<!-- nanfengji-contract-role: history -->
> 历史证据：全文中的“当前／最新”、版本、旧命令和能力描述只属于各自记录日期，不提供现行规则或操作授权；[合同索引](contracts/README.md)。
> 当前实现与维护请从[现行入口](one-shot-capture-implementation.md)和[项目状态](PROJECT_STATUS.md)读取。原证据正文不改写。

# 采集入口架构复核（2026-09-18）

> 2026-09-19 用户已放弃 Shizuku 路线，暂用现有系统底部双指上划与上下音量键。本页保留失败分析和隔离实验作为历史证据，不再授权继续宽范围输入接管研究或部署；当前入口以 [模型录入合同](screenshot-model-recording-contract.md#2-允许来源与提示资格) 为准。未交付的 Shizuku Debug 依赖与接入已移除并备份，未更改手机权限或卸载已安装的软件。

## 结论与范围

宽范围双指上划尚未实现，v1/v3 的输入接管方案已被用户实际操作否决；v2 只是撤回输入接管的恢复包，不是宽手势修复。不得继续调整阈值或补发点击后再次作为修复交付。

本报告先记录代码、平台输入、合同、设置路由与测试可信度审查，再记录用户要求的最小实现。下文“已确认的问题”是 v1/v2/v3 历史缺陷，不应当作最新源码描述。既有其他未提交成果保留。

### 后续实现状态（同日晚间）

- 已从服务中移除 TouchInteractionController、触摸探索接管、区域配置和合成补点；Manifest 明确不请求触摸探索、不能合成手势。当前只接收系统快捷回调。此举移除吞点击的代码路径，但不代表用户物理触摸已验收，也不实现下半屏宽手势。
- 按用户截图将页面改为恰好两张卡片：上卡标题“一键采集”居中，仅“服务设置”和“快捷方式设置”两个按钮；小字、设置帮助、暂停和诊断删除。下卡仅解释双指上划与上下音量键。外部入口读取真实系统服务/快捷绑定显示“已设置”或“未设置”。
- 两个目的地分开。普通应用直接请求受保护设置失败后，已连接的本应用服务仅在用户明确点击时，通过系统设置公开 UI 行导航到本服务页或快捷编辑页；最多 6 秒、限定 Settings 包、指定请求显示器、唯一标签、禁止点选开关/勾选框，离开 Settings 或不确定即停止。未连接服务的首次授权仍存在只能进入系统总页的限制，不能宣称所有状态均已直达。
- 新增实际节点 ACTION_CLICK、不同目标显示器、超时/离开、重复标题、权限控件和服务目的地停止的测试。全套 250 suites、1399 tests：1398 通过、1 个历史夹具跳过、0 失败/错误；Debug/Release 构建与 Release lint 通过。没有运行 connected AndroidTest。
- 最新源码已不同于 v3；OPPO 尚未安装本轮构建。普通 App 在真实 OPPO 的两个跳转、状态回显、物理导航仍待保数据覆盖后的独立验收；模拟器/单测不代替真机。

用户要求保持不变：双指上划是主要入口，起手位置有合理操作范围；上下音量键入口保留；不增加屏幕采集按钮；主动采集不做应用/交易页面白名单；普通点击、滚动和主导航不能被破坏。锁屏、安全窗口等安全边界不因扩大应用范围而取消。

## 已确认的问题

最新逐项复核和重新设计见本文末尾“第二轮审查与重新设计”；下表保留先前 v1/v2/v3 的失败机制。

| 优先级 | 问题 | 证据与影响 |
|---|---|---|
| P0 | 把“识别手势”实现成“先接管下半屏的所有触摸” | `ScreenCaptureAccessibilityService.kt:143–219`；等待第二指期间，原应用没有获得正常触摸流。用户已两次报告底栏点击失效。 |
| P0 | 用合成点击替代原始点击 | 同文件 `replayTap`；v3 在 STATE_CLEAR 后注入新的 48ms 点击，没有成功/取消回调、原事件身份或防重入证明。即便某次点击有效，也不能证明原始按下、抬起、长按、拖动及焦点语义保留。 |
| P0 | 放行方案同时绕过识别 | v2 全屏 touch-exploration passthrough 直接委托原应用；AOSP `TouchExplorer` 在该路径跳过手势识别，不能靠 `onGesture` 得到任意下半屏双指上划。 |
| P1 | 两个“快捷方式”按钮实际同一条路由 | `OneShotCaptureSettingsScreen.kt` 两个按钮调用同一个 `openSystemSettings`，其调用只请求服务详情，不请求音量键快捷编辑。 |
| P1 | OPPO 详情/快捷设置受权限保护，静默回退总页 | `CaptureAccessibilitySetup.kt:43`；真实 ColorOS Settings Manifest 中详情要求 `OPEN_ACCESSIBILITY_DETAILS_SETTINGS`（signature\|installer），快捷编辑要求 `MANAGE_ACCESSIBILITY`（signature\|setup\|recents\|role）。普通 App 无该权限。原代码捕获失败后直接打开无障碍总页，按钮名称却没有变化。 |
| P1 | 将配置、连接、回调和功能成功混为一谈 | `captureSetupHint` 用 connected/callbackCount 宣称可以试宽手势；所有入口共用一个回调计数，但 UI 宣称分别计数；设置页没有读取音量键实际绑定状态。 |
| P1 | 合同与实现冲突 | 实施文档承诺单指原样交还、不会自动点击；v3 实际启用 `canPerformGestures` 并补发点击。用户要求的是合理范围，45% 与 140ms 是实现自行设定，未经过操作验收。 |
| P1 | 测试只验证内部决定，不验证点击交付 | 策略单测断言 WAIT/DELEGATE/REPLAY_TAP；服务测试调用 accessibility-button shadow，不产生真实控制器触摸流。`gesturesDispatched.isEmpty()` 的用例没有进入补发路径。 |

### 设置直达的实际边界

读取的是这台 OPPO 的 `/system_ext/priv-app/Settings/Settings.apk`，不是根据其他系统版本猜测。

- 服务详情消费 `android.intent.extra.COMPONENT_NAME` 的扁平组件字符串。
- 快捷编辑页消费 fragment arguments 内的 `targets` 字符串数组；不是服务详情的同一入口。
- 这两个 Activity 虽然 exported，但有上述系统级权限，shell 能启动不能证明南枫记能启动。不能申请普通运行时权限解决，更不能用内部 fragment 注入绕过。
- ColorOS 另有公开的 `oplus.intent.action.settings.ACCESSIBILITY_DOWNLOAD`：要求 normal 级 `oplus.permission.settings.LAUNCH_FOR_EXPORT`，并支持 `fragment_args_highlight_list`。这是“已下载应用列表并高亮”的候选缩短路径，**不是快捷方式编辑直达**；本轮未将它写入 App，也未验证普通 App 调用，不以它冒充用户要求。
- 未找到已验证、普通应用可用的快捷编辑直达入口。不能通过换按钮名或新增帮助卡片宣布解决。

### 输入实现的其他风险（尚非真机根因证明）

- region 配置及 requestDelegating 的异常被忽略，状态仍可能显示启用；部分注册失败没有全量 fail-open 证明。
- 显示器变化时全量注销/重新注册，可能打断在途触摸；physical mode、logical metrics 与旋转坐标没有统一合同。
- 手势 MOVE 中立即采集，没有固定手势开始时的目标窗口，也没有证明松手后的目标稳定；多显示器接收与默认显示器截图范围不一致。
- `FlexibleTwoFingerSwipeUpPolicy.onMotionEvent` 在 ACTION_DOWN reset 之前检查 terminalDecision，依赖 STATE_CLEAR 总能到达。
- 回调计数和震动发生在采集会话接纳之前，繁忙时会出现收到动作但没有新任务；两者必须在内部证据中区分。

没有证据说明主导航 Compose 代码是这次两轮回归的首因。`MainActivity`、`MainBottomBar`、`DynamicIslandWindow` 本轮没有相关差异；普通提示浮层有 FLAG_NOT_TOUCHABLE，不能凭现象先改底栏布局。

## 最初简化草案（已由用户截图要求取代）

设置只保留两种入口：**双指上划、上下音量键**。不增加“快捷方式设置”副本，不展示连接计数、显示器信息、重置计数、长帮助或技术诊断。现有皮肤、白卡、共享设置行与导航结构保持不变。

- 双指上划：主要入口；应用内可调整的选项留在本页，不能把“调整手势”伪装成跳到无障碍总页。未证明可用的范围不显示“已开启/已就绪”，也不新增无效开关。
- 上下音量键：保留为可选入口，读取真实绑定状态；点击目标必须是实际编辑页。若设备不提供可访问的直达路由，不能悄悄换成总页；只在执行失败时给一句准确说明，不堆常驻教程。
- 服务授权是首次使用的前置步骤，不重复包装成两种快捷方式设置。原图会发给配置模型的隐私同意必须保留，可精简但不可删去用途。
- 删除诊断文案不等于删除内部观测。技术状态留在开发报告与脱敏日志，不转嫁给用户。

以上为最初草案。用户后续明确要求“两张卡片，上方设置、下方解释”，当前实现以上文“后续实现状态”为准；不把“两张卡片”误解成只留两条方法设置行。

## 结构重设：先证明输入能力，再连接账本

不新建大型框架。沿现有边界分清四个所有者：

1. **系统入口适配**：只处理系统快捷回调、真实入口配置及显示器能力。自定义宽手势必须先单独证明不会破坏原始触摸；不以自动点击补偿作为安全设计。
2. **触发接纳**：固定来源、显示器、目标和 session id；仅接纳一个在途任务。收到回调不等于已接纳，更不等于入账。
3. **采集与处理**：复用既有 `AccessibilityWindowCapture`、`OneShotCaptureProcessor` 和唯一账本写入口；不重写模型/去重，不恢复应用白名单。
4. **设置导航**：独立判断目的地与调用权限，返回“实际请求的入口/无法直达”，不在 UI 内散落 Intent 和静默兜底。

Android 当前公开的 TouchInteractionController 是输入接管接口，不是无损旁路监听器；所核对的 AOSP observed-motion 接口为 hidden/TestApi，不能用反射、Root 或额外特权假装普通应用能力。现有证据否定 v1/v2/v3，不据此断言所有未来平台方案绝无可能；但目前没有满足全部要求的可交付宽手势方案。

## 验收重设

先冻结功能效果的判定，再写实现，不再用 APK 构建成功代替体验成功。

- 单指红灯：底部各导航项、快速点按、连续点按、长按、列表拖动都由原应用收到完整手势；禁止缺失、重复或合成替代。接收端事件轨迹和点击结果均须验证。
- 双指红灯：下半屏多个起点、两指非完全同时落下、左右手、慢快不同速度都能按约定触发一次；非目标手势不能触发。具体容差经隔离验证后再定，不先写死百分比作承诺。
- 生命周期：连接/中断/恢复、暂停、折叠、旋转、显示器移除时先保住正常输入；未证明的能力不得标 ready。
- 设置红灯：用普通应用身份启动目标，核对落地页；返回后回读真实配置。shell 启动与 Intent mock 只能作诊断，不能验收“直达”。
- 输入注入：此前 scrcpy/input 注入没有进入真实 TouchInteractionController 路径；AOSP InputDispatcher 的注入与硬件通知路径不同。不能用注入点按证明物理触摸不被吞。
- 永久不运行 connected AndroidTest；主设备不装测试辅助包、不作候选方案试验。先隔离验证；任何主设备交付仍需当前明确授权、验签、非 debuggable、保数据覆盖。

审查阶段全套 JVM 结果为 248 suites、1388 tests、1387 通过、1 个旧夹具跳过、0 失败/错误（2026-09-18 19:26 起）。它暴露覆盖缺口，**不证明宽手势或普通点击可用**。后续实现阶段新增的测试与当前总数见本报告开头。

## 手机、产物和源码不是同一个版本

| 对象 | 状态 |
|---|---|
| OPPO 当前 | 19:26 回滚 v2，19:27 只读回查服务 connected/enabled/consent=true。宽手势未成立，回滚后物理导航仍需独立确认。 |
| v2 恢复包 | `20260918_Nanfengji-Android_v1.0.15_CompatibilityUpdate-v2.apk`；SHA-256 `bad5947262c5115ab369fcc3bc2274c2c9e4f893e0be0ab5902470198c516a1b`。 |
| v3 拒收包 | `20260918_Nanfengji-Android_v1.0.15_CompatibilityUpdate-v3.apk`；SHA-256 `8014732383dbea6be209552176f5a906b3dc3abcd9343b44e1e4babee11ed045`，用户实际点击再次失败。 |
| 当前工作区 | 已移除服务中的 v3 输入接管与合成点击；设置页/导航有新的实现和回归测试。仍须完成真实设备交互验收，不能用构建通过直接宣布解决。 |

产物目录：`/Users/nanzhufeng/.codex/artifacts/nanfengji-gesture-overlay-20260918/`。均为 1.0.15/code17，不能用版本号辨认。历史 Android Debug 证书兼容签名不能称生产签名。回滚前后 CE/DE inode、首次安装时间连续，只证明这些元数据未变，不冒称数据库全量内容校验。

## 平台证据入口

- [TouchInteractionController 文档](https://developer.android.com/reference/android/accessibilityservice/TouchInteractionController)
- [AccessibilityService 文档](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService)
- [Android 16 TouchExplorer 源码](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-16.0.0_r1/services/accessibility/java/com/android/server/accessibility/gestures/TouchExplorer.java)：passthrough/delegation 路径、手势检测跳过及结束时序。
- [Android 16 AccessibilityServiceInfo 源码](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-16.0.0_r1/core/java/android/accessibilityservice/AccessibilityServiceInfo.java)：observed motion 的 hidden/TestApi 边界。
- [Android 16 InputDispatcher 源码](https://android.googlesource.com/platform/frameworks/native/+/refs/tags/android-16.0.0_r1/services/inputflinger/dispatcher/InputDispatcher.cpp)：notifyMotion/filter 与注入分支。

系统 APK 解读和 AOSP 机制说明不等同于完整 OEM 实机时序。确认为“输入所有权设计不满足需求”；v3 每个失败点击的具体底层时序仍未取得可闭环硬件轨迹。

## 第二轮审查与重新设计

### 本轮目标与边界

用户再次明确核心是跨应用、合理范围起手的双指上划；上下音量键保留，不接受用屏幕按钮或只改设置页替代。本轮审查输入代码、原生能力、合同、状态模型、测试入口和安装现场，给出重新设计及其可行性门槛。没有安装 APK、切换服务、修改系统配置、执行 connected AndroidTest、修改账本或扩大权限。

### 冲突清单（以本轮当前源码和只读现场为准）

| 等级 | 冲突与证据 | 影响 | 处理决定 |
|---|---|---|---|
| P0 | `ScreenCaptureAccessibilityService.kt:143` 只注册系统 `onClicked`；`dump` 明确 system-shortcut-only。`FlexibleTwoFingerSwipeUpPolicy` 全部生产引用仅在其自身文件中 | 源码里存在宽手势算法不等于 App 能收到该输入；当前宽手势不是“阈值太严”，而是没有接线 | 两种能力分开登记；禁止以调整孤立算法作为修复 |
| P0 | 旧算法输出 WAIT/DELEGATE/REPLAY_TAP，先保留触摸所有权再决定补发；原生 delegation 不是完整历史触摸流的无损转交 | 与单指按下/抬起、连续点击、长按、拖动保真冲突 | 否决这条架构，不再调 140ms/45% 或合成点击 |
| P0 | OPPO 本轮只读 `dumpsys accessibility` 仍为 touchExplorationEnabled=true、requestMultiFingerGestures=true；ColorOS `OplusGestureShortcutOptionController.getSummary()` 根据 touchExplore 在 3 与 2 之间选择 | 旧包为自定义双指开启的系统模式，同时改变原生快捷的手指数；两条入口互相干扰。截图中“双指”标题配“三根手指”说明有代码依据 | 系统底部快捷与自定义宽手势不能共用未经说明的触摸探索模式；不得把当前源码与手机旧包混作一个验收对象 |
| P1 | `FlexibleTwoFingerSwipeUpPolicyTest` 7 项只喂算法；`ScreenCaptureAccessibilityServiceTest` 使用 Shadow 回调，测试 Application 只实现 ShortcutProbeOwner，不实现 OneShotCaptureOwner，生产 startCapture 第一行因此直接返回 | 既没覆盖系统分发原始手势，也没覆盖触发到截图。本轮 14 项全部通过仍不能证明宽手势/真实点击 | 测试按“纯算法/系统回调/输入保真/采集链路”分别报告；禁止把总数作为入口完成证据 |
| P1 | `architecture-governance.md` 旧条款写“P0 无截图、P1/P2 未接线”，当前服务实际调用截图和处理器；`ShortcutProbe`、服务还有旧 P0 注释 | 合同描述与代码职责不一致，审查容易检查错边界 | 本轮更正架构所有权条款；旧注释作为待清理债务记录，不静默伪装成功能修复 |
| P1 | `ShortcutProbe.supported` 仅检查 SDK>=34；外部“已设置”只读系统服务与 gesture/volume 绑定，任一满足即可 | 未表达宽手势支持、运行失败、收到动作与入账之间的差异；音量键已设置不能证明双指入口可用 | 内部能力按入口拆分；“已设置”只表示配置，不作为核心能力验收信号，不为此向用户增加诊断卡片 |
| P1 | `triggerCapture` 先计数/震动，再调用可能因 busy 或缺 owner 返回的 startCapture | 手势反馈看似成功却没有接纳任务 | 新设计先接纳，再给采集反馈；原始回调计数只留诊断 |
| P1 | 服务未连接时快捷按钮转服务设置；详情受保护后仍可降为无障碍总页；已连接时节点导航还依赖系统中文标签和可见列表 | 两按钮在所有状态直达指定页的合同尚未满足；不该用 Intent/mock 成功盖过这一边界 | 单列已有服务/首次授权两种路径及真实落地验收；不作为宽手势问题的解决方案 |

保留正确边界：主动采集没有应用/交易页面白名单；锁屏、安全窗口、键盘和歧义窗口限制属于安全检查，不是账单应用限制。原图、模型、复核和唯一账本入口不因手势重设计而重写。

### 平台能力结论

1. 公共 `onMotionEvent` 文档明确：订阅来源的事件不再发送给系统剩余部分；这不是不干扰原应用的旁路监听。把方法名里的 observe 当作透传保证是错误的。
2. AOSP Android 16 的 `setObservedMotionEventSources` 确有“不消费、继续分发”的语义，但标记 `@hide`、`@TestApi`、flagged API。本机 Android 36 的公开 android.jar 用 javap 查验仅有 get/setMotionEventSources，没有 observed setter。不能据源码存在就承诺普通 App 可调用；没有使用反射、隐藏 API 豁免或系统权限绕过。
3. 本机 ColorOS Settings 的“更多选项”从 `OplusGestureShortcutOptionController` 进入 `AccessibilityButtonFragment`，其 gesture controller 写入 `accessibility_button_mode`；该页其余控制器是悬浮按钮位置、大小、透明度、淡出和预览，未发现宽范围起手区域设置。这一条具体候选路线被排除，不据此宣称已穷尽厂商所有私有接口。
4. 因而现有普通 APK/公开无障碍权限方案没有得到满足全部要求的实现。真正待验证的是系统提供的输入观察/仲裁能力，不是距离阈值或页面布局。Root、系统签名、厂商特权集成会改变部署/安全前提；未获新授权不得引入，且不能未经验证声称 Shizuku 或一次 ADB 授权就能解决。

### 新设计：先输入能力，后采集接线

保持现有简洁 UI，不新加常驻按钮/设置项。以下是目标设计，尚未实现，尤其输入适配器目前无已验证普通权限后端：

`受支持的输入观察/仲裁后端 → 双指识别器 → 单次触发接纳 → 原有窗口截图/模型/账本`

| 边界 | 责任 | 不得承担 |
|---|---|---|
| 平台输入适配器 | 明确能力、displayId、单调时间、pointerId、开始/移动/结束/取消；普通非目标交互原样保留；断开时不阻断输入 | 全屏透明触摸拦截；应用层补发原点击；把缺平台能力伪装为 ready |
| 纯双指识别器 | 在输入通道已成立后识别方向、双指时间差和移动；区域由实际可用屏幕几何定义，不含固定 45% 的产品承诺 | 自行 dispatchGesture、开窗口、截图、振动或写账 |
| 触发接纳 | 一次手势一个 id，校验同意/启用/目标、繁忙拒绝、按单调时间防重；接纳后才反馈 | 回调次数当任务成功；收到 MOVE 就对未稳定目标立即入账 |
| 既有采集链路 | 固定目标窗口与显示器，目标变化终止，调用原有截图、模型、复核、去重和写入 | 新建第二套账本逻辑；恢复应用白名单 |
| 状态与设置 | 内部分开系统底部手势、宽范围手势、音量键；配置、能力、运行、接纳、处理结果分层 | 凭音量键配置或服务 connected 给宽手势盖章；增加技术诊断 UI |

重要未决交互：纯旁路识别仍会把双指上划送给原应用；原应用可能滚动或处理双指动作，导致采集页内容变化。因此“收到事件副本”只是必要条件，不足以完成产品。后端若能在识别后安全仲裁目标手势，需要验证取消不会触发已有点击；若只能观察，必须明确并验证页面稳定策略。不能把这一冲突藏进截图延迟或再用合成点击修补。

### 实施顺序与可判定验收

1. **能力门槛，当前阻塞**：仅隔离环境、普通应用身份，证明后端能接收两指数据且原目标获得正常单指事件。模拟器 root、shell/UiAutomation 注入成功不能冒充普通 APK 的物理输入能力；未通过不接账本、不打新“宽手势修复包”。
2. **输入验收**：左右/中间及下半屏多个非底边起点，近同时与错开落指、快慢上划、取消、非目标方向；每次有效动作最多接纳一次。配对测试快速点击、双击、长按、列表拖动、主导航，缺失/重复/错误触发为失败。输入轨迹至少包含 action、pointerId、时间和接收顺序，不记录私人页面正文。
3. **目标及生命周期**：两指动作期间原应用是否滚动/切页；内外屏、旋转、切前台、服务重连/中断/销毁；显示器与窗口不能漂移。没有安全目标就拒绝且不写账。
4. **业务链路**：能力和输入测试通过后，单次 gesture id 进入既有采集用例；验证繁忙、取消、模型失败/待核对、重复账单，不新增本地模型裁决兜底。
5. **真机交付**：前四门通过才准备同签名非调试包，经当前明确授权覆盖 OPPO；用户物理手指与底栏回归是最终入口验收。当前设置修订包不能以“宽手势修复”交付。

本轮只读检查与诊断测试：`:app:testDebugUnitTest --tests '*FlexibleTwoFingerSwipeUpPolicyTest' --tests '*ScreenCaptureAccessibilityServiceTest' --tests '*ShortcutProbeManifestTest'`，14 项通过、0 失败，运行 15 秒。此结果恰好证明覆盖不足：服务没有宽手势接线，算法测试依然全绿。没有新的功能修复、APK 构建或设备安装；核心阻塞没有被文档更新解决。

本轮平台证据：[公共 onMotionEvent 语义](https://developer.android.com/reference/android/accessibilityservice/AccessibilityService#onMotionEvent(android.view.MotionEvent))、前文 AOSP Android 16 源码。ColorOS 定向反编译保存在本机 `/tmp/nanfengji-coloros-gesture-controller.java`、`/tmp/nanfengji-coloros-button-options.java`、`/tmp/nanfengji-coloros-gesture-options.java`，仅用于本设备能力分析，不随产品发布。

## GitHub 复用调查与只读输入实验（2026-09-18）

> **最新要求覆盖下述只读候选**：用户要求所有双指交互专供南枫记，不能让原应用滚动、缩放或误点。因此纯旁路读取不再是可交付路线。下文保留为研究记录，最新独占实验见文末；不要继续把旁路识别接入截图就称完成。

用户明确要求找现成实现。此次没有再修改触摸拦截阈值，而是核对实际输入后端和部署前提。

| 项目 | 可参考内容 | 不能省略的前提 |
|---|---|---|
| [EliLei/MultiFingerGestureX](https://github.com/EliLei/MultiFingerGestureX) | system_server 中的多指状态、输入监视与识别后仲裁；作者列出 ColorOS 16 测试 | Root / LSPosed；GPL-3.0。不是普通 APK 可直接调用的能力，也不是本机验证 |
| [hxreborn/three-finger-swipe](https://github.com/hxreborn/three-finger-swipe) | 多指识别参数、monitorGestureInput、pilferPointers 和资源释放 | Xposed 系统框架环境；GPL-3.0。不能直接把三指模块包装成南枫记免授权双指入口 |
| [JakeWharton/adb-event-mirror](https://github.com/JakeWharton/adb-event-mirror) | ADB getevent 读取与事件解析/传输；Apache-2.0 | 该项目目标端回放使用 su/sendevent；这里只参考读取侧，没有执行下载脚本或采用回放 |

新的候选是通过**用户授权的 shell 进程只读触摸 evdev**，不创建触摸覆盖层、不接管原应用事件、不补发点击。它是新增授权后端，不属于普通无障碍权限方案；不能未经用户同意常驻读取全局输入。

### 已取得的证据

- OPPO 本轮只读检查：ADB shell 的组含 input；无需 su 的 `getevent -lp` 能读取内外屏两个多点触摸设备的 slot、tracking id、X/Y 范围。这仅证明设备可打开/能力可查询，没有订阅或记录用户真实触摸轨迹，没有安装、开启 Root 或改系统权限。
- 新建专用隔离模拟器 `NanfengjiRawInput20260918` / `emulator-5596`，普通 shell、没有 adb root。通过仅本机且带 token 的模拟器 gRPC 硬件触摸通道生成输入；不使用 `adb shell input` 冒充内核触摸。
- 1080×2400 屏幕，从 y=1700/1730（距底边 700/670 像素）的两个起点同步向上移动 360 像素：并发只读 `getevent -t` 收到 49 条内核事件、2 个 contact，每条 7 个样本、Y 差值 -4915（设备原始坐标单位）、结束残留 contact=0。
- 保持同样的只读输入观察，点击设置首页已读取节点“Apps”的中心：9 条内核事件、1 个 contact、结束残留=0；原系统界面由 SettingsHomepageActivity 进入 SubSettings，层级出现 Default apps。原点击由系统正常处理，没有回放。
- 以上只是“原始多点事件可观察、一次正常点击不被该读者吞掉”的隔离证明，不是南枫记手势识别器、真实 OPPO 物理输入、全手势回归或采集入账验收。

### 下一门槛与未决边界

1. 需要用户同意额外的授权后端，才可在主设备验证。ADB shell 可读不能直接推断 Shizuku UserService 的组/SELinux 权限同样可读；还需验证脱离电脑、重启后激活、进程死亡及授权撤销。尚未植入后台进程。
2. 只订阅识别出的触摸设备，不保存键盘事件、私人输入轨迹或页面内容。折叠屏/旋转必须动态关联输入设备与显示，不能固定 event 节点号。
3. 纯只读方案不会阻止原应用处理双指动作；需验证目标是否滚动/缩放，以及截图目标稳定性。没有通过之前不称完整方案成立。
4. 通过以上门槛后再实现输入适配器、纯识别器、单次接纳，并接既有截图链路；不引入 Root 模块或复制点击注入代码，不增加常驻屏幕按钮。

临时实验源码和上游快照：`/tmp/nanfengji-gesture-reuse.H0bo0M/`，入口 `probe_grpc_touch.py`。不包含生产实现；没有修改南枫记功能代码、构建或安装新 APK。此结果将“没有候选后端”推进为“有隔离证据的授权 shell 候选”，不是宽手势问题已解决。

## 双指独占输入的隔离验证（2026-09-18，未交付）

### 产品合同修正

- 双指成立后归南枫记所有；有效上划触发采集，其他方向、取消和识别失败也不能重新透传成原应用滚动、缩放或点击。不得以应用白名单限制主动采集；不增加浮动按钮。
- 单指输入、键盘、底栏与退出后的系统触屏必须保持可用。音量键保留，设置仍是已确定的两张卡片、两按钮和居中标题。
- 第一根手指在第二根落下**之前**已产生的单指滚动不能事后撤回。这是实时单指转发的明确边界，不能将下述有限测试宣称为“任意时间差、所有设备、所有双指情形绝无画面变化”。迟到第二指、单指长按已触发、系统手势、第三指和已有惯性滚动仍要专门验收。

### 新证据与失败保留

1. 普通 shell、SELinux Enforcing 的专用 `emulator-5596`：`EVIOCGRAB` 独占 50 ms 后正常释放；`/dev/uinput` 可打开并取得版本 5。不使用 Root，不在 OPPO 执行此探针。
2. 仅该固定 AVD 可启动的本地 C 原型，生命周期 40 秒、独立进程 watchdog 45 秒：独占物理触屏；通过虚拟触屏实时转发单指；双指取消原触摸并吞掉直到全部抬起。没有将这些代码放入正式 APK，也没有新增手机配套 App。
3. 红灯：尝试从 uinput 注入 `SYN_DROPPED` 并不等于 Android 的取消接口；150 ms 错开落指时误点了原页面 Apps。证据 `/data/local/tmp/nanfengji-exclusive-test.IAfnaN/`。此路径已否决，不能删除失败记录或称最初实验已通过。
4. 修正使用虚拟设备的拒绝触点信号 `MT_TOOL_PALM`，依据 AOSP InputReader 对单触点转 palm 发送 CANCEL 的测试。仍是实验性映射，不代表 OEM 一定兼容。复跑同一输入：下半屏三处非底边双指上划不改变 Apps 行位置；错开落指不打开 Apps；之后单指实际打开 Apps；精确终止本进程后虚拟设备消失、物理单指仍打开 Apps。完整脚本 exit=0，证据 `/data/local/tmp/nanfengji-exclusive-test.vzWvlO/`。
5. 单指拖动另外已测到原列表正常移动。键盘回归首次未取得键位节点，随后界面读取空节点/超时，尚不能称键盘通过；没有将 shell input text 当作物理键盘证据。专用 AVD 重启后，设置页在 Gboard 手写界面，关闭独占原型的同动作也未输入预期文字，因此不能断言是输入原型造成。
6. 在同一 Debug APK 内增加隔离的 `InputIsolationPreviewActivity`（不是新 App，不进入 Release），以 shell-only provider 回读点击、CANCEL、最大 pointer 数、列表位移和是否输入固定测试文字，不返回用户文字/坐标轨迹。首次夹具未处理系统栏，输入框中心被状态栏遮挡；已修正系统栏并要求焦点、IME 可见。最新 Debug 构建 5 秒通过，仅覆盖专用模拟器；此后受控基线依然多次在 provider 读取 15 秒超时，键盘与接收端 CANCEL 回归未取得绿灯。停止继续叠加输入修改，不把测试页编译/安装成功当键盘通过。

### 代码与剩余门槛

- 实验源码在 `verification/capture/exclusive_input_capability_probe.c`、`exclusive_input_avd_probe.c`、`exclusive_input_avd_probe.py`；该目录被现有 gitignore 忽略，当前是本地验证产物，不是已提交交付代码。
- 上一旁路实验的 debug-only JNI Type-B 全状态读取及 9 项识别/帧适配测试、5 项单次接纳门测试保留；纯读取断开专用 ADB 后 3 次上划识别成功，但采集桥实际计数仍为 0，不称截图链路通过。普通 Debug 构建不再强制需要研究 NDK，原型需显式 `-Pnanfengji.rawTouchProbe=true`；Release 不含该 native 原型。
- 独占实验未接截图/模型/入账。未验证 OPPO 的 ioctl/SELinux、内外屏映射、旋转、长期运行、重启激活、权限撤销和完整输入语义保真。不能将模拟器 shell 能力等同 OPPO 正式应用能力。
- 不允许把主设备当实验机，也不沿用上次安全修订包的安装授权部署此输入后端。任何后续真机交付仍须正式包、验签、保数据及当前明确授权。
- 产品前提已更新：用户否决“每次重启连电脑”，随后明确最多增加 Shizuku，不再增加其他配套软件；这不是主设备 Debug 或实验接管授权。不得继续将已否决的方案列为待用户选择。

### Shizuku 候选与键盘前提复核（未交付）

- 官方 Shizuku 13.6.0 的 [BootCompleteReceiver](https://github.com/RikkaApps/Shizuku/blob/2650830c/manager/src/main/java/moe/shizuku/manager/receiver/BootCompleteReceiver.kt) 含 Android 13+、WRITE_SECURE_SETTINGS、上次 ADB 启动条件的开机恢复。它同时写入无线调试、USB 调试和授权超时全局设置；不能直接复制为产品默认行为。此前“每次必须连电脑”的表述过度，现予纠正。
- [Android 16 QPR2 AdbDebuggingManager](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/android16-qpr2-release/services/core/java/com/android/server/adb/AdbDebuggingManager.java) 在没有 Wi-Fi 连接或网络未获信任时关闭无线调试，不能据上游代码承诺任意环境无感恢复。手机端激活、重启和断网仍需分开验收。
- `monitorGestureInput` / `pilferPointers` 需要 MONITOR_INPUT；同分支 Shell Manifest 未声明该权限。不能以 Shizuku 等同 Root/系统签名来复活此候选。
- 隔离 AVD 的 Gboard 实际停在手写工具条，原回归却点普通键盘旧位置，故此前 textLength=0 不是独占导致的键盘故障证据。通过界面的 Show on-screen keyboard 打开实际浮动键盘后，在同一焦点和同一布局上执行物理 `qqq`、物理退格清空、开启有硬时限的独占、再次物理 `qqq`：基线与独占均通过，独占进程仍存活，脚本 exit=0，之后清理本次子进程。入口 `exclusive_input_avd_probe.py --recipient-keyboard-current`；坐标仅用于这个已观察的固定 AVD，不声称通用键盘兼容。
- 新增 Shizuku debug-only 依赖和 5596 隔离 UserService，拒绝 Root 身份，只允许所有者 App 调用，固定本地实验程序、无任意命令接口；UserService 120 秒上限、native 40 秒及独立 45 秒 watchdog。尚未验证完成，不进入 Release。
- 官方 APK 仅安装 5596：v13.6.0.r1086.2650830c，签名 SHA-256 `268b5590e868fb08bae7e0ac413564cd1ff88f5ccff74af9dbd0dc918e30db30`，来源为官方 GitHub Release，未在 OPPO 安装。研究材料 `/tmp/nanfengji-autostart-audit.PUsUgW/`。
- 官方 Shizuku 启动的 UserService 确认 uid=2000；`--recipient --recipient-no-keyboard --shizuku` exit=0，实际接收端确认最大 pointer 数不超过 1、scrollY=0、ACTION_CANCEL>0、错开落指 clicks=0、随后单指 clicks=1。
- 新识别连接只在 Debug：native 完整 slot 帧经私有子进程管道进入既有 ObservedTouchFrames/ObservedTouchRecognizer，不写坐标日志；只有识别出的随机手势 ID、单调时间和 begin/complete/cancel 经 Binder 进入现有采集 gate，替代此前阻塞的每手势 `content` 子进程。
- `--capture --shizuku` exit=0：系统 Settings 页非底边物理模拟双指上划后，实际 captureAccepted 和 windowCaptured 各增加 1，原 Apps 节点位置不变；不是模型或入账完成。构建和 14 项 gate/recognizer/frame 定向测试 15 秒通过，0 失败。
- `--recipient-keyboard-current --shizuku` exit=0：同一浮动 Gboard 在独占前和 Shizuku 启动的独占过程中均通过真实模拟触屏 `qqq`，后者确认进程仍在运行。首次隔离生命周期复测暴露两个夹具问题：清理目标未兼容 `--frames` 参数、读取 `/proc/bus/input/devices` 被 SELinux 拒绝；分别改为所有者停止及精确 argv 核对、只读 `getevent -lp`，未绕过权限。
- 真实红灯保留：终止 Shizuku 后，虚拟输入设备未在 3 秒观察窗口内消失。父 Java/UserService 消失不能依赖 Java 回调清理 native 子进程；修复为 native `PR_SET_PDEATHSIG(SIGKILL)` 并检查设置前后父 PID，显式停止对所持有子进程使用 `destroyForcibly()`，不发送宽匹配信号。
- 修复后 `--backend-death --shizuku`、`--owner-death --shizuku` 均 exit=0：分别精确终止隔离 Shizuku server、force-stop 隔离南枫记，虚拟触屏消失，之后物理点击实际打开 Settings 的 Default apps。最后回读没有本实验输入进程或虚拟触屏。最后 Debug 构建 5 秒通过，未重建 Release。
- OPPO 在本轮只读能力核对时返回 device not found；未安装 Shizuku、未覆盖南枫记、未部署探针或改其设置。已请求用户重连，只做只读核对。当前仍是 **API 35 固定 AVD 的原型证据**，不是 OPPO API 36、旋转、折叠屏、多指系统手势、长期运行、重启恢复或生产接入通过。

参考：[AOSP 单触点 palm 取消测试](https://android.googlesource.com/platform/frameworks/native/+/58593e6b12385679e8d83a20f316d806542fc0ca/services/inputflinger/tests/InputReader_test.cpp)、[AOSP shell 的 uhid 输入权限](https://android.googlesource.com/platform/system/sepolicy/+/refs/heads/android16-qpr2-release/private/shell.te)。引用只证明平台设计，不能替代当前设备验收。
