<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

# 当前交接：采用系统底部双指上划与上下音量键；Shizuku 路线已放弃

- **2026-09-19 开关真实状态与直观命名（13:43:57 已获准保数据覆盖）：** 用户明确正常进入返回不能显示“重试”，开关应直接显示真实是否开启，并将“快捷方式”改为更直观名称。现按钮为“采集开关 · 已开启/未开启”和“手势与按键”；删除导航失败派生文案和临时 requested/failed 状态，正常返回/导航取消不会污染开关。系统总开关、本服务选中、应用同意/启用共同决定状态，旧连接回调不能覆盖系统关闭；共用监听在前台观察配置，onResume 强制回读，后台/销毁注销。保留上一增量的向后导航取消。
- 红灯：系统总开关关闭但仍保留服务选中时，旧读取错误返回 true；定向 14 项中该项失败。修复后 33 项定向回归通过、0 跳过，包含开启/关闭、正常反复返回、后台改配置后返回、前台通知、注销监听、返回取消及内屏窗口。Release Lint/assemble 61 秒成功；UI 基线审计 19/19，仅静态基线，未做本轮模拟器/手机 UI 验收。
- 最新冻结包 `~/.codex/artifacts/nanfengji-capture-state-20260919/20260919_Nanfengji-Android_v1.0.15_CaptureStatus_CompatibilityUpdate.apk`，SHA-256 `9981a94212af70cd015a6b9ae4bd1fafc6a3202b51922ccc49b4f050e55241b1`，1.0.15/code17、非 debuggable，沿用已核验历史兼容证书。用户明确“覆盖安装”后，13:43:57 已按 push + pm install -r --user 0 成功更新；安装后 APK 拉回与冻结包 SHA-256 完全一致。appId=10532、首次安装时间 2026-07-09 00:49:35、CE/DE inode=1663076/1153036 不变，设备暂存包已清理；旧 d7f52eb1 包已备份。此包包含返回修复并替代下述未安装 SettingsBackFix 候选。未自动打开应用或操作系统设置，真实页面状态刷新与侧边返回仍待用户使用确认。本次源码涉及 CaptureAccessibilitySetup、CaptureShortcutState、OneShotCaptureSettingsScreen 及定向测试；未提交/发布。

- **2026-09-19 系统设置返回回跳修复（已构建，待本次覆盖授权）：** 用户报告在“已下载的应用”用侧边返回后又自动进入。已在真实导航器的 Robolectric 边界复现：服务页→返回下载列表时旧逻辑再次 ACTION_CLICK 服务行；旧代码仅以 `step != lastStep` 防重，未限制导航方向。现为单向导航：观察到较浅页面立即 CANCELLED、移除后续轮询；UI 清除本次请求且不显示失败重试，用户明确再次点入口才重启。两入口均覆盖。
- 红灯：CaptureSettingsNavigatorTest 7 项中新增返回场景 1 项失败（重复点击），其余 6 通过。修复后 29 项相关回归全绿、0 跳过；Release Lint/assemble 59 秒成功。含正常向前三层、动画 root 短暂缺失、超时/离开 Settings、安全控件、两个入口的返回取消、显式重启及内屏窗口回归；尚未在 OPPO 验证侧边返回。
- 冻结包 `~/.codex/artifacts/nanfengji-settings-back-20260919/20260919_Nanfengji-Android_v1.0.15_SettingsBackFix_CompatibilityUpdate.apk`，SHA-256 `72f2876cef619975e397853032eb77f2c63d560a459f7edadb66b5db658e7512`；1.0.15/code17、非 debuggable、同现装历史兼容证书。现装仍为内屏区域修复包 d7f52eb1，已哈希核对并备份。已询问本次保数据覆盖授权；获准后安装回读，再由用户从入口进入并连续侧边返回验收。未提交/发布，保留无关 WIP。

- **2026-09-19 内屏窗口拒绝修复（已获准覆盖，后续已取图并返回已记录）：** 用户截图反馈仍为“当前页面状态无法安全采集”。OPPO 只读服务计数确认回调已接收、取图为 0；本轮监听获得两次相同拒绝，底部 TYPE_APPLICATION 装饰窗 `named=true`，`active/focused=false`，bounds=(0,2392,2248,2480)，实际区域仅左右底角。此前“无包名 caption”假设不完整，旧包确实仍拒绝；现装 APK 拉回 SHA-256 为 `62ddff1fcb99066336a0246273f4826ea08d593a43f022beb086ec05820a896f`，与 13:02 两入口包一致。
- 适配器新增读取真实 region，窗口策略按两角几何识别装饰而非包名；区域参与截图前后目标一致性比较。真实结构在 Robolectric Android 窗口适配器中先红（2 项中 1 项同错误失败），再绿；17 项相关定向回归全通过、0 跳过，Release Lint/assemble 68 秒通过。未做模拟器；13:28/13:30 两次只读回查修复包实际回调/接纳/取图各 1，结果“已记录”。已证明真实取图和重复记录路径通过；未追加操作用户页面或读取业务正文，不扩大为所有折叠/旋转形态通过。
- 冻结 APK `~/.codex/artifacts/nanfengji-inner-caption-20260919/20260919_Nanfengji-Android_v1.0.15_InnerWindowRegionFix_CompatibilityUpdate.apk`；SHA-256 `d7f52eb109d31bca735fce466f15c616bc79d12d1bec5e2f97acf5728baea984`；119467875 bytes，1.0.15/code17，非 debuggable，证书与现装相同（历史 Android Debug 兼容证书，不称独立正式签名）。该目录保留旧包、红绿日志、测试报告和诊断；本轮不提交、不发布。用户本轮明确允许保数据覆盖，13:18:03 已成功安装；手机 APK 拉回与冻结包字节一致。appId=10532、首次安装时间 2026-07-09 00:49:35、CE/DE inode=1663076/1153036 不变；未自动启动 Activity、未改系统设置，手机暂存 APK 已清理。服务已自动重连且 consent/enabled=true、取图基线为 0。后续设备实际取图计数及“已记录”结果已回读，证据 successful-device-capture.txt 保存于上述目录。

- **2026-09-19 13:02 两入口修订（手机最终落点待验）：** 用户最终明确“两个入口，一个开关，一个选项”，不再合并。上卡仅居中标题、`采集开关`/`快捷方式`；删除底部 Snackbar；快捷方式失败不静默跳服务页，失败仅原按钮显示重试。已修复 Settings 动画短暂 root=null 被当作离开设置立即失败的问题，回归先红后绿；其他应用仍立即停止、6 秒超时、不操作勾选。服务 dump 仅增加导航枚举/节点数，不输出页面文本。
- 用户授权约一分钟系统页导航，实际观察路径为“无障碍→已下载的应用→南枫记一键采集→快捷启用→修改无障碍快捷方式”，最后页包含双指向上滑动/音量键。仅手动路径证明，不是应用两按钮成功证据；未点击开关/选项。已另询问约两分钟从应用按钮验证，等待回复，不能继续占用手机。
- 本次全量 257 suites / 1441 tests，1440 通过、1 既有样本跳过、0 failures/errors；Release Lint/assemble 成功（77 秒），日志 `/tmp/nanfengji-nav-final.log`。已获此前保数据覆盖授权，经同证书门禁以非 debuggable 兼容包覆盖 OPPO，13:02:20 安装成功。冻结 `20260919_Nanfengji-Android_v1.0.15_TwoEntryNavigation_CompatibilityUpdate.apk` 位于下述证据目录，SHA-256 `62ddff1fcb99066336a0246273f4826ea08d593a43f022beb086ec05820a896f`；appId、首次安装时间、CE/DE inode 不变。使用历史 Android Debug 兼容证书，不称独立正式签名。
- 此前 11:54 已覆盖的 InnerCaptionFix 包修复 ColorOS 内屏底部 rootless 薄 caption 被误认为第二应用：仅排除无 package、非 active/focused、位于目标底部且高度≤5%的窗口，键盘/其他已命名应用/较大未知窗仍拒绝。窗口失败诊断仅结构信息。该包全量 1439 tests（1438 通过、1 跳过），SHA-256 `82f62c4fd29dfcd03ef50a5dfb9477210ac415bf6c3071ce570ba1a196ef2201`，已被本次两入口包替代。用户所报“当前页面无法安全采集”仍需同一真实页面重测，不以规则测试冒充完整采集验收。

- **2026-09-19 11:40 漏项修复与获准覆盖：** 用户要求“全部修复”，随后明确允许最小脱敏模型测试与 OPPO 同签名保数据覆盖。已修复缺最终备注导致有效字段/用量丢失，以及两条已有自动流水更新路径遗漏最终备注的问题；无人工记录覆盖、历史批量改写或数据迁移。下列早期“仍未覆盖”状态由本条替代。
- 红灯分别确认 1 项缺备注响应丢字段、2 项已有流水最终备注未更新；修复后全量 JVM/Robolectric 256 suites / 1438 tests，1437 通过、1 既有回放样本缺失跳过、0 failures/errors；Release Lint、构建和签名身份门禁通过。最终日志 `/tmp/nanfengji-remark-risk-final.log`（59 秒）。新增真实 Room 用量保留和待核对保留字段/禁止写账回归。
- 本任务独立 `NanfengjiRawInput20260918 / emulator-5596` 用无采集、无模型、无账本写入的既有 Debug 预览验证：2248×2480 / 442dpi 内屏居中、横向内屏居中、1140×2616 外屏回归，联系表在下述证据目录。没有重启独占输入或 Shizuku 实验。模拟器形态切换不代替 OPPO 物理折叠验收。
- OPPO `3B157F009E800000` 已按 push + `pm install -r --user 0` 成功覆盖；同历史兼容证书 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`，Release / 非 debuggable，不称独立正式签名。现装包拉回与冻结 APK 字节一致，SHA-256 `ae9dcc0595276cc98012c7d4ac86fe2e0c764690ecca09d97de09c937559512c`。appId、首次安装时间、CE/DE inode 不变；仅更新安装时间。两种系统快捷绑定保留，touch exploration/multi-finger/motion events 仍关闭，Shizuku server 未运行，无线调试为 0。手机安装临时文件已清理，未自动启动 Activity。
- 当前尚缺的真实验收：电脑端没有当前模型凭据，密钥仅存手机 Keystore，未导出或增加后门；已请用户在内屏通过两种现有快捷方式采集同一笔真实待录入账单，回报居中、备注、触发及去重结果。未收到回复前，不宣称真实模型准确率或 OPPO 完整采集已通过。
- 冻结包、安装前旧包与回读证据：`/Users/nanzhufeng/.codex/artifacts/nanfengji-remark-risk-20260919/`；文件 `20260919_Nanfengji-Android_v1.0.15_RemarkRisk_CompatibilityUpdate.apk`。不再打包改写该冻结产物；无 GitHub 发布。

- **当前最高决定（2026-09-19）：用户明确放弃 Shizuku 路线，暂用现有系统底部双指上划与上下音量键。** 停止宽范围/全局双指独占及 Shizuku 生产化工作，不再将其列为待完成或待授权任务；不以悬浮按钮替代。设置仍保留两卡片、两个设置入口及真实已设置状态。
- 未交付 Shizuku 的 Debug 依赖、Provider 注册、授权预览 Activity、UserService 和调试调用入口已移除。移除的源文件与修改前入口均备份于 `/Users/nanzhufeng/.codex/artifacts/nanfengji-shizuku-retired-20260919.ufMlOR/`。历史隔离实验仅留作资料，不继续部署；手机已安装的官方 Shizuku 未卸载、未启动，手机系统权限不变。
- 内屏灵动岛居中和 12 例模型备注优化均保留，仍未覆盖手机。本轮只做路线收敛，不授权历史流水修改或手机安装。
- 路线收敛验证：`CaptureAccessibilitySetupTest`、`ShortcutProbeManifestTest`、`ScreenCaptureAccessibilityServiceTest` 共 20 项通过、0 失败；`:app:assembleDebug` 成功，总计 49 秒。源码和构建声明回查无 Shizuku 引用。仅本地构建，未安装任何设备；日志 `/tmp/nanfengji-retire-shizuku.log`。

以下为此前实现和验收记录；其中“继续 Shizuku”“全部双指独占”及宽范围开发计划已由上面的用户决定撤销，不作为后续任务。

- 2026-09-19 最新备注增量：用户给出 12 组正确结果。已确认旧模型只输出 productName，自动写账不写 userRemark，读取策略因而重复拼接商户。新增模型最终字段 ledgerRemark，经统一裁决/待核对传入既有 userRemark；商品语义保留供分类，人工编辑/清空不再污染它。通用规则及版本见 [唯一合同](../screenshot-model-recording-contract.md#43-最终备注与商品语义分离2026-09-19)，实际私有样本只在本地测试，不写进正式请求。旧缓存身份已升级；新交易响应缺最终备注按不完整处理。
- 备注验证：12 样本在真实 Provider 解析→裁决→写入口→统一展示的本地 HTTP 响应夹具中先红后绿；231 项定向回归通过。冻结代码后的 `:app:testDebugUnitTest :app:lintRelease` 49 秒成功（包含 Release 编译），255 suites / 1435 tests，1434 通过、1 既有历史回放样本缺失跳过、0 失败。最终日志 `/tmp/nanfengji-model-remark-final.log`，初始红灯 `/tmp/nanfengji-model-remark-red.log`。没有真实模型联网生成验证、手机安装、历史流水改写或数据库迁移；不将夹具预设的正确模型响应称为模型准确率验证。

- 2026-09-19 最新插入需求：内屏灵动岛固定在整个屏幕顶部系统栏居中，不跟随右侧摄像头；外屏规则不变。已修改共享 CutoutGeometry，使用全显示器度量与展开大屏中心锚点，内屏取消摄像头图文空槽；20 项相关回归及 Release Kotlin 编译通过。未覆盖手机、未做真机视觉验收；详见 [位置合同与验证](../dynamic-island-feedback.md#最后增量)。
- Shizuku 安装授权已执行：OPPO 经 ADB 5039 安装官方 13.6.0/code1086，pm install 成功，现装包 SHA-256 与官方来源下载文件一致、签名验证通过。未覆盖南枫记、未启动 Shizuku、无线调试仍为 0；暂存 APK 已精确清理。证据 `/Users/nanzhufeng/.codex/artifacts/nanfengji-shizuku-install-20260919.bNOVkg/verification.md`。此前仅查 5037 而判断手机断开不准确。
- 手势适配已发现并修正原型写死模拟器 32767 坐标的问题：OPPO 内外屏真实轴参数 fixture 先出现 2 个行为失败，改为 native 私有管道传 GEOMETRY，21 项定向测试全绿；仅隔离 5596 更新后，真实模拟双指经 Shizuku 触发 capture accepted/captured 各 +1、原页面未移动。随后接收端回归会话被打断，结果未取得，不宣称该次通过；最新 5596 已不在 ADB 5039/5037 列表。生产接入、OPPO 独占能力与完整输入保真仍未通过。

- 已撤销的历史目标：全部双指由南枫记独占，不同时滚动/缩放/误点原应用。普通单指、键盘和系统导航必须正常的安全要求仍保留。
- 已撤销的历史候选：最多增加 Shizuku，不增加其他配套软件、不走 Root。停止继续验证或生产化 UserService。
- 最新隔离结果：5596 / API 35、shell 2000、Enforcing；在同一个 Gboard 浮动键盘和受控输入框中，真实模拟触屏点按 `qqq`，独占前、独占运行中均通过，进程存活断言通过，脚本 exit=0。先前失败的坐标对应普通键盘，但实际显示手写工具条；保留失败记录，不扩大成 OPPO 或全部键盘通过。正在接官方 Shizuku 13.6.0 与 debug-only API 13.1.5 实测启动身份，尚未正式交付。
- 重启前提纠正：官方 Shizuku BootCompleteReceiver 已有 Android 13+、WRITE_SECURE_SETTINGS 条件下的手机端恢复代码，不是“一定要每次连电脑”。但该实现会开启无线/USB 调试并关闭授权超时；Android 16 AOSP 要求连接已信任 Wi-Fi。不能承诺任意网络下无感恢复，也不在手机照抄这些全局设置。
- 最新链路绿灯：官方 Shizuku 的 UserService 确认 uid=2000，通过三处非底边双指不滚动、实际 ACTION_CANCEL、错开落指零误点、后续单指按钮回归。再以真实模拟触屏触发 Settings 页宽手势，经 private pipe 的同一识别器及 Binder 回调接现有 capture gate，accepted/captured 各 +1、原 Apps 行位置不变，脚本 exit=0；不是只读计数、content 注入手势或入账通过。新 Debug 构建与 14 项定向测试通过，仅安装 5596。OPPO 当前 ADB 已断开，已请用户重连以只读核对能力；未以此跳过生产化与手机验收。
- Shizuku 版键盘 `qqq` 同场基线/独占通过。退出测试发现 native 子进程可能残留，已加父进程死亡信号及精确强制释放；复跑 Shizuku server 终止、南枫记被 force-stop 两条红灯均通过，虚拟设备消失、原页面物理点击恢复。最后构建 5 秒通过，仅 Debug；回读没有实验触屏进程或虚拟设备。不得宣称宽手势正式版已完成。
- 新的独占能力隔离验证已推进到输入层：专用 `emulator-5596`、普通 shell、SELinux Enforcing 下 EVIOCGRAB/uinput 可用；本地有硬生命周期的原型通过三处非底边双指不滚原页、错开落指不误点、随后单指打开系统 Apps、进程被精确终止后物理触屏恢复。第一次 SYN_DROPPED 取消失败导致误点，改用虚拟触点拒绝后同一测试 exit=0，失败证据保留。详见 [双指独占实验](../capture-entry-architecture-audit.md#双指独占输入的隔离验证2026-09-18未交付)。不代表 OPPO、所有双指情形或实际采集链路通过。
- 本轮独占原型只在 `verification/capture/`（现有 gitignore 忽略）执行，没有进入正式 APK；主设备未再写入。键盘回归遇到界面读取空节点/超时，尚未通过；已重启本任务专用 AVD 恢复观测，其他设备不动。上一旁路 debug JNI 及接纳门的 14 项测试保留，实际采集桥仍是 0；研究 NDK 构建改为显式 `-Pnanfengji.rawTouchProbe=true`，不阻断普通 Debug 构建。下一步先取得键盘及完整输入保真证据，不能用内核能独占直接进入真机部署。
- 新增同一 Debug APK 内的受控接收页 `InputIsolationPreviewActivity`，记录实际接收到的动作数/取消数/位移及固定测试文字布尔值；已修正该夹具的系统栏遮挡。最新 `:app:assembleDebug` 5 秒通过、仅安装 5596；键盘断言仍未通过，不能归因成主设备键盘新故障，也不称输入原型已保真。当前所有主设备状态继续以此前安全修订包验收为准。
- 停止时已核对专用 AVD 名并正常关闭 5596、停止仅本任务使用的 ADB 5039；没有常驻实验输入接管。最后一次延迟回读显示受控基线 editorFocused=true、imeVisible=true、textLength=0（尚未执行到有效键盘验证），不能从中声称键盘损坏或通过。其他模拟器与 OPPO 保留。

- 最新用户验收：在询问修订包安装后的“键盘打字、底部导航点击是否正常”后，用户明确回复“正常”。这两项输入安全回归已获 OPPO 实际使用确认，不再重复要求同一轮测试；不将此结论扩大为宽范围手势、采集入账或全部输入场景通过。

- 最新结果：用户明确“允许”后，已用冻结 SettingsRevision 非 debuggable APK 经 push + pm install -r --user 0 成功覆盖 OPPO，安装时间 2026-09-18 21:34:13。手机现装 SHA-256 与 b4d8db9bff96ac05cbf01f5b3a75224be7619268c1dbf2c172555e9a0ca26d73 完全一致；同历史 Android Debug 兼容证书，不称生产签名。appId=10532、首次安装时间=2026-07-09 00:49:35、CE inode=1663076、DE inode=1153036 前后不变；不是账本逐行哈希。
- 安装后服务由系统重新绑定，capabilities=129（原131），touch exploration / multi-finger / motion events 均 false；音量键和系统手势绑定保留。未自动启动 Activity、开启服务或写快捷设置；未部署触摸探针。手机暂存 APK 已清理。证据和现装旧包回退备份：`/Users/nanzhufeng/.codex/artifacts/nanfengji-input-safety-install-20260918.0mtPY2/`。输入安全修复本轮收口；下一候选为恢复隔离的免配套 App 宽手势验证，不能重新采用触摸接管/点击回放。

以下为本次覆盖前的诊断与实验记录，主设备安装状态以上述最新结果为准。

- 用户真实对照已确认：关闭南枫记一键采集无障碍服务后键盘恢复正常。故障归属该服务链路，不能再归因输入法；与此前主导航失灵一起作为必须通过的安全回归。故障时只读现场 touchExplorationEnabled=true、requestMultiFingerGestures=true；用户操作后的回读为 false/false（服务仍显示 bound，不能据此推断用户具体关闭了哪个开关）。主设备包最后更新时间仍为 2026-09-18 19:26:26，本轮没有主设备安装、设置写入或辅助进程部署。
- 当前源码与冻结 SettingsRevision APK（SHA-256 仍为 b4d8db9bff96ac05cbf01f5b3a75224be7619268c1dbf2c172555e9a0ca26d73）已核对：打包后的 res/X6.xml 中 canRequestTouchExplorationMode=false、canPerformGestures=false、flags=0x150；不是仅源码口头结论。本轮服务/Manifest 定向 JVM 测试成功（9 秒）。尚未覆盖主设备，未证明开启修复包服务后键盘/主导航都正常。任何覆盖仍需当前明确授权，不能将此安全修订包宣传为宽范围手势完成。
- 宽手势实验因主设备键盘报告暂停：本轮只向专用 emulator-5596 安装 Debug 南枫记。新增 debug-only RawTouchProbe / ObservedTouchRecognizer 和 testDebug 7 项，先红后绿；辅助进程从同一 APK 以 shell 启动，PPID=1，关闭专用 ADB 5039 后 3 次非底边上划计数通过、系统 Apps 页点击通过、进程到期退出。验证脚本最后把 ps 无进程的退出码 1 当异常，因此整个脚本尚未绿；另有宿主 gRPC/fork 警告待清理，不隐瞒。未接采集/IPC，不进入 Release，不依赖额外 App。用户报告后专用模拟器及 ADB 5039 已停止，其他模拟器和主设备连接未停止。

- 最新进展：用户要求找 GitHub 实现；已核对 MultiFingerGestureX / three-finger-swipe（Root / Xposed 路线）和 adb-event-mirror（Apache-2.0，读取侧 getevent，回放侧需 su，不采用回放）。具体证据见 [GitHub 复用与只读实验](../capture-entry-architecture-audit.md#github-复用调查与只读输入实验2026-09-18)。OPPO 只读 shell 能查询内外屏多点触摸设备；专用 emulator-5596 在非底边双指上划时读到两条完整内核轨迹，并发读取时普通点击仍进入系统 Apps 设置。仅输入通道的隔离可行性，不是功能验收；未改生产功能、未安装 APK、未改主设备授权。
- 下一步边界：需要额外授权的 shell 后端，不把 ADB 读取直接等同 Shizuku 已可用。未获用户同意不得部署主设备常驻全局输入读取；脱离电脑、进程恢复、折叠/旋转、原页面双指滚动与稳定截图仍待验证。保留两卡片/两按钮 UI 和音量键，不以 Root 或屏幕按钮替代核心要求。临时实验 `/tmp/nanfengji-gesture-reuse.H0bo0M/probe_grpc_touch.py`。emulator-5594 现被其他任务使用，不再操作；本轮只控制新建专用 5596。

- 当前最高优先级：用户明确要求重新检查代码、合同、架构，重点是宽范围双指上划，不是设置页或安装。第二轮审查完成，结论与具体重新设计见 [入口架构复核的第二轮审查](../capture-entry-architecture-audit.md#第二轮审查与重新设计)。核心仍未修复；不得将下述设置修订包作为宽手势修复交付，不继续催用户试装。
- 本轮新确认：宽手势算法在生产服务中没有引用，7 个纯算法测试仍全绿；服务测试的 Application 没有采集 owner，startCapture 实际早退；稳定架构文档还停在 P0 无截图阶段（本轮已更正）。OPPO 只读现场仍开启 touch exploration，ColorOS 对应代码将原生快捷手指数切成 3。系统更多选项只改按钮/手势模式，未提供宽范围区域设置。
- 公共 onMotionEvent 会消费订阅的触摸来源；可透传观察的 observed setter 是 hidden/TestApi，公开 Android 36 android.jar 无此接口。没有已验证普通权限后端。重新设计先证明输入观察/仲裁、原点击保真与目标页面稳定，再接采集；系统特权/Root/厂商集成是新的部署安全前提，未获授权不引入、不声称 Shizuku 已解决。
- 本轮定向 JVM 14 项通过、0 失败（算法 7 / 服务 4 / Manifest 3），15 秒；它们不覆盖物理输入，不能当宽手势绿灯。本轮仅修改审查、架构文档和交接，未改功能代码、未构建/安装 APK、未变更系统授权、未运行 connected AndroidTest。文档修改前快照位于 `/Users/nanzhufeng/.codex/artifacts/nanfengji-input-architecture-audit-20260918/`。

- 最新 UI 要求已实现：恰好两张卡片；上卡“一键采集”标题居中，仅服务设置/快捷方式设置两个按钮，小字、设置帮助、暂停、诊断均删除；下卡解释双指上划与上下音量键。外部入口读取真实绑定显示已设置/未设置。
- 已移除服务中的 TouchInteractionController、触摸探索区域接管和合成点击，XML 明确禁止触摸探索与手势合成。不能把移除错误路径等同于用户物理触摸验收；下半屏宽范围双指上划仍未实现，不能以原生底部手势冒充。
- 两个设置目的地已拆分。ColorOS 两个直达 Activity 都受系统权限保护；连接中的本服务可在用户明确点击后，经 Settings 公共节点行导航，指定请求显示器，6 秒超时，不点权限/勾选框，离开设置即停止。服务未连接的首次授权仍有退回总页限制；真实 OPPO 普通应用链路尚未验收。
- 上一实现轮命令 `JAVA_HOME=Android Studio JBR ./gradlew --max-workers=2 -Pnanfengji.compatibilityUpdateCertificateSha256=<已核实证书> :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :app:lintRelease` 成功：250 suites、1399 tests，1398 通过、1 历史夹具跳过、0 失败/错误。新增节点导航、服务目的地停止、多显示器、重复标题和不代选开关测试；没有运行 connected AndroidTest。当前测试报告目录已被本轮 14 项定向结果替换，不按目录文件重算为全套结果。
- 隔离模拟器 emulator-5594 / NanfengjiIsland20260918，1140×2616/442dpi：新 Debug 包已安装，实际导航到目标页并截图确认居中标题、两卡片和两按钮。外部未绑定状态正确显示未设置。证据 `/tmp/nanfengji-capture-two-cards-centered.png`。启动期间出现历史冷启动/字体加载 ANR，AOT 后本次启动成功，但不宣称性能根因已修复。临时 XML 已删除，adb root 已还原，自己的 scrcpy 已结束；未操作其他模拟器。
- OPPO 仍是先前 19:26 回滚的 v2；本轮未覆盖、未改系统授权。最新只读现场手势/音量键目标仍为本服务，touch exploration=true。先前提出的设置包覆盖不是核心问题的下一步；没有新安装授权。未来安装必须另按门禁，且不能以 shell 直达或 UiAutomation 暂时压制服务的开关状态验收。
- 冻结非 debuggable 兼容签名 APK：`/Users/nanzhufeng/.codex/artifacts/nanfengji-capture-settings-20260918/20260918_Nanfengji-Android_v1.0.15_SettingsRevision.apk`，SHA-256 `b4d8db9bff96ac05cbf01f5b3a75224be7619268c1dbf2c172555e9a0ca26d73`，1.0.15/code17。证书 SHA-256 `0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3`，历史 Android Debug 兼容证书，不能称生产签名。恢复 v2/拒收 v3 包仍在 `nanfengji-gesture-overlay-20260918` 目录，不能按版本号辨认。
- 全部历史缺陷、当前更正和边界见 [入口架构复核](../capture-entry-architecture-audit.md)；既有真实淘宝订单取图/模型/入账/去重证据保留于 [实施记录](../one-shot-capture-implementation.md)，不重复冒充本轮宽手势成功。
- 上一 checkpoint 代码 a08fc9e / 文档57e7a1c；本轮没有提交/推送。所有无关 WIP（含“关于”页面）保留，没有 reset/restore/stash/clean。

历史交接见 [复核前快照](2026-09-18-before-input-architecture-audit.md)。
