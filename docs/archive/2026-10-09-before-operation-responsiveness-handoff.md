<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

# 当前交接：账单删除延迟优化

## 当前结果（2026-10-09）

- 用户反馈列表点击删除后消失慢。已定位删除事务先调用 EvidenceLinkIntegrityService，旧实现读出全部截图/通知证据正文，再逐条筛选和 UPDATE；证据量增加会增加删除提交前的读取、分配和写入成本。列表仍等待真实事务提交后刷新。
- ScreenshotEvidenceDao、NotificationEvidenceDao 新增 detachExpense 定向批量 UPDATE，按 linkedExpenseId 只解除当前账单关联。EvidenceLinkIntegrityService 改为两条 SQL，不加载全库正文、不逐条更新。保留原始证据、原原因和待核对状态，不移出删除事务；无数据库版本/数据迁移变化。
- 先红后绿：新增拒绝全量证据读取的删除回归，原实现失败，优化后通过。真实 Room 覆盖删除提交失败全量回滚、IMPORTED/DUPLICATE 证据解除、正文保留、原因追加及其他账单不受影响。
- 定向 testDebugUnitTest：40 tests，0 failures/errors/skipped，日志 /tmp/nanfengji-delete-room-final.log（17秒）。生产源码 assembleDebug、lintRelease 通过，日志 /tmp/nanfengji-delete-green.log（65秒）；后续只增强真实 Room 测试。差异检查通过。红灯 /tmp/nanfengji-delete-red.log。
- 未安装或操作手机、未测 OPPO 点击到消失的实际耗时；减少删除提交前成本已由代码与回归证明，不宣称具体毫秒速度或真机验收完成。没有预先隐藏尚未提交的账单，也未弱化失败回滚。

## 历史指针

- 上轮全部反馈核对及遗留风险：[归档](2026-10-09-before-delete-latency-handoff.md)、[核对清单](../feedback-audit-2026-10-09.md)。
- 下一步仅按用户当前明确授权安装正式验签包并检查实际删除反馈；禁止 connectedAndroidTest、主设备 Debug/清数据。
