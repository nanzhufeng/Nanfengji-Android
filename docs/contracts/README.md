<!-- nanfengji-contract-role: index -->
> 当前合同统一路由；[合同索引](README.md)。

# 南枫记当前合同索引

## 适用边界与优先级

本索引是当前项目合同的统一路由，不复制各领域正文。用户当前明确要求及全局硬门禁优先；项目AGENTS保存长期执行规则，以下领域正文各自拥有明确范围。代码与适用测试证明工程事实；合同代表确认规则，发现实现不同应记录差异，不能凭代码存在擅自改变用户要求。

所有文档标为“长期执行规则 / 领域合同 / 状态快照 / 维护流程 / 领域参考 / 历史记录”。历史、版本验收、旧计划、草案和问题复盘不能提供当前操作授权，也不能复活退役功能。当前文档中的已注明历史段落同样不是现行规则。新规则先更新唯一正文，其他入口只路由。

## 唯一领域正文

| 领域 | 唯一正文 | 范围 |
| --- | --- | --- |
| 产品 | [product-brief](../product-brief.md) | 目标、当前输入方向及退役边界 |
| 架构 | [architecture-governance](../architecture-governance.md) | 所有者、依赖、写入/读取、日期/汇率/证据；历史OCR模块仅解释来源 |
| 采集实施 | [one-shot](../one-shot-capture-implementation.md) | 系统入口、窗口安全、会话/同意/取消/恢复 |
| 模型输入与字段学习 | [model contract](../screenshot-model-recording-contract.md) | 原图、路由、字段、学习匹配、最终备注、费用/审计、人工确认；历史自动页面筛选不适用当前入口 |
| 备注分类学习 | [remark learning](remark-category-learning.md) | 备注特征、真实编辑差异、精确记忆、上下文与冲突；替代交易对象独断 |
| 分类 | [category-system](../category-system.md) | 稳定身份、运行目录、精确退役名、自建保护与事故边界 |
| 反馈 | [dynamic-island](../dynamic-island-feedback.md) | 实际阶段、挂载、终态、取消与提示动作 |
| 批量分类 | [batch editing](../batch-category-editing.md) | 图表明细选择、连续编辑和保存等待 |
| 主题 | [dark-skin](../dark-skin.md) | 本项目主题/控件当前规则；旧验收不冒充现状 |
| 共享UI | [UI母版](../development-reference/02-ui-design-reference.md) | 项目共享几何、层级、材质与状态连续；跨平台需适配 |
| 文件与备份 | [data transfer](data-transfer-and-backup.md) | 可回导协议、完整恢复与证据，不授权分类事故整库恢复 |
| 账号与云 | [accounts/sync](accounts-and-sync.md) | 配置/账号/恢复码/冲突/加密与服务验证边界 |
| 构建与交付 | [delivery](build-and-delivery.md) | 凭据、冻结、证书、设备门禁、快照/发布与回读 |
| 长期执行 | [AGENTS](../../AGENTS.md) | 启动、范围、安全、验证、停止与文档分层 |

分类匹配读分类合同，模型能否入账读模型合同，窗口能否采集读实施合同，保存/查询路径读架构；不能因一份文档称“唯一权威”扩大到其他领域。平台服务名和源码字段保留原标识，中文沟通统一称内部实体“交易对象”，界面只用分类、平台、备注。

## 状态与维护

[PROJECT_STATUS](../PROJECT_STATUS.md)是当前能力与验证快照，[CURRENT_HANDOFF](../CURRENT_HANDOFF.md)只接续当前任务。完整历史见[开发档案](../南枫记完整开发档案.md)，跨项目入口仍为[development-reference](../development-reference/README.md)，项目Skill只是流程，不另立业务规则。

每次新增/修改规则：确认领域→修改唯一正文→更新来源和相邻入口→登记历史/状态边界→运行[合同检查](../../.agents/skills/sync-nanfengji-docs/scripts/check_contract_registry.py)和文档链接/业务输入检查。新增Markdown须在[registry.json](registry.json)登记类型和权威路径。检查保证结构/已知冲突短语不回流，不能代替语义或业务测试。

[本地checkpoint增量沉淀](checkpoint-experience-audit-2026-10-18.md)与[最终回归](checkpoint-regression-2026-10-18.json)单独记录提交与验证，不取代领域正文。[最近语义审计](audit-2026-10-25.md)记录已修正冲突、源码依据、范围、验证与未确认项；[2026-10-20审计](audit-2026-10-20.md)、[2026-10-19审计](audit-2026-10-19.md)、[2026-10-18审计](audit-2026-10-18.md)、[2026-10-17审计](audit-2026-10-17.md)与[2026-10-12审计](audit-2026-10-12.md)保留历史，不能替代当前复查。

registry中的source_bindings只绑定当前所有者文件，不证明其中行为正确；latest_semantic_audit只指向已注册历史记录。所有contract／rule必须归属现行owner，自身为权威；其他authority不得终止于history或形成引用环。

现有非registry的合同JSON是日期验收／覆盖／源码摘要等结构化证据，不提供现行规则或设备授权；新增规则型JSON须显式登记其责任与校验，不借报告文件形成第二权威。

检查顺序：先运行检查工具的隔离测试，再运行check_contract_registry.py，最后validate_docs.py --check-anchors并传适用source-inputs清单和全部注册Markdown。锚点检查覆盖ATX标题、重复标题后缀及HTML id，跳过代码块示例；不验证引用式链接、外部链接或自然语言事实。

历史已提交代码固化见[2026-10-20增量checkpoint](checkpoint-experience-audit-2026-10-20.md)、[813项输入](checkpoint-source-inputs-2026-10-20.json)及[最终回归](checkpoint-regression-2026-10-20.json)；原[2026-10-19 checkpoint](checkpoint-experience-audit-2026-10-19.md)保留日期。这些记录不产生第二套业务规则，也不授权重复装机或发布；当前工作区及最新已验输入从[状态](../PROJECT_STATUS.md)读取，不以813项旧清单代替后续增量。

2026-10-20启动、21日完成的[完整项目复盘](../南枫记完整开发档案.md)与[结构化摘要](project-retrospective-2026-10-21.json)覆盖当时的代码／文档／配置／测试和两套本地Git历史；该次仅文档／Skill，应用门禁复用原时间。档案记录实现和证据，不成为另一份业务规范。

[2026-10-25采集跳转回归复盘](../capture-foreground-regression-2026-10-25.md)记录10月23日入口改动的任务栈缺陷、原生复现、真机中行验收和当时其余13平台尚未完成的范围；后续分层收口见[状态](../PROJECT_STATUS.md)，不改变现行分类或采集安全规则。

当前已提交代码见[2026-10-25增量checkpoint](checkpoint-experience-audit-2026-10-25.md)、[823项输入](checkpoint-source-inputs-2026-10-25.json)和[回归复用／新门禁回执](checkpoint-regression-2026-10-25.json)。同输入已完成的应用门禁保留原时间；本次只补提交覆盖与文档固化，不复跑合同语义审计或设备验收。
