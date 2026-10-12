<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 南枫记 P6 物理模块边界评估设计

## 目标

根据当前真实依赖判断是否立即拆 Gradle 模块；无论是否拆分，都必须留下可自动验证的依赖方向和下一次复评门槛。

## 当前事实

- 工程只有 `:app`；领域目录 17 个生产文件中，`Money.kt` 与 `LedgerRemarkPolicy.kt` 仍直接依赖 Room `ExpenseEntity`。
- UI 仍有多处直接消费 Room 实体或数据层展示 DTO；ViewModel 的导航所有者又消费 UI 导航模型。
- 数据层当前不反向依赖 UI，这是已经具备的单向边界。

立即建立 `:domain`、`:data`、`:presentation` 会同时要求迁移实体读取模型、金额扩展、备注输入模型和导航模型，影响 P1–P5 刚稳定但尚未设备验证的链路。增加一个只装少数文件的空壳模块不能解决循环，反而制造虚假完成感。

## 决策

本轮不增加 Gradle 模块。先以 `ModuleDependencyBoundaryContractTest` 固定以下机械边界：

- 数据层不得依赖 UI、ViewModel 或 Activity。
- 领域层不得依赖 UI/ViewModel；现有 domain -> data 债务只允许两个登记文件，不得增长。
- UI 不得直接依赖 DAO、Room 实现或具体 Repository 实现。
- 任何新增跨层依赖必须先更新所有权地图和物理模块评估，不得静默扩散。

## 复评门槛

同时满足以下条件后再建立物理模块：

1. 领域金额与备注规则只消费领域输入模型，不再引用 `ExpenseEntity`；
2. UI/VM 消费稳定读取模型，不直接引用 Room Entity；
3. 导航与报告参数迁到明确的 presentation contract，消除 ViewModel -> UI 包依赖；
4. P1–P5 至少完成一次当前 APK 的设备回归，并有独立迁移窗口。

## 验收

- 评估文档包含当前证据、明确决策、允许债务和复评门槛。
- 依赖契约测试通过，构建通过。
- 不移动大批源码、不创建空壳模块、不做设备操作。
