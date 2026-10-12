<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 首页消费详情入口设计

## 目标

让首页“今天消费”和“本周消费”成为语义完整的消费详情入口：范围准确、只显示支出、打开后不需要展开分组即可阅读明细。

## 已确认根因

首页当前只调用 `AppNavigationViewModel.navigateToLedger(LedgerDateFilter)`。日期范围随后由 `LedgerDateRanges` 解析，但 `LedgerInteractionState` 会保留通用流水页的按月分组状态；`CapturePanelScreen` 也只自动展开一个分组。首页入口没有把 `LedgerQuery.includedInSpending` 设为 `true`，因此收入或不应计入消费的流水仍可进入详情。

## 交互规格

| 首页入口 | 查询范围 | 展示 |
| --- | --- | --- |
| 今天消费 | 当前时区当天的 `[00:00, 次日00:00)`，且 `includedInSpending=true` | 直接显示当天支出明细，不显示可折叠分组卡 |
| 本周消费 | 当前周周一至下周一的 `[00:00, 00:00)`，且 `includedInSpending=true` | 按本周的每天显示日期、当日支出与对应明细；不显示月度或折叠分组 |

- 明细仍可进入既有编辑页；本次不改变账本写入、分类、金额、备注或通用流水页功能。
- 消费详情入口不显示会把语义带离当前范围的通用分组/范围筛选控件。
- 底部“流水”显式进入时仍重置为既有通用流水入口；系统返回仍保留既有页面状态规则。
- 读取继续通过 `LedgerQueryRepository` 和已有最多 300 条的 `LedgerWindow`，不读取完整账本。

## 架构边界

- `AppNavigationViewModel` / `AppNavigationState` 是入口意图的唯一所有者：区分通用流水与首页消费详情。
- `LedgerViewModel` 是查询过滤与有界明细窗口的唯一所有者；新增的消费范围必须映射为 `LedgerQuery.includedInSpending=true`，不得由 UI 二次过滤实体。
- `CapturePanelScreen` 只按入口意图选择“通用分组”或“平铺日明细”表现，不能自行推断日期或支出语义。

## 验收与停止条件

1. 定向测试证明今天/本周入口分别传递精确范围、仅消费查询和正确的展示模式。
2. 定向测试证明首页消费详情不走折叠分组，通用流水仍保留既有分组能力。
3. 运行受影响的 JVM 测试与 Debug 构建；构建证据不表述为设备验收。
4. 完成后停止，不扩展到本年、全部、图表或其他入口；设备覆盖安装须沿用或重新取得明确授权。
