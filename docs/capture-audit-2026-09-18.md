<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](contracts/README.md)。

# 采集与近期功能缺陷检查 · 2026-09-18

本轮检查已有截图采集、模型处理、去重、待核对、灵动岛，以及批量分类和主题相关回归。保留现有模型识别，不修改真实账本、不调用真实模型、不安装主设备。本记录不代表一键采集 P1–P4 已实现。

## 已修复及证据

| 问题 | 修复 | 验证 |
| --- | --- | --- |
| 结果提示等待超时后，主线程恢复仍补弹旧成功提示 | `ScreenshotCaptureOverlay` 在排队和延迟挂载两个阶段检查请求有效性 | Robolectric 真实窗口测试先失败；修复后超时不挂载、正常请求仍显示成功 |
| 取消延迟结果提示后，“采集中”的安全退出计时被移除 | 保留原处理提示安全时限，只有新提示实际挂载时才替换计时 | 追加回归先复现滞留；修复后取消时不弹成功，处理提示仍按时退出 |
| 连续修改分类且前次学习未完成时，将中间人工分类错记为模型原分类 | 保存时沿用持久化的原分类快照；改回原分类时清除未提交学习 | 真 Room 回归先复现 OTHER 被替换成 FOOD；修复后最终分类正确、原分类不漂移 |
| 一条流水有旧学习事件时，最新修改的待恢复快照被查询排除 | 待恢复记录不受旧事件排除条件限制；事务内重读当前流水，恢复新修正并淘汰旧记忆 | 真 Room 连续两次恢复测试先失败；修复后留下三个有序事件，仅最新分类记忆有效 |
| 两个待核对任务的哈希碰撞，导致通知覆盖和 PendingIntent 跳转串单 | 用完整任务键区分通知 tag，显式 Intent 增加唯一 data 标识 | Aa/BB 相同 hash 的公开通知路径测试先失败；修复后两条通知均保留并指向各自任务 |

另修复 Debug OCR 诊断卡片 `expanded` 在重组时重新创建的问题，使用 `remember(trace)` 保持展开状态；这是 Lint 发现的诊断 UI 问题。现有 `RoomLedgerMutationServiceRoomTest` 改用隔离 Application，避免实际 WorkManager 初始化干扰数据库测试，原数据库与迁移断言保留。

删除一条已过时的“双按钮浮层源码布局”断言。用户已要求紧凑一行灵动岛；实际窗口和摄像头几何行为由 `DynamicIslandWindowTest`、`DynamicIslandCutoutTest` 验证，未恢复旧双按钮界面。

## 执行验证

- 原项目路径、Android Studio JBR、`--max-workers=2`。
- `:app:testDebugUnitTest` 定向运行采集/模型/通知/证据/核对、分类修改/学习、主题/设置/图表、灵动岛窗口和几何测试：**113 套、718 项通过，0 失败、0 跳过**。
- 首轮 708 项中仅旧“双按钮浮层”断言失败；随后补全窗口与延迟取消回归，得到上述最终结果。
- `:app:assembleDebug :app:compileReleaseKotlin :app:lintDebug` 最终通过。首次 Lint 的 `UnrememberedMutableState` 错误已修复，没有新增 suppression 或 baseline 绕过。
- `git diff --check -- .` 通过。当前未提交、未发布，保留此前工作区成果。
- 证据目录：`/Users/nanzhufeng/.codex/artifacts/nanfengji-capture-audit-20260918`，含红灯、绿灯、构建日志及 `test-summary.json`。最终测试日志 `nanfengji-capture-audit-final.log` 的测试部分通过，但同次后续 Lint 失败；Lint 修复后的独立成功日志为 `nanfengji-capture-audit-build-green.log`，两者不能混称同一次整体成功。

## 未闭环边界

1. **新一键采集仍是 P0，状态 WAITING_FOR_DEVICE_VALIDATION。** 见 [实施计划](one-shot-capture-implementation.md)。P1 图像采集、P2 模型链路接入、P3 旧入口退役、P4 真机验收尚未完成；不能因旧截图链路测试通过，就声称新方案已全量落地。
2. 本次只读检查独立模拟器 `emulator-5594 / NanfengjiIsland20260918` 的历史 ANR。7 条历史记录的主线程位置分散于 Application 初始化、Dex 加载、Room 观察器、Compose 和 HardwareRenderer；对应系统总 CPU 约 73%–96%。这不足以证明单一业务根因，更不足以宣称启动/渲染卡顿已经修复。当前 `lastanr` 无记录不能抹去历史事件。
3. 批量编辑保存测试通过，不能替代真机连续编辑时延、低端设备、OEM 后台唤醒或真实模型服务验收。本轮未改变后台学习的全局写锁设计，后续如复现连续保存卡顿，应单独测量锁等待与事务时长。
4. 未运行 `connected*AndroidTest`，未对 OPPO 安装/启动/清数据，也未调用用户模型、云同步或读取真实账单作测试。此次修复不需要数据库版本迁移。

本轮以确认缺陷的红绿回归及编译/Lint 为停止点；不把通过的测试解释为“全链路无漏洞”。
