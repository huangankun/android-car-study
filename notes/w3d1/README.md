# notes/w3d1/ · AOSP 源码存档

W3D1 用到的源码文件，从 `android.googlesource.com` 单文件拉取（googlesource 直连不通，需走代理）：

```bash
curl -sS -x http://127.0.0.1:7897 \
  "https://android.googlesource.com/platform/packages/services/Car/+/refs/tags/android-13.0.0_r83/<path>?format=TEXT" \
  | base64 --decode > <file>.java
```

## 为什么固定 r83

镜像报错文本与 `refs/tags/android-13.0.0_r83` **逐字一致**；`android13-release` 分支的同一段代码文本已经改过（`inconsistent with given zone`）。引用行号前先对分支，否则会指出错误的依据。

## 文件清单（`src/`）

| 文件 | 关键位置 | 本次用它证明什么 |
|---|---|---|
| `CarShellCommand-android-13.0.0_r83.java` | L2533–2536、L2543、L3279 | `Property area type is inconsistent…` 是 CLI 自己的位运算入参检查 |
| `VehicleHal-r83.java` | L667–675、L843–850 | `Unsupported property type` 在造 `HalPropValue` 时抛；`Can not get property value` 是 catch-all |
| `BinderHelper-r83.java` | L85–107 | `cmd` 通道不校验 shell uid（注释要求底层命令自检） |
| `ICarImpl-r83.java` | L183–185、L707–712 | cmd 监听器注册；`dump()` 才有 DUMP 权限校验 |
| `PropertyHalService-r83.java` | L176–192 | `getProperty` 只查支持列表 + 透传，不构造 status |
| `CarPropertyService-r83.java` | — | 服务层权限校验入口所在类 |
| `CarPropertyManager-android-13.0.0_r83.java` | L985 | 客户端 `Unsupported property` 抛点 |

源码为 Apache 2.0，仅作学习比对，行号请以本目录文件为准（不要对照在线最新版）。