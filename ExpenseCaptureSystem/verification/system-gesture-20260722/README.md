# Android 底部系统手势专项验证

## 验收目标

- 从屏幕精确底边上滑时，由 Android 一次完成 Home 手势，不先滚动 App 页面或临时显示黑色系统托板。
- 从页面内容区起滑时，仍由页面正常滚动。
- 修复窗口手势策略后，主导航、固定筛选和内容布局保持既有位置，不用整体上移规避冲突。

## 隔离模拟器证据

- 设备：本任务独立 Find N5 外屏规格 AVD，`1140 × 2616 / 442dpi / font scale 1.0`，手势导航模式。
- 精确底边上滑：5/5 次直接进入 Launcher，0 次停留 App、弹黑条或滚动页面。
- 内容区上滑：App 保持前台并正常滚动。
- 四个导航入口边界保持原值：`y=2464–2597`。
- 截图：[主导航原几何](01-main-navigation-original-geometry.png)。

## OPPO 真实设备证据

- OPPO 验收时正式包与设备安装包 SHA-256 一致：`579967d040f5b3ea09f49655e69f2fe45ea8fc9e0ae8ddfda6cfed1726d7b43b`。checkpoint 冻结包为 `3f6904ea…a6d49`；设备随后离线，未把后者冒充精确同包真机复验。
- 精确底边上滑一次进入 ColorOS Launcher；主导航边界安装前后均为 `y=2464–2597`。
- 安装前后均为 13,868 条流水，数据目录 inode 均为 `1663076`；`stopped=false`，截图前台服务保持运行。
- 真机截图含真实消费数据，仅保留在项目外私有验收目录，不进入 Git。

## 自动门禁

- `BottomNavigationGlassContractTest` 固定透明系统栏、默认系统栏行为、禁止 transient-bar 首滑召回与原底部几何。
- JVM 953 项强制重跑，0 失败、0 错误、1 条件跳过。
- Android 测试源码、Release lint/build、六皮肤基线 19/19 与 `git diff --check` 通过。
