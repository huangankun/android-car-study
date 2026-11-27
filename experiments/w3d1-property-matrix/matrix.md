# W3D1 · 属性行为矩阵（实测两批：2026-11-24 CLI 侧 / 2026-11-27 App 侧）

环境：AVD `aaos`（Android 13 / `sdk_gcar_arm64` / userdebug / `adb root`）；AOSP 源码对齐 `refs/tags/android-13.0.0_r83`（镜像报错文本与该 tag 逐字一致，`android13-release` 对不上，见 P3）。
原始命令：`commands.txt`；原样输出：`raw/`（CLI 批）+ `../w3d1-app-permission/raw/app-logcat.txt`（App 批）。

## 一、矩阵主表

| # | 调用者 / 属性 / 操作 | 实测输出（截断） | 拒在哪一层 | 源码依据 | 证据 |
|---|---|---|---|---|---|
| 1 | shell（VehicleHal 直连）· `HVAC_TEMPERATURE_SET` 0x15600503（float，区 0x31/0x44，16–32℃）→ area 0x31 写 22.5 | `set ... successfully`，读回 `floatValues: [22.5]` | **全链路通** | `CarShellCommand.runSetVehiclePropertyValue` | commands.txt |
| 2 | 同上 · area 0x99（不存在的区） | `Cannot set a property: ... (code 2)` | **VHAL**：`StatusCode.INVALID_ARG` | `CarShellCommand` L2543 兜底打印；`VehicleHal.set(v)` 抛 ServiceSpecificException | 命令 2 |
| 3 | 同上 · `GEAR_SELECTION` 0x11400400（access 0x1 只读，GLOBAL 区）写 8 | `(code 4) (code 4)` | **VHAL access 位**（服务层已放行） | 同 #2 | `raw/r3-readonly.txt` |
| 4 | 同上 · `HVAC_FAN_SPEED` 0x15400500（int 1–7，区 0x75）误用 area 0 | `Property area type is inconsistent with given area ID: 0` | **CarShellCommand 自己的入参检查**，连 VehicleHal 都没进 | `CarShellCommand` L2533–2536 + `isPropertyAreaTypeGlobal()` L3279（纯位运算 `(propId & VehicleArea.MASK) == GLOBAL`） | 命令 3 |
| 5 | 同上 · 伪造 propId 0x1a0000ff（SEAT 区位）用 area 0 | **同一句** | 同上（**与属性是否存在无关**） | 同上 | `raw/r4-unknown-prop.txt` |
| 6 | 同上 · 0x11400100（GLOBAL 位合法、HAL 未声明）area 0 写 8 | `Cannot set a property: ... (code 2)` | **VHAL**：不在支持列表 → INVALID_ARG | 同 #2 | `raw/r4b-unknown-11400100.txt` |
| 7 | 同上 · `VEHICLE_MAP_SERVICE` 0x11e00c00（vendor 组）写 1 | `Unsupported property type: property=299895808, areaId=0` | **CarService 进程内 VehicleHal**：造不出 `HalPropValue` | `VehicleHal.setPropertyFromCommand` L667–675 | `raw/r5-vendor-write.txt` |
| 8 | 同上 · 只写属性 `SEAT_MEMORY_SELECT` 0x15400b80（access 0x2）读 | `Can not get property value for property: ... in areaId: 1 // 0x1.` | **VehicleHal catch-all**（真因被吞） | `VehicleHal.dumpPropertyValueByCommand` L843–850：`catch (RuntimeException)` 一律打这一句 | `raw/r5-writeonly-read.txt` |
| 9 | 同上 · vendor 组 0x11e00c00 读 | **同一句** | 同上（原因是权限组不够） | 同上 | `raw/r5-vendor-read.txt` |
| 10 | 同上 · 未实现的 vendor 属性 0x21400f34 读 | **同一句** | 同上（原因是属性根本不存在） | 同上 | `raw/r5-unknownvendor-read.txt` |
| 11 | `su 10200 cmd car_service`（**伪 App 身份，无效实验**） | get/set 全成功，连 `PERF_VEHICLE_SPEED` 都读得到 | **不是权限漏洞**：命令跑在 CarService 进程内，属性调用身份是 system uid | `BinderHelper.onTransactForCmd` L85–87 注释「不检查 shell uid，底层命令应自检」；`CarShellCommand` 构造函数形参直接是 `VehicleHal` | `raw/r6-app-uid-*.txt` |
| 12 | 同一 uid 10200 跑 `dumpsys car_service --services` | `Permission Denial: ... without permission android.permission.DUMP` | **ICarImpl.dump 的 DUMP 检查**（这里才用了调用者身份） | `ICarImpl.dump` L707–712 | 命令输出 |
| 13 | **真 App**（uid 1010204，零 car 权限）· 读 `HVAC_TEMPERATURE_SET` 0x31 | `SecurityException: requires android.car.permission.CONTROL_CAR_CLIMATE` | **CarPropertyService 服务层权限校验** | `CarPropertyService.checkPropertyAccessibility` → `VehiclePropertyIds.getReadPermission` | `app-logcat.txt` |
| 14 | 同一 App · 写 `HVAC_TEMPERATURE_SET` 0x31 = 21.0f | `SecurityException: requires android.car.permission.CONTROL_CAR_CLIMATE` | 同上（**读和写共用一个权限**） | 同上 | `app-logcat.txt` |
| 15 | 同一 App · 读只写属性 `SEAT_MEMORY_SELECT` 0x15400b80 | `SecurityException: Platform does not have permission to read value for property Id: 0x15400b80` | 同上，但走「该属性没有 read 权限 → 特殊文案」分支 | 同上 | `app-logcat.txt` |
| 16 | 同一 App · 读 `PERF_VEHICLE_SPEED` 0x11600207 | `SecurityException: requires android.car.permission.CAR_SPEED` | 同上 | 同上 | `app-logcat.txt` |

App 批的完整 logcat：

```
11-27 11:48:09.001  3850  3850 I CARPROBE: =START= uid=1010204 pkg=com.example.carprobe
11-27 11:48:09.006  3850  3887 I CARPROBE: createCar OK, connected=true
11-27 11:48:09.007  3850  3887 I CARPROBE: getCarManager OK, pm=android.car.hardware.property.CarPropertyManager@675ff8
11-27 11:48:09.008  3850  3887 E CARPROBE: GET temp DENIED java.lang.SecurityException: requires android.car.permission.CONTROL_CAR_CLIMATE
11-27 11:48:09.008  3850  3887 E CARPROBE: SET temp DENIED java.lang.SecurityException: requires android.car.permission.CONTROL_CAR_CLIMATE
11-27 11:48:09.009  3850  3887 E CARPROBE: GET seatmem DENIED java.lang.SecurityException: Platform does not have permission to read value for property Id: 0x15400b80
11-27 11:48:09.009  3850  3887 E CARPROBE: GET speed DENIED java.lang.SecurityException: requires android.car.permission.CAR_SPEED
11-27 11:48:09.016  3850  3887 I CARPROBE: =END=
```

## 二、这张表推翻了四个想当然

1. **同一条报错文本对应至少三种原因。** `Can not get property value for property: X in areaId: Y.` 只有一个出处：`VehicleHal.dumpPropertyValueByCommand()` 的 `catch (RuntimeException)`。只写属性无读权限、vendor 权限组不够、属性压根不存在，全压成同一句。**看到它不能归因**，必须换证据（logcat / 单独复现 / 源码分支判断）。
2. **`Property area type is inconsistent with given area ID` 跟属性真假无关。** 来自 `CarShellCommand` 对 `(propId & VehicleArea.MASK) == VehicleArea.GLOBAL` 的位运算检查：areaId 传 `0` 而 propId 不是 GLOBAL 区，就先被 CLI 拒掉。**伪造的 propId 和真实存在的分区属性会得到完全相同的报错**——最容易让人错判成「属性不存在」。
3. **`cmd car_service` 不是 App 的代理人。** 它是 CarService 进程内的 shell 通道（`BinderHelper` 明确不校验 shell uid），属性读写直连 `VehicleHal`，不走 binder、不过权限检查。拿它「证明 App 侧会 SecurityException」是错的——#11 就是踩进去的坑。
4. **同一个操作，调用者不同，拒因完全不同。** 写只读属性 `GEAR_SELECTION`：#3（VehicleHal 直连）被 VHAL 判 `code 4 ACCESS_DENIED`；真 App 在服务层就被 `CONTROL_CAR_CLIMATE` 拦住，**根本到不了 VHAL**。面试要说清是哪一段拦的，不能一句「没权限」带过。

## 三、原任务表第 5 行（`STATUS_NOT_AVAILABLE` / code 3）：本镜像复现不出来，改源码论证

**实测结论**：`raw/status-scan.txt` 里 178 条属性逐条读，155 条 `status: 0`（AVAILABLE），23 条读失败且全部被那句 catch-all 吞掉，拿不到 status。**这台镜像里没有 status != AVAILABLE 的样本**，`code 3` 无法靠实验产出。

**源码论证（明确标注：未实测）**：`PropertyHalService.getProperty()`（L176–192）全程只做两件事——`isPropertySupportedInVehicle(halPropId)` 查 HAL 支持列表、`mVehicleHal.get(halPropId, areaId)` 取值，然后 `value.toCarPropertyValue(mgrPropId, propConfig)` 原样转换。**中间没有任何「取不到就构造 status=3」的分支**。所以 `STATUS_NOT_AVAILABLE` 只可能来自 VHAL 侧返回值，CarService 只做透传。要实测它，需要真车或 vendor 私有 VHAL 实现，模拟器给不了。

## 四、坑（写进 stepper 的问题日志）

| 编号 | 症状 | 原因 | 解法 |
|---|---|---|---|
| P1 | 按交接文档 `0x15400500` 写 22.5 | 该 ID 是 `HVAC_FAN_SPEED`（int 1–7，区 0x75），不是温度。温度是 `0x15600503`（float，区 0x31/0x44，16–32℃） | 写前先 `get-carpropertyconfig` 核对 propId/类型/区 |
| P2 | 所有失败命令 `echo $?` 都是 0 | `cmd` 只把输出写 stdout，业务失败不改退出码 | 判据看输出文本，不看 exit code |
| P3 | 拉 `android13-release` 的 `CarShellCommand.java` 找不到镜像里的报错文本 | 镜像对应 r83，该分支文本已改成 `inconsistent with given zone` | 先 grep 报错文本定位分支，再用 `refs/tags/android-13.0.0_r83` |
| P4 | `curl .../<path>?format=TEXT` 返回空 | gitiles 必须带 `+/<ref>/`：`.../Car/+/refs/tags/...?format=TEXT` | 见 commands.txt 里的完整 URL |
| P5 | macOS `base64 -d file.b64` 报错 | BSD base64 不吃位置参数 | `base64 --decode < file.b64 > out` |
| P6 | javac 报「找不到符号 Car / CarPropertyValue」 | 设备上 `/system/framework/android.car.jar` 里只有一个 `classes.dex`（dex 格式），javac 读不了 | 编译用 SDK 自带 stub：`platforms/android-34/optional/android.car.jar` |
| P7 | 覆盖安装后跑的还是旧代码 | Activity 已在栈里，`am start` 复用旧进程 | `adb install -r` → `am force-stop` → `am start` |
| P8 | 想用 `su 10200 cmd car_service` 冒充 App 验权限 | 命令在 CarService 进程内执行，调用者身份是 system uid | 权限实验只能真 APK：`../w3d1-app-permission/build.sh` 一键重建 |