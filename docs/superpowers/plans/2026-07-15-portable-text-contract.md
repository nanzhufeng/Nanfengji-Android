<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 南枫记 P5 导入、导出与备份文本保真 Implementation Plan

**Goal:** 用一个可空文本契约统一文件边界的未设置、明确清空和真实值语义。

## Task 1：失败用例

- [x] 写 `OptionalTextFieldContractTest`。
- [x] 扩展便携流水测试，证明未设置值不应混入展示回退文本，显式文本应精确保留。

## Task 2：统一 CSV/XLSX

- [x] 实现 `OptionalTextFieldContract`。
- [x] `PortableLedgerFormat` 只编码真实 `userRemark`。
- [x] CSV/XLSX 通过同一契约解码并保留旧版本兼容和行级诊断。

## Task 3：统一便携 ZIP 与完整备份边界

- [x] 便携 ZIP 使用同一编码/解码契约，不再调用展示策略。
- [x] 完整备份保留 JSON nullable 精确保真和旧字段缺失兼容。

## Task 4：机械护栏

- [x] 新增 `PortableTextBoundaryContractTest`，禁止文件协议依赖 `LedgerRemarkPolicy`。
- [x] 机械确认 CSV、XLSX、便携 ZIP 只通过共享契约解释 `userRemarkSet`。

## Task 5：验证与交接

- [x] 重跑可空文本、CSV、XLSX、便携 ZIP、完整备份与恢复定向 JVM 测试。
- [x] 运行 `:app:compileDebugKotlin :app:assembleDebug`。
- [x] 运行格式扫描和 `git diff --check`。
- [x] 更新所有权地图、交接与本计划，明确未执行真实恢复。
