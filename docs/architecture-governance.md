<!-- nanfengji-contract-role: contract -->
> 当前领域合同：只持有所属领域规则；[合同索引](contracts/README.md)。

# 当前架构所有权与入口地图

本文只登记当前代码所有者、公开路径、入口边界和未解决债务。业务规则分别由[合同索引](contracts/README.md)列出的领域正文持有，不再在架构表复制OCR细节、分类优先级、UI数值或版本验收。

## 当前规则所有权地图

| 概念 | 代码所有者／公开入口 | 生产消费者与合同 |
|---|---|---|
| 账本普通写入 | [RoomLedgerMutationService](../app/src/main/java/com/nanzhufeng/expensecapture/data/repository/RoomLedgerMutationService.kt) | 手工、自动输入、编辑与批量分类；统一校验、去重和事务。恢复／事故修正仍是显式特权流程，不是页面直接写DAO的例外 |
| 统一读取 | [LedgerQueryRepository](../app/src/main/java/com/nanzhufeng/expensecapture/data/repository/LedgerQueryRepository.kt) | 流水、搜索、图表、汇总分桶与导出；有界窗口由接口及其MAX_WINDOW_SIZE持有，格式化不重解释事实 |
| 备注真值 | [LedgerRemarkPolicy](../app/src/main/java/com/nanzhufeng/expensecapture/domain/ledger/LedgerRemarkPolicy.kt) | 列表、编辑、文件与备份；null、显式空串、历史回退分开 |
| 分类目录 | [CategoryRepositoryImpl](../app/src/main/java/com/nanzhufeng/expensecapture/data/repository/CategoryRepositoryImpl.kt) | 管理、选择器、学习及导入；[分类合同](category-system.md)拥有稳定键／退役名／当前目录 |
| 编辑分类草稿 | [ExpenseEditScreen](../app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditScreen.kt) | 状态容器按草稿身份、收支选择分开；按最新目录验证稳定key，历史未变引用保留；[分类合同](category-system.md) |
| 分类展示 | [CategoryPresentation](../app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/CategoryPresentation.kt) | 各入口共用名称与图标；[UI合同](development-reference/02-ui-design-reference.md) |
| 模型订单裁决 | [ScreenshotEvidenceCoordinator](../app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinator.kt) | 主动采集、证据和复核，经唯一订单裁决后写账；[模型合同](screenshot-model-recording-contract.md) |
| 系统快捷入口 | [CaptureShortcutActivity](../app/src/main/java/com/nanzhufeng/expensecapture/data/capture/CaptureShortcutActivity.kt) | 受系统权限保护的同名alias保留目标身份，NoDisplay单次分发到当前服务，不排队／补授权／自启 |
| 主动取图与会话分支 | [ScreenCaptureAccessibilityService](../app/src/main/java/com/nanzhufeng/expensecapture/data/capture/ScreenCaptureAccessibilityService.kt)／[AccessibilityWindowCapture](../app/src/main/java/com/nanzhufeng/expensecapture/data/capture/AccessibilityWindowCapture.kt)／[SingleShotScreenRequest](../app/src/main/java/com/nanzhufeng/expensecapture/data/capture/SingleShotScreenRequest.kt) | 服务在等待前确定初始目标；适配器拥有默认窗口和初始无窗口的单次屏幕分支、前后快照及资源释放，请求拥有单次消耗和过期。准入与安全边界只由[实施合同](one-shot-capture-implementation.md)持有 |
| 交易日期精度与最终分类准入 | [ScreenshotTransactionTimestamp](../app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotTransactionTimestamp.kt)／[ScreenshotOrderDecision](../app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderDecision.kt) | 解析保留时间来源，最终裁决区分缺分类、缺时间与非法时间；[模型合同](screenshot-model-recording-contract.md)持有条件，不在输入适配器另建默认规则 |
| 采集会话 | [OneShotCaptureProcessor](../app/src/main/java/com/nanzhufeng/expensecapture/data/capture/OneShotCaptureProcessor.kt) | 同意、pending身份、取消、超时和恢复；不复活相册自动发现 |
| 快捷状态与诊断 | [ShortcutProbe](../app/src/main/java/com/nanzhufeng/expensecapture/data/capture/ShortcutProbe.kt) | 应用选择／系统授权／连接／回调分别表达；持久诊断由CaptureServiceDiagnostics持有 |
| 模型服务 | [ScreenshotAiEnrichmentCoordinator](../app/src/main/java/com/nanzhufeng/expensecapture/data/ai/ScreenshotAiEnrichmentCoordinator.kt) | 候选串行、完整响应预算与缓存；服务目录和已存配置由SecureScreenshotAiSettings持有 |
| 模型目录与顺序 | [ScreenshotAiProviderRouting](../app/src/main/java/com/nanzhufeng/expensecapture/domain/ai/ScreenshotAiProviderRouting.kt) | 路由不由设置菜单排列决定；ScreenshotAiVisionModelPolicy统一过滤网络目录与旧缓存 |
| 修正学习 | [CorrectionLearningWriter](../app/src/main/java/com/nanzhufeng/expensecapture/data/repository/CorrectionLearningWriter.kt) | 真实编辑事实→后台可恢复学习；[备注学习](contracts/remark-category-learning.md)及模型字段学习各自限定范围 |
| 学习恢复与历史登记 | [CorrectionLearningHistoricalBackfill](../app/src/main/java/com/nanzhufeng/expensecapture/data/repository/CorrectionLearningHistoricalBackfill.kt)／[Scheduler与Worker](../app/src/main/java/com/nanzhufeng/expensecapture/data/ai/LedgerLearningWorker.kt) | Application启动恢复门禁后调度；pending恢复与旧人工修正本地登记分开，不虚构原值，不自动外发历史样本；[学习合同](contracts/remark-category-learning.md) |
| 学习归纳 | [LedgerLearningCoordinator](../app/src/main/java/com/nanzhufeng/expensecapture/data/ai/LedgerLearningCoordinator.kt) | 只有真实请求进入AiUsageDao；本地精确记忆不冒充模型归纳 |
| 待核对 | [CaptureReviewCoordinator](../app/src/main/java/com/nanzhufeng/expensecapture/domain/capture/review/CaptureReviewCoordinator.kt) | 保存完整候选、原始证据与人工决定；读模型不能自动确认旧任务 |
| 手动图片 | [ImageImportDecisionCore](../app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/ImageImportDecisionCore.kt) | 原图／OCR／逐条裁决／复核；与主动原图模型入口分开，月汇总不能否决可信明细 |
| 文件与备份 | [FullBackupRestoreCoordinator](../app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupRestoreCoordinator.kt) | [文件合同](contracts/data-transfer-and-backup.md)拥有协议／保存位置／预览／恢复／回滚 |
| 云同步 | [NanfengCloudSyncCoordinator](../app/src/main/java/com/nanzhufeng/expensecapture/data/cloud/NanfengCloudSyncCoordinator.kt) | 账号、密钥包裹、远端revision与冲突；[账号合同](contracts/accounts-and-sync.md) |
| 图片复核状态与任务流程 | [ImageImportReviewEngine](../app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/ImageImportReviewEngine.kt)／[UiState](../app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/ImageImportReviewUiState.kt)／[Screen](../app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/ImageImportReviewScreen.kt) | 引擎定义真实已处理组与提交资格；Settings只协调草稿与异步结果，MainActivityDataTransfer保留原写入入口。报告移除只清复核Store与报告内存，不删除流水／原图；[文件合同](contracts/data-transfer-and-backup.md) |
| 后台及草稿 | [AsyncImageImportReviewDraftStore](../app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/AsyncImageImportReviewDraftStore.kt) | 草稿串行IO、最新代次及失败恢复；不是正式账本 |
| 导航与可见读取 | [AppNavigationViewModel](../app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/AppNavigationViewModel.kt) | RootPageHost消费；返回保留来源，底部导航显式重置，不为动画常驻四页查询 |
| 设置路由 | [SettingsScreen](../app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt) | SettingsPage及SaveableStateHolder拥有根／二级／导出状态；控件只发原业务回调 |
| 字体大小弹层与阴影 | [FontSizePickerPopup](../app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/FontSizePickerPopup.kt)／[FontPopupShadow](../app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/FontPopupShadow.kt) | 锚定、立即选择及缓存模糊遮罩由共享组件持有；参数与例外见UI合同，不逐页复制阴影 |
| 首页图表容量与触觉 | [HomeChartLayout](../app/src/main/java/com/nanzhufeng/expensecapture/ui/home/HomeChartLayout.kt)／[SpendingCalendarCard](../app/src/main/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarCard.kt) | 当前周期共享行列容量；选中变化使用AppHapticFeedback，同柱移动不重复触发 |
| 头图资源 | [HeaderArtworkCache](../app/src/main/java/com/nanzhufeng/expensecapture/ui/home/HeaderArtworkCache.kt) | 后台串行解码／有界LRU；HeaderArtworkContrast按实际裁切采样前景 |
| 反馈 | [DynamicIslandWindow](../app/src/main/java/com/nanzhufeng/expensecapture/feedback/DynamicIslandWindow.kt) | 唯一提示窗口所有权、挂载和计时；[反馈合同](dynamic-island-feedback.md)，不裁决账本 |
| 日期选择与导航 | [AppCalendarMonthHeader／AppDateJumpDialog](../app/src/main/java/com/nanzhufeng/expensecapture/ui/common/AppCalendarNavigation.kt)、[AppDateWheelPicker](../app/src/main/java/com/nanzhufeng/expensecapture/ui/common/AppDateWheelPicker.kt)、[单日Host](../app/src/main/java/com/nanzhufeng/expensecapture/ui/common/AppDatePickerDialog.kt)、[范围窗](../app/src/main/java/com/nanzhufeng/expensecapture/ui/common/AppDateRangePickerDialog.kt) | 共享固定六行／年月跳转；滚轮只导航，范围草稿只经确认应用；业务时间边界由[文件合同](contracts/data-transfer-and-backup.md#导入与导出)持有，样式由UI合同持有 |
| 图表展示容量与图标颜色 | [SimpleCharts](../app/src/main/java/com/nanzhufeng/expensecapture/ui/analytics/SimpleCharts.kt)、[ExpenseCard](../app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseCard.kt) | 分类条形全部传入行，饼图图例13项；流水图标固有配色与金额语义色分离，不改变查询或金额算法；[UI合同](development-reference/02-ui-design-reference.md) |
| 单笔消费排行 | [LedgerQueryRepository](../app/src/main/java/com/nanzhufeng/expensecapture/data/repository/LedgerQueryRepository.kt)／[ExpenseRanking](../app/src/main/java/com/nanzhufeng/expensecapture/data/repository/ExpenseRanking.kt)、[AnalyticsViewModel](../app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/AnalyticsViewModel.kt)／[ExpenseRankingList](../app/src/main/java/com/nanzhufeng/expensecapture/ui/analytics/ExpenseRankingList.kt) | 统一读取按退款后实付及锁定汇率在SQLite全局排序，再有界分页；UI只格式化／导航，草稿编辑仍由既有所有者提交；规则见[UI合同](development-reference/02-ui-design-reference.md#9-日历趋势和比例) |
| 主题与共享UI | [AppSkin](../app/src/main/java/com/nanzhufeng/expensecapture/ui/theme/AppSkin.kt) | 令牌及共享组件，详见[UI合同](development-reference/02-ui-design-reference.md)和[暗色合同](dark-skin.md) |
| 数据库与迁移 | [AppDatabase](../app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt) | schema以当前注解和完整迁移链为准，不能把旧学习增量的schema32当版本锁；32→33仅新增非唯一dedup索引 |

## 输入入口矩阵

| 入口 | 标准化／裁决边界 | 写入或保真 |
|---|---|---|
| 手工、编辑、批量分类 | 用户明确输入，分类目录和备注合同 | LedgerMutationService；人工决定不被学习覆盖 |
| 一键采集 | 系统快捷→默认窗口或符合实施合同的单次屏幕→私有原图→模型候选→唯一裁决 | 两种取图都汇入原会话与写账链；正常写入／重复／非交易／完整待核对，绝非P0计数入口 |
| 手动图片 | OCR和图片类型分流，只提供证据 | 逐条写入、重复跳过、失败／月日差异单独复核 |
| CSV／XLSX | 可回导协议与第三方原始分类分开 | 保真字段、精确兼容及统一写入，不以当前自动规则覆盖已确认分类 |
| 通知兼容（实时入口未启用） | 解析／证据代码保留，Release manifest未注册监听器 | 不接收新系统通知；历史通知规则不提供重新启用授权 |
| 定期扣款 | 订阅及实际发生状态由既有所有者适配 | 复用统一账本与查询，不把通知当窗口采集前提 |
| 完整恢复／授权事故修正 | 专属预览、身份校验、事务与回滚 | 不自动重分类、不直接SQL改真实账本 |
| 相册监听／自动删图 | 已退役，仅历史／兼容代码 | 不能由备份、旧计划或调试页面复活 |

## 依赖方向

输入适配器→领域／用例→Repository与证据存储→读取模型→UI／反馈。Application是组成根，Activity协调系统选择器与生命周期；UI不依赖DAO，data不反向依赖展示。逻辑边界回归见ModuleDependencyBoundaryContractTest；不为整理建立空壳物理模块。

## 已知边界与技术债

- 升级前08:13／08:17／08:38三次解绑已定位为其他排错聊天对主设备执行uiautomator dump；手势清除后服务重连不代表绑定恢复。完整因果、原始证据与不外推边界只由[采集实施](one-shot-capture-implementation.md#诊断失败和可取消性)及其调查记录持有；其他历史关闭与长期稳定仍未全闭环，当前连接不作根因证明。
- 灵动岛当前支持点岛面收回、展开暂停计时；通用UI标准要求的岛外点击收回尚无当前窗口监听实现，不把标准写成已交付能力，详见反馈合同。
- ScreenCaptureAccessibilityService.triggerCapture仍先记录回调／触觉，再由startCapture处理繁忙；回调计数不是接纳次数。保持行为，本轮只澄清，不宣称已优化。
- 新饮食二级分类尚未命名／实现，缺原分类的69条事故记录也不猜改，见分类合同。
- MainActivity、图片解析器、订单裁决、编辑页和设置页仍是大文件。后续仅在触及具体概念时按本表拆职责并验证，旧[物理模块评估](physical-module-evaluation.md)只作历史依据，不做全面重写授权。

## 变更规则与证据

改动前定位本表所有者及领域正文，再枚举实际入口。更改规则先更新唯一正文；代码事实与用户目标不同则保留为已知缺口，不能以“合同统一”名义暗改功能。领域／入口测试、构建、模拟器、真机与外部服务分开。

旧表、历史OCR详细链和阶段数据完整保存在[复查前快照](archive/2026-10-17-before-contract-refresh-architecture-governance.md)。当前版本、安装、输入哈希及验证见[PROJECT_STATUS](PROJECT_STATUS.md)，接续仅看[CURRENT_HANDOFF](CURRENT_HANDOFF.md)。
