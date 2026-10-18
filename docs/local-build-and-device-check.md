<!-- nanfengji-contract-role: history -->
> 历史证据：全文中的“当前／最新”、版本、旧命令和能力描述只属于各自记录日期，不提供现行规则或操作授权；[合同索引](contracts/README.md)。
> 当前实现与维护请从[现行入口](contracts/build-and-delivery.md)和[项目状态](PROJECT_STATUS.md)读取。原证据正文不改写。

# Local Build And Device Check

> **文档状态（2026-07-14）**：本文是历史构建与设备方法库，不代表当前装机包。当前装机哈希、服务状态、唯一任务和验证边界只看 `docs/CURRENT_HANDOFF.md`。尤其不要直接安装原工作区现存的旧 APK；需要安装时必须从当前源码重新构建并核对产物。

> ## 2026-07-13 当前构建与设备记录（优先）
>
> - 原工作区执行 `:app:compileDebugUnitTestKotlin` 与 `:app:assembleDebug --no-daemon` 成功；最新 Debug APK 已用 `adb -s 3B157F009E800000 install -r` 覆盖安装 Find N5 并启动 `MainActivity`。
> - 在这次安装后，南烛枫反馈同一美团订单的**新截图仍未入账**。本文件不保存该新样本的 MediaStore ID、分析摘要或失败理由；下一轮先按 `CURRENT_HANDOFF.md` 只读采集实际断点，不能重放旧 `1000153090` 或把此前“漏箭头”回退当作真机通过。
> - ASCII 验证镜像：`C:\nfg-ecs-backup-link-20260713`。本轮只运行 `FullBackupRepositoryTest`、`EvidenceLinkIntegrityServiceTest`、`ExpenseRepositoryImplTest`、`BackupRestoreLayoutMetricsTest` 等定向 JVM 用例；成功不代表中文路径 JVM runner 成功。
> - Find N5 实机：先复现完整备份因 `截图存在悬空流水关联: 13185` 被安全阻断，修复后进入预览并创建非加密 ZIP `南枫记-完整备份-20260713-0024.zip`（约 14.1 MB）。未执行恢复类操作。
> - 同一 APK 已打开备份页核对新布局，未点击创建、恢复或清理。当前页面标题起点与三张主卡片均完整，未发现触控/比例问题。
> - 当前禁止将“本轮非加密创建成功”扩大为 AES、真机 Restore/Replace/MERGE、真实证据清理或权限重新授权已通过。
> - 下方 AVD、长图、通知与旧 UI 记录均是历史验证；不得因本次交接重跑，除非当前截图断点直接触及它们。

> ## 2026-07-12 长图复核输入与取消边界
>
> - 隔离 AVD `emulator-5556` 重新回放用户 11 月长图，真实结果仍为 `81/97` 条、差 `¥630.07`，零写入；下拉报告后“逐日复核（未写入账本）”可点击，并显示 11-12 原图 `¥68.15` / 当前 `¥19.95` 与补录表单。
> - 表单中的复核说明为可选；金额、商户、时间和“我已逐项核对原图”为必需。复查 `emulator-5556` 的输入法清单仅有 `LatinIME` 与语音输入法，当前默认也是 `LatinIME`；因此模拟器 ADB 不能注入中文商户，Windows 模拟器捕获亦受 `SetIsBorderRequired` 限制。未伪造英文商户、未点击补录提交。
> - 已用 App 内“取消”收束测试：账本保持 `10 / ¥754.45`，`image_import_review_draft_v1.xml` 为 `<map />`，取消后的手动原图证据保留待核对。ASCII 镜像 `C:\nfg-expensecapture-jvm-20260712-final-review` 的复核引擎 9/9、设置规则 4/4 通过。
> - 已按授权尝试将同一长图导入 Find N5 做一次真实中文输入验证；点击“导入图片”后被 OPPO 系统应用锁的隐私密码页拦截。未尝试绕过/猜测密码，按返回键回到南枫记后已删除仅供测试的 Download 副本；只读复查为 `TEST_FILE_REMOVED`、`NO_REVIEW_ENTRY`、`RECORD_SOURCE_VISIBLE`，没有产生复核草稿或正式流水。
> - 当前 Debug APK 覆盖安装到隔离 AVD 后，复跑同一长图并进入“逐日复核”。为补齐 Android 35 的中文自动化缺口，临时安装 F-Droid 签名、无权限的 ADBKeyBoard 仅用于测试：填入 `22.00 / 滴滴出租车服务 / 10:34`、勾选原图核对后，按钮实际变为可点；点击反馈为“已暂存 1 条（未写入账本）”和 `10:34 · 滴滴出租车服务 · ¥22.00`。最终导入仍被其余阻断项禁止。App 内取消后显示“未写入 81 条待确认明细”，复核草稿再次为 `<map />`；测试键盘已卸载、LatinIME 已恢复，Download 测试图片已删除。

> ## 2026-07-12 最新定向验收
>
> - 本轮仅修改设置首页截图入口：`自动捕获 / 管理权限` 改为 `截图自动收录 / 打开记录来源`，避免截图主通道误入系统通知设置。
> - 原工作区 `:app:assembleDebug --no-daemon` 成功；Debug APK 已使用 `adb -s 3B157F009E800000 install -r` 覆盖安装到 Find N5，无卸载、清数据、`pm clear` 或 instrumentation。
> - Find N5 展开内屏已实际点击新入口，进入 `记录来源` 页面而非 Android 通知页；同屏确认截图自动收录、图片导入、表格导入和手动记账布局可见、可触。
> - 本项没有在 Find N5 导入、写入或删除任何测试流水。外屏样本验证 OCR 语义；内屏本次只验证应用布局和导航，后续若需 OCR 像素密度回归仅补一张内屏交易截图。

> ## 2026-07-12 完整备份恢复设备闭环（最高优先）
>
> - 在新建、仅含测试数据的 AVD `NanfengBackupRestore_API35`（`emulator-5556`，Android 35）完成；未触碰 `emulator-5554` 的既有账本或 Find N5，未卸载、清数据或运行 `connectedDebugAndroidTest`。
> - **非加密 ZIP**：创建、文件选择、检查、预览、Replace 与 MERGE 均在 App 内执行。Replace 将两条测试流水恢复为归档内一条；MERGE 保持同一 `dedupGroupId` 的既有流水不重复写入，并保留另一条金额相同但去重组不同的流水，确认不是按金额去重。
> - **AES ZIP**：创建 `南枫记-完整备份-20260712-1418.zip`（`5,093` bytes，SHA-256 `2912a7d64deb7d7e3877ab5d09772d5bdcfc416af675f8b89e354ada1038d568`）；无密码进入验证页，错误密码显示“密码不正确或备份已损坏”，正确密码检查后预览为流水 `3`、分类 `61`。AES Replace 将 `4 / ¥101.47` 恢复为 `3 / ¥81.46`；随后 AES MERGE 保持 `3 / ¥81.46`，没有重复写入。
> - **重新授权提示**：以启用“截图自动收录意愿”的专用未加密备份 `南枫记-完整备份-20260712-1425.zip` 验证。恢复预览和完成结果均显示“恢复后需重新授权”，逐项列出“截图读取意愿已恢复，仍需相册或文件权限”和“系统屏幕提示仍需悬浮层权限”；这证明意愿可迁移，不声称系统授权被迁移。
> - **中断回滚**：将测试账本增加到 `4 / ¥101.46` 后，恢复该三条流水备份，并由独立监视器在恢复日志 `DB_COMMITTED` 阶段强制结束 App。冷启动后自动回滚为原 `4 / ¥101.46`，首页同步显示同一金额，`files/evidence/restore-journal` 已清除。该项为真实设备进程中断验证，不是 JVM/fake 结论。
> - **DCIM 截图目录**：同一 AVD 已启用截图自动收录，将合成支付成功图写入 `DCIM/Screenshots/` 并触发系统媒体扫描后，App 收录为 `screenshot_evidence` 的 `IMPORTED`（MediaStore ID `1000000024`、金额 `¥1.23`、商户 `商戶NF TEST IMPORT`、原因“已取得金额、商户和完成状态”），测试账本 `4 / ¥101.46 -> 5 / ¥102.69`。`adb push` 本身不产生 Android 文件观察事件，故此处显式媒体扫描；真实系统截图仍由 App 的目录观察主动扫描，不能把 ADB 注入差异写成目录策略失败。
> - **真实京东订单截图回归**：从用户提供的已完成订单详情生成两张新的系统截图。原始 OCR 将“支付方式”稳定误读为“支付万式”，修复后仅在“京东、完成、实付款、订单编号、支付方/万式、明确 `合计¥金额`”全部同屏时放行，首次识别 `¥269.00 / 三星京东自营官方旗舰店` 为 `IMPORTED`（关联流水 `22`）；同订单再截图得到 `DUPLICATE` 并链接同一流水。测试账本由 `5 / ¥102.69` 变为 `6 / ¥371.69`，证明只新增一笔。金额 `269` 来自页面直写，不从 OCR 数字猜测小数点。
> - **仍未验证**：含真实私有原图的 Replace/MERGE/清理、真实设备/Find N5 恢复，以及恢复后的实际重新授权操作；不得用本 AVD 的测试数据结论替代它们。

> ## 2026-07-12 完整备份创建与检查实测（优先）
>
> - `emulator-5554` 实际创建非加密 `南枫记-完整备份-20260712-1348.zip`（`3,230,436` bytes，SHA-256 `f495b708e3c9884dcf0ba2914355cff970e20fccac6dbef75077da5bb7de3f4c`），再从恢复入口选取并进入预览。
> - 同设备实际创建 AES ZIP `南枫记-完整备份-20260712-1352.zip`（`3,231,286` bytes，SHA-256 `ae37baea0d62bcfe1d78783b9e7f887a3fc53d0bb38a11fdce3903f2ea633098`）；恢复入口明确要求密码，输入一次性测试密码 `nfg-aes-test-20260712` 后通过格式检查并进入预览。密码不保存。
> - 两份预览均与创建快照一致：流水 `13077`、分类 `61`、定期扣款 `0`、证据记录 `9`、原图 `4`、原图缺失 `0`。本轮仅验证 `create -> inspect -> preview`，没有点击完整替换、合并、回滚、清理或任何恢复写入。
> - 同源码完整备份核心 JVM 套件在 `C:\nfg-expensecapture-jvm-20260712-backup-task10` 通过：`FullBackupArchiveTest`、`FullBackupRepositoryTest`、`FullBackupRestoreCoordinatorTest`、`RoomFullBackupRestoreStoreTest`、`BackupPasswordProtectionTest`、`BackupPreferencesRegressionTest`。这是 ASCII 镜像结论，不替代设备 Replace/MERGE/回滚验收。

> ## 2026-07-12 图片逐日复核草稿与设置页收尾（优先）
>
> - `emulator-5554` 已实际从“设置 → 记录来源 → 图片导入”选择 11 月主长图；解析保持 `81/97` 条、`¥7,633.59/¥8,263.66`、差 `¥630.07`，确认导入仍被安全阻止。
> - 进入“逐日复核”后，`2025-11-12` 显示原图 `¥68.15` / 当前 `¥19.95`；强制结束并重启 App 后，最近导入报告和同一复核日均恢复。全程未确认导入或写入正式账本。
> - 验收后已在 App 内取消该测试批次；`image_import_review_draft_v1.xml` 内容为空，说明草稿已清除。该 XML 空文件是 SharedPreferences 容器，不代表尚有草稿。
> - 取消后旧会话仍曾显示“逐日复核”入口；根因是入口条件没有要求待确认事件。已以 `cancelledImageBatchDoesNotOfferToReopenDayReview` 先失败、后在 ASCII `C:` 镜像通过的回归修复：保留诊断报告，但已取消批次不能重新打开复核并创建新草稿。覆盖安装后报告会话状态不持久化，模拟器记录来源页不再显示该批次。
> - 已审计“草稿不进完整备份”：`ImageImportReviewDraftStore` 只在 Application/MainActivity/Settings 流使用，未注入 `FullBackupRepository` 或 `FullBackupRestoreCoordinator`；归档只写 `settings/app-settings.json` 与 `settings/subscription-drafts.jsonl`，前者模型仅含截图收录意愿和通知引导平台。因此图片逐日复核草稿不会跨设备迁移。
> - 截图自动收录卡的“开启并授权”与“授权自动删图”已改为同一行的绿色/橙色语义按钮；模拟器可访问层级为前者 `[228,543]-[383,588]`、后者 `[682,543]-[868,588]`。账本备份与恢复按钮为橙色，管理分类保持绿色。

> ## 2026-07-12 长图伪日期对账修复（优先）
>
> - 设备复现确认：11 月主长图的拉丁 OCR 将 `11月18日` 读为 `1118 B`。旧宽松日期规则把它拆为 `1月11日`，再被 11 月上下文纠正成伪造的 `2025-11-11 / ¥46.28`；原图实际底部并无 11-11 行，¥46.28 属于 11-18。
> - 修复：只有月日数字之间存在 OCR 可识别分隔符（`月`、`A` 或 `9`）时才接受宽松日期；无分隔的 `1118 B` 一律不猜测拆分。新增 `ImageTextExpenseParserTest.doesNotTreatCompactLatin1118AsNovemberEleventhDayTotal`，先失败后在 ASCII `C:` 镜像通过完整解析器测试类。
> - 中文工作区已编译并 `install -r` 到 `emulator-5554`；同图回放仍安全阻断确认导入，但复核页阻断 `8 → 7`，`2025-11-11` 消失，真实 `2025-11-12` 的 `¥68.15 / ¥19.95` 缺口正常保留。没有确认导入或写入账本。
> - 人工补录设备提交尚未完成：模拟器只有拉丁输入法，shell 注入中文商户会失败；字段保持为空、按钮禁用，未用英文商户替代原图事实。

> ## 2026-07-12 单图图片导入写入/删除闭环（优先）
>
> - `emulator-5554` 仅使用明确的合成测试图 `verification/ocr-diagnostics/nanfeng-image-import-confirmation-test.png`；画面内容为微信支付、支付成功、商户 `NF_TEST_IMPORT`、`CNY 1.23`、`2026-07-12 12:34`，不含真实交易或个人数据。
> - 先在 App 内“图片 OCR 诊断（不写账）”验证：流水 `13077 → 13077`、计入支出 `107948100 → 107948100` 分、截图证据 `3 → 3`，解析 `1` 条；随后从同一“记录来源 → 图片导入”路径得到 `1` 张成功、待确认 `1` 条、`¥1.23`，确认前导入/更新为 `0`。
> - 用户明确授权后，实际点击“确认导入”：报告显示写入/更新 `1` 条；流水显示 `13078` 条，顶部只出现 `商戶NF TEST IMPORT · 图片导入 · CNY · 07-12 12:34 · ¥1.23`。随后只对该可见卡片左滑并点击 App 内“删除”，流水恢复 `13077` 条、支出恢复 `¥1,079,481.00`，该商户文本不再存在。
> - 导入时创建的私有原图证据保留为未伪关联状态；本次授权只删除测试流水，未清除证据或设备文件。未操作 Find N5，未卸载、清数据或运行 `connectedDebugAndroidTest`。

> ## 2026-07-12 图片导入逐日复核补充验证（优先）
>
> - 中文工作区已再次执行 `:app:compileDebugKotlin :app:compileDebugUnitTestKotlin :app:assembleDebug --no-daemon` 成功，APK 仅以 `install -r` 覆盖安装到 `emulator-5554`；未卸载、清数据、`pm clear` 或运行 `connectedDebugAndroidTest`。
> - 在模拟器实际从“设置 → 记录来源 → 图片导入”选择过 11 月主长图，报告显示 `81/97` 条、`¥7,633.59/¥8,263.66`、差 `¥630.07`、导入/更新 `0`；确认按钮禁用，进入“逐日复核（未写入账本）”后可见 11-11 的 `¥46.28 → ¥0.00` 日差异、未决候选和原生复核说明输入。
> - 逐日日期条已从单行压缩改为横向滑动；12 月长图实测一次可完整显示 `12-13` 至 `12-16` 四个日期按钮，并继续显示候选、原图日汇总和禁用的采用/拒绝动作。该次 12 月回放为误选样本，仍安全阻断且导入/更新为 `0`，不能计作 11 月基线替代。
> - 新增的“原图人工补录”规则已在 ASCII `C:` 镜像的 `ImageImportReviewEngineTest` 通过：无原图说明保持阻断；完整事件和说明仅影响同一图片、同一日期。UI 已编译，尚未做填写并提交补录的设备验收，不能声称长图已完整导入。
> - Windows 画面捕获仍对 Emulator 返回 `SetIsBorderRequired failed (0x80004002)`；本次改用 Android 可访问层级做可见文本验证。系统文件选择器的自动搜索状态不稳定，连续两次未可靠进入目标搜索态后已停止重放，不把该外部 UI 问题误记为 OCR 失败。

> ## 2026-07-12 图片导入/诊断当前验证（优先）
>
> - 原中文工作区已执行 `:app:compileDebugKotlin :app:compileDebugUnitTestKotlin :app:assembleDebug --no-daemon` 成功（仅既有 SDK XML v4 警告）；Debug APK 以 `adb -s emulator-5554 install -r` 覆盖安装并启动，未卸载、清数据、`pm clear`、`-wipe-data` 或运行 `connectedDebugAndroidTest`。
> - Debug 诊断页已从 App 内设置入口实际进入并完成文件选择器单图回放；`OcrDiagnosticActivity` 保持 `exported=false`。逐日对账字段同时写入 app-private batch JSON 与诊断 UI，不是独立 OCR 分支。
> - 定向样本 `Screenshot_2026-05-20-19-26-41-63.jpg`（`2248×17309`）最终耗时 `42.455s`（此前同图约 `193s`）；`81` 条候选、`0` 张失败，仍被 3 组未决候选和 11 月对账差额 `¥630.07` 阻止确认导入。
> - 设备前后快照：流水 `13077 → 13077`、计入支出 `107948100 → 107948100` 分、截图证据 `0 → 0`、最新截图证据 `null` 未变化。Find N5 本轮未操作。
> - ASCII 镜像 `C:\nfg-ecs-task4-20260712` 已通过 `LongScreenshotOcrPolicyTest`、`ImageImportDailyReconciliationTest`、`OcrDiagnosticTraceFactoryTest`、`ImageCandidateArbitratorTest` 等定向 JVM 断言；这不是中文工作区 JVM runner 的通过结论。
> - 详见 `verification/ocr-diagnostics/failure-matrix-2026-07-12.md`。该样本尚未通过图片导入验收；不得为了通过对账而推算缺失金额或放宽判重。

> ## 2026-07-12 OCR 诊断回放边界（历史记录，已被上方更新覆盖）
>
> - **原中文工作区已确认**：执行 `:app:compileDebugUnitTestKotlin :app:compileDebugAndroidTestKotlin :app:assembleDebug --no-daemon` 成功（仅既有 SDK XML v4 警告）；Debug APK 已对 `emulator-5554` 使用 `install -r` 覆盖安装并启动。没有卸载、清数据、`pm clear`、`-wipe-data` 或 `connectedDebugAndroidTest`。
> - **模拟器 instrumentation 已确认**：直接执行 `OcrDiagnosticRunnerInstrumentedTest` 为 `OK (2 tests)`，涵盖一张真实长账单的分段 OCR Trace 与一张支付成功位图的零写入截图裁决。这不是 43 张真实样本的诊断页回放，也不是图片解析成熟度结论。
> - **零写入只读核对**：该直接 instrumentation 前后，流水 `13077`、计入支出 `107948100` 分、截图证据 `0`、最新截图证据 ID `-1` 均未变化。43 份原始输入经 SHA 校验后仅复制到唯一临时目录和模拟器 Download；没有确认导入、没有生成诊断私有 JSON。
> - **当前阻塞**：Debug `OcrDiagnosticActivity` 按设计 `exported=false`，从 shell 启动被 `SecurityException` 拒绝；Windows 自动化读取模拟器窗口又报 `SetIsBorderRequired failed: 不支持此接口 (0x80004002)`。按安全流程未对不可观测窗口注入 UI 操作，所以设置页/SAF 选图、43 样本 Trace、Trace JSON 导出和诊断页自身快照尚未验证。不可把这个阻塞误写为 OCR/解析失败或通过。
> - **Find N5**：`3B157F009E800000` 本轮未连接，未安装、未回放、未读取或更改真实账本。待设备实际连接且可从设置页可视操作时，只做一张长图和一张交易图的诊断页零写入回放；验收必须由页面前后快照与私有 JSON 同时证明。
> - 详细逐样本矩阵见 `verification/ocr-diagnostics/failure-matrix-2026-07-12.md`；Phase 2 首先补诊断 UI 的可回归启动/选择契约，**不是**据此放宽 OCR 规则或去重窗口。

> ## 2026-07-12 完整备份/恢复验证边界（优先）
>
> - **原中文工作区已确认**：Task 1–11 的 `:app:compileDebugUnitTestKotlin` / `:app:compileDebugKotlin`、`:app:assembleDebug` 多次成功；Task 11 还成功执行 `:app:compileDebugAndroidTestKotlin`。这只证明编译/打包，不证明设备恢复。
> - **同源码物理 C: ASCII 镜像已确认**：完整归档/AES、备份仓库、恢复协调器、legacy 分流、恢复页面文件流和证据清理目标 JVM 套件通过，代表性最终计数为 32/32、43/43、12/12、53/53、13/13、33/33。不得改写成原中文路径 JVM 成功。
> - **未确认**：`connectedDebugAndroidTest` 未运行；完整备份创建、AES 密码输入、Replace/MERGE 恢复、内部回滚、系统文件选择器、权限重新授权和真实证据清理均未在模拟器或 Find N5 执行。Task 11 Android Room instrumentation 仅编译，未执行。
> - 中文路径直接运行 JVM runner 仍全局 `ClassNotFoundException` 初始化失败；它不是本轮业务断言失败，也不能计为测试通过。若需补 JVM 执行，请同步源码到新的物理 ASCII 目录并记录目录、命令和 XML 结果。
> - 不要为了补验证对真实账本跑 Replace、清理或 `connectedDebugAndroidTest`；这类操作需要专用测试数据/设备与明确授权。


> ## 2026-07-12 跨日刷新与定期扣款复制（优先）
>
> - 根工作区执行 `:app:compileDebugUnitTestKotlin :app:assembleDebug --no-daemon` 成功。
> - 物理 ASCII 镜像 `C:\nfg-expensecapture-jvm-20260712` 实际执行 `:app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.viewmodel.CapturePanelUiStateTest --no-daemon` 成功；其中包含“数据库不发新数据、仅日期跨日时今天消费归零”的回归。
> - `emulator-5554` 覆盖安装后，定期扣款编辑器仅存在 `MainActivity` 窗口，不再创建承载输入框的 `ModalBottomSheet` 应用面板。输入 `AI-Test` 后长按，屏幕实际显示 Translate / Cut / Copy / Paste；日志未再出现 `TextView does not support text selection`。测试文字随后已清空，未保存计划或流水。
> - 同一 APK 已覆盖安装到 Find N5 `3B157F009E800000` 并启动；未卸载、清数据或运行 instrumentation。

> ## 2026-07-11 当前验证口径（优先）
>
> 当前实际工作区为 `C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem`，直接在 `C:` 构建；不要创建或使用 `Y:` 映射盘。Java 使用 Android Studio JBR，Android SDK 使用用户目录 SDK：
>
> ```powershell
> $env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
> $env:ANDROID_HOME='C:\Users\Administrator\AppData\Local\Android\Sdk'
> $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
> .\gradlew.bat :app:compileDebugUnitTestKotlin :app:assembleDebug --no-daemon
> ```
>
> 2026-07-11 上述编译和 `:app:assembleDebug` 已成功。当前中文路径下运行 `:app:testDebugUnitTest` 会在测试初始化阶段出现 `ClassNotFoundException`；这是未解决的 runner 环境问题，不能把它写成测试通过，也不能把它误归为截图用例断言失败。
>
> 订阅草稿/复制规则/保存结果的本轮 JVM 回归使用同一源码的物理 ASCII 镜像 `C:\nfg-expensecapture-jvm` 完成；原工作区只执行编译与 APK 构建。APK 已以 `adb -s emulator-5554 install -r` 覆盖安装并启动，实测未保存订阅草稿退出后能恢复、非空字段出现可靠“复制”入口。为避免向用户的模拟器账本写入虚构流水，本轮未在设备保存测试订阅；Find N5 未在本轮操作。
>
> 后续定期扣款表单统一改为原生系统复制，不再显示“复制”入口；新版本已在 `emulator-5554` 和 Find N5 覆盖安装。模拟器实测灰底白卡、分类下拉、原生可选输入和固定底部保存区；Find N5 完成 Room 12→13 迁移，并确认原有会员计划保留且无 AndroidRuntime 崩溃。仍未创建虚构流水。
>
> 文档冲突标记：本文后续较早段落中关于临时 `X:`、完整 JVM/instrumentation 成功数和模拟器的记录均是历史验证，不是当前截图自动收录改动的验证结论；下一轮以本段和 `docs/dev-handoff.md` 的“最新验证”作为当前口径。
>
> Find N5 安装唯一命令：
>
> ```powershell
> & 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' -s 3B157F009E800000 install -r app\build\outputs\apk\nanfeng\南枫记-v0.1.0-debug.apk
> & 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' -s 3B157F009E800000 shell am start -n com.nanzhufeng.expensecapture/.MainActivity
> ```
>
> 禁止卸载、清数据、`pm clear`、`-wipe-data`，也不要默认跑 `connectedDebugAndroidTest`。需做设备回归时只使用真实新截图或明确的模拟通知；不要为验证要求用户真实消费。

更新时间：2026-07-11

## 1. 项目路径

```text
C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem
```

## 2. 当前构建状态

项目已经包含 Gradle Wrapper：

```text
gradlew
gradlew.bat
gradle/wrapper/gradle-wrapper.jar
gradle/wrapper/gradle-wrapper.properties
```

旧文档中“没有 Gradle Wrapper”的描述已过期。

## 3. 推荐命令

PowerShell：

```powershell
cd C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat :app:compileDebugKotlin :app:compileDebugUnitTestKotlin :app:compileDebugAndroidTestKotlin
.\gradlew.bat :app:assembleDebug
```

中文路径使用临时 `subst X:` 时，从 `X:\` 作为工作目录运行 Wrapper，避免混用映射盘和原路径导致 Kotlin 增量缓存根目录冲突。当前 KSP 2.0.20-1.0.25 在本工作区传入 `-Pksp.incremental=false` 会触发 `cleanFilenames` 内部错误，因此本轮使用 `--no-daemon` 且不传该参数；不要据此把问题误记为业务测试失败。

`assembleDebug` 完成后，供安装和交付的 APK 固定生成在：

```text
app\build\outputs\apk\nanfeng\南枫记-v0.1.0-debug.apk
```

需要把新版放到模拟器时，只使用覆盖安装：

```powershell
.\gradlew.bat :app:assembleDebug
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' install -r app\build\outputs\apk\nanfeng\南枫记-v0.1.0-debug.apk
```

说明：不要把 `connectedDebugAndroidTest` 当成默认验证命令。设备测试链路可能卸载或重装目标包；除非用户明确接受本轮风险，否则不运行。任何情况下都不要手动卸载 App、执行 `pm clear` 或重置应用数据。

模拟器固定规则：

- 默认使用带桌面窗口的可视 `ExpenseCapture_API35`，不得默认加 `-no-window`。
- 安装、启动和直接 instrumentation 测试都在这台可视模拟器中完成。
- Debug APK 生成成功后自动覆盖安装并启动 `com.nanzhufeng.expensecapture/.MainActivity`。
- 测试暂时占用目标进程时，测试结束后必须重新打开 App。
- 重启模拟器不等于重置；禁止 `-wipe-data`、卸载包或清理应用数据。

如果需要 adb，系统 PATH 可能找不到，使用绝对路径：

```powershell
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' devices
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' shell pm list packages | Select-String 'com.nanzhufeng.expensecapture'
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' shell am start -n com.nanzhufeng.expensecapture/.MainActivity
```

## 4. 最近验证结果

当前交接前最近一次验证：

- `.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest`
  - 构建成功。
- 主 APK 与测试 APK 均通过 `adb install -r` 覆盖安装成功。
- 直接 instrumentation 关键回归：6 项通过。
  - 2025-11 整月：97 条、¥8,263.66。
  - 2026-06 整月：100 条、¥17,483.03。
  - 2026-06-07 `Codex` 会员 ¥677.00/11:21 独立明细。
  - 通知消费、通知非消费、基金扣款样本。
- `ImageImportInstrumentedTest`：2026-07-10 在可视模拟器完整运行，62/62 通过。
- 本轮便携账本、历史分类、个人学习与迁移聚焦直接 instrumentation：33 项通过。
- 最新 CSV/XLSX 备注证据优先直接 instrumentation：32 项通过；其中“食品酒水/早午晚餐 + 电源适配器”在 CSV 与 XLSX 均归入购物消费 > 数码硬件。
- 历史随手记精确分类映射与 CSV/XLSX 回导直接 instrumentation：22 项通过；真相层只读审计覆盖 12,501/12,988 笔支出（96.25%），其余歧义组合保留其他消费。
- 设备：
  - `emulator-5554`
- 包名：
  - `com.nanzhufeng.expensecapture`
- 启动：
  - `com.nanzhufeng.expensecapture/.MainActivity` 成功。
- 当前模拟器窗口：
  - `Android Emulator - ExpenseCapture_API35:5554`，App 已重新打开并置前。

## 5. 真相层导入审计与最终设备回归

真相层 CSV 只允许通过显式参数读取，审计脚本只输出数量、日期、金额和历史分类组合等聚合值，不会复制原始行，也不会向源目录写入任何文件：

```powershell
& .\verification\ledger_import_audit.ps1 -TruthCsv 'D:\CodexProjects\随手记消费档案\02_结构化主库_真相层\个人消费总流水_随手记合并版_修正版.csv'
```

最终设备回归必须使用直接 instrumentation。不得运行 `connectedDebugAndroidTest`，不得使用 `uninstall`、`pm clear` 或 `-wipe-data`。测试 APK 的覆盖安装可能临时替换测试包；结束后必须覆盖安装当前 Debug APK 并重新打开 App：

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' install -r app\build\outputs\apk\nanfeng\南枫记-v0.1.0-debug.apk
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' install -r app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' shell am instrument -w -r -e class 'com.nanzhufeng.expensecapture.data.importexport.PortableLedgerFormatInstrumentedTest,com.nanzhufeng.expensecapture.data.importexport.PortableLedgerRoundTripInstrumentedTest,com.nanzhufeng.expensecapture.domain.model.LegacySuishoujiCategoryMapperInstrumentedTest,com.nanzhufeng.expensecapture.domain.model.CategoryCatalogInstrumentedTest,com.nanzhufeng.expensecapture.data.db.ExpenseDatabaseMigrationInstrumentedTest,com.nanzhufeng.expensecapture.data.db.MerchantProfileMigrationInstrumentedTest,com.nanzhufeng.expensecapture.data.repository.ExpenseRepositoryPersonalLearningInstrumentedTest#twoConsistentCorrectionsOverrideLaterAutomaticFoodCategory,com.nanzhufeng.expensecapture.data.repository.ExpenseRepositoryPersonalLearningInstrumentedTest#portableCsvAndXlsxRowsKeepImportedCategories' com.nanzhufeng.expensecapture.test/androidx.test.runner.AndroidJUnitRunner
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' install -r app\build\outputs\apk\nanfeng\南枫记-v0.1.0-debug.apk
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' shell am start -n com.nanzhufeng.expensecapture/.MainActivity
```

图片导入完整回归使用同一套覆盖安装步骤，只替换为以下直接 instrumentation 类；执行后以实际输出更新通过数：

```powershell
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' shell am instrument -w -r -e class 'com.nanzhufeng.expensecapture.data.importexport.ImageImportInstrumentedTest' com.nanzhufeng.expensecapture.test/androidx.test.runner.AndroidJUnitRunner
```

设备运行规则：保持 `Android Emulator - ExpenseCapture_API35:5554` 图形窗口和 App 可见；模拟器启动器的 stdout/stderr 日志窗口必须隐藏，不得以可见黑色终端代替图形模拟器。

## 6. OPPO 实机检查重点

不要要求用户为测试反复真实消费。优先使用模拟通知、样本文本、导入样本和自动化测试。

实机只检查：

1. APK 能安装和启动。
2. 通知读取权限入口能打开。
3. 开启权限后返回设置页，状态能及时刷新。
4. 常见平台通知是否能被系统转发给 App。
5. 后台清理后通知监听是否仍稳定。
6. 快捷磁贴、小组件能否打开 App。

记录真实通知样本到：

```text
docs/validation-notification-samples.md
```

## 7. 2026-07-11 来源接入实机记录

- 使用 `adb -s 3B157F009E800000 install -r app/build/outputs/apk/nanfeng/南枫记-v0.1.0-debug.apk` 覆盖安装成功，随后启动 `com.nanzhufeng.expensecapture/.MainActivity`；没有卸载、清数据或运行 instrumentation。
- Find N5 展开内屏：设置 → 记录来源显示微信、支付宝、京东商城、京东金融/白条、美团、中国银行六个平台；包可见性修复后均不再误报“未安装”。
- 实际点击支付宝和中国银行的“打开通知设置”，均进入对应 ColorOS 应用通知页，页面“允许通知”为开启；返回南枫记后卡片变为“已接入 · 待首条验证”。
- 本轮未生成真实交易通知，也未验证“已验证”升级；该状态只能由通知证据入库触发，不能写为已通过。

## 8. 2026-07-11 记录来源布局与入口实机记录

- 主工作区执行 `:app:testDebugUnitTest :app:assembleDebug --no-daemon` 并成功；随后使用 `adb -s 3B157F009E800000 install -r` 覆盖安装 Debug APK 并启动 `MainActivity`。没有卸载、清数据或运行 instrumentation。
- Find N5 展开内屏（约 509dp）中，设置 → 记录来源的微信、支付宝、京东商城、京东金融/白条、美团、中国银行为两列等宽卡片；说明和“打开通知设置”按钮均完整可见。
- “其他记录方式”保持通知区之外的单列分组。表格导入（CSV/XLSX 聚合）、图片导入和手动记账均显示记录数及最近时间；表格和图片入口均实际打开 ColorOS 文件选取器，手动记账实际打开既有金额、分类、平台、日期和备注表单。验证中未选取文件，也未保存账目。
- JVM `UiLayoutMetricsTest.sourceSettingsColumns_useTwoColumnsAtExpandedThreshold` 锁定 439dp 为单列、440dp 和 509dp 为两列；外屏未在本轮重新折叠实测，不应写为完成外屏视觉审计。

## 9. 2026-07-11 记录导出与展开内屏底栏实机记录

- 主工作区以 `--rerun-tasks` 运行 `:app:testDebugUnitTest :app:assembleDebug --no-daemon` 成功，随后通过 `adb -s 3B157F009E800000 install -r` 覆盖安装并将 `MainActivity` 恢复前台；没有卸载、清数据或运行 instrumentation。
- Find N5 展开内屏：设置中的记录来源与记录导出为两张并排、同为 152dp 最小高度的入口卡，点击记录导出后，范围（全部/本月/今年/自定义）与 CSV/XLSX/图片按钮在两卡下方全宽显示。首页、流水、图表和设置底栏标签均较屏幕边缘向内收且使用相同占位宽度；选中状态只改变视觉样式，中央 `+` 未移动。
- Find N5 外屏：通过 `cmd device_state state 0` 临时切换到 CLOSED（1140x2616）检查，记录导出卡紧接记录来源卡下方，展开面板完整；底栏保留原有边距与选中范围。检查后已用 `cmd device_state state 3` 恢复 OPENED。
- CSV 导出点击进入 ColorOS 系统保存流程，但系统隐私保护要求指纹或密码。验证时选择取消，不输入凭据、不绕过验证、不创建文件；因此 XLSX 和图片导出保存页未在本轮实际完成。导出回调与格式按钮仍由 JVM 构建和界面 XML 共同核对，后续可在设备解锁后补充真实保存验证。
- 底栏稳定性补验：在展开内屏依次点击首页、流水、图表、设置，四个标签的 UI 边界在每次切换后保持一致；首页 `[147,2272][401,2405]`、流水 `[596,2272][850,2405]`、图表 `[1399,2272][1653,2405]`、设置 `[1847,2272][2101,2405]`。选中状态仅改变底色、文字颜色和字重。

## 10. 2026-07-11 模拟器：定期扣款与灰底视觉

- 在 `emulator-5554` 运行 `:app:compileDebugUnitTestKotlin :app:compileDebugAndroidTestKotlin :app:assembleDebug --no-daemon` 后，用 `adb install -r` 覆盖安装并启动 `MainActivity`；没有卸载、清数据或运行 instrumentation。
- 已实际检查灰色页面底、首页/设置的低透明图标水印、设置中的“定期扣款”和“旧版便携账本（含订阅计划）”、定期扣款空状态及新建表单。表单只打开未保存，故没有污染已有流水。
- `:app:testDebugUnitTest --tests PortableSubscriptionArchiveTest` 在测试初始化阶段报 `ClassNotFoundException`；没有执行到断言。当前中文路径的 JVM runner 问题仍需独立修复，不能将它记为功能测试失败或测试通过。

## 11. 2026-07-11 JVM runner：物理 ASCII 镜像验证

- 原工作区中的测试类已编译，但 Gradle Test Executor 会把 `C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem` 里的中文路径编码成乱码，导致 `ClassNotFoundException`。英文 Junction 无效，因为 Gradle 会解析回真实路径。
- 将同一源码（排除 `.git`、`.gradle`、`build` 与 `verification`）物理复制到 `C:\nfg-expensecapture-jvm` 后，执行 `:app:testDebugUnitTest --no-daemon`：39 个套件、166 个测试、0 failures、0 errors、0 skipped。说明断言和本次订阅/截图修复都已实际执行。
- 该镜像仅为验证用，完成后应删除；正常 APK 仍必须从原工作区构建并以 `adb install -r` 覆盖安装。

## 12. 2026-07-11 模拟器：图表入口复现检查

- 用户报告模拟器点击图表后退出。重新对 `emulator-5554` 覆盖安装最新 Debug APK 后，从首页实际进入图表，展示 13,077 条流水的饼图与分类明细正常；首页与图表连续往返 8 次，应用进程持续存在，AndroidRuntime 缓冲区没有新的崩溃记录。
- 本次没有取得旧崩溃堆栈，因此不能将其归因到某一段图表代码；当前结论仅是最新 APK 上该路径未复现。若再次出现，应先保留应用前台并读取 AndroidRuntime，再修改实现。
