<!-- nanfengji-contract-role: history -->
> 本地checkpoint与增量固化记录；不另立业务规则或设备／发布授权，现行正文见[合同索引](README.md)。

# 2026-10-25代码checkpoint与文档固化

## 代码身份与范围

代码提交`d2a94bcb179796e954a5946e264942f956d231d1`，父提交`7b83f189fd64bbf5eb3d9c008019b5b202bb7867`，分支`fix/screenshot-cold-start-audit`。35项代码路径已进入Git，其中10项为此前未跟踪的源码／资源／测试；其余为已跟踪增量。本轮没有新增业务修改，仅固化既有采集可靠性、日期／分类准入、诊断和单笔消费排行实现。

[823项源码／构建输入](checkpoint-source-inputs-2026-10-25.json)分别对工作区、暂存区及代码提交内容核验，均匹配原最终候选输入。完整范围与验证见[回执](checkpoint-regression-2026-10-25.json)。文档随后作为独立checkpoint提交；状态记录代码提交，不追逐自身文档提交SHA。父仓库其他项目改动不纳入提交。

| 新增核心文件 | 持有职责／验证 |
| --- | --- |
| [CaptureShortcutActivity](../../app/src/main/java/com/nanzhufeng/expensecapture/data/capture/CaptureShortcutActivity.kt) | 系统快捷目标与服务生命周期解耦，单次分发；既有组件身份保留 |
| [SingleShotScreenRequest](../../app/src/main/java/com/nanzhufeng/expensecapture/data/capture/SingleShotScreenRequest.kt) | 初始缺窗的单次屏幕请求、有效期及不可重复消耗 |
| [capture_shortcut_target.xml](../../app/src/main/res/xml/capture_shortcut_target.xml) | 系统快捷目标元数据 |
| [ExpenseRanking](../../app/src/main/java/com/nanzhufeng/expensecapture/data/repository/ExpenseRanking.kt) | 排行查询请求／分页结果，不另设写账入口 |
| [ExpenseRankingList](../../app/src/main/java/com/nanzhufeng/expensecapture/ui/analytics/ExpenseRankingList.kt) | 排行展示、分页与既有编辑导航 |
| [UnclassifiedCaptureAdmissionTest](../../app/src/test/java/com/nanzhufeng/expensecapture/data/ai/UnclassifiedCaptureAdmissionTest.kt) | 缺分类准入、目录和完整事实门槛 |
| [CaptureShortcutActivityTest](../../app/src/test/java/com/nanzhufeng/expensecapture/data/capture/CaptureShortcutActivityTest.kt) | 快捷活动分发与任务／资格边界 |
| [ExpenseRankingRoomTest](../../app/src/test/java/com/nanzhufeng/expensecapture/data/repository/ExpenseRankingRoomTest.kt) | 真实Room全局排序、金额口径与分页 |
| [ExpenseRankingInteractionTest](../../app/src/test/java/com/nanzhufeng/expensecapture/ui/analytics/ExpenseRankingInteractionTest.kt) | 真实Compose排行交互与编辑返回 |
| [ExpenseRankingViewModelTest](../../app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/ExpenseRankingViewModelTest.kt) | 状态、筛选、排序与分页恢复 |

## 最终回归：已完成项复用

用户明确要求“已完成的部分忽略”。823项输入与2026-10-25T13:02:47.860527+08:00最终门禁完全一致，原build.log包含各任务及BUILD SUCCESSFUL，因此不重复运行应用测试、编译、构建或设备流程。

| 已完成门禁 | 原结果／边界 |
| --- | --- |
| 完整JVM／Robolectric／Room／Compose | 303 suites，1802项：1801通过、1既有私密ZIP夹具缺失跳过，0失败／错误；不是本轮新运行 |
| Android测试源码 | compileDebugAndroidTestKotlin通过，仅编译；未执行任何connected测试 |
| Release Lint | 101 Warning、5 Information、0 Error；原警告保留，不因固化清零 |
| Release构建与身份 | assembleRelease／verifyReleaseSigningIdentity通过；non-debuggable，历史兼容证书，与独立生产证书身份分开 |
| 冻结APK | SHA `8f580ffca674fcebfc9325744f58c3100e9ef5b45947d765815f3c6cb5ded288`，120667299 bytes；本轮重新读取原文件核对大小／SHA，没有重建或重签 |
| 设备与业务 | 原保数据覆盖及平台结果保持原候选／日期；12平台用户实测，去哪儿／携程按用户认可仅代码与本地回归；本轮NOT RUN设备／模型／云 |

原APK生成时的Git／时间／工作树元数据不因后来提交而变化。输入一致可复用其验证，不将原APK冒称本轮从新提交重建，也不把本地checkpoint称为GitHub已发布版本。

## 本轮新增检查与文档沉淀

- 逐项验证823输入在工作区、Git索引及提交中存在且字节一致；35项显式代码候选，没有夹带其他项目或私密验收资产。
- 新运行维护工具隔离测试、全量Markdown注册／领域权威／源码绑定、全部本地链接／锚点、输入保真及diff格式检查；最终数量和结果在机器回执。
- 已完成的[合同语义审计](audit-2026-10-25.md)及9类冲突处理原位固化，不重做一次审计、不刷新原报告时间。当前状态、接续、完整档案与可迁移经验改指实际代码checkpoint。
- 经验沿用已有唯一正文：入口状态事件与真实目标分开、缺字段按精度与分支处理、写账事实与反馈分离、输入／提交／产物／设备／发布分别定位。此次补上提交覆盖证据，不创建重复Skill或第二套规则。

新增本记录、最终回归回执及823项输入清单；既有合同／档案等文档纳入后续独立提交。正式沉淀表示已纳入本地版本控制，不代表远端同步或应用新发布。

## 仍保留的边界

历史上游解绑调用者、原ANR、学习PARTIAL、长期OEM、全视觉／云矩阵及原数据恢复缺口继续由[状态](../PROJECT_STATUS.md#verification-gaps)持有；两旅行平台不写成真机通过。新饮食分类与岛外收回等未实现目标未被偷偷补做。

本轮不安装、不操作手机、不调用模型／云、不修改其他项目、不推送或发布；原历史审计中的LOCAL ONLY／当时未提交是原时间事实，当前提交状态以本记录、状态页和Git为准。
