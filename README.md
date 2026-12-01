# Android 车载系统服务学习记录

> Android Car / System Services Study Notes —— 记录我从「跑 → 读 → 改 → 写」四个动作出发，系统性学习座舱 Android 系统服务的过程。每一条命令、每一份 dump、每一个踩过的坑都是真实发生过的。

## 这是什么

一个公开的学习仓库。目标是建立 Android 系统服务（WMS / AMS / binder 应用侧 / CarService）与调试手段（dumpsys / perfetto / logcat）的实战经验，并把每一步的源码解读、实验、踩坑记录下来。

背景：作者有 10 年 C++ 车载多媒体 Framework 开发经验（智能座舱、高通 8295/8155 平台），强项在 HAL、多媒体栈、图形层，短板是 Android 系统服务这一环。这个仓库就是补齐这一环的过程——不是教程合集，而是带**真实命令、真实输出、真实踩坑**的学习日志。

## 方法论：跑 → 读 → 改 → 写

1. **跑**：先在模拟器上把系统服务「跑起来、看输出」（dumpsys / logcat / service call）
2. **读**：定向精读源码（Shizuku → AOSP CarService），只读一条链，不横读失控
3. **改**：改一处代码，用 dumpsys / 日志验证自己的修改
4. **写**：每个阶段沉淀一篇「问题 → 机制 → 验证」的文章

## 学习路线（4 周）

| 周 | 主题 | 内容 |
|---|---|---|
| W1 | 环境 + Shizuku | dumpsys 十连、Shizuku 源码精读与修改 |
| W2 | AAOS 黄金链路 | Vehicle HAL → CarService → CarPropertyManager → App |
| W3 | 改代码 + perfetto | CarService 加 dump 字段、perfetto 抓车控 trace |
| W4 | CarLauncher + 收尾 | dumpsys window、仓库收尾、面试 10 题 |

## 目录结构

<!-- TREE:START -->
```
./
├── experiments/
│   ├── w1d5-first-modification/
│   │   ├── build-info.txt
│   │   ├── logcat-evidence.txt
│   │   └── modification.patch
│   ├── w2d1-aaos/
│   │   ├── build-info.txt
│   │   ├── build-props.txt
│   │   ├── car-service-list.txt
│   │   ├── dumpsys-car_service.txt
│   │   └── screenshot-launcher.png
│   ├── w2d2/
│   │   ├── hals.txt
│   │   ├── inject-vhal-test.txt
│   │   ├── property-configs.txt
│   │   ├── property-reads.txt
│   │   ├── service-call.txt
│   │   └── services.txt
│   ├── w2d5/
│   │   ├── inject-timeline.txt
│   │   └── logcat-property-chain.txt
│   ├── w3d1-app-permission/
│   │   ├── app/
│   │   │   ├── src/
│   │   │   │   └── com/
│   │   │   │       └── example/
│   │   │   │           └── carprobe/
│   │   │   │               └── Probe.java
│   │   │   └── AndroidManifest.xml
│   │   ├── raw/
│   │   │   └── app-logcat.txt
│   │   └── build.sh
│   ├── w3d1-property-matrix/
│   │   ├── raw/
│   │   │   ├── propconfig.txt
│   │   │   ├── props.json
│   │   │   ├── r1-readonly-read-ok.txt
│   │   │   ├── r3-readonly.txt
│   │   │   ├── r4-unknown-prop.txt
│   │   │   ├── r4b-unknown-11400100.txt
│   │   │   ├── r4c-prop-zero.txt
│   │   │   ├── r4d-unknown-1540000a.txt
│   │   │   ├── r5-unknownvendor-read.txt
│   │   │   ├── r5-vendor-read.txt
│   │   │   ├── r5-vendor-write.txt
│   │   │   ├── r5-writeonly-read.txt
│   │   │   ├── r6-app-uid-get.txt
│   │   │   ├── r6-app-uid-set.txt
│   │   │   ├── r6-app-uid-vehicle-speed.txt
│   │   │   └── status-scan.txt
│   │   ├── commands.txt
│   │   └── matrix.md
│   └── README.md
├── notes/
│   ├── dumpsys/
│   │   ├── 01-activity.md
│   │   ├── 02-window.md
│   │   ├── 03-package.md
│   │   ├── 04-permission.md
│   │   ├── 05-power.md
│   │   ├── 06-battery.md
│   │   ├── 07-meminfo.md
│   │   ├── 08-cpuinfo.md
│   │   ├── 09-gfxinfo.md
│   │   ├── 10-services.md
│   │   └── README.md
│   ├── w1d3/
│   │   ├── BinderSender-annotated.md
│   │   ├── README.md
│   │   ├── ServiceStarter-annotated.md
│   │   ├── ShizukuService-annotated.md
│   │   ├── ShizukuUserServiceManager-annotated.md
│   │   └── shizuku-architecture.html
│   ├── w2d3/
│   │   ├── src/
│   │   │   ├── CarPropertyService.java
│   │   │   ├── IVehicle.aidl
│   │   │   ├── PropertyHalService.java
│   │   │   ├── README.md
│   │   │   └── VehicleHal.java
│   │   ├── CarPropertyService-annotated.md
│   │   ├── IVehicle-annotated.md
│   │   ├── PropertyHalService-annotated.md
│   │   ├── README.md
│   │   └── VehicleHal-annotated.md
│   ├── w2d4/
│   │   ├── src/
│   │   │   ├── CarPropertyManager.java
│   │   │   ├── ICarProperty.aidl
│   │   │   └── README.md
│   │   ├── CarPropertyManager-annotated.md
│   │   ├── ICarProperty-annotated.md
│   │   ├── README.md
│   │   ├── 概念辨析.md
│   │   └── 示例App-读车速.md
│   ├── w3d1/
│   │   ├── src/
│   │   │   ├── BinderHelper-r83.java
│   │   │   ├── CarPropertyManager-android-13.0.0_r83.java
│   │   │   ├── CarPropertyManager-android13-release.java
│   │   │   ├── CarPropertyService-android13-release.java
│   │   │   ├── CarPropertyService-r83.java
│   │   │   ├── CarServiceImpl-r83.java
│   │   │   ├── CarShellCommand-android-13.0.0_r83.java
│   │   │   ├── CarShellCommand-android13-release.java
│   │   │   ├── ICarImpl-r83.java
│   │   │   ├── PropertyHalService-r83.java
│   │   │   ├── README.md
│   │   │   └── VehicleHal-r83.java
│   │   └── README.md
│   ├── README.md
│   ├── w1d1-环境搭建-stepper.md
│   ├── w1d2-dumpsys十连-stepper.md
│   ├── w1d3-shizuku导读-stepper.md
│   ├── w1d4-深读与问题清单-stepper.md
│   ├── w1d5-第一次改代码-stepper.md
│   ├── w1d7-周复盘.md
│   ├── w2d1-aaos镜像试跑-stepper.md
│   ├── w2d1-car-service-map.md
│   ├── w2d2-dumpsys-car-service实验-stepper.md
│   ├── w2d2-车服务排障方法论.md
│   ├── w2d3-黄金链路导读-stepper.md
│   ├── w2d4-三层异步辨析.md
│   ├── w2d4-黄金链路App侧-stepper.md
│   ├── w2d5-logcat追踪-stepper.md
│   ├── w2d7-两周检查点复盘.md
│   └── w3d1-属性行为矩阵-stepper.md
├── scripts/
│   ├── README.md
│   └── check_readme.py
├── traces/
│   └── README.md
├── .gitignore
├── LICENSE
└── README.md
```
<!-- TREE:END -->

> 目录树由 `scripts/check_readme.py --fix` 自动生成，手改无效。

## 当前进度（13/28）

- [x] **W1D1** 环境搭建（cmdline-tools + arm64 模拟器 + AVD boot）
- [x] **W1D2** dumpsys 十连（10 条系统服务 dump，含逐段讲解）
- [x] **W1D3** Shizuku 导读（starter → service → BinderSender 架构图 + 源码逐行注释）
- [x] **W1D4** 深读与问题清单（attachApplication / observer / 去重 / UserService vs CarService）
- [x] **W1D5** 第一次改代码（加标记日志 → 构建 → logcat 验证，证据在 `experiments/`）
- [x] **W1D6** 文章底稿定稿《Shizuku 源码解读》（掘金暂缓，发布并入多平台分发待办）
- [x] **W1D7** 周复盘（[`notes/w1d7-周复盘.md`](./notes/w1d7-周复盘.md)）
- [x] **W2D1** AAOS 镜像试跑（Android 13 automotive arm64 启动成功，`dumpsys car_service` 1733 行）｜[车服务地图](./notes/w2d1-car-service-map.md)
- [x] **W2D2** dumpsys car_service 玩熟 + 属性读写 + service call 实验｜[stepper](./notes/w2d2-dumpsys-car-service实验-stepper.md)
- [x] **W2D3** 黄金链路精读（Vehicle HAL → CarService：读/写/事件三条路径 + 4 份逐行注释）｜[stepper](./notes/w2d3-黄金链路导读-stepper.md)
- [x] **W2D4** 精读 CarPropertyManager → 示例 App（双向 binder + 错误码翻译，黄金链路打通）｜[stepper](./notes/w2d4-黄金链路App侧-stepper.md)
- [x] **W2D5** logcat 追踪真实属性请求（CarShellCommand 入口 + mSyncGetSetPropertyOpCount + 注入时间戳对比）
- [ ] **W2** AAOS 黄金链路：Vehicle HAL → CarService → CarPropertyManager → App（进行中）

## 文章索引

> 为保护多平台首发权重，文章成稿独立存放在私有仓库维护；对外发布后在此回填公开阅读链接。

| # | 标题 | 状态 | 公开链接 |
|---|---|---|---|
| 01 | 不用 Root，让普通 App 调系统 API：Shizuku 源码拆解 | 已发布（公众号 · 老黄上车） | [微信阅读](https://mp.weixin.qq.com/s/IN2ZRjJ8DWVkR8Iv7or0EQ) |
| 02 | 一个车控属性从 HAL 到 App 的旅程 | 定稿待发 | 待回填 |

## 环境要求

- macOS（Apple Silicon）+ Android SDK（cmdline-tools / platform-tools / emulator）
- Android 14（API 34）`google_apis;arm64-v8a` 模拟器镜像
- 构建 Shizuku 额外需要：**NDK 29** + **JDK 21**（JDK 17 会报「无效的源发行版：21」）

## 更新记录

- 2026-10-30：W1D1-W1D2（环境 + dumpsys 十连）
- 2026-10-31：W1D3-W1D4（Shizuku 导读 + 深读）+ W1D5 环境搭建（NDK/Java 21）
- 2026-11-01：W1D5 首次改代码验证通过 + W1D6 文章 v1
- 2026-11-02：W1D6 文章底稿定稿；W1D7 周复盘 → **W1 完成（7/28）**；掘金暂缓，发布并入「多平台分发」待办
- 2026-11-03：W2D1 AAOS 镜像试跑成功（复合 tag + QEMU 逗号坑已解）+ W2D2 属性读写闭环 + service call 实验
- 2026-11-04：W2D2 修正 inject 认知（伪造事件非写操作）+ 新增车服务排障方法论
- 2026-11-11：W2D3 黄金链路精读（Vehicle HAL → CarService 三条路径 + 4 份逐行注释 + AOSP 源码存档）
- 2026-11-13：W2D4 精读 CarPropertyManager → 示例 App（双向 binder + 错误码翻译）+ 概念辨析（Stub/强弱类型）
- 2026-11-16：W2D4 复习（三层异步辨析）+ W2D5 logcat 追踪 + README 全量校验脚本 check_readme.py
- 2026-11-18：W2D5 修正（`get` 也触发 `mSyncGetSetPropertyOpCount`——真机复验 + android14-release 源码；原文误称 get 不触发）
- 2026-11-19：W2D7 两周检查点复盘（补做）+ 排期口径改为「按阶段目标、不锁报到日」；CarLauncher 整条线降级
- 2026-11-22：W2D7 复盘去掉「3 道自测题」模板，改为三个待拍板；排期二次校准（A 段 11-22 当天收，W3 从 11-24 起，让开 11-23/11-25 两个求职关键日）
- 2026-11-27：W3D1 属性行为矩阵（16 行 × 归因到层，含真 App 权限探针 APK）；源码对齐 android-13.0.0_r83；W2D7 复盘收口，首发渠道定为公众号
- 2026-12-01：文章 01 正式对外发布（公众号「老黄上车」，已声明原创，含时序图）→ https://mp.weixin.qq.com/s/IN2ZRjJ8DWVkR8Iv7or0EQ

## License

[MIT](./LICENSE)