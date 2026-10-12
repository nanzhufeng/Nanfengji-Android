<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

# 当前交接：刷新边界与前后台生命周期遗漏修复

## 当前结果（2026-10-09）

- 用户要求继续检查遗漏风险并修复。重点复查空窗口、前后台、页面销毁和筛选/保存后刷新；结果追加在 [读取复查报告](../read-refresh-audit-2026-10-09.md) 后续遗漏检查。
- 删除最后一条可见账单后，活跃窗口变空；旧汇总重发会再次启动分页，已改为复用仍活跃的窗口观察。新增回归先红后绿，保留同一窗口接收后续新增。
- 可见性绑定改为 PageReadLifecycleBinding 直接监听 STARTED：后台暂停聚合不依赖下一帧重绘，前台恢复读最新状态；导航切换解绑旧观察。首页/图表/流水过滤状态保留。
- Composition 最终销毁解除生命周期绑定、暂停首页图表、取消流水分页/窗口监听；普通编辑遮盖仍保留有界行窗口，保证已保存字段可到达。LifecycleRegistry 和 DAO订阅数回归覆盖即时暂停/恢复、关闭解绑与旧观察不再更新。
- 最终完整 testDebugUnitTest + assembleDebug + lintRelease：270 suites /1532 tests，0 failures/errors，1 skipped（缺真实回放文件），日志 /tmp/nanfengji-refresh-edge-final-verified.log（38秒），差异检查通过。红灯 /tmp/nanfengji-refresh-edge-red-confirmed.log。
- 无覆盖安装、发布、设备操作或 connectedAndroidTest。真机响应/帧率、实际大库、系统导航及服务风险保留；不能声称整个产品零遗漏或手机问题已消失。

## 指针与下一步

- [前轮读取实现](2026-10-09-before-refresh-edge-handoff.md)、[操作核对](../operation-responsiveness-audit-2026-10-09.md)、[全部反馈清单](../feedback-audit-2026-10-09.md)。
- 上下文已达HANDOFF，不继续扩展分支。下一步仅按当前明确授权交付正式验签包，验证今天流水、删最后一条后新增、编辑保存返回、前后台/内外屏切换及恢复，并记录真实耗时。主设备禁止Debug、卸载和清数据。
