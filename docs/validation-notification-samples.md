<!-- nanfengji-contract-role: history -->
> 历史通知样本／设备记录：原实时监听状态与MVP规则仅属于原日期，不代表当前Release；[合同索引](contracts/README.md)。当前入口读[架构地图](architecture-governance.md)。

# Notification Sample Validation

> ## 2026-07-13 当前范围调整（优先）
>
> 用户已明确：不再为补齐真实系统通知样本投入当前开发时间。当前 `AndroidManifest.xml` 已移除 `ExpenseNotificationListenerService`，新通知不会进入解析、通知证据或账本。保留本文件的合成样本、受支持包边界和诊断记录仅为历史兼容；禁止据此扩张自动入账规则或重新开启监听。截图 + OCR 的证据链、去重与图片导入闭环优先。
>
> 下方“监听器在线”“通知已开启”等内容是 2026-07-11 的历史设备状态，已不代表当前安装包；当前动态事实见 `docs/CURRENT_HANDOFF.md`。

Device: OPPO Find N5
ColorOS version: 待真实样本时补记
App version: 0.1.0
Date: 2026-07-11

## 设备接入状态

> ### 2026-07-11 实机补充（优先）
>
> - Find N5 上南枫记的 `NotificationListenerService` 已在系统“Live notification listeners”中在线，支付宝 App 级安卓通知也处于允许状态。
> - 实际支付宝付款“苏州供电公司 · 付款成功 ¥10.00”只出现在支付宝 App 内消息；`notification_evidence` 没有 `com.eg.android.AlipayGphone` 新行，系统状态栏也没有该支付事件。结论：该样本不具备第三方通知捕获条件，不能用来否定解析器，也不能标为支付宝真实通知回归。
> - 当前监听器会记录 Clash 等无关通知；在来源白名单修复前，数据库中的无关 `REQUIRES_REVIEW` 行不属于平台样本。

- 南枫记通知读取权限：已开启。
- 支付宝、京东商城、京东金融/白条：本轮已恢复 App 级通知；系统页只显示默认/静默通道，不能证明营销与交易已分离。
- 微信、美团：检查时已允许通知。
- 工商、中信、北京银行等银行 App：本轮保持关闭，未改动。
- 当前表中的样本仍是 `SYNTHETIC`，不代表已获得真实 Find N5 通知文本。

## Samples

| Source | Package / channel | Scenario | Quality | Raw notification text | Parsed amount | Parsed merchant | Event type | Decision | Included in spending | Evidence id | Result |
|---|---|---|---|---|---:|---|---|---|---|---:|---|
| 支付宝 | `com.eg.android.AlipayGphone` / 待采样 | 消费 | SYNTHETIC | 付款成功，商家与金额 | 43.80 | 鸭喜香轻柠茶 | EXPENSE | IMPORTED | true |  | JVM 回归 |
| 微信支付 | `com.tencent.mm` / 待采样 | 消费 | SYNTHETIC | 收款方、金额、支付成功 | 32.00 | 星巴克中国 | EXPENSE | IMPORTED | true |  | JVM 回归 |
| 京东白条 | `com.jd.jrapp` / 待采样 | 消费 | SYNTHETIC | 白条支付成功，交易金额 | 599.00 | 京东自营 | EXPENSE | IMPORTED | true |  | JVM 回归 |
| 京东白条 | `com.jd.jrapp` / 待采样 | 还款 | SYNTHETIC | 白条自动还款成功 | 599.00 |  | REPAYMENT | IMPORTED | false |  | JVM 回归 |
| 美团月付 | `com.sankuai.meituan` / 待采样 | 消费 | SYNTHETIC | 月付支付成功 | 42.80 | 美团外卖 | EXPENSE | IMPORTED | true |  | 既有样本 |
| 美团月付 | `com.sankuai.meituan` / 待采样 | 还款 | SYNTHETIC | 月付自动还款成功 | 42.80 |  | REPAYMENT | IMPORTED | false |  | 既有样本 |
| 支付宝 | `com.eg.android.AlipayGphone` / 待采样 | 处理中 | SYNTHETIC | 缴费机构处理中，预计48小时到账 | 100.00 |  | ABNORMAL | REJECTED_PENDING | false |  | JVM 回归 |
| 退款 | 支付来源待采样 | 退款 | SYNTHETIC | 退款成功，已退回 | 43.80 | 鸭喜香轻柠茶 | REFUND | IMPORTED | false |  | JVM 回归 |
| 转账/充值 | 支付来源待采样 | 非消费 | SYNTHETIC | 转账已完成 | 200.00 |  | TRANSFER | IMPORTED | false |  | JVM 回归 |

## MVP Rules To Verify

- 京东白条消费应为 `EXPENSE`，且 `includedInSpending = true`。
- 美团月付消费应为 `EXPENSE`，且 `includedInSpending = true`。
- 白条、月付、信用卡还款应为 `REPAYMENT`，且 `includedInSpending = false`。
- 退款应为 `REFUND`，且 `includedInSpending = false`。
- 转账、充值应为 `TRANSFER` 或 `ABNORMAL`，且 `includedInSpending = false`。
- 同一笔支付通知在 10 分钟窗口内不应重复生成多条消费记录。
- 所有收到的通知都要保存本地证据；未知来源、缺字段、处理中和失败通知写证据但不写流水。
- 新真实样本必须保留包名、通知渠道 id、标题、正文和时间；可打码手机号、地址、订单号。只有追加为 `REAL_FIND_N5` 后才能扩展自动入账规则。
