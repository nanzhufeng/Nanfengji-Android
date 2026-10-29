<!-- nanfengji-contract-role: contract -->
> 当前领域合同：适用范围以合同索引为准；[合同索引](README.md)。

# 备注分类学习规则与架构

2026-10-12，按用户最新要求：用户只改分类，备注没有改变；根据实际备注判断分类，而不是把它误记成改备注。本合同替代旧“交易对象一致就覆盖分类”的口径，只作用于分类学习；真实备注、平台、币种与收支类型的修正仍保留各自约束。

## 1. 事实与训练目标分开

- 保存前后备注统一读LedgerRemarkPolicy。历史userRemark=null可由旧展示策略读出已有备注，不等于用户看到空备注；显式空串仍是主动清空。
- 只改分类时，原备注存储保持；不把展示文本回填误算为备注修改，不为了创建学习而改账单备注。
- 分类修正的监督目标是用户保存的分类，备注是上下文特征，不是要求用户改动的字段。
- 真正改备注时记录前后值；连续修正保留原始输入语义到最新目标的映射，避免把已经修正的文本误当下一笔原输入。
- 新事件记录准确快照，旧审计字段不批量重写。旧记录展示分类依据，不能用不可靠的“空→文本”描述用户动作。

## 2. 唯一规则与安全范围

1. 首先使用已可见备注，而不是优先使用包含地址/编号等原始证据。显式备注优先，旧展示的“交易对象 · 正文”布局前缀仅做兼容分离；隐私过滤保持。
2. 精确备注与最新人工分类形成确定性的本地分类记忆，不需要外部模型请求、图片重读或等待第三条样本。
3. 同备注跨对象有不同目标时，交易对象/已确认别名仅帮助限定上下文；同一上下文仍有分类冲突则拒绝应用，不按多数票选择。
4. 没有有效备注匹配时，交易对象不能单独覆盖分类。近似匹配必须有足够备注关键词及有效来源，原AI规则接口继续兼容，不伪造新规则来源。
5. 当前分类目录、自建同名、停用和最新修正状态持续有效；无效／歧义学习结果交回原模型最终裁决，学习层不猜默认类别。裁决层是否按“仅缺分类先入其他消费”处理，唯一条件见[模型合同](../screenshot-model-recording-contract.md#31-不使用-ocr-自动录入)；不得把未命中学习等同于必须复核，也不得伪造学习命中。
6. 旧safeProductSemantic为空但已有人工确认的分类及明确correctedRemark时，可只读使用该备注与分类的关系；这不证明用户曾改备注，也不改旧事件字段或自动外发。
7. 单条精确记忆与模型归纳规则是不同能力。应用分类记忆不代表模型已调用或泛化规则已完成；真实调用仍必须有usage审计。

## 3. 实现架构

| 层 | 唯一职责与源码 |
| --- | --- |
| 用户可见备注 | [LedgerRemarkPolicy](../../app/src/main/java/com/nanzhufeng/expensecapture/domain/ledger/LedgerRemarkPolicy.kt)持有null/空值/历史展示 |
| 修正事实与特征 | [共享适配](../../app/src/main/java/com/nanzhufeng/expensecapture/data/repository/LedgerCorrectionLearningRecorder.kt)读取有效备注和保守脱敏；[Writer](../../app/src/main/java/com/nanzhufeng/expensecapture/data/repository/CorrectionLearningWriter.kt)记录真实差异 |
| 保存与失败恢复 | [Room写入门](../../app/src/main/java/com/nanzhufeng/expensecapture/data/repository/RoomLedgerMutationService.kt)先保存；[回填](../../app/src/main/java/com/nanzhufeng/expensecapture/data/repository/CorrectionLearningHistoricalBackfill.kt)共用备注语义，不读错原始证据 |
| 分类记忆判定 | [RemarkCategoryPreference](../../app/src/main/java/com/nanzhufeng/expensecapture/data/repository/RemarkCategoryPreference.kt)按精确备注、最新来源、上下文及当前目录决定唯一分类 |
| 模型归纳与审计 | 原LedgerLearningCoordinator和AiUsageDao继续持有真实请求/提案校验；本地精确记忆不冒充模型归纳 |
| 展示 | [学习记录展示](../../app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/CorrectionLearningRecordPresentation.kt)区分分类依据与真实备注修改，不改审计事实 |

分类精确记忆不自行锁定数据库版本；当前schema与迁移链由AppDatabase唯一持有，32→33非唯一去重索引属于后续独立迁移。该学习能力不额外添加字段、不改变文件/备份协议，也不重分类历史流水。当前精确记忆仍是分类选择的输入，最终入账走原裁决和LedgerMutationService；人工确认不被学习反向覆盖。

## 启动恢复与历史登记边界

[Application](../../app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt)在恢复门禁完成后会调度[CorrectionLearningBackfillScheduler](../../app/src/main/java/com/nanzhufeng/expensecapture/data/ai/LedgerLearningWorker.kt)，并重新检查已有待归纳任务；学习记录不只在本次编辑时变化。实际候选由[ExpenseDao](../../app/src/main/java/com/nanzhufeng/expensecapture/data/db/ExpenseDao.kt)筛选：待学习恢复快照，或已由用户修正、非手工／CSV／XLSX／订阅／未知来源且尚无学习事件的流水。

[HistoricalBackfill](../../app/src/main/java/com/nanzhufeng/expensecapture/data/repository/CorrectionLearningHistoricalBackfill.kt)在事务内复查当前记录：有pending快照使用SAVE_RECOVERY恢复，纯历史使用HISTORICAL_BACKFILL登记本地关系；缺少旧原值不虚构修改前分类或备注。历史登记consentAtCreation=false，不自动把这些历史记录外发模型，不批量重分类账本；有效快照恢复可清理本条pending元数据。它可能新增事件／记忆，恢复时还会将旧待消费事件标为被新版本取代，不能把“保留原审计事实”误解为所有状态字段永不变化。

覆盖安装的数据核对须区分账本事实、目录／修复审计和可恢复学习；记录变化应核对来源、revision和时序。只有安装前聚合摘要时，排除新增项也不能凭空重建旧行基线。不能静默忽略学习差异，也不能据一次聚合变化断言损坏；未知项单列，不把安装成功升级为全组保真通过。动态证据只留在[状态](../PROJECT_STATUS.md)。

## 4. 验证与边界

回归覆盖：仅分类修改保留null备注存储、非空备注优先于原始隐私证据、兼容回填不创建虚假学习、真实备注修改/二次修正、交易对象缺失仍使用同备注分类、冲突不按多数票、不同备注不按交易对象强套、删除来源独立、停用/自建保护、旧空语义只读兼容与展示不虚构动作。

[2026-10-12历史验证](remark-category-verification-2026-10-12.json)记录当时命令和结果，不代表当前包重新运行。只使用虚构/既有回归夹具，不把附图私人样本写进代码。该次已按明确授权保数据覆盖并只读核对账单指纹，未写手机账单/触发真实模型或启动UI；覆盖成功不能宣称实际学习界面和后续采集已验收。见[安装记录](remark-category-overlay-2026-10-12.json)。69条缺原分类事实不在本次任务范围。

当前版本、实际验证及数据／设备边界统一见[PROJECT_STATUS](../PROJECT_STATUS.md)，不在学习正文维护另一份装机状态。
