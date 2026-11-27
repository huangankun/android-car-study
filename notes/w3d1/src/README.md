# notes/w3d1/src/ · 源码原样存档

由 `../README.md` 的 `curl | base64 --decode` 命令直接从 `android.googlesource.com` 拉取，**未做任何改动**，用于核对报错文本与行号（Apache 2.0）。

| 文件 | 分支 | 说明 |
|---|---|---|
| `CarShellCommand-android-13.0.0_r83.java` | android-13.0.0_r83 | **本次基准**：报错文本与镜像逐字一致 |
| `VehicleHal-r83.java` | android-13.0.0_r83 | `setPropertyFromCommand` / `dumpPropertyValueByCommand` |
| `BinderHelper-r83.java` | android-13.0.0_r83 | `onTransactForCmd`（cmd 通道不校验 shell uid） |
| `ICarImpl-r83.java` | android-13.0.0_r83 | cmd 监听器注册 + `dump()` 的 DUMP 校验 |
| `PropertyHalService-r83.java` | android-13.0.0_r83 | `getProperty` 只查支持列表并透传 |
| `CarPropertyService-r83.java` | android-13.0.0_r83 | 服务层权限校验入口 |
| `CarPropertyManager-android-13.0.0_r83.java` | android-13.0.0_r83 | 客户端侧抛点 |
| `CarServiceImpl-r83.java` | android-13.0.0_r83 | `CarService` 的薄壳（真正实现在 `ICarImpl`） |
| `CarShellCommand-android13-release.java` | android13-release | **对照用**：同段代码文本已改（`inconsistent with given zone`），说明不能盲引分支 |
| `CarPropertyManager-android13-release.java` | android13-release | 对照用 |
| `CarPropertyService-android13-release.java` | android13-release | 对照用 |

引用行号时**只引 r83 那几份**，并注明「以本目录文件为准」。