<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 南枫记 P6 物理模块边界评估 Implementation Plan

**Goal:** 以当前依赖事实决定是否拆 Gradle 模块，并把结论落实为自动化边界。

## Task 1：依赖审计

- [x] 核对 Gradle 模块、domain -> data、data -> UI、UI -> Room 实现和 ViewModel -> UI 依赖。
- [x] 记录立即拆分的迁移面和风险。

## Task 2：失败契约

- [x] 新增 `ModuleDependencyBoundaryContractTest`。
- [x] 在缺少正式评估记录时确认测试失败。

## Task 3：落实决策

- [x] 写 `docs/physical-module-evaluation.md`，明确本轮拆分或延期及证据。
- [x] 固定数据层单向依赖、domain 现有债务上限和 UI 禁止实现依赖。
- [x] 写清物理拆分复评门槛，禁止增加空壳模块。

## Task 4：验证与交接

- [x] 重跑模块边界及 P1–P5 架构契约。
- [x] 运行 `:app:compileDebugKotlin :app:assembleDebug`。
- [x] 运行依赖扫描和 `git diff --check`。
- [x] 更新架构地图、SOP、交接与本计划，明确未做物理拆分和设备验证。
