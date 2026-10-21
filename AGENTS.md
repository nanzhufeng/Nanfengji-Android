<!-- nanfengji-contract-role: rule -->
> 长期执行规则；当前事实读[状态](docs/PROJECT_STATUS.md)，领域正文从[合同索引](docs/contracts/README.md)选择。

# 南枫记长期开发契约

## 启动与范围

- 先读本文件、状态和任务相关[交接](docs/CURRENT_HANDOFF.md)，确认App目录、实际Git根、代码基线和WIP。默认单主代理，未经南烛枫明确同意不新增子代理。
- 保护已有修改及未跟踪成果；未经明确授权禁止reset、restore、checkout、clean、stash或覆盖未知内容。Git先统计再限路径读，大文件只读相关片段；阶段切换执行用户级上下文门禁。
- 每轮明确目标、允许范围及验收；两次最小修复无效即停止叠补丁并记录证据／未知。达到本轮范围即停止，不自动开启设备、服务或发布任务。
- 工程事实以源码和适用验证为准；旧聊天、提交标题及类名不证明入口启用。未完成用户要求保留为缺口，复用旧验证不刷新其时间。

## 数据与交互

- 所有者按[架构地图](docs/architecture-governance.md)：普通账本修改经LedgerMutationService，读取经统一查询；恢复／清空及事故修正只走登记特权流程。UI不直访DAO，输入适配器不另立裁决。
- 保护金额／币种／日期、人工修正、可空文本和证据关联；最终备注与原始证据分开。订单身份与组合去重按领域合同，不按同金额猜重复，不以履约状态独断录入。
- 分类身份独立于名称和顺序；改名、停用、自建同名及退役名按[分类合同](docs/category-system.md)。缺原值不猜改、不盲逆迁移；原审计事实不由派生缓存重写。
- 界面保持分类、平台、备注；内部店铺／服务方统一称交易对象，不新增必填输入。采集与学习分别按[实施](docs/one-shot-capture-implementation.md)／[模型](docs/screenshot-model-recording-contract.md)／[学习](docs/contracts/remark-category-learning.md)；不借旧文档复活退役功能。
- 系统Back保留任务，底栏是显式重置边界。共享名称／顺序／图标、标题／返回／动作与明暗分区按[UI合同](docs/development-reference/02-ui-design-reference.md)及其全局唯一正文，保留用户确认的产品例外。

## 验证、设备与交付

- 日常选相关行为回归；交付门禁见[构建与交付合同](docs/contracts/build-and-delivery.md)。领域、真实存储、测试源码编译、构建、像素／页面、模拟器／真机／真实服务及远端分别报告；纯文档不触发应用构建或设备。
- 永久禁止任何connected*AndroidTest，不通过序列号、变量或脚本绕过。主设备禁止Debug／仪器／辅助测试包、自动部署、卸载、清数据及wipe-data，禁止uiautomator dump／UiAutomation等抑制已有无障碍服务的接管排错；模拟器只使用本任务独立空闲目标，多图先联系表。
- 主设备安装须当前明确授权，只允许核验包名／版本／non-debuggable／现装兼容证书及SHA后的Release保数据覆盖；唯一临时路径、pm install -r --user 0、回读与精确清理，不自动启动UI或改系统设置，不卸载绕过签名差异。
- 签名优先完整NANFENGJI_SIGNING环境变量，备用用户Gradle的App专属命名空间；历史兼容证书与独立生产身份分开。凭据、真实账本和原图不入Git／日志。
- 源码输入、Git索引覆盖、冻结APK、装机和远端发布分别核对；重建／重签是新候选。独立GitHub与父仓库历史不混推；显式候选排除私密配置、验证资产、缓存和APK，ignore不代表已跟踪数据安全。

## 文档与方法

- 领域正文唯一；状态持有当前能力／基线／验证，交接只接续任务，版本和测试数量不写入本文件或Skill。历史记录不提供操作授权。
- 完整复盘先盘点全部第一方代码／配置／测试／文档及适用Git历史；结构扫描不等于逐行审计。结论关联代码、适用验证或Git记录；无证据的动机／原因标为UNKNOWN，冲突保留来源；新增Markdown登记registry并检查链接／锚点及输入保真。
- 开发、排错、测试、审查、同步分别读[项目Skills](.agents/skills)；档案见[完整开发档案](docs/南枫记完整开发档案.md)，跨项目从[参考母版](docs/development-reference/README.md)和[迁移经验](docs/可迁移开发经验.md)进入。项目维护不自动扩张到全局规则、记忆或其他项目。
