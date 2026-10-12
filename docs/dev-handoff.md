<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](contracts/README.md)。

# 南枫记开发交接

> **文档状态（2026-07-14）**：本文保留历史全量背景，不再是新对话的启动入口，也不得从下方旧“当前任务”续做。新对话默认只读 `AGENTS.md`、`docs/CURRENT_HANDOFF.md`、`docs/next-codex-prompt.md` 和新的 `git status --short`；只有 `CURRENT_HANDOFF.md` 明确指向时才读取本文相关章节。

> ## 2026-07-13 当前交接优先段（覆盖下方较早“下一步”）
>
> **先读** `docs/CURRENT_HANDOFF.md`，再读本文件。下方保留全过程历史，不能把旧待办重新当作当前事实。该动态文档已在“同一美团订单的新截图仍未入账”后更新；下一轮先定位最新失败证据，不可按下方历史自行续修。
>
> ### 当前代码状态
>
> - Room 当前为 **v16**；`screenshot_evidence.analysisSummary` 由 v15→v16 增量迁移新增。`EvidenceAsset`、订阅、私有证据、完整备份恢复均是既有成果。交易日人民币汇率快照只有设计文档 `docs/superpowers/specs/2026-07-13-daily-rate-snapshot-design.md`，尚未迁移/实现/安装。
> - 截图统一分析器、订单页/支付详情/京东商城/退款提取器及可见失败摘要均已进入代码；但新美团截图仍未入账。此前“商户漏箭头”回退只在 ASCII 镜像通过，**不是 Find N5 修复结论**。
> - `FullBackupRepository` 已兼容历史截图证据悬空关联：仅在**备份快照**中保留证据和原图、清空无效 `linkedExpenseId`、改为 `REQUIRES_REVIEW`。这不是删除真实证据，也不是对数据库静默清洗。
> - `data/evidence/EvidenceLinkIntegrityService.kt` 与 `ExpenseRepositoryImpl.deleteExpense()` 已形成未来预防：同一 Room 事务中先解除截图/通知证据关联、再删除流水。不要删除这条保护来“简化”删除逻辑。
> - `ui/settings/BackupRestoreLayoutMetrics.kt` 将备份页固定为 40dp 顶部与 12dp 卡片间距；`BackupRestoreLayoutMetricsTest` 锁定数值。
>
> ### 最新验证（只可按此表述）
>
> - 原中文工作区本轮：`compileDebugUnitTestKotlin`、`assembleDebug` 成功。
> - 物理 ASCII 镜像 `C:\nfg-ecs-backup-link-20260713`：`FullBackupRepositoryTest`、`EvidenceLinkIntegrityServiceTest`、`ExpenseRepositoryImplTest`、`BackupRestoreLayoutMetricsTest` 成功。这不是中文路径 JVM runner 结论。
> - Find N5 `3B157F009E800000`：最新 Debug APK 已覆盖安装；非加密完整备份 `南枫记-完整备份-20260713-0024.zip` 已真实创建（约 14.1 MB）；备份页仅做布局核对。没有在 Find N5 做 AES 创建、Restore、Replace、MERGE、回滚或证据清理。
>
> ### 当前工作优先级
>
> 1. 截图 + OCR：先只读定位新美团失败截图在 MediaStore、OCR、统一分析或协调器的实际断点；未完成“新图入账 + 复图判重”前，禁止推进其他平台、长图或汇率。
> 2. 11 月长图仍 `81/97`、差 `¥630.07`，保持安全阻断；仅在当前美团闭环完成后再继续。
> 3. 汇率快照仍只做设计，不得迁移或安装半成品。通知样本不再是当前投入重点。
>
> ### 不可触碰
>
> - 不 reset/checkout/清理本脏树；不卸载、清数据、`pm clear`、`-wipe-data`、默认 `connectedDebugAndroidTest`。
> - 真机真实账本不得做 Replace/MERGE/证据清理/破坏性导入，除非南烛枫为该动作明确授权。
> - 不能按金额、总额差、商户 OCR 或扩大时间窗猜图片事实；不可从 `175` 猜 `17.5`。

> ## 2026-07-12 长图逐日复核设备复查（最高优先）
>
> - 仅在隔离 AVD `emulator-5556` 从“记录来源 → 图片导入”重新选择原始 11 月长图 `Screenshot_2026-05-20-19-26-41-63.jpg`。实际解析仍为 `81 / 97` 条、`¥7,633.59 / ¥8,263.66`、差 `¥630.07`，确认导入保持阻断，流水前后均为 `10 / ¥754.45`。
> - 报告下拉后实际进入“逐日复核”：`2025-11-12` 显示原图 `¥68.15`、当前 `¥19.95`；“原图人工补录”的金额、商户、时间、原图核对勾选和可选说明均可见，说明不是必填项。未决候选和日差仍会阻止最终确认。
> - 未提交中文补录：测试 AVD 的 `adb input text` 对中文商户抛出 InputManager 空指针，Windows 模拟器画面捕获同样受 `SetIsBorderRequired` 限制。没有用英文商户替代原图事实，也没有放宽商户必填。该限制是测试环境输入链路，不是 OCR/导入裁决失败。
> - 取消测试批次后，复核草稿偏好为 `<map />`，最新手动图片证据为 `REQUIRES_REVIEW / 用户取消手动图片导入，原图已保留待核对`；没有写入流水。当前源码物理 ASCII 镜像 `C:\nfg-expensecapture-jvm-20260712-final-review` 运行 `ImageImportReviewEngineTest` 9/9 与 `SettingsScreenLayoutTest` 4/4 通过。
> - 已按授权尝试在 Find N5 进行一次真实中文输入补录：从“记录来源 → 图片导入”进入系统文件选择器时，被 OPPO 应用锁的隐私密码页拦截。未绕过或猜测密码；返回 App 后，已删除我推送至 Download 的长图副本。只读复查确认无“逐日复核”入口且记录来源仍可见，因此没有留下草稿或正式流水。后续仅在设备由南烛枫本人解锁该系统页后继续此一项，不重跑长图 OCR。
> - **补录闭环已补齐（隔离 AVD、当前 Debug APK）**：临时安装无权限 ADBKeyBoard 后，真实填入原图可见的 `¥22.00 / 滴滴出租车服务 / 10:34` 并勾选核对；“按原图补录这一行”由禁用变为可点，点击后显示“已暂存 1 条（未写入账本）”及对应明细。仍有其余日差与未决候选，故没有出现最终确认导入。随后从 App 内取消整批，显示“已取消图片导入，未写入 81 条待确认明细”，草稿 XML 恢复 `<map />`。测试键盘已卸载、原 LatinIME 与测试图片副本均已恢复/清理；不需要再以 Find N5 的应用锁状态重复此项。

> ## 2026-07-12 截图主通道与 Find N5 展开内屏补验（最高优先）
>
> - 设置首页原“自动捕获 / 管理权限”会打开系统通知页，与“截图+OCR 为主、通知辅助隐藏”的当前方向冲突。现已改为“截图自动收录 / 打开记录来源”，按钮进入 App 内统一的记录来源页；通知服务保留为底层兼容能力，但没有在当前设置入口暴露为主路径。
> - 原中文工作区 `:app:assembleDebug --no-daemon` 已通过，APK 仅 `install -r` 覆盖到 Find N5 `3B157F009E800000`。展开内屏实测：点击设置首页新入口进入“记录来源”，没有跳转到系统通知设置；截图自动收录、图片导入、表格导入和手动记账均完整显示，底栏稳定。
> - 当前 N5 展开内屏验证的是布局、触控和导航；用户提供的外屏截图仍足以作为 OCR/订单去重输入样本，但不能替代不同内屏像素密度下的截图识别回归。若后续补内屏真实截图，只需一张代表性交易图定向验证，勿重跑整批样本。
> - 隔离 AVD 的抖音订单页再次核对：首次 `IMPORTED` 为 `¥97.90 / 龙太姜食官方旗舰店`，同订单第二张为 `DUPLICATE` 且链接首笔；备注保留“平台：抖音”，不以 OCR 近似文本改写商户。退款仍保留待核对，未记为消费。
> - 原中文路径运行目标 JVM 测试仍全局 `ClassNotFoundException`；本次 ASCII 镜像因未同步设置页新增依赖而不能运行该 UI 测试，属于镜像滞后，不构成业务断言失败。截图解析相关测试的既有 ASCII 通过记录不因本次设置页改动而重跑。

> ## 2026-07-12 完整备份恢复设备验收更新（最高优先）
>
> - 已在独立的测试 AVD `NanfengBackupRestore_API35` / `emulator-5556` 完成完整备份 v1 的设备端 `create -> inspect -> preview -> Replace/MERGE` 闭环；旧 `emulator-5554` 既有账本和 Find N5 均未触碰。下方任何“Replace/MERGE/回滚/重新授权尚未设备验证”的旧段落只保留历史，不再代表当前状态。
> - 非加密和 AES ZIP 均已创建、由系统文件选择器选回并检查；AES 无密码进入验证页、错误密码被拒绝、正确密码进入预览。AES Replace 已实测 `4 / ¥101.47 -> 3 / ¥81.46`，AES MERGE 后仍为 `3 / ¥81.46`。非加密 MERGE 已证明同一稳定去重组不重复、不同去重组的同金额流水保留。
> - 恢复“截图自动收录意愿”的专用备份在预览和完成结果均逐项显示“恢复后需重新授权”：相册/文件权限与悬浮层权限；系统授权没有被迁移。
> - 已在恢复日志 `DB_COMMITTED` 风险窗口强制结束测试 App；冷启动后账本由回滚快照恢复到中断前 `4 / ¥101.46`，恢复日志被清除。这是隔离 AVD 的设备级进程中断验证。
> - `DCIM/Screenshots/` 设备回归已补：合成支付成功图经系统媒体扫描后被自动收录为 `IMPORTED`，包含 `¥1.23`、`商戶NF TEST IMPORT` 与明确裁决原因。ADB 推文件不会触发 Android 的文件观察事件，因此仅显式补媒体扫描；这不影响真实系统截图由目录观察触发扫描的路径。
> - 真实京东订单详情截图已在同一隔离 AVD 复现：OCR 会把“支付方式”读成“支付万式”。当前严格订单页规则接受这一个形近误读，但仍同时要求京东、完成、实付款、订单编号与页面直写 `合计¥金额`。首次截图实测入账 `¥269.00 / 三星京东自营官方旗舰店`，同订单第二张截图实测为 `DUPLICATE` 并链接首笔；未按金额单独判重，也未推测小数点。
> - 待验证边界收缩为：真实私有原图/证据清理、Find N5 真实账本恢复（未经再次明确授权不得执行）、真实平台截图回归及折叠内屏审计。

> ## 2026-07-12 当前源码/交接冲突更正（最高优先）
>
> - **截图双目录**：`ScreenshotCandidatePolicy.eligibleAfter()` 当前已复用 `ScreenshotWatchPaths.mediaStoreRelativeDirectories()`，会放行 `Pictures/Screenshots/` 与 `DCIM/Screenshots/`，仍拒绝过期水位线及已见 MediaStore ID。`C:\nfg-ecs-task4-20260712` 的 `ScreenshotWatchPathsTest` 与 `ScreenshotMediaCandidateTest` 已在当前源码通过。下方“只接受 Pictures、DCIM 未闭环”的段落是较早交接事实，不能再作为当前代码结论；但尚未用设备后台新建 DCIM 截图完成端到端实测。
> - **当前验证边界**：完整备份的 Replace/MERGE 仍只能在明确测试数据的模拟器环境验证；不得对现有模拟器或 Find N5 的既有账本做破坏性恢复。真实平台截图/通知样本与 Find N5 展开内屏审计仍待用户设备可用时执行。

> ## 2026-07-12 交接整理：当前代码与下一轮起点（最高优先）
>
> - **开发阶段**：截图自动收录、定期扣款、私有证据库和 `nanfeng-full-backup` v1 已在当前脏工作区中实现，当前从“实现落地”进入“可控真实流程验收”。不要把本轮整理当作重新实现这些能力的授权。
> - **已由当前代码复核的截图收拢**：`ScreenshotOrderEvidence` 已按订单号、金额分、件数与订单内容相似度裁决重复；通知监听入口已限制为六个受支持包。`ScreenshotAutoCaptureManager.listAfter()` 已查询 `Pictures/Screenshots/`、`DCIM/Screenshots/`，**但** `ScreenshotCandidatePolicy.eligibleAfter()` 仍只接受前者，DCIM 截图会在候选过滤阶段丢失；双目录支持尚未闭环，不能写成已修复。
> - **本轮最应做的事**：先让 `ScreenshotCandidatePolicy` 复用 `ScreenshotWatchPaths` 的双目录定义，并补两目录候选回归；随后在 `emulator-5554` 的明确测试数据上，手动验证完整备份的非加密/AES 导出、检查、预览、Replace/MERGE、回滚与重新授权提示；再用 Find N5 的正常、可脱敏截图补订单指纹/OCR 回归。不要用真实账本做 Replace、清理或 instrumentation。
> - **本轮未运行新构建或设备测试**：本次仅做仓库扫描与交接文档整理。验证结论仍以紧随其后的 2026-07-12“完整备份、私有证据与恢复交接”及 `docs/local-build-and-device-check.md` 顶部优先段为准。
> - **工作区安全**：根目录仍有大量未提交改动和未跟踪的新模块，均属当前开发成果；禁止 `git reset`、`git checkout`、清理未知文件、卸载、清数据或以 `connectedDebugAndroidTest` 作为默认验证。

> ## 2026-07-12 完整备份、私有证据与恢复交接（优先）
>
> - 已交付 `nanfeng-full-backup` v1：覆盖九张 Room 表、分类/商户学习、定期扣款与草稿、可迁移设置、截图/通知证据和可用原图。归档用稳定局部 ID 维持关联；不迁移旧设备的 `contentUri`、`mediaStoreId`、水位线、seen IDs 或实际系统权限。
> - 密码可选：`password=null` 生成兼容的未加密 ZIP；非空密码使用 Zip4j 标准 AES-256 加密全部条目。空密码被拒绝，密码不会写入日志、清单或异常。不要把未加密 v1 写成 AES 已启用。
> - 证据原图先流式复制到 App 私有目录，Room 仅保存哈希、受控相对路径和状态；`AVAILABLE` 必须能重开且 SHA-256 合法。历史不可读原图记为 `ORIGINAL_MISSING`，不伪造哈希；自动截图、手动图片和历史回补均复用该库，OCR 只读私有副本。
> - 恢复走 `inspect -> stage -> preview -> restore`，完整替换或合并前暂停截图/订阅写入、创建并校验内部回滚快照。原图用 generation 指针原子切换；恢复后的截图证据清空设备本地 URI/MediaStore ID。MERGE 只以非空 `importEvidence` 或 `dedupGroupId` 判重，绝不以同金额判重。
> - Android 截图/通知/文件授权不属于备份内容。恢复结果应逐项提示“需重新授权”；截图收录意愿可迁移，不等于系统权限已恢复。旧 v2/v3 仅称“不完整旧版便携账本”，不含自定义分类、商户学习、完整配置和原始截图；Full/legacy/加密未验证 ZIP 均只经专用恢复入口，表格入口只接 CSV/XLSX。
>
> ### 本轮验证事实与边界
>
> - 原中文路径工作区已多次成功执行编译和 `:app:assembleDebug`；Task 11 还成功编译 `:app:compileDebugAndroidTestKotlin`。当前中文路径直接运行 JVM 测试仍全局 `ClassNotFoundException` 初始化失败，没有业务断言结论。
> - 业务 JVM 通过结论来自同源码物理 `C:` ASCII 镜像：完整归档/AES 32/32、备份仓库 43/43、恢复 12/12、legacy 分流 53/53、恢复 UI 文件流 13/13、证据清理 33/33。这些不是本中文工作区 JVM 运行结果。
> - Task 1–11 未运行 `connectedDebugAndroidTest`，也未在设备实际执行完整备份、密码 ZIP、恢复替换、权限重新授权或证据图片清理。Task 11 Room instrumentation 仅编译未执行；不得把 JVM/fake 或编译成功写成设备恢复已通过。
> - 用户主动清理仅允许 `AVAILABLE`、有证据引用且全部裁决为 `IMPORTED/DUPLICATE` 的资产；手动多流水 `linkedExpenseId=null` 不影响资格。recovery 残留删除失败时报告“已清理原图，残留清理待重试”，残留只在 active generation 受控目录统计/重试且不进入完整备份。


> ## 2026-07-12 跨日刷新与原生复制根因修复（优先）
>
> - 首页此前只在流水或通知来源 Flow 重新发射时计算“今天 / 本周 / 本年”；设备跨过 00:00 不会产生数据事件，因此首页保留前一天缓存，而流水页进入时按当前日期筛选后正常。现加入独立日期边界 Flow：订阅开始时立即发射当前日期，前台持续打开时在下一本地自然日开始后约 50～300ms 重新发射；数据库无变化也会重算首页。
> - 新增回归 `homeStateRefreshesWhenCalendarDayChangesWithoutDatabaseEmission`，先因缺少日期信号编译失败，后在物理 ASCII 镜像 `C:\nfg-expensecapture-jvm-20260712` 实际执行 `CapturePanelUiStateTest` 成功。原中文路径仍只用于编译和 APK 构建。
> - 定期扣款复制失败不在 `EditText` 参数，而在 `ModalBottomSheet` 的独立应用面板窗口。相同 `NativeFormTextField` 在“记一笔”Activity 中可显示系统 Cut / Copy / Paste，在弹层中则无法正确启动系统选择浮层。现将定期扣款编辑器改为同一 Activity 内的灰底编辑页，保留白卡、草稿即时保存、分类和固定底部保存按钮。
> - 删除仅断言 `usesSystemTextSelection=true` 的伪回归。该测试从未执行长按、选区或复制，不能再作为“复制已通过”的证据。
> - 模拟器已实际长按 `AI-Test` 并看到 Translate / Cut / Copy / Paste；随后清空测试文字并退出，未保存测试计划或流水。Debug APK 已依次通过 `adb install -r` 覆盖安装到 `emulator-5554` 和 Find N5，并启动 `MainActivity`；未卸载、清数据或运行 instrumentation。

> ## 2026-07-11 自动扣款表单统一增补（优先）
>
> - 原“会员订阅”已重命名为“定期扣款计划”。计划现在保存真实支出 L1/L2：可选“通信网络 · 手机话费”等，不再把所有定期扣款硬塞为会员。Room 12→13 为历史计划增加 `l1Category`，默认 `MEMBERSHIP`；已有计划和既有流水语义不变。
> - 自动生成流水使用计划自身 L1/L2。旧版便携账本升级到 v3 携带该字段，仍可读取旧 v2 备份并默认会员分类。
> - 订阅编辑弹层以“记一笔”为唯一参照：浅灰底承托白色表单卡，顶部为分类下拉、第二项为商家或平台，不再输入订阅名称；全部文字输入使用原生 `EditText`，系统长按复制稳定，不保留人工“复制”按钮。
> - 保存区固定在弹层底部，表单主体独立滚动，小屏不再把保存按钮挤出可视区。模拟器和 Find N5 均已覆盖安装；Find N5 的既有 `ultra mobile paygo` 计划完成迁移后仍保留其原有“会员订阅 · 其他会员”分类，应用无 AndroidRuntime 崩溃。

> ## 2026-07-11 订阅编辑与输入复制增补（优先）
>
> - 定期扣款编辑草稿现在按“新建”或具体计划 ID 即时保存到设备私有偏好；用户退出、返回或关闭编辑页后再次进入可继续填写。只有 Room 保存及到期补记都成功后才清除此草稿；校验失败会留在表单，不会丢输入。
> - 此段历史中的 `CopyableOutlinedTextField` 与人工“复制”按钮已被后续“自动扣款表单统一增补”替代；现统一使用记一笔同源的原生 `EditText` 输入组件。
> - 保存订阅计划不再只显示笼统“已保存”。到期补记生成流水时提示生成数量并提供“查看流水”；未到期则明确显示下次扣款日。未来计划不提前伪装为真实支出，也不提前计入统计。
> - 最新验证：主工作区 `:app:compileDebugUnitTestKotlin :app:assembleDebug --no-daemon` 成功；同一源码在物理 ASCII 镜像 `C:\nfg-expensecapture-jvm` 的草稿、复制规则与订阅保存结果 JVM 回归成功。APK 已仅覆盖安装至 `emulator-5554`；实际验证了未保存草稿关闭后恢复，以及非空输入框显示“复制”。未创建测试订阅，因此未在设备上人工保存虚构流水；未触碰 Find N5，也未运行 instrumentation。

> ## 2026-07-11 截图优先修复增补（优先）
>
> 本轮已完成源码级最小修复，未删除或直接修改任何既有用户流水：
>
> - 截图订单去重改为先比较 `screenshot_evidence` 保留的订单内容。可读订单号优先；否则使用精确金额、件数、平台/订单页和内容相似度。OCR 商户如“泰记/奏记”只是辅助内容，不能单独决定重复。
> - 同金额近邻订单的件数或稳定内容明确不同，才绕过通用“商户 + 金额 + 10 分钟”去重作为新订单写入；证据模糊则保留 `REQUIRES_REVIEW`，不入账也不删图。
> - 支付宝付款页不再要求 OCR 必须出现“支付宝”字面名。真实“账单详情”OCR 会把商户、负号金额、完成状态拆到不同候选；现增加严格合并规则，仅在“完成状态 + 唯一负号小数金额 + 明确机构商户 + 具体消费内容”同时成立时入账，并优先保留页面支付时间。
> - MediaStore 查询现与文件监听共用 `Pictures/Screenshots/` 和 `DCIM/Screenshots/`；此前只查询 Pictures 的冲突已修复。
> - 通知监听服务入口现在只接收六个受支持平台包，Clash 等无关通知不再写 `notification_evidence`；已支持但未知格式的通知仍会保留诊断。
> - 设置页把“截图自动收录（主通道）”置于“通知辅助（可选）”之前。截图不会再把平台的系统通知状态标为已验证；通知状态文案明确为系统通知通道。
>
> ### 本轮验证边界
>
> - 2026-07-11：` :app:compileDebugUnitTestKotlin :app:assembleDebug --no-daemon` 成功，随后已对 Find N5 使用 `adb install -r` 覆盖安装并启动 `MainActivity`；未卸载、清数据或运行 instrumentation。
> - 新增的截图订单、支付宝、通知来源与目录回归源码均能编译。当前中文路径运行这两组 JVM 测试仍在初始化阶段以 `ClassNotFoundException` 失败，未进入断言；不能声称测试通过，也不要把它记成截图断言失败。
> - Find N5 已用真实“苏州供电公司 / -10.00 / 交易成功 / 电费”截图做后台自动回归：App 不在前台时约 2.27 秒完成 OCR 和入账，桌面存在 `SYSTEM_ALERT_WINDOW` 结果浮层；同图再次进入媒体库约 1.90 秒判为 `DUPLICATE`，未重复入账。测试副本按授权删除，3 条早期待核对测试证据已由 App 精确清理。
> - Find N5 真实支付宝 `Pockyt Shop / -681.39 / 100.00美元 / Apple Gift Card` 已补回归。账单详情专用规则优先于通用图片解析，英文 `Shop/Store/Market/Service` 商户与 Gift Card 直接证据可识别；礼品卡按 `TRANSFER` 记录为“储值转移”，保留 USD 地区/面值线索但不计生活支出。同图回放先 `IMPORTED`、再 `DUPLICATE`，测试副本均自动删除。
> - “全部流水”现在展示 `nonExpenseEvents`，但分组支出、日/月/年统计仍只累计 `includedInSpending=true`。实机显示 `储值转移 · 图片导入 · USD · 07-08 22:15 · Pockyt Shop · 681.39`，7 月 8 日支出从错误的 1423.44 修正为 742.05，月支出保持 4693.73。
> - 流水卡片第二行已与“记一笔/编辑流水”的备注字段接通：`userCorrected=true` 且备注非空时优先显示最新备注，空备注才回退商户；来源、币种和时间继续保留。此前保存端已更新 `rawText`，但列表只读 `merchant`，因此出现“编辑成功但小字不变”。
> - 新增长期强约束：无论截图、通知、表格、图片还是手动来源，备注只保留商家、平台、商品/服务详情及必要用途/外币面值。完整 OCR、通知全文、文件行和诊断噪声必须留在独立证据，不得塞进备注，也不能因精简备注而丢证据。
> - 通用用户级 Skill `debugging-android-screenshot-ledgers` 已安装；后续支付宝、微信、中国银行、京东白条等截图录入故障优先按其证据链和设备验收矩阵处理，平台未获真实样本前不得宣称跑通。
> - 待实机补验：同一美团订单重复截图、不同订单但同金额的人工确认路径，以及 Find N5 展开内屏的流水/记一笔/设置其余页/导入报告。Windows 可见模拟器不是 Find N5，不得替代实机结论。

> ## 2026-07-11 当前交接增补（优先于本文较早段落）
>
> 本轮只整理交接文档，不改业务代码。工作区有大量未提交的截图自动收录与折叠屏改动；它们属于当前开发成果，下一轮不得用 `git checkout`、重置或清理覆盖。
>
> ### 当前阶段
>
> `南枫记` 是 Kotlin + Jetpack Compose + Room 的本地优先个人账本。导航、记一笔、CSV/XLSX/便携账本导入导出、图片导入 OCR、分类管理、日历与图表已具备。当前正在从“通知捕获为主”调整为 **截图自动收录为主、平台通知为可选补充**；这一方向已由南烛枫确认，但代码/UI 尚未完全收拢，属于下一轮首要工作。
>
> ### 本轮真实实现与实机事实
>
> - 新增截图自动收录：`ScreenshotAutoCaptureService` 前台服务、`ScreenshotAutoCaptureManager`、`ScreenshotCaptureOverlay`、`ScreenshotEvidenceCoordinator`、`RoomScreenshotCapturePersistence` 和 Room 截图证据表。
> - 监听 `Pictures/Screenshots` 与 `DCIM/Screenshots` 的文件写入、MediaStore 回调以及 350ms 补扫；**但实际 `listAfter()` 目前只查询 `Pictures/Screenshots/`，因此 DCIM 路径仍是代码/意图冲突，未验证前不能宣称支持。**
> - 截图仅处理启用后新生成的图片；先做 OCR 初筛，普通截图静默跳过；交易截图写 `screenshot_evidence`，强证据才入账。成功或确认重复时，代码会在“管理所有文件”授权存在时请求删除截图；本机授权已开，但图片后来也可能被用户手动删除，不能仅凭图片不存在推断是 App 删除。
> - 覆盖层位于屏幕下方，处理中和结果复用同一窗口，避免两次销毁/重建闪烁。普通系统截图实机检查在 0.35 秒和 4 秒均无提示。
> - 真实 Find N5 美团订单截图已写入：`商品待取件 + 商品费用/商品費用 + 合计/台計`。传统字形曾让一张已付款订单被阻止；本轮已把 `費 -> 费`、`計 -> 计` 归一化并加了 JVM 用例源码。历史已拒绝的图片不会自动回补。
> - 实机数据库显示同一订单反复截图会因 OCR 商户错字（如“泰记/奏记”）和 10 分钟窗口出现不稳定去重，已有重复流水风险。**不要批量删用户账；修复前先设计可解释的订单内容指纹，并保留真实重复消费的人工修正通道。**
> - 支付宝实测：南枫记通知监听服务已授权且在线；支付宝 App 内存在“苏州供电公司 · 付款成功 ¥10.00”的内部消息，但 `notification_evidence` 中没有支付宝系统通知。说明该交易没有投递 Android 状态栏，不能被 `NotificationListenerService` 捕获。支付宝安卓通知权限已开启；不要把“打开通知设置”或“已接入”写成付款通知已验证。
> - 当前通知监听器会把非目标 App（实测 Clash 状态通知）也写进 `notification_evidence`，数据库已出现大量无关证据。下一轮应先在 `ExpenseNotificationListenerService` 入口过滤受支持包/合法来源，再谈通知覆盖率。
>
> ### 关键代码与职责
>
> - `MainActivity.kt`：Compose 根、导入入口、Android 权限/系统设置回调、截图/通知/导入状态接线。
> - `ExpenseCaptureApplication.kt`：Room、仓库、通知协调器、截图协调器、来源状态流的组合根。
> - `data/screenshot/ScreenshotAutoCaptureManager.kt`：截图发现、OCR 调度、去重互斥、删除策略；优先审计此文件的目录查询、已见 ID、时序。
> - `data/screenshot/ScreenshotEvidenceCoordinator.kt`：截图证据、完成状态、金额/商户裁决、订单详情页专用规则；不要以总额差或金额大小猜小数点。
> - `data/screenshot/RoomScreenshotCapturePersistence.kt`：截图入账、修正已有低质量自动图片记录、与通用仓库去重衔接。
> - `data/notification/ExpenseNotificationListenerService.kt`：当前所有系统通知均进入协调器，是无关通知膨胀的入口。
> - `data/notification/NotificationSourceSetup*.kt`：六个平台来源卡及状态；当前会把匹配到的平台截图证据算作 `VERIFIED`，但文案仍偏“通知验证”，需在截图优先改造时澄清。
> - `ui/settings/SettingsScreen.kt`：记录来源、截图开关/授权/最近证据、通知卡、导入导出入口；>=440dp 两列来源卡。
> - `ui/home/SpendingCalendarCard.kt`：点击选择反馈；当前选中框保留底色、使用亮金橙色细边，不应再点击后消失。
>
> ### 未解决问题与下一步（按优先级）
>
> 1. 将“截图优先、通知辅助”落实为完整产品流：设置文案、来源状态、开关层级、诊断和回归均以截图为第一通道；通知仅保留受支持平台的补充价值。
> 2. 修复截图去重：同一订单多次截图不能因 OCR 商户小错重复入账；不能只扩大“同商户同金额”的时间窗口，否则会吞真实重复消费。先为订单详情证据设计可解释指纹/相似度规则，写真实样本回归，再改代码。
> 3. 修复 `ExpenseNotificationListenerService` 的无关通知入库，避免 Clash 等状态通知持续污染 Room；保留未知“受支持平台”通知的诊断能力。
> 4. 用刚才支付宝付款页截图验证新版传统标签规则；若仍失败，以 `screenshot_evidence` 的原文和裁决为唯一事实，不要求用户保留截图文件。
> 5. 再做 Find N5 展开内屏逐页审计：流水、记一笔、设置其余页、导入报告。日历/图表/记录来源已有针对性验证，不要重复做。
>
> ### 明确冲突，不要静默改写
>
> - 较早段落把“通知统一捕获”描述为核心完成项；最新产品方向已改为截图优先，通知只辅助，需逐页/逐文案收拢但本轮未改业务 UI。
> - `NotificationSourceSetupRepository` 会让截图证据把平台置为 `VERIFIED`，而来源卡语义历史上是“通知验证”；下一轮要显式处理命名/状态冲突。
> - `ScreenshotWatchPaths` 含 DCIM，但 `listAfter()` 只查询 Pictures；不能声称双目录已支持。
> - 较早“最近验证”写有临时 `X:` 和 JVM 成功历史；当前直接 `C:` 的 JVM runner 仍失败，不能引用旧成功数为本轮结论。
>
> ### 最新构建与设备验证（仅这些可以声称已运行）
>
> - 2026-07-11：主工作区执行 `:app:compileDebugUnitTestKotlin :app:assembleDebug --no-daemon` 成功。
> - 同日用 `adb -s 3B157F009E800000 install -r app/build/outputs/apk/nanfeng/南枫记-v0.1.0-debug.apk` 覆盖安装 Find N5，并启动 `com.nanzhufeng.expensecapture/.MainActivity`；未卸载、未清数据、未运行 instrumentation。
> - 相关 JVM 测试源码可以编译；` :app:testDebugUnitTest --tests ...` 在当前中文路径工作区运行时统一以 `ClassNotFoundException` 初始化失败，**不得声称 JVM 测试通过**。当前已知是测试运行环境问题，非新截图用例的断言失败；需先独立复现/修复 runner 才可恢复通过结论。
> - 不要使用 `Y:`；本轮直接在 `C:` 工作区构建。不要默认运行 `connectedDebugAndroidTest`。

更新：2026-07-11。本文件是下一轮开发的当前事实基准；历史文档若冲突，以当前代码和本文件为准。

## 接手结论

`南枫记` 是 Android Kotlin + Jetpack Compose + Room 的本地优先个人记账 App。当前可运行、可构建，且在 OPPO Find N5 外屏和展开内屏做过覆盖安装与界面核对。不要重做架构；下一轮应从剩余的高风险数据链路或折叠屏其余页面适配继续。

## 工程与结构

- 根目录：`C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem`
- 配置：`settings.gradle.kts`、`build.gradle.kts`、`app/build.gradle.kts`；AGP 8.5.2、Kotlin/Compose 2.0.20、Room 2.6.1、minSdk 29、targetSdk 35、Java 17。
- 包名：`com.nanzhufeng.expensecapture`；显示名与交付 APK 名称：`南枫记`。
- 代码：`data`（Room、导入导出、通知、解析、仓库）、`domain`（分类、事件、金额、去重）、`ui`（Compose）、`viewmodel`。
- 导航：首页 / 流水 / 图表 / 设置，底部中央 `+` 为记一笔。

## 已完成

- 本地账本、通知监听、来源识别、解析、去重、退款与非消费事件处理。
- CSV、XLSX、便携账本、随手记格式、简易格式的导入导出；导入保留原始金额、币种、来源、商户、备注与证据。
- CSV/XLSX 逐行诊断已接通：`CsvImporter.parseWithDiagnostics`、`XlsxImporter.parseWithDiagnostics` 输出成功行和拒绝行；`MainActivity` 写入 `ImportReport.tableRejectedRows`；设置页可展示文件/工作表/行号/原因。禁止再用数量差反推行号。
- 图片 OCR 导入已实现：ML Kit 中英文识别、多候选、长图分块、预览确认、导入报告。`OcrRecognitionEvidence` 与 `ImageCandidateArbitrator` 会只对空间行绑定、同身份等证据充分的冲突自动裁决；证据不足为 `UNRESOLVED` 并阻止写入。
- L1 生活行为分类、L2 场景分类、可持久化分类管理和可解释的个人学习规则。
- 消费日历与柱状图视图：日 / 周 / 月 / 年、金额 / 百分比、长按进入对应流水；系统返回保留日历状态，底部导航是显式重置边界。
- 首页、流水、图表、记一笔的字体使用内置 Noto Sans CJK SC 可变字体，常规/500/600/700 四档一致。
- Find N5 外屏约 413dp、展开内屏约 509dp：展开内屏饼图最大宽度 380dp 并居中；日历在 >=440dp 使用完整千分位金额和比例化格内间距。

## 本轮最近改动

- `ui/theme/Type.kt`、`Theme.kt`：内置字体及字重。
- `ui/home/HomeScreen.kt`：首页四项标题粗体。
- `ui/capture/ExpenseCard.kt`：流水第二行元信息 9sp、提高对比度并扩大行间距。
- `ui/capture/ExpenseEditScreen.kt`：记一笔顶部四项标签宽度 85%、字体 12.5sp、项目高度 29dp。
- `ui/analytics/SimpleCharts.kt`：饼图明细行距 10.5dp；内屏饼图最大宽度 380dp。
- `ui/home/SpendingCalendarCard.kt`、`SpendingCalendarData.kt`：日历、折叠屏适配、完整金额、格内三段间距比例 `1 : 0.8 : 1`。
- 测试：`ui/theme/AppTypographyTest.kt`、`ui/UiLayoutMetricsTest.kt`、`ui/home/SpendingCalendarFormatTest.kt`。
- 通知捕获：新增统一裁决器、证据协调器和黄金样本。监听到的通知均写入 `notification_evidence`；只有已确认的事件可写流水。处理中/失败/未知通知进入诊断，重复通知关联既有流水 id。
- Room：数据库升至 v10，`notification_evidence` 新增通知 key、渠道、裁决和原因字段，并保留 v9 -> v10 迁移。
- 通知来源接入：设置页新增微信、支付宝、京东商城、京东金融/白条、美团、中国银行六张独立卡片；每张可直达目标 App 的系统通知设置。状态只可为“未接入 / 已接入 · 待首条验证 / 已验证 / 未安装”；“已验证”只由 `notification_evidence.packageName` 的真实证据驱动，绝不由流水数量推断。
- Android 11+ 包可见性：`AndroidManifest.xml` 的 `<queries>` 已声明上述六个目标包。没有这层声明时，Find N5 会把已安装 App 错误显示为“未安装”；`NotificationSourceSetupTest` 对此保留回归。
- 记录来源页面适配：在宽度 `>=440dp` 的展开内屏，六个通知平台采用两列等宽卡片，保持完整说明、按钮和触控面积；窄屏保持单列。通知平台之后独立保留“其他记录方式”单列分组：表格导入（CSV/XLSX 聚合）、图片导入、手动记账，分别显示来源记录数与最近时间，并复用原有文件、图片和记一笔入口。三项不参与通知接入或验证计数。
- 设置入口收拢：首页已移除重复的表格/图片导入按钮；导入只保留在“记录来源 → 其他记录方式”，导入中会显示原有进度并仅禁用表格/图片入口，手动记账仍可用。导出改名为“记录导出”，保留原有全部/本月/今年/自定义与 CSV/XLSX/图片格式；外屏紧随记录来源卡，宽度 `>=440dp` 时与来源卡并排并共享 152dp 最小高度，配置面板始终全宽。清除数据独立为“数据维护”卡。
- 展开内屏底栏：宽度 `>=440dp` 时，两侧边距 44dp、首页/流水/图表/设置四个标签统一使用 30dp 横向内边距；窄屏保持 18dp / 18dp。选中状态只改变视觉样式，不得改变任何标签位置；不改变中间 `+`、导航恢复默认边界或页面状态。

## 当前未完成与风险

1. OCR 已实现且样本回归通过，但候选证据和裁决仍需以更多真实冲突样本验证；不能标为“成熟完成”。
2. OPPO 三指手势尚未实现；先验证 ColorOS/Android 能力与权限边界，不能直接承诺可接入。
3. Find N5 已重点适配首页日历、图表饼图和设置中的记录来源页；流水、设置其余页面、记一笔等展开内屏仍需要逐页视觉审计，不能假定全局已完美适配。
4. 历史随手记数据驱动的个人默认分类仍应继续审计。规则可升级为轻量 ML，但必须可解释、可回滚、可人工修正。
5. 通知统一捕获已完成合成样本回归和 Android 测试代码编译，但尚未获得真实 Find N5 的支付宝、微信、京东/白条、美团或银行交易通知。京东金融仅在正文明确含“白条”时识别；普通京东/美团订单仍必须进入诊断，不能称为成熟完成。
6. Find N5 已验证支付宝与中国银行的来源卡能精确进入其 ColorOS 通知页，返回后升级到“已接入 · 待首条验证”；其余来源卡已确认可见和可操作，但本轮未逐一实际跳转。真实首条通知与“已验证”升级仍待正常使用样本。

## 文档冲突

- 旧文档若称“CSV/XLSX 行级诊断仅有结构、未接通”，已过期；当前代码和 `TableImportDiagnosticsInstrumentedTest` 表明该链路已接通。
- 旧文档若称产品或交付 APK 为“南烛枫随手记”，与当前 `strings.xml`、`app/build.gradle.kts` 冲突；当前名称是 `南枫记`。保留旧称仅作为历史项目族名称。
- OCR 状态必须拆开写：已实现、样本回归、候选仲裁成熟度，不能笼统写“未实现”或“已完成”。

## 下一步优先级

1. 在 Find N5 正常使用中获取支付宝、微信、京东白条、美团和银行的真实交易/非交易通知样本，脱敏后追加到 `docs/validation-notification-samples.md` 与黄金回归；未采样格式保持诊断。随后核对来源卡由“已接入 · 待首条验证”升级到“已验证”。
2. 用真实冲突 OCR 样本补充证据和仲裁回归；证据不足必须继续阻止导入。
3. 审计历史随手记导入后的“其他消费”，只基于明确证据补个人规则。
4. 先做 OPPO 三指手势可行性验证，再决定是否做产品接入。

## 不要重复做

- 不要重建主导航、基础分类体系、图片导入或 CSV/XLSX 行诊断。
- 不要用月度差额补明细、改金额凑总额，或按数量差反推被拒绝行。
- 不要把基金定投、申购、理财扣款当生活支出；它们是 `TRANSFER`。
- 不要把 L3 商户做成主分类；商户仅辅助检索、解释和学习。
- 不要删除、卸载、清数据或重置用户设备 App。

## 最近验证

- 最新：`2026-07-11` 在临时 `X:` 路径运行 `:app:testDebugUnitTest` 与 `:app:compileDebugAndroidTestKotlin` 成功；通知裁决、协调器、黄金样本及既有 JVM 回归均包含在本次 JVM 测试中。
- 同日 `:app:assembleDebug` 成功；使用 `adb -s 3B157F009E800000 install -r app/build/outputs/apk/nanfeng/南枫记-v0.1.0-debug.apk` 覆盖安装到 Find N5，`MainActivity` 已恢复前台，通知读取授权仍存在。
- `2026-07-11`：临时 `X:` 工作目录下 `:app:testDebugUnitTest` 与 `:app:assembleDebug` 均成功；Find N5 展开内屏覆盖安装成功。来源页显示六个平台，支付宝与中国银行均实际进入正确 ColorOS 通知页（“允许通知”为开启），返回后分别显示“已接入 · 待首条验证”。本轮未运行 instrumentation。
- `2026-07-11`：主工作区在 Find N5 展开内屏实际检查“设置 → 记录来源”。六个平台已按两列显示；表格导入、图片导入、手动记账按单列分组且保留记录数/最近时间。分别点击后，表格与图片进入 ColorOS 文件选取器，手动记账进入原有金额、分类、平台、日期和备注表单；本次未选择文件或保存流水，也未运行 instrumentation。窄屏单列由 `recordEntryColumnsFor(439.dp)` JVM 回归锁定，展开阈值 `440dp` 由同一回归锁定。
- `2026-07-11`：主工作区重新运行全部 JVM 测试和 Debug 构建并覆盖安装 Find N5。展开内屏中“记录来源”和“记录导出”并排，导出范围与 CSV/XLSX/图片按钮全宽展开；外屏中记录导出紧邻记录来源下方，未出现重复导入按钮。CSV 导出实际进入 ColorOS 系统保存流程，但被设备隐私保护的指纹/密码页拦截；未输入凭据、未创建文件，也未验证 XLSX/图片保存页。展开内屏底栏首页/设置已向内收，选中项范围加长；外屏保持原有密度。本轮未运行 instrumentation。
- `2026-07-11`：修正底栏选中状态导致的位置跳动。Find N5 展开内屏依次切换首页、流水、图表、设置四项，四个标签的 UI 边界每次均为 `首页 [147,2272][401,2405]`、`流水 [596,2272][850,2405]`、`图表 [1399,2272][1653,2405]`、`设置 [1847,2272][2101,2405]`；选中状态只改变颜色与字重。
- 本轮没有运行 instrumentation；`NotificationCaptureSimulationInstrumentedTest` 仅完成编译，不能声称已在设备通过。
- 同轮已通过 `UiLayoutMetricsTest`、`AppTypographyTest`，并对 Find N5 使用 `adb install -r` 覆盖安装、启动 `MainActivity`、截取展开内屏。
- 早期但仍有效的回归：`ImageImportInstrumentedTest` 62/62；表格诊断含 CSV/XLSX 各类格式的 JVM/instrumentation 覆盖。再次运行前注意设备测试会临时替换目标包。
- 通知统一捕获的本轮验证结果应以 `NotificationCaptureEvaluatorTest`、`NotificationCaptureCoordinatorTest`、`NotificationParserTest`、`:app:compileDebugAndroidTestKotlin` 与本轮 `:app:assembleDebug` 实际输出为准；不要声称未运行的 instrumentation 已通过。

## 安全验证规则

- 优先使用可见 `ExpenseCapture_API35` / `emulator-5554`，结束后重新打开 App。
- 覆盖安装只能使用 `adb install -r`；禁止 `adb uninstall`、`pm clear`、`-wipe-data`。
- `connectedDebugAndroidTest` 有替换安装风险，不是默认命令。要跑 instrumentation 时使用明确类名的 `adb shell am instrument`，之后重新覆盖 Debug APK 并打开 App。

## 2026-07-11：定期扣款与界面底色

- 定期扣款已落地：`subscription_plans`/`subscription_occurrences` 保证每个计划周期只生成一次；支持按月/按年、月末与 2 月日期钳制、暂停/恢复/归档、启动与 WorkManager 补记。暂停期间不会回补，归档仅停止后续执行。
- 计划流水来源是 `SUBSCRIPTION_PLAN`，归入会员支出并计入消费统计；截图或受支持通知若与计划按商户、币种、金额、扣款日相符，会关联既有计划流水，不再重复写入。
- 设置页新增定期扣款管理、完整便携备份（ZIP，含流水、计划和执行记录）以及独立的“订阅计划和执行记录”清理项。仅清理账本时保留执行记录，避免后台把历史流水重新补回。
- 主导航四页底色统一为 `#F3F5F7`，白色卡片保留；首页/设置使用现有图标的低透明度单枚水印，流水与图表保持更高信息密度。
- 2026-07-11：已在 `emulator-5554` 覆盖安装并实际检查首页、设置、完整备份入口、订阅管理及新建表单。表单未保存，未写入测试流水；未运行 instrumentation。
- 本轮构建成功：`:app:compileDebugUnitTestKotlin :app:compileDebugAndroidTestKotlin :app:assembleDebug --no-daemon`。中文原路径的 Gradle 测试子进程会把路径编码成乱码并触发 `ClassNotFoundException`；在物理 ASCII 临时镜像 `C:\nfg-expensecapture-jvm` 运行同一源码的完整 JVM 套件，39 个套件、166 个测试、0 失败/错误/跳过。不要把“原路径直接运行失败”写成断言失败，也不要再称 JVM 测试未验证。
