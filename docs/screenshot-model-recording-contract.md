# 一键采集与图片模型录入规则合同

> **唯一权威正文。** 本文定义南枫记一键采集与图片模型录入的产品规则、代码所有者和回归门槛。涉及截图来源、页面筛选、模型、分类学习、提示、费用或审计的改动，必须先读本文；其他文档只能链接到这里，不得复制或改写本合同。

## 1. 目标和终态

用户在任意当前前台应用主动触发双指上划或上下音量键快捷操作后，南枫记应：

1. 验证当前窗口来源与会话资格，显示紧凑“采集中”；由既有模型判断交易内容，非交易结果不写账。
2. 把**原图**交给模型，取得商户、商品或服务、金额、交易时间、平台和事件类型。
3. 以用户修正学习决定最终分类；模型分类只在没有唯一学习结果时兜底。
4. 写入、重复、待核对、非交易必须是不同终态。字段不完整或模型失败时保留待核对，不能用本地规则补写交易事实。
5. 调用记录必须显示实际金额；服务端未返回实际金额但返回 token 时，显示明确的本地估算。

自动录入不是“尽量猜对”。商户、商品、金额和分类无法可靠确定时，必须停在待核对。

## 2. 允许来源与提示资格

**2026-09-19 当前入口决定：** 用户放弃 Shizuku 路线，暂用系统现有的屏幕底部双指上划和同时长按上下音量键。不再要求本期实现宽区域起手或全局双指独占；不启用实验输入接管、不增加配套软件依赖，不把历史研究结果描述为已交付能力。普通单指、键盘和导航保持系统原行为。

### 2.0 当前主动入口与旧自动路径

当前默认入口是系统快捷操作，窗口包名直接来自当次无障碍窗口事实，不需要使用情况访问；只读包名和窗口几何，不持续读正文。旧相册监听、UsageEvents 来源筛选和 OCR 页面预筛退役，下述历史自动发现限制不得被用来重新启用旧链路。主动触发允许显示采集进度，模型判断非交易时结束且不写账；不会用本地规则补写交易字段。目标限制、取消及授权细节见 [实施合同](one-shot-capture-implementation.md)。

### 2.1 当前主动采集范围

唯一所有者：`WindowCaptureTargetPolicy`。

主动触发不设应用包名白名单，也不先判断是否属于“交易页面”。任意唯一、有效、聚焦的前台应用窗口都可进入原图模型链路，包括浏览器、分身应用和后续新增的账单软件；由模型判断画面中是否存在账单，`NOT_TRANSACTION` 不写账。

- 只在用户主动动作发生时读取当前窗口事实；使用情况访问不是此入口的前提。
- 锁屏、密码键盘、多应用窗口、来源不唯一、目标变化和大面积安全遮罩继续拒绝，这些是安全边界，不是账单应用限制。
- 不得为应用、商户、订单或页面类型新增主动采集白名单；`ScreenshotSourceAppPolicy` 只服务于已退役的历史自动发现链路。

### 2.2 历史自动截图页面筛选（已退役）

本节只记录已退役自动截图链路的历史页面筛选；不得套用到当前主动采集入口。

- 首页、搜索、推荐、直播、聊天、广告、活动页和南枫记页面一律静默。
- 这是提示资格筛选，不是交易字段抽取。筛选通过后立即挂“正在识别”，原图可读后才开始模型请求。
- 不得用延迟、全天 UsageEvents 扫描或 OCR 预检拖慢提示。来源判断窗口只覆盖截图前后短时间。

唯一所有者：`ScreenshotSourceAppAccess`、`ScreenshotPromptEvidencePolicy`、`ScreenshotAutoCaptureManager`。

## 3. 原图模型链路

### 3.1 不使用 OCR 自动录入

自动截图必须 `modelFirst = true`：原图直接传给模型；本地 OCR 不参与自动截图的交易字段、商户、商品、金额、时间或分类，也不能在模型失败时接管入账。

模型必须返回结构化交易字段。缺商户、金额、事件类型或有效最终备注时保留待核对；分类可先由唯一的修正学习提供，否则必须有模型有效分类。`NOT_TRANSACTION` 静默结束。旧已入队候选的兼容读取不等于新模型请求可缺最终备注。

手动图片导入是用户主动流程，不改变本条自动截图规则。

唯一所有者：`ImageEvidenceIngestion`、`ScreenshotAiEnrichmentCoordinator`、`ScreenshotEvidenceCoordinator`。

### 3.2 路由与模型选择

自动截图和修正学习都按同一顺序、使用各服务商当前保存且已同步的图片模型：

```text
DeepSeek → 智谱 → OpenRouter
```

- 第一优先级为 DeepSeek。当前显示名是 **DeepSeek · V4.1 Flash**，实际 API 请求名为 `deepseek-flash`。
- DeepSeek 失败、无效或字段不完整，才进入智谱；智谱同样失败才进入 OpenRouter。
- 运行时不得把路由固定为某个旧模型标识。模型目录更新后，当前配置参与下一次调用和分析身份。
- 模型设置只显示同步得到、能接收图片的模型；不允许手填任意模型名。
- 只有真实 API 请求才写调用记录；缓存复用、未配置和失败必须与成功分开说明。

唯一所有者：`SecureScreenshotAiSettings`、`ScreenshotAiVisionModelPolicy`、`ScreenshotAiProviderRouting`、`ScreenshotAiEnrichmentCoordinator`。

## 4. 商户、商品和分类学习

### 4.1 字段职责

模型负责从原图取得交易事实。商户是学习匹配的首要锚点；商品或服务只用于同一商户已有不同人工分类时的冲突区分。

- 商户通常出现在订单截图中，因此优先使用；它不是模型解析交易的硬门槛。
- 商品不是学习的主键，不能要求商品原文、OCR 整段文字或商品词完全一致。
- `merchantAliases` 表示同张截图中同一商户的品牌、门店或并列名称；它用于把别名归到同一个商户组，不能写死某一家商户。
- 平台、支付方式、订单状态、金额、时间、页面时段、优惠文案都不得决定生活分类。特别禁止任何“早餐/正餐/夜宵”的时间猜测。

### 4.2 学习优先级

用户对自动流水保存的分类修正，会形成可撤销的学习事件。对下一笔自动截图：

1. 先以规范商户及其别名寻找同一商户组；不要求全文完全一致。
2. 同一商户组的有效人工修正只有一个分类时，直接使用该分类。
3. 同一商户组存在多个分类时，才以商品/服务语义区分；仍无法唯一确定则不自动覆盖。
4. 没有唯一学习结果时，才使用模型分类；不能调用旧本地分类器补写模型字段。

学习必须在**两处**执行：截图统一裁决前，以及 `RoomLedgerMutationService` 保存自动流水时。第二处是防止学习事件在解析和保存之间完成后，模型旧分类重新覆盖已修正分类的最终门禁。

历史自动流水也会在正常截图后台维护中安全回填：仅改未人工编辑流水的一级/二级分类和决策来源；不得改金额、商户、时间、原始证据、来源、备注或去重身份。

唯一所有者：`resolveLearningMerchantIdentity`、`resolvePersonalCategoryPreference`、`RoomCorrectionLearningWriter`、`RoomLedgerMutationService`、`ScreenshotEvidenceCoordinator`。

### 4.3 最终备注与商品语义分离（2026-09-19）

`productName` 保留模型识别到的商品/服务语义供分类学习；新增 `ledgerRemark` 是按用户确认规则生成的最终备注，二者不得互相覆盖。生成指令唯一所有者为 `ModelLedgerRemarkRules`，版本 `screenshot-transaction-v13-final-ledger-remark` 参与分析身份，防止旧提示缓存直接复用。

| 场景 | 最终备注 |
| --- | --- |
| 餐饮、外卖、多件零食或杂货 | 完整商户/门店名，保留分店括号和店名本身的菜系；不追加菜名列表、外卖订单、共几件 |
| 单一明确商品 | 商品名及必要规格、型号、地区、面额；不再追加无必要的旗舰店名；容量和组合装规格不得当作件数尾巴删除 |
| 需区分渠道的礼品卡/数字商品 | 商户与核心商品名；保留 US 等地区，去掉重复卖家品牌/营销尾缀 |
| 个人转账 | 原图的方向与对象，不重复前置对象名字，不猜测或反转收付款方向 |
| 门店消费中的 AA 收款 | 不附加渠道标签；个人 AA 交易的实际用途和方向仍保留 |
| 同一商户的不同品牌/门店名称 | 按语义角色决定是否并列，不能见到相同字就删除；有分店信息的名称保留 |

模型只可使用原图事实，不补写、不擅自纠正相似字、不附加个人地址/电话/订单号。用户给出的 12 组正确结果在本地 `ModelRemarkExamples` 作为验收样本；正式提示只使用通用规则与虚构示例，不把私人样本自动外发给模型。

`ScreenshotOrderDecisionCore` 将通过可读性校验的最终备注传入 `ParsedExpenseEvent.userRemark` 和待核对草稿；`RoomLedgerMutationService` 写入已有 `ExpenseEntity.userRemark` 字段，读取仍由 `LedgerRemarkPolicy` 统一消费，不再进行“商户 · 商品语义”拼接。无需数据库迁移。待核对编辑只改变最终备注，明确清空仍为空；商品语义、原图证据和分类学习保持独立。

范围只覆盖后续模型录入及其人工核对路径；不批量修改已入账流水、不改历史 null 回退、不覆盖人工备注、不修改导入/导出与备份的保真语义。新请求确认是交易却未返回有效 `ledgerRemark` 时按模型结果不完整处理，保留待核对，不用本地删词或硬编码店铺兜底。

缺最终备注的有效 JSON 响应仍须保留其他结构化字段和服务端用量：Provider 不得因单个字段缺失提前丢弃整份响应。`ScreenshotAiCandidateUsefulness` 统一检查备注完整性，不完整结果不进入成功分析缓存；协调器保留部分候选及缺失原因，经待核对入口留存，禁止自动写账。HTTP 响应解析成功不等于完整交易或入账成功。

正常采集触发的已有自动流水更新（明确订单时间匹配、`repairAutomaticExpense`）与新增路径都传递最终 `userRemark`；仍保护已人工修正记录。兼容旧事件的 `userRemark=null` 表示没有新的最终值，不清空现存备注；这不是批量回填历史备注，也不改变仅分类回填的字段边界。

## 5. 保存、失败与人工边界

- `LedgerMutationService` 是唯一账本写入口。模型、截图适配器和 UI 都不能直接写 `ExpenseEntity`。
- 模型无完整有效结果：证据保留待核对；不允许 OCR、旧分类器、平台规则或金额时间规则补成一笔账。
- 已由用户编辑的流水绝不被后台学习回填覆盖。
- 重复判断使用订单事实，不能因为同商户、同金额或相近时间直接吞掉新消费。
- 主动采集反馈只对应当前会话；提示不得阻塞原图保存、模型调用或终态。旧自动截图提示资格不用于主动入口。

## 6. 调用金额和隐私

- 服务商返回实际 `cost` 时，调用记录显示“实际金额”。
- 未返回 `cost`，但返回输入和输出 token 且当前模型有已登记价目时，显示“金额估算”。
- 缺 token 或未登记模型价格时，不得伪造金额；审计必须如实标为不可估算。
- `deepseek-flash` 的估算按当前官方 cache-miss 单价计算，因为响应不提供缓存明细，不能假装使用 cache-hit 价格。
- 调用审计不保存 API Key、原图、订单正文、商户、商品、金额或模型原文。

唯一所有者：`ScreenshotAiCostEstimator`、`AiUsageDao`、`NanfengAiSettingsScreen`。

## 7. 仅 adb 的诊断出口

`ScreenshotPipelineAuditProvider` 仅用于 Release 覆盖后的开发诊断，不在前端显示：

| URI | 返回内容 | 禁止返回 |
|---|---|---|
| `content://com.nanzhufeng.expensecapture.audit/stage` | 管线阶段、终态码、时间 | 截图、OCR、商户、订单、账号、密钥 |
| `…/category-diagnosis/latest` | 学习是否命中、学习分类与保存分类是否一致 | 商户、商品、金额、原图 |
| `…/usage-diagnosis/latest` | 服务商、模型、成功状态、金额来源是否为实际或估算 | token 数、金额数、请求和响应正文、密钥 |

Provider 必须只读，不能成为修改真实账本的后门。

## 8. 修改门禁与回归清单

任何触及以下文件或职责的变更，先对照本合同，再运行对应测试；没有覆盖项不得宣称截图录入已修复。

| 改动 | 最低回归 |
|---|---|
| 主动入口当前窗口与安全拒绝 | `WindowCaptureTargetTest` |
| 交易页筛选、提示时机、冷态后台 | `ScreenshotBackgroundLifecycleContractTest`、`ScreenshotAutoCaptureManager` 相关测试 |
| 系统快捷操作、窗口取图、会话与恢复 | `ScreenCaptureAccessibilityServiceTest`、`ShortcutProbeManifestTest`、`WindowCaptureTargetTest`、`OneShotCaptureProcessorTest` |
| 原图模型、路由、模型目录 | `ScreenshotAiProviderRoutingContractTest`、`ScreenshotAiProviderRoutingTest`、`ScreenshotAiVisionModelPolicyTest` |
| 字段解析、待核对终态 | `ScreenshotEvidenceCoordinatorTest`、`ScreenshotPrivateEvidenceFlowTest` |
| 最终备注、商品语义、保存与展示 | `OpenAiCompatibleScreenshotAiProviderTest`、`ModelFinalRemarkDecisionTest`、`RoomLedgerMutationServiceTest`（12 组端到端本地响应夹具）、`CaptureReviewCoordinatorTest`、`PortableLedgerRemarkRoundTripTest`；这些不代表真实模型生成验收 |
| 商户组、别名、修正学习 | `CorrectionLearningWriterTest`、`RoomLedgerMutationServiceTest`、`ScreenshotEvidenceCoordinatorTest` |
| 费用显示 | `ScreenshotAiCostEstimatorTest` |

完整 JVM 回归与 Release 签名门禁：

```bash
JAVA_HOME='/Applications/Android Studio.app/Contents/jbr/Contents/Home' \
./gradlew :app:testDebugUnitTest :app:packageRelease :app:verifyReleaseSigningIdentity \
  -Pnanfengji.compatibilityUpdateCertificateSha256=<已安装证书 SHA-256>
```

真机验收必须单独证明：系统快捷回调、当前窗口取图、采集反馈、真实模型调用、分类写入和重复采集。内外屏及生命周期结果单独记录。不得用构建、安装或模拟数据替代。

## 9. 变更规则

1. 不得为了单笔订单、单个商户、单个商品或某个截图写白名单、硬编码分类或时间规则。
2. 不得恢复 OCR 自动入账、模型失败本地补写、模型分类压过修正学习，或手填固定模型名。
3. 改动本合同定义的行为时，同一提交必须更新本合同、对应测试和 `CURRENT_HANDOFF.md` 的实机事实。
4. 需要回滚时优先回滚到最近通过本合同全部回归的 Git checkpoint；不得删除学习记录、真实流水或证据来“恢复正常”。
