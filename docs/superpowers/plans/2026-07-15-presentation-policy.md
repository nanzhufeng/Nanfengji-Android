<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 南枫记 P3 展示模型、金额文本与共享模态 Implementation Plan

**Goal:** 建立用户可见金额和流水行的唯一展示策略，并用契约保护已统一模态入口。

## Task 1：金额策略

- [x] 写 `MoneyTextTest` 并确认缺少类型而失败。
- [x] 实现纯数字、人民币、币种、输入和零值留空格式。
- [x] 运行金额策略测试通过。

## Task 2：流水行展示模型

- [x] 写 `LedgerItemPresentationTest`，覆盖标题、第二行、备注、净额与退款。
- [x] 实现 mapper，并让 `ExpenseCard` 只消费展示模型。
- [x] 保留 `LedgerRemarkPolicy` 为备注唯一语义所有者。
- [x] 运行流水备注和展示模型测试。

## Task 3：迁移用户可见金额

- [x] 迁移首页、流水汇总、图表、消费日历和非消费事件。
- [x] 迁移订阅、图片复核、设置与编辑金额初始文本。
- [x] 不修改数据协议、去重键、导入报告和备份格式。

## Task 4：展示与模态契约

- [x] 新增 `MoneyDisplayBoundaryContractTest`，禁止 UI 私有货币格式。
- [x] 重跑 `ModalSurfaceContractTest`，确认白色模态与原生日期入口不回退。
- [x] 全局搜索只允许图表轴、百分比和非金额单位保留局部格式。

## Task 5：验证与交接

- [x] 重跑金额、流水、日历、分析、设置和模态定向 JVM 测试。
- [x] 运行 `:app:compileDebugKotlin :app:assembleDebug`。
- [x] 运行 `git diff --check`。
- [x] 更新所有权地图、交接和本计划；明确未做设备验证。
