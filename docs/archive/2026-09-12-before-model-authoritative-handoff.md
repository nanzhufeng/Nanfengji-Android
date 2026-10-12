<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

# 当前交接：南枫记

## 2026-09-11 v1.0.5 已发布

- GitHub PR #15 已合入 `main`：`49d7b2a48854d2e46e85e4585c1fddca49c29c4d`；`v1.0.5` 标签指向同一提交，Release 已正式发布（仓库仍为私有）。
- 发布页：<https://github.com/nanzhufeng/Nanfengji-Android/releases/tag/v1.0.5>。APK 与校验文件从 `/Users/nanzhufeng/GitHub/Nanfengji-Android/` 英文短路径上传，GitHub 远端摘要与下载回验 SHA-256 均一致；APK 为 `119048022` 字节。

- 发布版本为 `1.0.5 / 7`；本轮只递增版本元数据、更新 README 实机预览及过期的千问色板测试断言，功能代码沿用上一已覆盖验收版本。
- 定向 JVM 回归 23 项通过，Release 构建通过。未重跑完整回归或外部真实模型调用。
- APK SHA-256：`6a0853e08a14c6d62c58de01640eb6c684969c70c3a291a5c10294a43d6f7af0`。Release 构建不可调试，沿用 Android Debug 证书 `0f89bc92…e12fdf3`；不能称为独立正式签名。
- 本次仅发布 GitHub；手机仍为上一已验收 `1.0.4 / 6`，不重复覆盖安装。智谱仍需用户在软件内保存该服务 API Key 并启用。

## 2026-09-11 智谱 GLM-5.3 双模型与三段自动兜底（代码/定向 JVM/Release/OPPO 覆盖已验证）

- **模型目录：** 原“千问”服务槽位的用户可见名称、固定端点和预设已迁移为“智谱”；可选 `GLM-5.3 Flash`（快速、多模态截图理解）与 `GLM-5.3`（复杂分类／修正学习）。模型名、GLM-5.3 系列和 Flash 的多模态属性按 Z.ai 官方模型页核验。
- **安全迁移：** 千问 API Key 的加密密文仍留在本机，但被明确标记为旧服务凭据，绝不发送给智谱；智谱开关默认关闭，须保存智谱 API Key 后方可参与外发。此举避免跨服务商误用或泄露 Key。
- **路由：** 自动模式固定串行：`DeepSeek V4.1 Flash → 智谱 GLM-5.3 Flash → OpenRouter GPT-5.6 Terra`。前一项不可用、超时或请求失败时才进入下一项；成功响应即停止，避免同一批脱敏样本重复外发。`GLM-5.3` 保留为智谱页的手动高能力选项，不改变自动顺序。
- **自动验证：** 模型目录、路由、费用与用量、模型设置 UI、修正学习定向 JVM 用例通过；其中新增回退用例确认前两项失败后严格按 DeepSeek → 智谱 → OpenRouter 依次尝试，审计记录为 `FAILURE`、`FAILURE`、`SUCCESS`。`:app:assembleRelease -x :app:verifyReleaseSigningIdentity` 通过。未以真实 Key 调用外部服务。
- **OPPO 覆盖：** 同签名 `pm install -r --user 0` 成功。候选与设备 `base.apk` SHA-256 均为 `3073ade8bdcffe76141ea62beb5924848ee4cacbe01ea87a9faf72c342de2a54`；`firstInstallTime=2026-07-09 00:49:35`、`ceDataInode=1663076`、`deDataInode=1153036` 均未变，未卸载、未清数据、未运行仪器测试。实机已查看智谱页，确认两项模型均可见、旧千问 Key 未显示。

## 2026-09-11 本地修正规则不再等待网络（代码/定向 JVM/Release/OPPO 实机结果已验证）

- **根因与修复：** 本地“两条同商户 + 同目标分类”的归纳任务被错误附加了 `NetworkType.CONNECTED`，因此即使无需模型、两条证据也齐全，系统未判定联网时 Worker 根本不会执行。现已移除初始本地学习任务的网络约束；只有生成本地规则之后、仍有待交给模型兜底的队列才使用联网续跑。
- **规则口径：** 同一归一化商户与同一目标分类达到两条，立即生成个人本地规则；商品备注只用于提取商户身份和后续更窄命中，不要求两笔商品文字完全相同，也不要求原分类一致。
- **实机结果：** OPPO 的 `闪购星马快送超市(相城店)` 与 `闪购星马块送超市(相城店)` 两条不同商品备注、不同原分类、相同目标“饮食消费/零食水果”的修正，现均在“费用与用量 → 修正学习记录”显示“规则已生成”。Worker 日志记录本轮 `LedgerLearningWorker` 已成功执行，并已完成实机截图核验。
- **自动验证：** `:app:testDebugUnitTest --tests LedgerLearningCoordinatorTest --tests ScreenshotAiModelPresetsTest --tests ScreenshotAiProviderRoutingTest --tests NanfengAiSettingsPresentationContractTest` 通过；`:app:assembleRelease -x :app:verifyReleaseSigningIdentity` 通过。未执行仪器测试。
- **OPPO 覆盖：** 同签名 `pm install -r --user 0` 成功。候选与设备 `base.apk` SHA-256 均为 `3b0cd2cfd4a518d459bf5c4b7b704fa57d79b03f730f2b2217ca21e385b3bf95`；`firstInstallTime=2026-07-09 00:49:35`、`ceDataInode=1663076`、`deDataInode=1153036` 均未变，未卸载、未清数据、未运行仪器测试。

## 2026-09-11 修正学习记录信息层级收敛（代码/定向 JVM/Release/OPPO 覆盖已验证）

- **展示：** “修正学习记录（本地）”每条改为“学习结果／时间 → 商品：脱敏备注语义 → 分类：原分类 → 修正后分类”。商品语义直接来自已有的 `safeProductSemantic`，因此能看出这次学习针对什么商品，不展示原始敏感文本。
- **去重：** 去除状态标题与 `statusReason` 中“样本已保留”的重复说明；`RETAINED_FOR_MORE_EVIDENCE` 仅显示“未形成规则”。分类前后完全相同的历史回填事件不再占用“修正学习记录”，但数据库审计和本地记忆均未删除、未改写。
- **顶部切换条：** 模型设置与费用／用量的白色胶囊外层内边距统一由 `3dp` 压为 `2dp`，外层仅比橙色选中胶囊多 `4dp`，不再显得厚重；文字高度、圆角、点击范围和切换逻辑不变。
- **自动验证：** 先新增商品展示／去重／历史未变分类过滤契约并确认其在实现前编译失败；实现后 `:app:testDebugUnitTest --tests CorrectionLearningRecordPresentationTest --tests NanfengAiSettingsPresentationContractTest` 通过（8 tests, 0 failures）。`:app:assembleRelease -x :app:verifyReleaseSigningIdentity` 产出候选包；未运行仪器测试。
- **OPPO 覆盖：** 候选与现装包均为 `com.nanzhufeng.expensecapture 1.0.4 / 6`，候选未声明 `debuggable`，签名证书 SHA-256 均为 `0f89bc92…e12fdf3`。使用 `pm install -r --user 0` 同签名覆盖；候选与安装后实际 `base.apk` SHA-256 均为 `e5f62c27a268a0d6935153fa4aa3ec9bfc8b3671ac9abd13d390788a8b593416`。覆盖前后 `firstInstallTime=2026-07-09 00:49:35`、`ceDataInode=1663076`、`deDataInode=1153036` 不变，已显式启动且 `stopped=false`；未清数据、未运行仪器测试。尚待南烛枫在设备实看列表密度与长商品备注截断效果。

## 2026-09-10 闪购超市、自我学习与模型兜底入账恢复（代码/定向 JVM/Release/OPPO 覆盖已验证）

- **裁决标准：** 不再把商品 OCR、平台与模型字段交叉叠加为超市截图的入账门槛。缺少更具体分类事实时，商户名称含“超市”这一条即归入“食品消费／零食水果”；已有同商户个人历史时，一条历史选择即可采用。只有明确商品语义彼此冲突时仍进入待核对，避免把已知矛盾静默写错。
- **同商户归一：** “闪购”被视为履约入口而非商户身份，`闪购星马快送超市（相城店）` 会归一为 `星马快送超市`，从而可以命中既有个人学习记录。
- **学习与模型链：** 首轮虽缺分类、但已裁决出商户/金额时，待核对草稿仅作为学习查询探针，继续查同商户个人记忆及已启用的 AI 学习规则；命中后回到唯一裁决核心并直接入账，探针绝不直接写库。未命中时，已配置模型的整页结构化结果也回到该核心参与补齐；仅模型不可用、关键字段仍缺失、明确分类冲突或流水去重不唯一时才保留人工核对。
- **人工处理：** 原始草稿缺分类但预填能推导分类时，现在强制打开可编辑表单，并将预填结果显示/提交；完整草稿也提供“编辑这笔记录”。可直接修改商户、金额、一级/二级分类和备注，不再只有确认／稍后／不录入三种终结动作。
- **自动验证：** 新增“首轮缺分类仍命中学习规则并直接入账”的红绿用例；`:app:testDebugUnitTest` 的截图裁决、模型兜底策略、截图写入学习规则、超市兜底、个人历史、冲突保留、商户归一、预填/确认与人工核对定向用例通过；`:app:assembleRelease -x :app:verifyReleaseSigningIdentity` 通过。未运行仪器测试。
- **OPPO 覆盖：** 候选与现装包均为 `com.nanzhufeng.expensecapture 1.0.4 / 6`，`DEBUGGABLE=false`，证书 SHA-256 均为 `0f89bc92…e12fdf3`。使用 `pm install -r --user 0` 同签名覆盖；候选与安装后实际 `base.apk` SHA-256 均为 `60ba07700e78578888679b1d7d89ae565eb717692e809eba117ff780a8b4c196`。覆盖前后 `firstInstallTime=2026-07-09 00:49:35` 不变，应用已显式启动；未清数据、未运行仪器测试。尚待南烛枫用一张新的正常截图确认真实模型/学习/入账端到端行为。

## 2026-09-09 截图终态自动删图恢复（代码/定向 JVM/Release/OPPO 覆盖已验证）

- **根因与恢复：** `MainActivity` 把设置固定传为关闭，自动处理又固定 `hasAllFilesAccess=false`，而后置删除依赖已被移除的 `MANAGE_EXTERNAL_STORAGE`，因此截图永远不会删。现已恢复真实持久化开关和 Android“管理所有文件”授权入口；升级用户缺少旧字段时默认恢复开启，但界面会如实显示“待授权”。
- **删除边界：** 仅自动截图、私有证据可重新打开、终态提示确已挂载且裁决为“成功入账”或“确认重复”时才删除；待核对、识别失败、普通截图、提示未挂载、未授权或用户关闭时保留原图。手动选择的图片与既有历史图片不进入本轮自动删图范围。
- **自动验证：** 先以新增 `autoDeleteEnabled` 门禁测试得到编译失败，再补实现；` :app:testDebugUnitTest --tests ScreenshotCaptureStoragePolicyTest --tests ScreenshotCaptureReliabilityTest --tests ScreenshotBackgroundLifecycleContractTest --tests ScreenshotPrivateEvidenceFlowTest` 通过。完整 `:app:testDebugUnitTest :app:assembleRelease -x :app:verifyReleaseSigningIdentity` 通过（Release lint 通过）。未执行仪器测试。
- **OPPO 覆盖：** 使用 `pm install -r --user 0` 同签名保数据覆盖；候选与设备回读 `base.apk` 均为 SHA-256 `12165ffb17c0a8dc3209878cac912cd87552b71c21990daf139e01d90baf3439`，版本 `1.0.4 / 6`、证书 `0f89bc92…fdf3`。覆盖前后 `firstInstallTime=2026-07-09 00:49:35`、`ceDataInode=1663076`、`deDataInode=1153036` 不变，已显式启动且 `stopped=false`；设备临时 APK 已删除。当前系统“管理所有文件”仍为 `default`（未授权），因此尚待南烛枫在“授权与导入 → 自动删图”授权后，用一张新的成功或重复截图确认真实删除回读。

## 2026-09-02 中国银行交易明细截图录入（代码/定向 JVM/Release/OPPO 覆盖已验证）

- **实现：** 已识别中国银行“明细”页的结构化字段：只采纳“支出金额”，忽略“交易后余额”；从“对方账户／名称账号”提取付款对象并去除末尾掩码账号；交易时间保持到秒。截图裁决同步标记为“银行卡”来源。
- **安全边界：** 银行页没有商品或服务明细时不猜测消费类别，按既有行为带入金额、商户、时间和来源后进入人工核对，不会把余额写入账本。
- **自动验证：** `:app:testDebugUnitTest --tests ImageTextExpenseParserTest --tests ScreenshotOrderPageEvidenceTest --tests ScreenshotPlatformEvidenceClassifierTest` 通过（68 tests, 0 failures）；`:app:assembleRelease -x :app:verifyReleaseSigningIdentity` 通过。未执行仪器测试。
- **OPPO 覆盖：** 候选与现装包均为 `com.nanzhufeng.expensecapture 1.0.4 / 6`、`DEBUGGABLE=false`，且签名证书 SHA-256 均为 `0f89bc92…fdf3`。使用 `pm install -r --user 0` 同签名覆盖；候选和安装后回读的 `base.apk` SHA-256 均为 `f14daf2b6f18d3b92b087f272e1c44a6b06e0c120345315524a0526c85d13cb4`。覆盖前后 `firstInstallTime=2026-07-09 00:49:35`、`ceDataInode=1663076`、`deDataInode=1153036` 不变，`stopped=false`。设备及本机临时 APK 已清理；尚待南烛枫以真实中国银行截图确认界面端的预填与人工分类核对。

## 2026-08-29 费用与用量增加逐条及累计金额估算（代码/定向 JVM/Release Kotlin/OPPO 覆盖已验证）

- **实现：** “AI 调用记录”保留服务商返回的真实金额，并新增与南枫 AI 同口径的版本化本地 Token 价目表兜底。服务商没有返回实际金额、且调用记录同时具备输入／输出 Token 时，每条记录显示“金额估算：≈ $… USD”，顶部“本机累计”同步显示所有此类调用的估算总额。真实金额与估算金额始终分开，不跨币种混加。按南烛枫后续要求，已删除“尚无可用费用数据”和“本地修正与真实模型调用分开记录；未外发不会伪装成调用。”两段提示文案。
- **覆盖范围：** 当前价目表仅覆盖南枫记可选模型中已有南枫 AI 价目依据的 `openai/gpt-5.6-terra`、`deepseek-v4-pro`、`qwen3.7-plus`。无 Token 或无已登记价目的历史调用保持无金额，不伪造估算；例如旧 `qwen3.7-max` 仍只在服务商返回实际金额时显示金额。
- **调用审计：** 修正学习新调用现将服务端返回的 Token／费用元数据写入既有 `ai_usage_records`，因此后续同样可逐条估算；未保存提示词、响应正文或 API Key，旧历史记录不迁移、不修改。
- **人民币显示：** 费用页的服务商实际金额与本地 Token 估算现均只显示人民币。CNY 原额直接使用；USD 统一按 `1 USD = ¥6.72494`（2026-08-29 本地显示汇率版本）折算后再做累计，原币种审计字段不被改写。未知币种仍不伪造折算金额。
- **自动验证：** `:app:testDebugUnitTest --tests ScreenshotAiCostEstimatorTest --tests NanfengAiSettingsPresentationContractTest --tests LedgerLearningCoordinatorTest` 通过；`:app:compileReleaseKotlin` 与 `:app:assembleRelease -x :app:verifyReleaseSigningIdentity` 通过。未执行仪器测试。
- **OPPO 覆盖：** 候选和已装包均为 `com.nanzhufeng.expensecapture 1.0.4 / 6`、`DEBUGGABLE=false`，证书 SHA-256 均为 `0f89bc92…fdf3`；使用 `pm install -r --user 0` 覆盖。最终候选与设备实际 `base.apk` SHA-256 均为 `b9e5425b25d427cdbb619244d535cef355f17ef73c9427d424ae4d37b223ce21`，大小 `119,015,226` bytes。覆盖前后 `firstInstallTime=2026-07-09 00:49:35`、`ceDataInode=1663076`、`deDataInode=1153036` 不变，`stopped=false`；不把南枫记前台状态作为本次已验证事实。设备临时 APK 已删除。尚待南烛枫在“费用与用量”实看逐条／累计人民币金额估算与两段提示文案均已消失。

## 2026-08-27 最终回归与本地 checkpoint（未再次安装）

- **范围：** 本 checkpoint 收口本轮 AI 服务二级页/分段记录、两条一致修正的本地窄规则、编辑分类保存即时状态、窗口订阅稳定性、图标随字号缩放及相应契约。已完成的历史模块不重新声明或重测。
- **最终回归：** `env JAVA_HOME='/Applications/Android Studio.app/Contents/jbr/Contents/Home' ./gradlew :app:testDebugUnitTest :app:assembleRelease -x :app:verifyReleaseSigningIdentity` 通过；JVM `1,237` 完成、`0` 失败、`1` 跳过，Release lint 通过。此前 4 项全局契约失败已修正为当前 `ExpenseCaptureTheme(..., fontSize = selectedFontSize)` 签名，并将 AI 橙色迁入共享 `SuishoujiColors`，避免页面结构色旁路。
- **产物边界：** 最终候选为 `app/build/outputs/apk/release/app-release.apk`，`1.0.4 / 6`、`118,998,842` 字节、SHA-256 `47f33370f72fb1c0950fbdf2f8d760978ad81bd8b5f2fa134733c591f8f462ac`、证书 `0f89bc92…e12fdf3`、`DEBUGGABLE=false`。本轮仅构建与校验，未再次安装；OPPO 当前仍是上一已回读候选 `e42449d5443d63888152ba1886147951183f298864cc2d565f7656f310d01064`，其 `firstInstallTime=2026-07-09 00:49:35` 与数据目录保持不变。
- **正式沉淀：** 已增量更新 `docs/app-development-experience-audit.md`、`docs/context.md` 和 `docs/decision-log.md`；只记录本轮已验证事实与待验风险，未写入密钥、账号或真账本数据。


## 历史归档

本文件只保留当前任务与最近有效证据。完整历史已原样保存在 [历史交接归档](CURRENT_HANDOFF_HISTORY_THROUGH_20260901.md)；仅在追溯旧决策或旧证据时按关键词读取，不作为当前状态全文加载。

归档 SHA-256：`14118611955ac247e9dab7c350916adf0a001f169031c43a047d75f715fbbe11`
