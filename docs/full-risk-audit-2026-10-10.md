<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](contracts/README.md)。

# 南枫记全盘风险复查（2026-10-10）

## 范围和事实源

- 用户授权检查遗漏风险并修复。目标 checkout：`/Users/nanzhufeng/CodexProjects/software-dev/ExpenseCaptureSystem`；Git 实际根目录为其父级，分支 `fix/screenshot-cold-start-audit`。保留原有大量 staged/unstaged/untracked 成果，本轮不提交、不推送、不发布、不安装。
- 已读取引用聊天“南枫记 11 -Android”、当前 `AGENTS.md`、`docs/CURRENT_HANDOFF.md` 和架构所有权地图。历史记忆只用于定位；当前结果以源码和本轮实际测试为准。
- 采用按风险检查：输入/采集、唯一账本写入、币种/类型去重、图片批量导入、订阅、删除关联、备份恢复、迁移、列表与详情读取、云端快照、后台任务和 Android 权限边界。不是逐个体验所有 UI，也不是整个产品零遗漏的证明。

## 本轮确认并修复

| 编号 | 可观察问题 | 修复边界和回归证据 |
|---|---|---|
| 1 | 流水活跃窗口刷新失败后，点击重试没有恢复监听 | LedgerViewModel 保存失败窗口的查询、当前有界行窗口和 generation；重试恢复同一窗口，筛选切换清除旧失败状态 |
| 2 | 图表详情刷新失败后，点击重试没有作用 | ReportDetailViewModel 单独记录窗口失败，重建监听并保留已加载行 |
| 3 | 详情分页成功会隐藏统计失败，统计流中止后无法重试 | 统计、分页和刷新各自持有错误；成功只清除本通道错误；重试可单独恢复统计 |
| 4 | 相同主体、时间、数字金额的 CNY 与 USD 被认为同一流水 | ExpenseDao 的普通去重增加实际 currencyCode，真实 Room 回归验证独立写入及同币种重复仍有效 |
| 5 | 按金额/订单时间补全会覆盖不同币种或收支类型的图片流水 | 候选 SQL 同时限定实际币种与 EventType；回归验证原支出逐字段保留 |
| 6 | 退出账号后迟到的上传结果回写旧凭据和登录状态 | 本机退出先使凭据失效；异步返回核对 userId/deviceId；过期操作作为取消传播，不能重建已退出凭据 |
| 7 | 云端恢复成功后生成的本地快照明文未清零，远端读取抛错也可能绕过清理 | 明文快照从生成起进入 finally 清理；恢复使用独立缓冲副本并清零；回归观察实际传递的 ByteArray |
| 8 | 图片批量身份只包含主体、分钟和金额，会丢弃不同币种/方向记录 | 共享 imageImportMutationEventKey 纳入币种和 EventType；保留人工修正行的匹配也核对币种；Room 批量入口验证三笔均落库 |
| 9 | 订阅匹配使用地区默认币种且只看计划原金额，实际流水已改仍误判重复 | 使用 event.currencyCode，并核对现存流水的主体、金额、方向、币种、时间和隐藏状态；计划改名/改价/改币种不重新定义已入账事实，匹配不限会员一级分类 |
| 10 | 上传回读失败之前就写入“已同步”元数据 | 回读 revision/hash 验证通过后再保存 lastSyncedAt/fingerprint；失败保留原元数据 |
| 11 | 取消预览需作为控制流传播并清理已解密内容 | CancellationException 原样传播；预览失败/取消都清零 decrypted，恢复和快照缓冲用 finally 清理 |
| 12 | 重叠的恢复确认可同时写入两次，并混用 pending revision | 同步、恢复确认、冲突预览和覆盖共用 syncMutex；内部已持锁路径不重复取锁；重复确认消费同一预览一次 |

## 入口与检查面

| 入口/消费者 | 检查与验证 | 边界 |
|---|---|---|
| 自动图片/通知写入 | 唯一 LedgerMutationService、普通/订单时间策略、真实 Room 数据断言 | 未调用真实模型，未验证厂商窗口与 OCR 真机输入 |
| 图片批量与订阅 | 同一写入所有者、身份键与订阅关联匹配、现存流水事实 | 未修改用户账本或正式订阅 |
| 列表/搜索/图表详情 | 有界窗口、错误独立性、重试与订阅恢复、既有生命周期全量回归 | 无真实大库耗时、帧率或完整菜单体验 |
| 删除/编辑 | 定向证据解绑、事务回滚、编辑保真与学习恢复已有 Room/JVM 回归纳入全量 | 不操作真实记录 |
| 导出/完整备份/迁移 | 既有协议往返、迁移、关联和恢复回滚回归纳入全量；本轮不变更 schema | 无真实文件回放覆盖全部入口 |
| 云账号/上传/恢复 | 假网关、真实加密代码、会话隔离、缓冲清理、回读状态、并发确认回归 | 不证明 Google/Supabase 真实服务、RLS 或真实账号路径 |
| Android 服务/安全 | 全量生产 Kotlin 搜索 destructive migration、主线程 DAO、GlobalScope、TODO/FIXME 均为零；已核对导出组件及系统服务权限声明，allowBackup=false | 静态核对与本地测试，不代替真机厂商行为 |

## 验证

- 基线全量测试：`/tmp/nanfengji-full-audit-baseline-20261010.log`，成功。
- 第一组红灯：`/tmp/nanfengji-full-audit-red-20261010.log`，28 项中新增 5 项行为失败。同步红灯：`/tmp/nanfengji-full-audit-cloud-red-20261010.log`，12 项中新增 2 项失败。币种入口红灯：`/tmp/nanfengji-full-audit-currency-red-20261010.log`，3 项中新增 2 项失败。编译配置错误不计作行为红灯。
- 前七项绿灯：`/tmp/nanfengji-full-audit-green-20261010.log`，6 suites /71 tests，0 failures/errors/skipped。
- 前九项完整验证：`/tmp/nanfengji-full-audit-final-20261010.log`，270 suites /1541 tests，0 failures/errors，1 skipped；1540 项通过，assembleDebug、lintRelease 成功（75 秒）。
- 同步边界红灯：`/tmp/nanfengji-full-audit-cloud-edge-red-20261010.log`，15 项中新增 3 项失败；绿灯 `NanfengCloud*Test` 成功，日志 `/tmp/nanfengji-full-audit-cloud-edge-green-20261010.log`（29 秒）。订阅计划变更补充红灯 `/tmp/nanfengji-full-audit-subscription-red-20261010.log`，随后最终全量转绿。
- 最终命令：`JAVA_HOME='/Applications/Android Studio.app/Contents/jbr/Contents/Home' ./gradlew --no-daemon -Pksp.incremental=false :app:testDebugUnitTest :app:assembleDebug :app:lintRelease`。
- 最终日志：`/tmp/nanfengji-full-audit-final-verified-20261010.log`，270 suites /1544 tests，0 failures/errors，1 skipped；**1543 项通过**，Debug 构建与 Release Lint 成功（80 秒）。差异空白检查通过。
- KSP 曾报告 symbolLookups 存储已注册；该环境失败不算红灯。后续使用独立 Gradle daemon 且关闭本次 KSP 增量缓存，未删缓存、改构建配置或削弱测试。

## 本轮文件

- 生产边界：`ExpenseDao.kt`、`RoomLedgerMutationService.kt`、`LedgerMutationModels.kt`、`SubscriptionCoordinator.kt`、`LedgerViewModel.kt`、`ReportDetailViewModel.kt`、`NanfengCloudSyncCoordinator.kt`。
- 对应回归/DAO fake：`RoomLedgerMutationServiceRoomTest.kt`、`RoomLedgerMutationServiceTest.kt`、`ExpenseRepositoryImplTest.kt`、`SubscriptionCoordinatorTest.kt`、`LedgerViewModelTest.kt`、`ReportDetailViewModelTest.kt`、`NanfengCloudSyncCoordinatorTest.kt`。
- 未更改数据库 schema 或真实数据，不新增用户常驻控件，不改变既有入口退役结论。

## 尚未闭环

- 缺少真实账单回放文件的 BillZipReviewReplayTest 保持跳过，未用用户数据库伪造样本。
- OPPO 内外屏窗口采集、手势、设置返回、真实截图模型识别、确认录入速度、前后台恢复、视觉与大库性能均未在本轮真机验证；宽松底部起手区域仍是既有未实现项，见 feedback-audit-2026-10-09.md。
- 未验收真实 Google/Supabase/Provider 服务、账号切换与远端交付。本轮没有付费模型调用、设备部署、清数据或 connected Android 测试。
