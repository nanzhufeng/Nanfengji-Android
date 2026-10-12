<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

> 历史归档：以下为本地3d1f0a1所存原档案（原核对日期2026-08-25）。仅保留历史分析，不是当前开发指令、现状或授权。其同事务/outbox建议、旧商户输入、schema27和旧发布重建步骤不能覆盖当前AGENTS及适用源码。当前全项目档案见[南枫记完整开发档案](../南枫记完整开发档案.md)。

# 南枫记完整开发档案

> 给后续开发者与 Claude 的项目接手说明。最后基于源码核对：2026-08-25。
> 本文的目标不是粉饰现状，而是让接手者能准确重建“人工修正学习”并证明它真的影响后续截图录入。

## 0. 2026-08-25 修复增量（优先于下方旧问题清单）

- 已修复影响编辑分类保存的底层事务边界缺陷：此前编辑流水与修正学习写入共用一个数据库事务，事件/记忆/job 任一失败都会回滚用户已经确认的分类。现在账单保存是第一独立原子阶段；学习是第二独立原子阶段，失败只能触发恢复，绝不能把编辑保存改成失败。
- Room `26 → 27` 在流水保存“学习恢复快照”：`correctionLearningPending`、原 L1/L2 分类及原自动来源。学习写入成功才清空；失败或中断由 `CorrectionLearningBackfillWorker` 恢复准确的原分类到修正分类，并在本地学习记录显示 `RECOVERED_AFTER_SAVE` 或 `RECOVERED_NEEDS_SEMANTIC`。因此“账单已保存但学习暂不可写”是可恢复、可追溯状态，不再静默丢失。
- 本轮已通过 JVM 全量测试与 Release 组装；尚未把这一个新的 Release 覆盖到 OPPO，也没有为验证而写入任何真实流水或触发真实模型。

- 编辑流水主页面 `ExpenseEditScreen` 已重新提供“商户 / 项目”原生输入，并进入同一份 `updatedDraft` 保存，不再只有失效的旧底部表单能改商户。
- 学习事件由 `RoomCorrectionLearningWriter` 在编辑保存事务内创建；本地记忆不再用“规范商户 + 全文 OCR 指纹精确相等”命中，而是同商户下至少两个脱敏关键词重合即可候选，分类出现同等冲突才不自动覆盖。聚合支付商户只要商品语义充分，同样可以建立记忆。
- 自动截图入口 `ScreenshotEvidenceCoordinator` 会先取得截图订单事实，再用匹配到的本地偏好重跑 `ScreenshotOrderDecisionCore` / `AutomaticCategoryDecisionCore`。这让个人偏好成为可追溯的 `PERSONAL_PREFERENCE` 分类证据，而不是写库末端补丁。
- 历史自动流水的既有人工分类会由 `CorrectionLearningHistoricalBackfill` 分批建立“仅本地、不可自动外发”的回填事件和记忆；`CorrectionLearningBackfillWorker` 可中断续跑。AI 学习批处理完成后用 follow-up work 继续下一批，避免原先 `ExistingWorkPolicy.KEEP` 在工作运行时丢掉续接。
- `ai_usage_records` 依旧只代表真实 HTTP 模型请求；设置页“修正学习记录（本地）”显示本地、历史、等待模型等状态，不能因未调用模型而假造调用记录。
- 已完成的源码级验证：编辑字段合同、近似关键词命中/冲突、自动截图将个人偏好送入唯一分类核心、学习协调器与实际自动写入路径的 JVM 定向测试。尚未完成：用户授权的真实非敏感截图和真实模型服务闭环。

## 1. 先给结论

南枫记的“修正学习”**不是完全没有代码**：当前已有数据库表、编辑保存后的记录器、后台协调器、真实模型调用审计、个人分类规则以及后续自动截图录入的规则应用路径。

但它实现的是一个很窄的旧合同：

```
首次保存的自动截图流水分类修正
    + 仍能找到 imported screenshot evidence
    + 用户已开启学习且当时之后产生样本
    + 已配置可用模型
→ 批量 AI 归纳 → 窄分类规则 → 后续自动截图唯一命中时应用
```

这**没有落实**南烛枫要求的产品合同：

> 用户在“编辑流水”界面保存的真实分类选择，应成为权威反馈；系统必须可追溯地学习其纠正逻辑，并在后续截图录入中据此纠正同类分类错误。

所以“修正后调用记录没有显示、截图仍重复分类错误”是可预期的产品缺陷，不应被解释为用户没有操作成功。当前代码会在多个条件不满足时静默不建学习样本；没有真正 HTTP 请求时，它又正确地不写 `ai_usage_records`，于是用户看起来就是“什么也没发生”。

本次建议的修复目标不是给旧链路补一个提示，而是建立**编辑保存 → 本地学习事件/任务 → 可解释状态 → 可验证模型调用 → 版本化规则 → 后续截图应用 → 再被修正时回写反馈**的完整闭环。

## 2. 项目身份与事实优先级

| 项目 | 当前事实 |
|---|---|
| 名称 | 南枫记（Nanfengji Android / ExpenseCaptureSystem） |
| 定位 | 本地优先、证据优先的个人记账应用；截图支付/订单是主入口，但普通手工记账、导入、编辑与统计也是一等能力。 |
| 技术 | Kotlin、Jetpack Compose、Material 3、Room、WorkManager、ML Kit、OpenAI-compatible 模型适配层。 |
| 源码根目录 | `ExpenseCaptureSystem/` |
| 当前数据库版本 | Room `27`；`25 → 26` 创建 durable 修正学习事件、个人记忆与任务表，`26 → 27` 追加学习失败恢复快照。 |
| 已知正式交付基线 | 2026-08-21 的交接记录为 GitHub `v1.0.2`；发布状态、版本、哈希和设备状态是动态信息，发版前必须重新核验，不应以本文替代。 |

事实优先级：**当前源码与数据库迁移 > `docs/CURRENT_HANDOFF.md` > 有针对性的测试/构建证据 > 本文 > 较早的 `chatgpt-project-context.md`**。后者仍有“首次自动截图修正”的旧合同描述，只能作为历史架构背景，不能继续当作产品需求。

## 3. 产品的不可协商合同

### 3.1 用户真实选择优先

- 编辑已有截图自动录入流水后，用户点击保存的分类是该笔流水的最终权威；原自动分类必须保留为可审计的“被纠正值”。
- 若分类发生了有意义的变化，必须原子写入一条本地学习事件；不能因为截图证据后来缺失、已经改过一次、模型未配置或网络离线而把事件丢掉。
- 金额、时间、商户、备注的编辑不能被悄悄变成“自动分类规则”。它们可作为识别质量反馈或独立学习类型，分类规则只以用户明确保存的分类变化为依据。

### 3.2 真正学习的定义

一次“学习”至少要能回答：

1. 哪一笔自动截图流水原本被分到什么分类？
2. 用户最终保存成了什么分类？
3. 为什么此时可/不可进入模型归纳？
4. 是否真的发起了外部模型请求？若发起，使用了哪家服务和模型、结果是什么？
5. 产生了哪条规则、规则由哪些用户修正支撑、何时开始生效？
6. 后续哪笔截图被哪条规则影响？若用户再次改掉，系统怎样纠正或停用该规则？

只写入一个 `userCorrected=true`，或只显示“已生成规则”，都不构成学习已落地。

### 3.3 调用记录的真实语义

不能为了“有记录”伪造 AI 调用：`ai_usage_records` 只记录实际已发出模型请求，这是正确的隐私与审计边界。

但必须新增并显示**修正学习记录/任务记录**，覆盖每次编辑保存产生的学习事件，即使没有外发也能看见明确原因，例如：

| 用户可见状态 | 含义 | 是否有 `ai_usage_records` |
|---|---|---|
| 已收集，等待模型 | 已保存权威修正，尚未具备可外发条件 | 否 |
| 已排队 / 批量处理中 | 有持久化任务，后台将处理 | 否 |
| 未外发：学习关闭 | 事件已留存，本地外发同意未开启 | 否 |
| 未外发：模型未配置 | 事件已留存，缺少可用模型/Key | 否 |
| 已发起模型调用 | 链接到真实调用记录 | 是 |
| 模型未形成安全规则 | 样本保留，等待更多或用户处理 | 是 |
| 已生成规则 | 展示规则、来源与生效范围 | 是或已有调用关联 |
| 应用于后续截图 | 标记规则 ID 与结果；可撤销/再次纠正 | 不一定 |
| 请求失败待重试 | 保存安全错误摘要和下次重试状态 | 是 |

设置页的“调用记录”可聚合展示这两类记录，但视觉上必须明确区分“本地学习事件（未外发）”和“真实 AI 调用”。绝不保存截图、完整 OCR、完整备注、订单号、账号、原始回答或 API Key。

## 4. 当前架构地图

```text
截图/自动录入
  → OCR / AI 字段证据
  → AutomaticCategoryDecisionCore（最终自动分类）
  → RoomLedgerMutationService.recordAutomaticEvent
       └→ 现有 personal_category_rules 仅在未来 IMAGE 自动事件中尝试覆盖分类

编辑流水保存
  → RoomLedgerMutationService.updateExisting
  → 当前 RoomLedgerCorrectionLearningRecorder
  → LedgerLearningWorker / Coordinator
  → OpenAI-compatible provider
  → ai_usage_records + personal_category_rules
```

核心所有权应保持：

- `RoomLedgerMutationService` 是账本写入边界；任何新的学习事件必须跟随成功的编辑事务，而不是由 Compose 页面自行猜测。
- `CategoryRuntimeCatalog` 是当前可用分类的唯一运行时语义来源；AI 提案和规则应用都必须用它校验。
- `AutomaticCategoryDecisionCore` 仍负责自动分类最终裁决；AI 学习只能生成受约束的个人规则，不能让模型直接写账本。
- `AiUsageDao` 仍只存真实模型调用审计；新的本地学习事件/任务表不可冒充它。

## 5. 现有修正学习代码：已经有的部分

| 层 | 位置 | 已实现能力 |
|---|---|---|
| 编辑接线 | `data/repository/RoomLedgerMutationService.kt` | `updateExisting` 与快捷分类在成功写入后调用学习记录器；记录成功才调度 WorkManager。 |
| 样本记录 | `data/repository/LedgerCorrectionLearningRecorder.kt` | 记录自动/人工分类、商户语义、脱敏 OCR 商品语义和修改字段。 |
| 数据 | `data/db/LedgerLearningEntities.kt`、`LedgerLearningDao.kt` | `ledger_learning_corrections` 和 `personal_category_rules` 已落库。 |
| 编排 | `data/ai/LedgerLearningCoordinator.kt` | 批量最多 12 条、找可用模型、调用 `summarizeLedgerCorrections`、校验提案、写规则和真实调用审计。 |
| 后台 | `data/ai/LedgerLearningWorker.kt` | 网络约束、30 秒延迟、失败时 WorkManager retry。 |
| 生效 | `RoomLedgerMutationService.applyPersonalCategoryIfEligible` | 仅对自动输入按规范商户 + 全部关键词唯一命中分类规则；手工、CSV、XLSX 不自动改写。 |
| 运行期接线 | `ExpenseCaptureApplication.kt` | 生产进程中已构造真实 recorder、dao、coordinator 和 scheduler。 |
| UI | `ui/settings/NanfengAiSettingsScreen.kt` | 可开关学习、展示短状态、在既有调用记录中把任务类型翻译为“修正学习”。 |

现有的保守规则边界值得保留：单商户、商品关键词必须来自脱敏样本、分类必须存在于当前目录、冲突规则不改写分类、手工与导入不受规则覆盖。

## 6. 为什么它没有满足需求：源码级根因

### 6.1 入口被限制为“首次 + 有证据”的极小集合

`RoomLedgerCorrectionLearningRecorder.recordFirstAutomaticCorrection` 一开始就返回 `false`，如果：

- `before.userCorrected == true`：同一流水第二次或以后保存的人为修正完全跳过；
- `before.id <= 0`：无既有流水不记录；
- `importedEvidenceForExpense(before.id) == null`：截图自动录入但证据关联丢失/历史数据未回填时静默跳过；
- 所有比较字段未变化：正常跳过。

`ledger_learning_corrections.expenseId` 还有唯一索引，因此即便移除 `userCorrected` 判断也只能记录一次。这个旧设计与“每次有意义的编辑保存都需可追溯”的要求直接冲突。

### 6.2 学习默认关闭，并有同意时间截断

`SecureScreenshotAiSettings` 默认关闭。每次开启会写入“从现在开始”的 consent 时间；`LedgerLearningCoordinator` 会把此前 `PENDING` 样本标为 `EXCLUDED_BY_CONSENT`。因此用户先纠正、后开启功能时，旧样本不会发起学习。这是隐私上合理的外发限制，但 UI 必须保留事件并解释，而不是让用户误以为保存无效。

### 6.3 “调用记录为空”在现有语义下是必然结果

协调器只有真的调用 `summarizeLedgerCorrections` 后才向 `ai_usage_records` 插入一行：

- 学习关闭、没有可用模型、没有合格分类样本：只有设置状态，没有 API 调用记录；
- 模型返回但没有安全可用的规则：会写 `NO_APPLICABLE_RULE`；
- 网络/模型失败：会写 `FAILURE`；
- 成功：写 `SUCCESS`。

这种“不伪造请求”的原则正确；错误在于唯一持久化的用户可见过程状态过少，且没有把某次编辑保存和某个处理结果关联起来。

### 6.4 AI 提案接纳过窄，样本可能永远保留

模型提案只有同时满足下列条件才入库：来源 ID 全在当前批次、同一规范商户、提案商户规范化一致、分类等于最后一条来源的人工分类、1–3 个关键词均在脱敏商品语义中、分类仍存在。任一不满足即丢弃。安全性正确，但没有“拒绝原因、样本组、再次归纳阈值、用户确认”机制；用户只会看见“仍不准确”。

### 6.5 后台调度不能证明每次保存都被消费

学习任务使用固定唯一名 `nanfeng-ledger-correction-learning` 和 `ExistingWorkPolicy.KEEP`。已有等待/运行/重试任务时，新 enqueue 可被忽略；虽然下次扫描可能批量捞到样本，但没有 durable outbox、任务版本或最终消费回执，无法证明每一次编辑事件都被处理。

### 6.6 规则没有完整的应用来源与反向反馈

`personal_category_rules` 只有商户、关键词、分类、来源 ID、启用状态和时间。当前自动流水没有可靠的“该分类由规则 X 覆盖”的持久化 provenance；用户下一次把它改掉时，系统也无法准确知道该停用、降权还是替换哪条规则。

## 7. 必须实施的目标架构

### 7.1 用事务性 outbox 取代“保存后临时回调”

编辑流水写入与学习事件创建必须在同一个 Room transaction 中完成。建议新增一个由领域用例拥有的 `CorrectionLearningService`（名称可调整），接收：

```text
expenseId / revision
automatic-origin snapshot（原自动分类、来源、规则/决策来源）
user-saved snapshot（最终分类）
evidence reference（可空，带 availability/reason）
safe merchant/product semantic（可空）
event type、createdAt、consent state
```

它应写入不可静默丢失的 `learning_events` 或 `learning_outbox`。截图证据缺失不是拒绝写事件的理由，而是状态 `BLOCKED_MISSING_EVIDENCE` 或 `NEEDS_SAFE_SEMANTIC`。学习 worker 只消费已提交事件，并将状态变化写回同一可查询表。

### 7.2 数据模型建议

推荐新增/替换为以下概念（可保留旧表做迁移/兼容读取）：

| 表/字段 | 用途 |
|---|---|
| `correction_learning_events` | 每次可学习的权威编辑事件；`expenseId + revision` 唯一，而不是 `expenseId` 唯一。保存自动值、用户最终分类、来源类型、规则 provenance、最小语义、证据状态、同意状态、创建时间。 |
| `learning_jobs` | 可重试的批处理/请求生命周期：`QUEUED`、`BLOCKED_*`、`SUBMITTED`、`SUCCEEDED`、`NO_SAFE_RULE`、`FAILED_RETRYING`、`CANCELLED`。带 event IDs、attempt、nextRunAt、usageId、错误类别。 |
| `personal_category_rules` 扩展 | `version`、`status`、`confidence/evidenceCount`、`supersedesRuleId`、`disabledReason`、`lastAppliedAt`、`lastCorrectedAt`。 |
| `expenses` 或关联表扩展 | 自动分类结果的 `decisionSource`、`appliedRuleId`、`automaticDecisionVersion`；让下一次用户纠正能够回溯因果。 |

迁移应保留现有 `ledger_learning_corrections`：将它们映射为 legacy event，并显式标记证据/来源未知，不能假装为新架构已验证事件。

### 7.3 目标流程

```text
自动截图录入
  → 决策核心给出自动分类 + 决策来源/规则 ID
  → 写账本

用户在编辑流水点保存
  → 同一事务：写最终流水 + append/replace 一个 learning event
  → UI 立刻显示“已收集”及事件 ID/原因
  → durable outbox 唤醒 worker
  → 检查同意、模型、最小语义、批量条件
      ├─ 不满足：写明确 BLOCKED 状态（不伪造 API 调用）
      └─ 满足：写 SUBMITTED，真实请求模型，写 ai_usage_records
  → 确定性校验提案 + 写版本化规则
  → 后续 IMAGE 自动录入唯一命中时应用，并写 appliedRuleId
  → 用户再次修正：新 event 指向该规则，规则可降级、停用或产生替代规则
```

### 7.4 模型与隐私边界

- 模型只输出**规则提案**，不能写 Room、不能修改历史流水、不能覆盖用户最终选择。
- 仅发送最小脱敏语义、原自动分类和用户最终分类；继续禁止截图、原始 OCR、金额、日期、完整备注、订单号、地址、账号、Key 和原始响应进入外发或 Git。
- 每条规则必须经本地 deterministic validator 校验；提案不合法时记录拒绝原因，不改变账本。
- 优先批量/去抖以控制费用，但“批量”不能成为事件丢失、状态不可见或永不触发的借口。
- 为用户提供规则列表、来源、最近应用、停用、删除、以及“这笔编辑不参与学习”的明确操作；默认仍以隐私同意为前提。

## 8. Claude 的实施顺序（不要跳步）

### M0：先冻结合同与现状回归

1. 读 `AGENTS.md`、`docs/CURRENT_HANDOFF.md`、本文及当前代码；不要相信旧文档的“闭环已完成”表述。
2. 为现有行为补回归：首次修正、有/无证据、第二次修正、学习关闭、未配置模型、模型无规则、已有 worker、规则命中后再修正。
3. 列出旧数据 migration 的可恢复策略；没有证据不要编造证据。

### M1：事件和任务的可靠落库

1. 在 `RoomLedgerMutationService.updateExisting` 的同一事务内写 learning event/outbox。
2. 以“自动来源 + 用户最终分类变化”判定分类学习资格；不要再用 `userCorrected` 和 `expenseId` 单次唯一性粗暴过滤。
3. 将“不可外发”改成可见状态，不删除事件。
4. 让 scheduler 有持久化消费依据：worker 崩溃、重复 enqueue、网络切换和应用重启后均能最终恢复；不得只依赖 `KEEP` 的偶然扫描。

### M2：调用记录与产品可解释性

1. 新增学习记录列表/详情，并与现有真实调用记录通过 `usageId` 或 correlation ID 关联。
2. UI 要说明本次编辑的状态、阻塞原因、规则结果和隐私边界；不可只显示全局一句“等待首次修正”。
3. 保持 `ai_usage_records` 的真实性，禁止为未发出请求造 usage 行。

### M3：规则生命周期和自动截图接入

1. 自动事件落库决策来源/规则 ID。
2. 规则只在未来 `SourceType.IMAGE` 的自动路径、满足规范商户 + 商品语义唯一命中时应用。
3. 多规则冲突、语义不足、分类已失效时安全回退到既有自动裁决/人工核对。
4. 用户把规则应用结果再次改掉时，生成带 provenance 的反馈并使规则可审计地停用、降级或替代；绝不能继续盲目命中。

### M4：验收和发布

1. 单元/Room migration/WorkManager 调度/MockWebServer 合约测试。
2. 隔离模拟器做真实 UI 流：自动截图候选 → 编辑保存 → 学习记录状态 → fake provider 请求 → 规则生成 → 下一笔截图命中 → 再修正回馈。
3. 用户明确允许的非敏感样本上才做一次真实外部模型请求；核对调用记录、规则和下一笔截图，不能以 JVM/安装代替。
4. 始终禁止 `connected*AndroidTest`；OPPO 仅在明确授权且同签名正式包已核验后覆盖安装，绝不卸载/清数据/数据库注入。

## 9. 验收清单：什么才算“完整打通”

| 场景 | 必须可观察的结果 |
|---|---|
| 自动截图分类错误，用户编辑并保存 | 流水保存成功；立即有本地学习事件，显示原分类、最终分类、事件状态。 |
| 同一流水第二次修改分类 | 生成新 revision 或可追踪地更新事件；绝不静默跳过。 |
| 证据缺失/语义不足 | 事件存在且明确被阻塞原因；不外发、不伪造调用。 |
| 学习关闭/模型未配 | 事件仍存在；明确显示未外发原因；启用/配好后可按同意规则继续处理。 |
| 真实模型成功 | 同一学习事件能跳转到真实 `ai_usage_records`；规则有来源、版本和生效范围。 |
| 模型无规则/非法规则 | 调用记录真实存在，事件保留；显示拒绝/保留原因，历史流水不被改写。 |
| 下一笔同类截图 | 规则在唯一匹配时实际影响最终分类，并保存 rule provenance。 |
| 规则误命中后用户改回 | 新反馈能定位原规则，停止/替代机制可见；不会无限重复错误。 |
| 隐私检查 | 外发 payload 与日志/数据库/Git 均不含禁传字段；Key 永不落入源码、文档、Release。 |

“编译通过”“JVM fake provider 成功”“Worker 已入队”“调用记录表存在”“APK 已安装”均不是上述端到端闭环的替代证据。

## 10. 当前验证证据与缺口

| 层级 | 已有证据 | 不能证明什么 |
|---|---|---|
| 源码接线 | 生产 `ExpenseCaptureApplication` 已构造真实 recorder/coordinator；自动事件路径会读取个人规则。 | 真实用户保存一定成为样本，也不能证明模型已被调用。 |
| JVM | `LedgerLearningCoordinatorTest` 覆盖 fake provider 成功、无规则保留、未配置不造调用；`RoomLedgerMutationServiceTest` 覆盖人工种子规则在 IMAGE 自动路径命中。 | 没有覆盖真实证据缺失、第二次编辑、实际 WorkManager 消费、外部服务。 |
| 构建/发布 | 2026-08-21 交接记录有 Release 构建、JVM 与同签名覆盖 OPPO 的历史证据。 | 不等于真实模型、真实截图或用户修正学习已闭环。 |
| 真实外部模型 | 本轮未触发。 | 当前最关键的“用户修正 → 请求 → 规则 → 下一笔截图”仍未有真实服务证据。 |

## 11. 关键源码索引

| 主题 | 文件 |
|---|---|
| 账本写入、编辑保存、规则应用 | `app/src/main/java/com/nanzhufeng/expensecapture/data/repository/RoomLedgerMutationService.kt` |
| 当前过窄样本过滤 | `app/src/main/java/com/nanzhufeng/expensecapture/data/repository/LedgerCorrectionLearningRecorder.kt` |
| 学习编排与真实调用审计 | `app/src/main/java/com/nanzhufeng/expensecapture/data/ai/LedgerLearningCoordinator.kt` |
| 后台调度 | `app/src/main/java/com/nanzhufeng/expensecapture/data/ai/LedgerLearningWorker.kt` |
| 运行状态合同 | `app/src/main/java/com/nanzhufeng/expensecapture/data/ai/LedgerLearningStatus.kt` |
| 修正/规则实体与 DAO | `app/src/main/java/com/nanzhufeng/expensecapture/data/db/LedgerLearningEntities.kt`、`LedgerLearningDao.kt` |
| 数据库迁移 | `app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt`（`MIGRATION_23_24`） |
| 应用级生产接线 | `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt` |
| 设置、学习状态和调用记录 UI | `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/NanfengAiSettingsScreen.kt` |
| 现有回归 | `app/src/test/java/com/nanzhufeng/expensecapture/data/ai/LedgerLearningCoordinatorTest.kt`、`data/repository/RoomLedgerMutationServiceTest.kt` |

## 12. 交给 Claude 的最短任务书

> 在南枫记 Android 中，把“编辑流水保存后的用户真实分类选择”做成可靠、可审计、可回滚的修正学习闭环。现有实现仅记录“首次且关联截图证据仍存在”的自动截图修正，故不能满足需求。请以账本事务为边界新建 durable learning event/outbox，不丢第二次修正，不因缺证据静默丢失；未外发必须有可见原因，但不得伪造 AI 调用记录。真实模型调用继续复用 `ai_usage_records`，并与本地学习事件关联。规则必须版本化、保守应用于未来 IMAGE 自动录入，记录 applied rule provenance，并支持用户再次修正后定位和停用/替代错误规则。完成后用 migration、单元/MockWebServer、隔离模拟器 UI 链和用户明确授权的一次非敏感真实服务链逐级验证；禁止 `connected*AndroidTest`，不得对 OPPO 清数据、卸载或注入数据库。

## 13. 维护与发布纪律

- 每个功能增量分开报告：源码/UI、自动测试/构建、隔离模拟器、真实设备、真实模型服务以及残余风险。
- 发布 GitHub 的通用流程是：任务分支 → push → Draft PR → 合并 `main` → 从合并提交重建并核验 → 版本升级的正式 Release；若同版本 Release 已存在，先升级版本再上传。:codex-annotation{index="1"}
- GitHub 只上传源码和最终可安装包；不上传本地验收截图、测试图片、AAB、校验文本、签名文本或说明附件。上传前将已核验 APK 复制到短、稳定、ASCII 的 `~/GitHub/<repo>/` 路径；上传后从 GitHub 下载回读 hash。
- API Key、token、私钥及等价认证信息只在本机受控运行时使用，绝不进入源码、文档、日志、构建物、Release 或 GitHub。
