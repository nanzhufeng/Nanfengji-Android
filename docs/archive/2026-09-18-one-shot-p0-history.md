<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

# 一键采集实施记录

## 任务边界与阶段

- 来源：用户提供的《南枫记_系统底部双指上滑一键采集_Codex完整开发方案_2026_09_17.md》。采用系统快捷操作，不实现自定义手势、悬浮入口、全局触摸、自动点击、录屏或 OEM 私有接口。
- 用户补充优先于附件：保留当前模型识别，只替换采集入口；产品称呼统一“一键采集”；旧方式退役后删除多余设置，不长期维护两套默认入口。
- P0 当前状态：`WAITING_FOR_DEVICE_VALIDATION`。已完成允许的代码和离线验证，不取图、不调用模型、不写账。P0 真实手势通过后才进入 P1。
- P1：API 34+ 目标窗口取图、会话取消、私有证据、资源释放；P2：既有模型/裁决/复核接线；P3：旧发现与原图删除路径隔离、旧设置删除，已按用户要求提前完成停用；P4：完整真机验收与交付。P1/P2/P4 未完成，不能称新入口已可录入。

## 初始 P0 基线及实际所有者（安装事实以最终 checkpoint 为准）

| 项目 | 本轮确认 |
|---|---|
| Git | 根目录 `/Users/nanzhufeng/CodexProjects/software-dev`；项目子目录 `ExpenseCaptureSystem`；分支 `fix/screenshot-cold-start-audit`；初始 HEAD `6e459e367094c899ad59ca0679b93475f300c62c` |
| 工作区保护 | 初始项目无改动；根部已有 AGENTS.md 修改及未跟踪成果。差异和未跟踪文件备份在 `/Users/nanzhufeng/.codex/backups/nanfengji-shortcut-p0-20260918-003511` |
| Android | `com.nanzhufeng.expensecapture`，1.0.14 / code 16；min 29 / target 35 / compile 35，未升级 |
| 签名 | 现有构建配置仍引用仓库忽略的 signing.properties，正式签名来源规范尚未在本轮迁移；本轮只编译/Lint，没有产出、验签或安装 APK |
| 旧发现 | `ScreenshotAutoCaptureManager` 拥有 ContentObserver、FileObserver、补扫与处理；Manifest 中 ForegroundService、Content Job、Health Job、RecoveryReceiver 使用既有独立进程链 |
| 执行 | Application 装配 manager、私有证据、裁决、复核和模型；manager 的协程与旧处理生命周期尚未解耦，本轮不改它 |
| 图像/身份 | `PrivateEvidenceStore.importOriginal(EvidenceInput)` 是私有图像入口；`ScreenshotEvidenceCoordinator.beginManualEvidence` 已支持 null mediaStoreId，但来源固定手工导入，不能直接冒充新来源 |
| 反馈 | 既有 `ScreenshotFeedbackCoordinator.awaitBeforeFullOcr` 会等待现有提示完成；新来源需要独立反馈通道，不能默认依赖旧悬浮提示 |
| 写入/恢复 | 最终仍经现有 `LedgerMutationService` / `LedgerMutationGate`。旧证据、清理、备份数据不修改；P0 设置不写入 AppSettingsSnapshot |
| 新所有者 | `ShortcutProbe` 统一用途同意、启用意愿、当前连接、回调次数及显示器诊断；Application 持有，UI 与系统服务共用 |

## P0 行为

- API 34 以下资源禁用服务；系统通过 `BIND_ACCESSIBILITY_SERVICE` 保护绑定。只声明 `flagRequestAccessibilityButton`，明确关闭窗口内容和取图能力，不订阅页面事件。
- 设置 → 授权与导入 → 一键采集。单独说明后同意启用；优先用系统可选服务详情 Intent，厂商不支持时回退无障碍列表；系统授权和手势绑定由用户手工操作。没有修改安全设置、自动授权或模拟手势。
- 连接或重连只注册控制器。初始控制器 unavailable 时也注册，等待真实系统通知。重连移除旧回调；generation 拒绝迟到的旧连接回调。
- P0 有意记录每个有效实际回调，不以去抖掩盖系统重复分发。一次动作是否只回调一次由真机观察；生产采集防重入属于 P1。
- 服务关闭、中断、销毁、解绑时取消连接。普通无障碍事件不解析、不计数。相同显示器状态通知不会重置计数；连接或真实显示器信息变化后重建诊断。
- 只保存本机用途同意和开关；连接、次数、时间和显示器事实限当前进程。没有持久化“手势已验收”字段，无法由回调推断手势种类。
- P0 列出系统公开可见的 displayId/尺寸/旋转/状态，不猜测内外屏编号，不把任何显示器作为取图目标；P1 再验证屏幕拓扑和目标窗口。
- 有效回调只计数及轻震，不为手势验证创建 View/悬浮窗；遵循系统触摸反馈设置。没有声音、自动打开主界面或任务队列。

## 对应设置及旧入口清理

- 新功能的页面、授权用途和状态统一用“一键采集”；按用户要求移除设置中的“功能审阅”说明。当前能力明确为“快捷动作验证”。模型识别方式按用户确认保留，未来取图阶段必须更新用途同意版本与说明。
- 2026-09-18 用户明确要求删除旧截图思路的入口：已移除旧相册自动收录、旧原图清理、其后台设置和最近截图处理入口/弹窗；旧自动监听和原图删除运行状态固定关闭，升级清理遗留任务，旧备份不能复活。历史流水、证据和人工核对保留。**P1/P2 尚未接通，停用旧链路不代表新一键采集已可录入。**
- 旧运行路径已按最新用户要求提前停用，后续继续清理仅服务旧路径的兼容代码。后台、自启动、通知、媒体权限须按真实使用者复核，不能误删手动图片导入、历史证据读取或新处理执行器仍需的能力。
- 同步更新设置说明、状态、反馈、诊断、产品介绍和规则入口中的产品用词；历史图像仍保留真实来源。无需全仓改类名或伪造旧证据来源。

## 本轮离线证据

- 红灯：新增 Manifest 合同在原工程因缺少系统绑定服务失败。日志 `/tmp/nanfengji-shortcut-p0-red.log`。
- 绿灯：`JAVA_HOME=Android Studio JBR ./gradlew :app:testDebugUnitTest --tests '*ShortcutProbe*' --tests '*ScreenCaptureAccessibilityServiceTest' --tests '*SettingsScreenLayoutTest' --tests '*SettingsRootInteractionContractTest' --tests '*ModuleDependencyBoundaryContractTest' :app:compileReleaseKotlin :app:lintRelease`。
- 结果：6 组、27 tests，0 failures / 0 errors；Release Kotlin 编译与 Release Lint 通过。日志 `/tmp/nanfengji-shortcut-p0-verification.log`。仅定向验证，不宣称全套测试通过。
- Robolectric 使用独立测试 Application 和虚拟系统 controller，验证真实服务注册、重复连接、关闭、销毁、中断重连以及无页面事件动作；不是 Find N5 真实手势或震动验收。
- UI 基线审计 19/19；未进行渲染视觉 QA。未运行任何 connected*AndroidTest，未操作真机、安装、发布或读真实账本。

## Find N5 P0 验收表（配置已读回，真实动作待验证）

| 项目 | 外屏 | 内屏 |
|---|---|---|
| Android API / ColorOS 完整版本 / 构建号 | 待记录 | 待记录 |
| 系统手势唯一目标为南枫记 | 已读回当前用户 gesture targets；不等同收到动作 | 未独立验证 |
| 无悬浮按钮、无额外菜单、不跳主界面 | 待验证 | 待验证 |
| 连续 10 次动作对应 10 次回调，非服务开关交替 | 待验证 | 待验证 |
| displayId / 尺寸 / 旋转与折叠切换后恢复 | 待记录 | 待记录 |
| 关闭功能后零反馈；系统导航、电源键与普通截图无冲突 | 待验证 | 待验证 |

只在当前授权及签名门禁通过后保数据覆盖。用户手工完成权限及快捷方式配置；设备结果不通过时停止 P1，不替换入口。真实账本写入不属于 P0 授权。

## 平台事实依据

- [Android 无障碍快捷方式](https://support.google.com/accessibility/android/answer/7650693?hl=en)：系统提供底部双指上滑入口，但不保证特定 ColorOS 配置可用。
- [AccessibilityButtonController](https://developer.android.com/reference/android/accessibilityservice/AccessibilityButtonController)：快捷动作及可用性回调，不能证明具体手势。
- [AccessibilityServiceInfo](https://developer.android.com/reference/android/accessibilityservice/AccessibilityServiceInfo)：target > 29 的快捷能力须在 XML 声明。

## 2026-09-18 真机设置诊断

只读 OPPO 系统配置：导航为手势模式，南枫记服务已绑定且 requestA11yBtn=true，gesture targets 唯一指向本服务，button targets 为空，服务无崩溃。用户已完成系统手势绑定。`isAccessibilityButtonAvailable` 不能等同手势配置；旧页面因此误报“请选择快捷手势”。已通过先失败的定向回归改为中性验证提示，不读取私有设置或自动授权。尚待用户实际动作后的计数，无法判断系统未分发还是应用未接收；未宣称手势无反应已修复。此文案修复晚于已安装 APK，未再次覆盖安装。
