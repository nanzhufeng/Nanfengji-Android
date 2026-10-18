<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

# 当前交接：南枫记

## 当前增量：紧凑灵动岛与系统图标遮挡（2026-09-18）

- 用户截图：普通“已修改 2 条分类”变成巨大黑色面板，带多余“南枫记”小字，并被系统状态栏图标覆盖。只改代码/验证，不覆盖安装。
- 确认代码原因：IsletIsland 原来在 title.length > 5 或详情/错误时延迟 420ms 自动展开，固定追加 98/150dp 高度，detail 为空补“南枫记”；普通应用窗口仍放在系统状态栏区域。
- 删除自动展开，短提示默认始终单行胶囊；宽度按实际文字、图标和摄像头间隙计算（80–280dp 且受视口限制），默认 36dp 高，图文居中，保留中心弹性展开收缩。无详情普通提示不再响应无意义展开。
- 有真实详情/多动作的提示仅在主动点击时展示内容，详情高度按实际内容测量、最大 280dp，删除空占位文案。人工核对保留紧凑直达动作。常规成功提示保留原结果文字，不再一律替成“已完成”。
- MainActivity 长消息不再用“南枫记”代替标题；DynamicIslandView 初始标题为空。
- 层级：优先已有且获许可的 TYPE_ACCESSIBILITY_OVERLAY；其次已获悬浮窗权限的 TYPE_APPLICATION_OVERLAY，再退回 Activity panel。普通窗口因系统限制无法覆盖状态栏，回退时居中放在状态栏下方并关闭不存在的摄像头间隙。FileOperationFeedback 的应用 Dialog 也使用安全位置。未扩大无障碍许可/采集设置权限。
- 平台依据：https://developer.android.com/reference/android/view/WindowManager.LayoutParams 说明 application overlay 低于系统状态栏；AOSP WindowManagerPolicy 的 accessibility overlay 层高于 status bar。OPPO 真实渲染尚未验收。
- 红灯：普通 overlay 的实际 LayoutParams.y 断言失败，确认原布局放在系统图标下。绿灯：45 项窗口、紧凑信息、摄像头、采集反馈/核对回归通过，0 失败/错误/跳过；Release Kotlin 编译、lintRelease、git diff --check 通过。
- 命令：`:app:testDebugUnitTest --tests '*DynamicIsland*' --tests '*ScreenshotFeedbackCoordinator*' --tests '*ScreenshotProcessingFeedbackWindow*' --tests '*CaptureReviewPromptPolicy*' :app:compileReleaseKotlin :app:lintRelease`，Android Studio JBR，max-workers=2。
- 证据：`/Users/nanzhufeng/.codex/artifacts/nanfengji-island-compact-20260918`（red.log、verification.log、tests.json）。未生成交付包、未安装、无模拟器/真机视觉证据，未提交/上传。
- [上一交接](2026-09-18-before-compact-island-handoff.md)：批量分类记忆、暗色按钮、纯色＋、月份平面化均尚未安装。继续等待用户明确安装指令。

## 持续边界

- 新一键采集仍为 P0 / WAITING_FOR_DEVICE_VALIDATION，P1 图像采集、P2 模型接入及 P4 真机全链路未完成；旧路径按用户最新要求提前停用，不能称新一键采集已可录入。
- 历史模拟器启动/渲染 ANR 仍无单一确定根因。真机完整动效、连续保存时延、新手势、真实模型与云同步未在此次安装中验收。
- 用户已删除“功能审阅”，不得重新加入设置。禁止 connected*AndroidTest、主设备 Debug/仪器测试、卸载或清数据。

## 停止范围

本轮代码修复和定向验证完成；不覆盖安装。不能把系统窗口类型/定位测试冒充 OPPO 状态栏实机视觉验收。
