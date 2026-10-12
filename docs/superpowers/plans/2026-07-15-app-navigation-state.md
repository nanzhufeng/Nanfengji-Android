<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 南枫记 P2 导航与页面状态统一 Implementation Plan

> 使用已确认的增量架构治理方案执行；单主代理，不启用子代理，不自动暂存或提交。

**Goal:** 建立唯一导航状态所有者，移除 `MainActivity` 的页面布尔开关，并机械固定“系统返回保留、底部导航重置”规则。

**Architecture:** `AppNavigationViewModel` 持有根标签、流水日期参数和覆盖页栈；`SaveableStateHolder` 保存现有页面内部状态；`MainActivity` 只渲染和转发动作。

## Task 1：导航模型与失败测试

- [x] 新增 `AppNavigationViewModelTest`，覆盖栈、系统返回、底栏和业务跳转。
- [x] 运行测试，确认导航类型尚不存在而失败。
- [x] 新增 `MainTab`、`AppOverlay`、`AppNavigationState` 与 `AppNavigationViewModel`。
- [x] 运行模型测试通过。

## Task 2：迁移 MainActivity 根导航

- [x] 使用 Compose `viewModel()` 获取唯一导航所有者并观察状态。
- [x] 用 `topOverlay` 替换备份、订阅、分类、编辑和报告详情布尔/可空变量优先级。
- [x] 用 `selectedTab/ledgerDateFilter` 替换根导航局部状态。
- [x] 所有打开、关闭、返回和业务跳转只调用导航 ViewModel。

## Task 3：固定页面状态连续性

- [x] 用 `SaveableStateHolder` 和稳定 key 包裹根页面与覆盖页。
- [x] 系统返回只移除退出页 key；下层页面 key 保持。
- [x] 底栏点击移除目标根页面 key，并调用目标页面的显式默认状态重置。

## Task 4：升级架构契约

- [x] 先改写 `FoldableStateContractTest`，要求导航 ViewModel 且禁止旧局部变量。
- [x] 新增 `AppNavigationBoundaryContractTest`，扫描旧页面开关和直接根状态赋值。
- [x] 运行契约测试并修复所有真实旁路，不通过字符串规避扫描。

## Task 5：最小充分验证与文档

- [x] 运行导航、折叠、日历、流水交互和编辑草稿定向 JVM 测试。
- [x] 运行 `:app:compileDebugKotlin :app:assembleDebug`。
- [x] 运行 `git diff --check` 和导航状态全局搜索。
- [x] 更新 `architecture-governance.md`、`CURRENT_HANDOFF.md` 与本计划复选框。
- [x] 明确记录未做模拟器/Find N5 验证，再进入 P3。
