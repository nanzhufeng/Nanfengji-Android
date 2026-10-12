<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 南枫记 P5 导入、导出与备份文本保真契约

## 目标

统一文件边界对可空用户文本的三态语义：

1. `null`：历史记录没有该字段或用户从未设置；
2. `""`：用户明确清空；
3. 非空字符串：用户设置的真实值，便携往返不由展示策略改写。

## 设计

- 新增纯 Kotlin `OptionalTextFieldContract`，统一把可空文本编码为 `isSet + value`，并统一解码合法/非法状态。
- 便携 CSV、XLSX 和旧版便携 ZIP 共用该契约；`userRemarkSet=false` 时 `value` 固定为空，禁止写入列表展示回退文本。
- 完整备份继续使用 JSON 原生 nullable 字段：字段缺失兼容旧版 `null`，显式空串保持空串，不增加冗余状态列。
- `rawText`、原始证据、账户和商户仍按各自既有字段精确保留；展示用 `LedgerRemarkPolicy` 不得进入文件协议。

## 兼容性

- 不提升便携格式版本：旧文件中 `userRemarkSet=false` 时 value 本就不具语义，新实现仍按 `null` 读取。
- 旧 schema 1 或旧 ZIP 缺少备注状态列时仍读为 `null`。
- 非法状态标记继续产生行级诊断（CSV/XLSX）或拒绝归档（便携 ZIP）。

## 验收

- `null`、显式空白和真实文本在 CSV、XLSX、便携 ZIP、完整备份各自往返语义一致。
- 文件协议源码不再调用 UI/列表备注展示策略。
- 不安装 APK、不执行真实恢复、不改数据库。
