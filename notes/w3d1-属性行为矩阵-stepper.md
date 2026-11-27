# W3D1 · 属性行为矩阵：把一个车控属性「怎么被拒」测到比改代码的人更细

> 日期：2026-11-24（CLI 批）/ 2026-11-27（App 批）
> 环境：AVD `aaos`（Android 13 / `sdk_gcar_arm64` / userdebug / `adb root`）
> 源码对齐：`refs/tags/android-13.0.0_r83`（`notes/w3d1/src/`）
> 产物：`experiments/w3d1-property-matrix/`（矩阵 + 原始输出）、`experiments/w3d1-app-permission/`（最小权限探针 APK）

## 任务卡

**目标**：在不能编译 AOSP 的前提下，用「可观测行为」把车控属性读写的失败路径测到方法级——每一条失败都要说清是**哪一层**拒的：CarShellCommand 的入参检查 / CarService 进程内的 VehicleHal / 服务层权限校验 / VHAL 的 access 位与状态码。

**为什么这么干**：W3 原定义是「改 CarService 加 dump 字段」，但本地没有 AOSP 源码树、Mac 也不能编（要 Linux + 约 400GB）。C 版把「我改过代码」换成「我把行为测到比改代码的人更细」，面试时讲的是**分层归因能力**，不是改过哪一行。

**知识点清单**（自测出题源就在这几条上）

1. `cmd car_service` 的命令在哪执行、调用者身份是谁。
2. 属性权限校验发生在哪一层，读/写是否同一个权限。
3. `propId` 的位布局：VehiclePropertyType（bit 20–23）/ VehicleArea（bit 24–27），GLOBAL 区判定。
4. `StatusCode`：`INVALID_ARG(2)` / `NOT_AVAILABLE(3)` / `ACCESS_DENIED(4)` 分别是谁产生的。
5. 「同一条报错文本」为什么不能当归因证据。

---

## S1 起环境，先确认「这镜像是什么」

```bash
A=~/Library/Android/sdk/platform-tools/adb
$A devices
$A shell getprop ro.build.version.release   # 13
$A shell getprop ro.build.type              # userdebug → 可以 adb root
$A root
$A shell id                                 # uid=0(root)
```

`adb root` 能成功是因为镜像是 userdebug，不是 user build。这一步不做，后面所有 `set-property-value` 都可能被 shell 权限挡住，测出来的「失败」全是假的。

## S2 属性清单是唯一的事实源：178 条

```bash
$A shell cmd car_service get-carpropertyconfig > raw/propconfig.txt
grep -c '^Property:' raw/propconfig.txt        # 178
```

**别用 `wc -l`**：每条属性可能带 `\tareaId:` 子行，行数 ≠ 属性数（这个坑之前污染过两周的统计）。

写之前必查三件事：**propId 对应的名字、属性类型（int/float）、areaId**。交接文档里给我的 `0x15400500` 写「HVAC 温度」是错的——它是 `HVAC_FAN_SPEED`（int 1–7，区 0x75）。温度是 `0x15600503`（float，区 0x31/0x44，16–32℃）。

## S3 CLI 批：把六种失败打出来

```bash
# ① 正常写：分区 float 属性
$A shell cmd car_service set-property-value 0x15600503 0x31 22.5
$A shell cmd car_service get-property-value 0x15600503 0x31     # 读回 22.5
$A shell cmd car_service set-property-value 0x15600503 0x31 16.0 # 恢复

# ② 不存在的区
$A shell cmd car_service set-property-value 0x15600503 0x99 22.5   # (code 2)

# ③ 只读属性
$A shell cmd car_service set-property-value 0x11400400 0 8         # (code 4)

# ④ area 传 0 给分区属性
$A shell cmd car_service set-property-value 0x15400500 0 22.5
#   → Property area type is inconsistent with given area ID: 0

# ⑤ 伪造 propId（area 也传 0）
$A shell cmd car_service set-property-value 0x1a0000ff 0 1
#   → 同一句！跟「属性不存在」没关系

# ⑥ HAL 未声明但区位合法
$A shell cmd car_service set-property-value 0x11400100 0 8         # (code 2)
```

**这一步最大的收获不是成功那行，而是发现「同一个报错文本对应不同层」**：

| 输出 | 谁打的 | 在哪 |
|---|---|---|
| `Property area type is inconsistent with given area ID` | `CarShellCommand` | 进程内位运算检查，**没进 VehicleHal** |
| `(code 2)` / `(code 4)` | VHAL 返回的 `StatusCode` | `VehicleHal.set()` → `IVehicle.set` |
| `Unsupported property type` | `VehicleHal.setPropertyFromCommand` | 造不出 `HalPropValue`（拿不到属性类型） |
| `Can not get property value ... in areaId` | `VehicleHal.dumpPropertyValueByCommand` 的 `catch (RuntimeException)` | **catch-all，真因被吞** |

`isPropertyAreaTypeGlobal` 的实现只有一行位运算：

```java
return (Integer.decode(property) & VehicleArea.MASK) == VehicleArea.GLOBAL;
```

所以「属性存不存在」跟这条报错毫无关系——**伪造 propId 和真实存在的分区属性，报错一字不差**。

## S4 反证：`cmd car_service` 根本不能代表 App

试过最偷懒的路子：`su 10200 cmd car_service get-property-value ...` 冒充普通 App uid。

结果**全部成功**，连本该要 `CAR_SPEED` 权限的 `PERF_VEHICLE_SPEED` 都读得到。

同一 uid 跑 `dumpsys car_service` 却被拒：`without permission android.permission.DUMP`。

矛盾点就是答案所在——去看源码：

- `CarShellCommand` 的构造函数形参直接是 **`VehicleHal`**（CarService 内部类，不经 binder），说明命令在 CarService 进程里跑。
- `BinderHelper.onTransactForCmd` 的注释写得很直白：「does not check shell UID so that test apps not having shell UID can use it. **Note that underlying command still should do necessary permission checks**」。
- 而 `get/set-property-value` 走的是 VehicleHal 直连，**没有任何权限检查**。

结论：属性调用的身份是 `system`（uid 1000），不是 10200。`su` 换 uid 换了个寂寞。**这条路验不出 App 侧权限**，必须真 APK。

## S5 App 批：最小 APK（不依赖 Gradle）

目录 `experiments/w3d1-app-permission/`，`./build.sh` 一键重建：

```bash
javac -bootclasspath android.jar:optional/android.car.jar  →  d8 → classes.dex
aapt2 link（无 res，只 link manifest）→ zip 塞 dex → zipalign → apksigner（debug keystore）
adb install -r out/aligned.apk
adb logcat -c && adb shell am start -n com.example.carprobe/.Probe && sleep 5
adb logcat -d -s CARPROBE:*
```

App 里**故意不声明任何 `android.car.permission.*`**，依次读温度、写温度、读只写属性、读车速属性。实测：

```
I CARPROBE: =START= uid=1010204 pkg=com.example.carprobe
I CARPROBE: createCar OK, connected=true
I CARPROBE: getCarManager OK, pm=android.car.hardware.property.CarPropertyManager@675ff8
E CARPROBE: GET temp DENIED java.lang.SecurityException: requires android.car.permission.CONTROL_CAR_CLIMATE
E CARPROBE: SET temp DENIED java.lang.SecurityException: requires android.car.permission.CONTROL_CAR_CLIMATE
E CARPROBE: GET seatmem DENIED java.lang.SecurityException: Platform does not have permission to read value for property Id: 0x15400b80
E CARPROBE: GET speed DENIED java.lang.SecurityException: requires android.car.permission.CAR_SPEED
I CARPROBE: =END=
```

三条结论：

1. App 侧第一道墙是 **`CarPropertyService` 的权限校验**，抛在 binder 返回点，App 只会看到 `SecurityException`。
2. 读和写 HVAC 温度**共用 `CONTROL_CAR_CLIMATE`**，不是各一个权限。
3. 只写属性被读时给的是另一句文案（`Platform does not have permission to read value for...`），跟「缺 CAR_XXX 权限」不是同一条分支。

对照 #3：同样是写 `GEAR_SELECTION`（只读属性），VehicleHal 直连那条路能到 VHAL 拿到 `code 4`；真 App 在服务层就被权限拦住，**到不了 VHAL**。同一操作、不同调用者、不同层——这就是「分层归因」的完整证据。

## S6 源码定因（`notes/w3d1/src/`，android-13.0.0_r83）

| 文件 | 关键行 | 作用 |
|---|---|---|
| `CarShellCommand.java` | L2533–2536、L2543、L3279 | 入参 area 检查、异常兜底打印、GLOBAL 位运算 |
| `VehicleHal.java` | L667–675、L843–850 | `setPropertyFromCommand` 造值、`dumpPropertyValueByCommand` 的 catch-all |
| `BinderHelper.java` | L85–107 | cmd 通道不校验 shell uid 的注释与实现 |
| `ICarImpl.java` | L183–185、L707–712 | 注册 cmd 监听、dump 的 DUMP 权限校验 |
| `PropertyHalService.java` | L176–192 | `getProperty` 只查支持列表 + 透传，不构造 status |
| `CarPropertyService.java` | 权限校验入口 | `checkPropertyAccessibility` |

拉单文件的命令（googlesource 直连不通，必须走代理且 URL 带 `+/<ref>/`）：

```bash
curl -sS -x http://127.0.0.1:7897 \
  "https://android.googlesource.com/platform/packages/services/Car/+/refs/tags/android-13.0.0_r83/service/src/com/android/car/CarShellCommand.java?format=TEXT" \
  | base64 --decode > CarShellCommand.java
```

## 问题日志（全部真实踩过）

| 编号 | 症状 | 原因 | 解法 |
|---|---|---|---|
| P1 | 按交接文档写 `0x15400500 22.5` | 那是 `HVAC_FAN_SPEED`（int 1–7）；温度是 `0x15600503` | 写前查 `get-carpropertyconfig` |
| P2 | 失败命令 `echo $?` 都是 0 | `cmd` 业务失败不改退出码 | 看输出文本 |
| P3 | `android13-release` 源码里找不到镜像的报错文本 | 镜像对应 r83，分支文本已改 | 先 grep 报错文本定位 tag |
| P4 | gitiles 返回空文件 | URL 必须带 `+/refs/tags/.../` 段 | 见 S6 命令 |
| P5 | `base64 -d file.b64` 报错 | BSD base64 不吃位置参数 | `base64 --decode < f.b64` |
| P6 | javac 找不到 `Car`/`CarPropertyValue` | 设备 `/system/framework/android.car.jar` 里只有一个 `classes.dex` | 编译用 `platforms/android-34/optional/android.car.jar` |
| P7 | 覆盖安装后日志没变 | Activity 复用了旧进程 | `install -r` → `am force-stop` → `am start` |
| P8 | 用 `su <uid> cmd car_service` 冒充 App | 命令在 CarService 进程内跑，身份是 system | 权限实验只能真 APK |

## 面试高频命令（亲手敲一遍）

```bash
# 1) 看我手上这个属性到底能不能写（先看 access 位）
adb shell cmd car_service get-carpropertyconfig 0x15600503
# 2) 写一个分区属性（注意 areaId 不是 0）
adb shell cmd car_service set-property-value 0x15600503 0x31 22.5
# 3) 拿权限证据（真 App 侧只会看到 SecurityException）
adb logcat -d -s CARPROBE:* | grep DENIED
```

**带走的方法**：看到「操作失败」，先问三句——① 这条报错是**哪行代码**打印的？② 打印它的是**客户端、CarService 还是 VHAL**？③ 换个调用者身份（shell / 真 App / 直连 VHAL）结论会不会变？三句问完，归因基本就落位了。

## 自测 3 题（先自己答，再看线索）

1. `set-property-value 0x15400500 0 22.5` 报 `Property area type is inconsistent with given area ID: 0`。这与「属性是否存在」有关吗？它到底是哪一层拒的、依据是什么？（线索：S3 表 + L3279）
2. 同一个只读属性 `GEAR_SELECTION`，用 `cmd car_service` 写会得到 `code 4`；换成一个没权限的普通 App 去写，会得到什么？为什么会不一样？差在哪一段？（线索：S5 结论 3）
3. 真 App 读 `HVAC_TEMPERATURE_SET` 和写 `HVAC_TEMPERATURE_SET`，需要几个权限？说出权限名，并解释为什么不能用 `Can not get property value` 这句判断失败原因。（线索：S5 logcat + S3 表末行）