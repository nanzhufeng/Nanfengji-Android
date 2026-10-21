<!-- nanfengji-contract-role: history -->
> 当前项目档案与历史证据路由，不另立业务规则；[合同索引](../contracts/README.md)。

# 南枫记完整开发档案

## 1. 本轮复盘范围与证据基准

2026-10-20按用户要求全面统一现行合同。262份既有Markdown全部做注册／链接检查，35份非历史文档核对角色和正文，14权威入口按源码／原验证分领域复核；227份原历史文件保持原字节。第一方文件、可达Git和配置脚本仅盘点／结构与关键链路核对，不宣称逐行安全审计。[本次审计](../contracts/audit-2026-10-20.md)及[机器摘要](../../verification/contracts-unification-20261020-work/verification.json)。

本档案原2026-10-19的完整内容、技术栈表、Git里程碑、失败过程、测试资产与冲突表逐项保存在[整理前完整快照](../archive/2026-10-20-before-contract-unification-南枫记完整开发档案.md)，不删除独有知识；当时“当前／最近／UNKNOWN”均按其日期阅读。最新能力、版本、候选、装机与服务缺口只由[PROJECT_STATUS](../PROJECT_STATUS.md)持有。

## 2. 项目目标、用户任务与边界

本地优先Android个人账本；主动窗口原图模型、手工／图片／表格输入汇入统一事实，可纠错与追溯。目标及退役边界只由[产品合同](../product-brief.md)持有，不用旧普通截图／相册发现路径覆盖当前用户意图。

## 3. 技术栈、平台与配置

实际版本由[App构建](../../app/build.gradle.kts)、[根构建](../../build.gradle.kts)、[settings](../../settings.gradle.kts)与[wrapper](../../gradle/wrapper/gradle-wrapper.properties)持有。当前API29可安装、主动取窗API34要求分开；Room schema和迁移以[AppDatabase](../../app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt)为准。原依赖版本表保留在历史快照，不在两处手工同步。

## 4. 工程目录与源码边界

`domain`持有规则／合同，`data`适配存储／系统／服务，`ui`／`viewmodel`消费统一状态；Application为组成根，Activity／DataTransfer负责平台协调。实际目录和安全边界见[Context](../context.md)；test为本地回归，androidTest仅编译，debug不能部署主设备，verification与artifacts不是公开源码。

## 5. 架构、核心模块与唯一所有者

唯一概念所有者、生产消费者、普通写入与恢复特权、日期滚轮／范围草稿及图表展示均登记于[架构地图](../architecture-governance.md)。不在本档案复制第二套表。

## 6. 核心数据流与失败边界

主动窗口／会话读[采集实施](../one-shot-capture-implementation.md)，结构化候选／费用读[模型合同](../screenshot-model-recording-contract.md)，学习读[备注学习](../contracts/remark-category-learning.md)，人工／文件／恢复读[文件合同](../contracts/data-transfer-and-backup.md)，云读[账号合同](../contracts/accounts-and-sync.md)。提示只消费真实终态，回调、写入、挂载和安装各自证明自身。

## 7. 关键决策、原因与权衡

原图模型与手动OCR分流、稳定分类身份、主账本先成立而派生学习可恢复、协议与展示分开、共享UI和精确冻结是仍适用的选择；原因、权衡与当时证据见[原决策表](../archive/2026-10-20-before-contract-unification-南枫记完整开发档案.md#7-关键决策原因与权衡)，现行规则仍回所属领域。

## 8. 开发过程与Git里程碑

完整Git里程碑保留在[原时间线](../archive/2026-10-20-before-contract-unification-南枫记完整开发档案.md#8-开发过程与git里程碑)。合同审计阶段核对当前分支252条／全部本地引用可达253条项目提交、41个本地引用；未fetch、不读reflog／不可达对象，也未把提交标题当行为证明。[元数据](../../verification/contracts-unification-20261020-work/git-all-history.tsv)。

## 9. 踩坑、修复与证据边界

分类迁移身份事故、旧闭包保存、派生学习核对、取消网络、日历容量、阴影合成和备份／回滚的原问题与证据保留在[原问题表](../archive/2026-10-20-before-contract-unification-南枫记完整开发档案.md#9-踩坑修复与证据边界)。新增纠正：升级前指定三次解绑已定位为外部UiAutomation接管，详见[采集实施](../one-shot-capture-implementation.md#诊断失败和可取消性)；不把后来证据反写成当时已经知道，也不外推所有故障。

## 10. 测试资产与实际验证

历史测试清单及运行项见[原测试章节](../archive/2026-10-20-before-contract-unification-南枫记完整开发档案.md#10-测试资产与实际验证)，最新执行／跳过／安装边界只看状态。静态@Test数量、JVM／真实Room、Android测试源码编译、像素、设备与服务分层；此前合同审计为纯文档，没有重跑应用测试或构建；后续checkpoint的最终回归另见[2026-10-20回执](../contracts/checkpoint-regression-2026-10-20.json)。[测试流程](../../.agents/skills/test-nanfengji/SKILL.md)。

## 11. 构建、签名与部署

步骤只由[交付合同](../contracts/build-and-delivery.md)和[质量参考](../development-reference/04-quality-and-delivery-reference.md)维护。冻结源码／APK、现装签名、安装回读与独立GitHub历史分开，不从历史命令取得授权；主设备禁UiAutomation接管，禁止全部connected测试。

## 12. 文档与代码冲突登记

[2026-10-20审计](../contracts/audit-2026-10-20.md)记录旧来源→源码／验证→处理→未确认项；[2026-10-19审计](../contracts/audit-2026-10-19.md)及更早快照只保留历史。结构门禁不证明自然语言或业务全正确，发现目标与实现差距仍须明列。

## 13. 已知问题、技术债与后续路线

唯一当前清单见[状态缺口](../PROJECT_STATUS.md#verification-gaps)：学习原历史PARTIAL、启动ANR、69条分类缺原值、新饮食分类未定、岛外点击未实现、全皮肤／真实服务与长期设备矩阵、大文件／迁移schema导出／发布脚本风险。不为合同整洁把未实现目标标为完成，也不暗加业务重构。

## 14. 长期维护与跨项目复用入口

每次从[AGENTS](../../AGENTS.md)、状态、当前交接、[合同索引](../contracts/README.md)进入；项目五类Skill维护开发／排错／测试／审查／文档同步方法。跨项目从[参考母版](../development-reference/README.md)与[可迁移经验](../可迁移开发经验.md)选择方法，重新验证目标平台／数据与授权。

## 15. 增量与维护索引

原[2026-10-19 checkpoint](../contracts/checkpoint-experience-audit-2026-10-19.md)及完整复盘保留原日期；此前合同审计仅统一合同／状态归属；随后按用户要求建立[2026-10-20代码checkpoint及正式沉淀](../contracts/checkpoint-experience-audit-2026-10-20.md)，代码744ef6331e3334959aa4f99b52cdf52150a7c9f9、最终回归和文档提交分开；不新增功能、重新安装、发布或同步到其他项目。后续只在唯一正文更新规则，验证和同步状态回状态页，避免多处复制易漂移的数量与哈希。
