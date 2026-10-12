<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 南枫记 P3 展示模型、金额文本与共享模态设计

## 目标

让用户可见的金额和流水行语义由统一展示层输出，避免页面自行格式化金额或从底层字段拼出另一套标题/备注。已完成的白色模态令牌与原生日期窗入口只补强契约，不重复实现。

## 边界

- 统一的是 UI 展示文本，不改变 `Double` 金额、换算、统计、去重、导入导出和备份协议。
- 用户金额始终保留两位小数；是否显示币种标记、千分位和零值留空由明确调用语义决定，不因空间自动缩写或四舍五入成整数。
- 图表坐标轴可使用整数刻度，但交易金额、汇总金额和明细金额必须两位小数。
- CSV/XLSX、图片报告、备份与 dedup key 的稳定序列化格式留在各自协议层，P5 再治理，不调用 UI 格式器。

## 所有者

- `MoneyText`：用户可见金额的唯一格式策略，固定 `Locale.US` 数字格式和两位小数；支持纯数字、人民币和按币种代码显示。
- `LedgerItemPresentation` / mapper：流水列表标题、第二行摘要、净额与退款摘要的唯一展示模型。
- `LedgerRemarkPolicy`：继续是用户备注与旧数据回退的唯一语义所有者；展示模型只能消费它。
- `SuishoujiColors.ModalSurface` 与 `showWhiteDatePicker`：继续是模态内容面和原生日期窗入口，不新增第二套 wrapper。

## 迁移范围

- 流水卡片改为只消费 `LedgerItemPresentation`。
- 首页、流水汇总、图表、消费日历、非消费事件、订阅、图片复核和设置中的用户可见金额改用 `MoneyText`。
- 编辑输入框使用 `MoneyText.editable` 生成初始/计算结果文本；解析输入仍保持现有规则。
- 数据层内部的金额键、退款证据、导入报告与导出文本不在 P3 修改。

## 契约

- `MoneyTextTest` 固定 `34.10`、千分位、CNY/HKD/USD、零值留空和负数结果。
- `LedgerItemPresentationTest` 固定用户备注覆盖、旧备注回退、净额和退款摘要。
- `MoneyDisplayBoundaryContractTest` 禁止 UI 重新出现常见货币格式字符串，并登记允许的图表轴/百分比格式。
- 既有 `ModalSurfaceContractTest` 必须继续通过。

## 验证边界

只运行 JVM、编译和打包；不安装模拟器或 Find N5。视觉字号、布局和颜色不改，因此不启动 Product Design QA。
