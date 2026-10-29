<!-- nanfengji-contract-role: history -->
> [合同索引](contracts/README.md)。2026-10-25实际排错记录；当前规则仍以[采集合同](one-shot-capture-implementation.md)与[模型合同](screenshot-model-recording-contract.md)为准。

# 采集跳转回归与历史操作复盘

## 已确认结论

自动切回南枫记来自本对话Codex在2026-10-23修复快捷绑定丢失时新增的系统活动入口。不是用户操作、平台改版或本次中行页面造成。当前中行“待核对：分类”是不同阶段的结果：原页面已取图且没有跳转，五个模型均返回HTTP200及结构化部分信息，最终有效分类未确定。现有证据不能进一步区分原始categoryHint为空、无效标签或无可用学习匹配；未保存的原始响应不能凭空还原。

## 时间线与归因

| 时间 | 证据与行为 | 结论 |
| --- | --- | --- |
| 2026-09-13 | Git `2e9217b1` 引入missingFields及“分类”完整性要求 | 缺分类转备用／待核对不是本次新加 |
| 2026-10-11 | Git `5eb1410d` 引入canFinish／canResolveLearnedFields，并采用当前有效分类校验 | 允许明确个人学习补齐分类／收支类型，不能把任意未知字段直接猜成已知 |
| 2026-10-21 | 发布v1.0.20源码输入冻结 | 当前模型协调器、Provider提示与解析、唯一裁决器三文件与该发布快照哈希完全一致 |
| 2026-10-23 12:14:27 +08 | 本对话Codex报告原型解绑重连通过且不抢前台 | 只覆盖无既有账本后台任务的条件，结论外推不足 |
| 2026-10-23 12:16:32 +08 | 同一对话Codex工具补丁新增CaptureShortcutActivity及同名alias；未设置taskAffinity | NoDisplay不绘制窗口，但系统NEW_TASK仍可复用账本后台任务，产生本次回归 |
| 2026-10-23 12:27:24 +08 | 覆盖候选9e4d944a，验证包、数据、绑定 | 覆盖回执明确未执行主设备物理手势／跨平台账单验收，不能说全平台完整流程都已打通 |
| 2026-10-25 | 同一旧包在独立Android15中：先打开南枫记，再打开设置，系统快捷动作后MainActivity回到前台 | 捕获用户同类症状的原生红灯，补足上次漏测条件 |
| 2026-10-25 10:29:13 +08 | 真机系统以NEW_TASK启动旧快捷alias，中行页面随后被账本替换 | 与隔离复现同一入口故障；不是凭“当前已连接”推定原因 |
| 2026-10-25 10:30:31 +08 | 显式空taskAffinity的新包19d6a327覆盖真机 | 14103账单及已检查数据／身份／系统设置保持；随后用户触发中行实际取图成功且仍留在中行 |
| 2026-10-25 10:31:32 +08 | 中行处理结束为人工核对，界面显示五模型均未确认分类 | 截图→模型通路恢复；该笔自动写账未通过，不能写成全流程PASS |

Git作者字段统一配置为nanzhufeng，不能据此认定历史业务代码由用户本人手写。10月23日入口变更的执行者可由本对话工具操作直接归因；分类规则更早执行者目前只定位到提交，不猜测具体人或其他对话。

## 这次改动及验证

仅对快捷活动显式设置空taskAffinity，补源码说明和配置回归；保留同名组件、无障碍授权、已有快捷绑定、原窗口截图路径和安全门禁，没有更改模型、分类、写账或平台名单。旧候选与新候选原生系统实验分别失败／通过；新包真实取图成功并保持源页面，未配置模型时只显示待核对、不拉起主页。

1781项完整回归：1780通过／1既有夹具跳过；Android测试源码仅编译，Release构建与Lint通过（101 Warning／5 Information／0 Error），non-debuggable及历史兼容证书校验通过。此验收仍不能替代每家银行和交易App的真实页面。

## 平台范围与未确认项

本轮用户明确排除美团，其余此前明确平台补齐13项：支付宝、淘宝、京东、抖音、微信、中国银行、工商银行、招商银行、滴滴、高德、去哪儿、携程、拼多多，均已核实安装。当前仅中行取得本轮真实取图与模型返回证据；其余未逐页完成，不声称全部通过。

中行当前可见区域显示支付渠道与商场附言，尚不足以确认具体消费用途；完整原始模型分类字段未保留，不能仅凭金额、商场名猜消费分类。现有规则下允许待核对，不应把它当作网络失败或无障碍再次掉线。若要改变“未确定分类如何入账”，须明确新的业务规则，不能在排错中静默改成随意分类。银行密码、验证码、锁屏和系统禁止截图窗口继续不采集。

## 证据入口

- [本轮完整回执](../verification/capture-foreground-20261025-work/verification.json)、[平台矩阵](../verification/capture-foreground-20261025-work/platform-matrix.json)
- [原生红灯](../verification/capture-foreground-20261025-work/native-red.json)、[任务栈绿灯](../verification/capture-foreground-20261025-work/native-green.json)、[实际取图绿灯](../verification/capture-foreground-20261025-work/capture-native-green.json)
- [构建验证](../verification/capture-foreground-20261025-work/build.json)、[真机保数据覆盖](../verification/capture-foreground-20261025-work/phone/overlay-receipt.json)
- [10月23日操作摘录](../verification/capture-foreground-20261025-work/history-operation-excerpts.json)、[会话输出审计](../verification/capture-foreground-20261025-work/history-session-audit.json)、[与已发布模型代码对照](../verification/capture-foreground-20261025-work/released-model-input-comparison.json)

原始手机证据和历史工具摘录只保存在本地忽略目录；正文不包含账单金额、账户、交易明细或凭据。
