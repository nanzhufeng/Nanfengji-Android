<!-- nanfengji-contract-role: history -->
> 项目完整档案与证据路由，不另立业务规则；[合同索引](../contracts/README.md)。

# 南枫记完整开发档案

## 1. 本轮复盘范围与证据基准

2026-10-19复核，App目录ExpenseCaptureSystem，实际Git根为父目录software-dev，独立GitHub源码仓库另有历史。本档案记录目标、现状、原因和历史；实时能力／安装／服务只由[PROJECT_STATUS](../PROJECT_STATUS.md)维护。本轮未改业务代码、资源、依赖、数据库或测试实现，未运行应用构建、设备、模型、云或发布。

| 范围 | 本轮实际检查与限制 |
| --- | --- |
| 全部第一方文件 | 起始1227个项目文件，1170个UTF-8文本结构扫描，704个Kotlin／Java源文件提取声明／包／静态@Test；Python／原生C／服务端TS／SQL也纳入文本扫描。JSON／XML无解析错误，8个Python文件AST及2个发布Shell语法通过。[文件清单](../../verification/project-retrospective-20261019-work/project-inventory.json)、[结构结果](../../verification/project-retrospective-20261019-work/static-review.json)、[脚本检查](../../verification/project-retrospective-20261019-work/script-syntax.json) |
| 配置与二进制 | 构建／Manifest／资源／迁移／服务端／发布配置核对；2个私密配置只查元数据，不读值。公开图标、字体等只盘点／摘要。缓存、build、verification、artifacts不当第一方源码；1871个已跟踪项目文件中646项位于历史验收资产目录，不据“已跟踪”称可公开。[跟踪／排除清单](../../verification/project-retrospective-20261019-work/git-tracked-and-exclusions.json) |
| Git覆盖 | 当前分支248条、41个本地引用共249条限本项目可达提交，保存全部主题／时间和当前分支逐提交变更路径；新增4个提交另核对stat。不读不可达对象／完整reflog、不fetch远端；提交标题不证明验收。[当前历史](../../verification/project-retrospective-20261019-work/git-current.json)、[全部可达历史](../../verification/project-retrospective-20261019-work/git-allRefs.json)、[变更路径](../../verification/project-retrospective-20261019-work/git-current-paths.txt) |
| 语义审阅 | 组成根、Manifest、14领域／62条所有者绑定和主要消费者重点核对；补查汇率、订阅、隐私／生命周期及服务端源码。其余代码做全量结构扫描；不是逐行代码安全审计、全部历史补丁审计或所有功能端到端验收 |
| 当前代码基线 | `dcc9827c55d711a1f9af49068b3d61179f219b5b`／792项应用输入；启动HEAD为文档提交`bf48388277afb92354d38d86cf37782fcb7cdb8d`，分支fix/screenshot-cold-start-audit，开始时项目工作区干净。[冻结输入](../contracts/checkpoint-source-inputs-2026-10-19.json) |
| 复用验证 | 最近本地应用门禁为2026-10-19 19:35 +08:00回执：1726项／1725通过／1跳过，Release Lint／构建／验签通过。本轮仅复核输入和回执，不刷新测试时间。[最终回归](../contracts/checkpoint-regression-2026-10-19.json) |
| 产物与同步 | 新构建902b2d34…未安装；最近安装6413b914…与公开v1.0.18的56dd1565…是不同候选，详见状态。当前文档为LOCAL ONLY，未提交／未推送，不把旧公开发布当新源码已交付 |

复盘前原文保留为[本轮快照](../archive/2026-10-19-before-project-retrospective-完整开发档案.md)，上一完整复盘仍见[2026-10-18原文](../archive/2026-10-18-before-project-retrospective-完整开发档案.md)。本轮机器检查与范围见[复盘摘要](../contracts/project-retrospective-2026-10-19.json)，缺证据的最初动机或原故障原因保持UNKNOWN。

## 2. 项目目标、用户任务与边界

南枫记是本地优先、可人工纠正的Android个人账本：手工记账与主动窗口采集、图片／CSV／XLSX导入，最终进入同一账本事实、分类、流水搜索、图表、订阅、导出备份和可选加密云同步。[产品合同](../product-brief.md)、[组成根](../../app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt)。

第一用户任务是：用户在前台页面主动触发系统快捷操作，采集唯一有效窗口原图，由模型与统一裁决决定写入、重复、非交易或完整复核；不是把普通截图自动视为记账意图。金额、币种、日期、最终备注、人工修正、来源及证据关联必须保持。用户界面使用“分类、平台、备注”；交易对象是内部身份，不另设必填输入项。

旧相册自动发现、UsageEvents准入／OCR预筛、Shizuku实验、自动删原图、自动备注整理与已删除功能审阅不是当前生产入口。通知解析和证据兼容代码保留，但Release Manifest未注册实时通知监听器。代码存在、配置可用与真实服务通过不能互相替代。[采集](../one-shot-capture-implementation.md)、[模型](../screenshot-model-recording-contract.md)、[Manifest](../../app/src/main/AndroidManifest.xml)。

## 3. 技术栈、平台与配置

| 组成 | 当前源码基准／用途 |
| --- | --- |
| 工程 | 单`:app`模块；Gradle8.7、AGP8.5.2、Kotlin／Compose编译插件2.0.20、KSP2.0.20-1.0.25；见[根构建](../../build.gradle.kts)、[settings](../../settings.gradle.kts)、[wrapper](../../gradle/wrapper/gradle-wrapper.properties) |
| 平台 | minSdk29、compile／target35、Java／Kotlin目标17；这只说明App兼容基线 |
| 主动采集 | `takeScreenshotOfWindow`要求API34；默认资源禁用、values-v34启用。Android10可安装不等于可使用主动窗口采集；见[平台适配](../../app/src/main/java/com/nanzhufeng/expensecapture/data/capture/AccessibilityWindowCapture.kt)、[默认开关](../../app/src/main/res/values/screen_capture.xml)、[API34开关](../../app/src/main/res/values-v34/screen_capture.xml) |
| UI | Compose BOM2024.06.00、Material3／图标库、Lifecycle2.8.4、Navigation2.7.7、Haze0.7.3；共享令牌／组件持有表现 |
| 存储与任务 | Room2.6.1、WorkManager2.10.5、Coroutines1.8.1、serialization-json1.7.3；主事务、可恢复派生学习与后台调度分开 |
| 文件与解析 | Zip4j2.11.5、ML Kit中文／拉丁文字、ZXing3.5.4；图片OCR与当前自动原图模型入口分流 |
| 账号 | Credentials1.5.0、GoogleID1.1.1及现有云适配；可选云地址／公开配置／手机号认证开关由构建读取，不在档案保存真实值 |
| 测试 | JUnit4.13.2、Robolectric4.16、本地Compose ui-test-junit4、协程与Work测试；androidTest依赖存在不授权执行connected测试 |

具体依赖以[App构建](../../app/build.gradle.kts)为准，不因复盘升级。Release当前non-debuggable、未开启minify；RawTouchProbe是显式可选的Debug研究构建，不能归入正式主设备安装。[构建与交付合同](../contracts/build-and-delivery.md)。

## 4. 工程目录与源码边界

| 目录 | 职责／本次可核验范围 |
| --- | --- |
| `app/src/main/.../domain` | 模型、分类、订单／字段裁决、账本变更与查询合同；不依赖具体页面 |
| `.../data` | Room、采集、模型适配、学习、导入导出、备份、证据、订阅、汇率与云 |
| `.../ui`／`viewmodel` | 用户操作、导航、可见读取与共享表现；消费领域状态 |
| Application／Activity／DataTransfer | 组成根、平台权限与选择器、生命周期和文件转换编排，不能成为新规则旁路 |
| `app/src/main/res`／`assets` | 主题／字体／品牌资源、声明与许可；真实品牌路径保留，绘制例外由UI合同持有 |
| `app/src/test`／`testDebug` | 本地行为、真实Room／SAF及图形回归；分别297／3个Kotlin/Java源文件 |
| `app/src/androidTest`／`debug` | 分别25／15个Kotlin/Java源文件；前者只编译，后者为隔离探针／预览，不能部署主设备 |
| `docs`／`.agents/skills` | 领域正文、状态、历史证据及五类可重复流程；索引登记角色与权威 |
| `verification`／`artifacts` | 本机验证材料，发布显式排除，不当作公开源码依赖或当前规则 |

本轮主源码Kotlin/Java364个，所有上述源码集共704个；这里不把资源、静态@Test或参数化运行项混作类／用例数量。[扫描清单](../../verification/project-retrospective-20261019-work/static-review.json)。

## 5. 架构、核心模块与唯一所有者

物理单模块不代表规则可以散落。当前逻辑边界与依赖守卫见[架构地图](../architecture-governance.md)和[模块边界测试](../../app/src/test/java/com/nanzhufeng/expensecapture/architecture/ModuleDependencyBoundaryContractTest.kt)。

| 概念 | 当前所有者／公开路径 | 关键边界 |
| --- | --- | --- |
| 普通账本写入 | [RoomLedgerMutationService](../../app/src/main/java/com/nanzhufeng/expensecapture/data/repository/RoomLedgerMutationService.kt) | 新增／编辑／删除／导入／批量分类经统一事务；恢复／清空另有特权通道 |
| 查询／备注 | [LedgerQueryRepository](../../app/src/main/java/com/nanzhufeng/expensecapture/data/repository/LedgerQueryRepository.kt)、[LedgerRemarkPolicy](../../app/src/main/java/com/nanzhufeng/expensecapture/domain/ledger/LedgerRemarkPolicy.kt) | 有界读取；null、明确清空与历史回退分离，列表／导出共享事实 |
| 分类 | [CategoryRepositoryImpl](../../app/src/main/java/com/nanzhufeng/expensecapture/data/repository/CategoryRepositoryImpl.kt)、CategoryCatalog／CategoryPresentation | 身份独立于顺序和名称；当前目录、自建同名、停用与精确旧名优先 |
| 主动窗口／会话 | [服务](../../app/src/main/java/com/nanzhufeng/expensecapture/data/capture/ScreenCaptureAccessibilityService.kt)、[处理器](../../app/src/main/java/com/nanzhufeng/expensecapture/data/capture/OneShotCaptureProcessor.kt) | 用户触发、唯一目标、同意、pending身份、取消／超时／恢复；不持续遍历业务正文 |
| 模型候选／订单 | [路由](../../app/src/main/java/com/nanzhufeng/expensecapture/domain/ai/ScreenshotAiProviderRouting.kt)、ScreenshotAiEnrichmentCoordinator／ScreenshotEvidenceCoordinator | 完整候选串行与预算、缓存身份、唯一裁决；失败不由OCR猜写 |
| 人工核对／学习 | [CaptureReviewCoordinator](../../app/src/main/java/com/nanzhufeng/expensecapture/domain/capture/review/CaptureReviewCoordinator.kt)、CorrectionLearningWriter／RemarkCategoryPreference | 人工最终值受保护，账本先成立；精确本地记忆与真实模型归纳分开 |
| 手动图片／表格 | ImageImportDecisionCore、MainActivityDataTransfer及原协议解析器 | 字段保真与逐条裁决；原始文件、可回导协议、当前模型准入不同 |
| 文件／恢复 | [FullBackupRestoreCoordinator](../../app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupRestoreCoordinator.kt)、RememberedExportDirectory | 导出目录统一；恢复预检／确认／写入门／回滚，用户导出与内部回滚资产范围不同 |
| 云账号 | [协调器](../../app/src/main/java/com/nanzhufeng/expensecapture/data/cloud/NanfengCloudSyncCoordinator.kt)、NanfengCloudSyncPolicy／Crypto | revision／本地指纹／认证解密决定同步或冲突；本地账本不依赖账号 |
| 汇率快照 | [ExchangeRateSnapshotService](../../app/src/main/java/com/nanzhufeng/expensecapture/data/exchangerate/ExchangeRateSnapshotService.kt)／FrankfurterExchangeRateClient | 按交易日处理原币／汇率状态，查询汇总不将缺汇率当零值；真实服务本轮未调用 |
| 定期扣款 | [SubscriptionCoordinator](../../app/src/main/java/com/nanzhufeng/expensecapture/data/subscription/SubscriptionCoordinator.kt)／SubscriptionSchedule | 计划生成周期发生项，经统一写入去重；历史发生事实不因计划更改而重解释 |
| 受保护账本 | [PrivateLedgerAccessController](../../app/src/main/java/com/nanzhufeng/expensecapture/data/privacy/PrivateLedgerAccessController.kt)／PrivateLedgerTotpStore、MainActivity.onStop | 解锁是进程内会话，后台重新锁定；不把界面保护推断为完整数据库加密或安全验收 |
| 导航／状态 | [AppNavigationViewModel](../../app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/AppNavigationViewModel.kt) | 系统Back保留任务状态，底栏显式重置；可见性／代次控制读取 |
| 反馈 | [DynamicIslandWindow](../../app/src/main/java/com/nanzhufeng/expensecapture/feedback/DynamicIslandWindow.kt) | owner／计时器／挂载只消费真实业务阶段，不能裁决或写账 |
| 共享UI | AppSkinTokens、MaterialPageHeader、FlatIcons、HomeChartLayout、FontPopupShadow | 七皮肤共用结构、图标／日历容量／阴影／触觉共享所有者，参数不逐页复制 |

## 6. 核心数据流与失败边界

1. **主动采集**：系统快捷动作→授权／连接／窗口目标→私有原图与pending→已配置模型候选→结构化字段／有效学习→订单裁决→写入／重复／非交易／完整待核对。API、资源释放与会话取消由[采集合同](../one-shot-capture-implementation.md)限定；缺字段不自动猜账。
2. **手工／复核**：显式用户输入→当前目录及事实校验→LedgerMutationService→持久化→统一查询／列表／图表。人工备注／分类不被学习反向覆盖。[模型与人工边界](../screenshot-model-recording-contract.md)。
3. **图片／文件**：用户选择→解码／OCR或协议解析→逐项预览与领域裁决→统一写入→原始行／证据留存。可回导null／空值与可读展示分开，不能用总额替换整月。[文件合同](../contracts/data-transfer-and-backup.md)。
4. **学习**：保存真实修改→原始快照与版本→账本提交→可恢复后台学习→精确记忆或有usage的模型规则；启动恢复门禁后另可恢复pending并登记符合条件的历史人工修正，不自动外发这些历史样本。过时、删除、冲突或来源歧义保守拒绝。[备注学习](../contracts/remark-category-learning.md)。
5. **备份／恢复**：统一目录创建新文件；用户导出在Application明确不含原图／资源索引，Repository内部默认保真用于回滚。恢复预检／预览／确认→写入门与私有回滚→阶段提交／失败恢复，不迁移系统授权。[消费者](../../app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt)。
6. **云同步**：当前账号／本机快照→远端metadata与密文校验→本地／远端revision和指纹比较→上传、下载、相同内容基线确认或冲突。凭据与恢复码不入文档／日志，实际服务另验。[账号合同](../contracts/accounts-and-sync.md)。
7. **读取消费**：持久真值→有界查询与展示模型→流水、编辑、统计、导出与提示。页面不重解释成功；处理中、提交成功、窗口可见、安装成功和真实业务验收分层。

## 7. 关键决策、原因与权衡

| 决策 | 可确认原因／依据 | 权衡与边界 |
| --- | --- | --- |
| 主动窗口取代普通截图意图 | 用户明确主动操作；旧相册发现／来源猜测不再适用，见采集合同与Manifest | 依赖API34／OEM系统快捷能力，不承诺宽区域手势或所有Android版本 |
| 原图模型与手动OCR分流 | 交易字段不应由失败后的本地猜测接管，见模型合同与Provider／裁决测试 | 外部模型可失败、超时或计费未知，必须保留原图与复核 |
| 分类稳定身份 | 历史槽位重排事故证明展示位置不能代表身份，见分类事故及Room回归 | 合并不能普遍反演；无可靠原分类保留未知 |
| 主账本先提交、学习可恢复 | 同步等待学习阻塞保存；Room可暂停Writer回归验证等待边界，见批量分类合同 | 派生任务必须有版本／幂等／恢复，不能泛化拆开必须同事务的业务 |
| 协议与展示／原始证据分开 | null、空串和历史备注回退不同；见LedgerRemarkPolicy与OptionalTextFieldContract | 不能为界面整洁修改导入原值或原始审计 |
| 共享语义与几何 | 分类名称、图标、日历容量、返回和阴影的重复反馈暴露分叉，见UI合同及共享组件 | 允许用户确认的品牌区／模型选项例外，不能把全局规则硬套所有局部 |
| 模糊与最终透明度分开 | 多层极弱alpha外圈在像素回归中消失，旧实现红／新实现绿，见FontPopupShadowTest | 原生像素回归不代替实机页面，缓存几何后还须核对窗口边缘 |
| 本地优先／可选加密云 | 账号不是本地账本门槛；云有配置／恢复码／冲突守卫，见云策略与测试 | 代码存在不等于服务部署、真实登录或跨设备恢复已通过 |
| 源码／APK／Git分别冻结 | 同版本不同候选与两套Git历史可能不等价，见交付合同及回归回执 | 本地输入等价不保证重建字节相同；提交、安装和远端发布分别核验 |
| 保留历史而缩短入口 | 旧规则与动态数量多处复制易复活过时路径，见合同审计 | 历史不删，但不能再提供权限、默认参数或当前完成结论 |

未经代码／测试／历史支持的最初动机标为未知；提交标题、现在的文件结构或一次成功不能单独证明原设计原因。

## 8. 开发过程与Git里程碑

下表是本地可达历史索引，不代表每项已在真实环境验收。完整248／249条范围见本轮证据清单，代表提交已核对变更路径。

| 日期／提交 | 记录中的阶段 | 当前适用边界 |
| --- | --- | --- |
| 2026-07-06 `9371bb8` | Android工程脚手架 | 工程起点；不能套用其旧协议／权限作为当前实现 |
| 2026-07-15 `ebfef27`／`db9340b`／`992f260` | 自动分类复合证据、备份复核任务、复核架构边界 | 当前规则另由现行所有者与迁移合同维护 |
| 2026-07-22 `025352c`／`6f0b436` | 后台采集、交互、导航、反馈与主题共享层checkpoint | 部分旧自动采集路径已退役，保留演进事实 |
| 2026-08-01／02 `0b48501`／`5377b7f` | 采集设置／备份保真及订单裁决／进程整理 | 不把旧发现架构称为现行默认入口 |
| 2026-08-11 `601f656` | 云账号与AI设置调整 | 配置与真实服务仍需单独核验 |
| 2026-08-20 `4be4b6f`及后续版本提交 | v1.0.x发布演进 | 本地发布标题不证明今天的远端状态 |
| 2026-09-13 `c55cdff` | 交易对象学习与提示时序修复记录 | 当前备注分类／字段学习已继续演进，以最新合同为准 |
| 2026-10-11／12 `5eb1410`／`dfdd05c` | 分类／账本／采集checkpoint与合同／Skill统一 | 旧学习事故与已退役方案不能通过历史入口复活 |
| 2026-10-17 `a3d4710`／`a2f4637` | 前一代码checkpoint与回归文档 | 旧774项／14e等候选保留各自证据，不混为当前包 |
| 2026-10-18 `652926d`／`0489880` | 界面／触觉／阴影增量与最终回归／合同固化 | 该checkpoint的776项源码已入Git；实际UI与服务缺口仍在 |

后续实际记录：

| 日期／提交 | 本轮核对的变更与边界 |
| --- | --- |
| 2026-10-18 `585fdb6` | 原完整复盘／五类Skill及v1.0.18合成截图，文档与图像绑定旧候选，不代表新UI验收 |
| 2026-10-18 `8106e2f` | v1.0.18公开发布回执固化，公开源码／APK身份见原回执；本轮未查远端 |
| 2026-10-19 `dcc9827` | 67文件代码checkpoint，纳入17个新增核心文件、删除旧OCR诊断页；相对776项基线新增17／删除1／改变49／不变726项，当前共792项 |
| 2026-10-19 `bf48388` | 21文件合同与回归文档提交，应用输入不变，历史与动态状态分层 |

差异依据见[逐文件摘要比较](../../verification/project-retrospective-20261019-work/source-delta-from-20261018.json)、本机Git stat及源文件；不是由标题推导根因。磁贴和桌面widget当前只打开MainActivity，不能从Capture类名或旧文案推断它们直接触发当前窗口采集。

更细的日期和失败过程见[历史复盘总览](../project-problem-retrospective/README.md)、[决策日志](../decision-log.md)、[本地完整历史](../../verification/project-retrospective-20261019-work/git-current.json)。没有当前可达提交佐证的操作不凭日期补造。

## 9. 踩坑、修复与证据边界

| 问题 | 已有根因／首个分叉与实现 | 验证与仍未知 |
| --- | --- | --- |
| 分类迁移事故 | 稳定槽位与展示顺序混用；精确退役名、自建保护、逐笔身份／时间／原值修正 | 真实Room／恢复回归；69条缺原分类不能猜改。[事故](../category-migration-incident-2026-10-10.md) |
| 显示新分类却保存旧值 | rememberSaveable以可变分类作为输入，替换容器后旧保存回调仍捕获旧容器；稳定草稿身份、选择同步更新、目录按key读取 | 实际Compose／Room回归；继续覆盖收入／支出隔离、失效key／同名复用、迟到目录和状态恢复，不推断历史身份。[分类合同](../category-system.md) |
| 启动后学习表变化被误作安装损坏 | 既有恢复／历史登记可新增事件和更新生命周期状态；主账本与学习组核对范围不同 | 保留严格STOPPED与学习PARTIAL，断连前缺少旧行完整核对，不能证明全部不变或已损坏。[状态](../PROJECT_STATUS.md) |
| 仅改分类被当改备注 | 把历史null的展示回退误当实际备注变化；共享备注策略与准确前后快照、备注主身份匹配 | 分类／学习回归；不批量重写审计或历史流水。[学习合同](../contracts/remark-category-learning.md) |
| 保存慢／重复订阅 | 学习事务等待与页面局部ViewModel所有权分叉；主事务先成立、按明细instanceId持有并释放读取 | Room等待边界和订阅回归；未测得真机所有锁竞争已消失。[批量合同](../batch-category-editing.md) |
| 网络取消仍阻塞／迟到结果 | 外层timeout不等于同步HTTP断开；CancellableAiHttpRequest释放等待并断开，迟到不得解析／审计／写账 | 本地取消测试；不证明服务端零计费。[采集合同](../one-shot-capture-implementation.md) |
| 日历切模式跳高／趋势拉伸 | 模式容量与剩余高度分叉；实际周期共尺、曲线plotHeight独立 | 日历回归／源码；当前全页面实机仍待确认。[UI合同](../development-reference/02-ui-design-reference.md) |
| 阴影生硬／外圈消失 | 极低alpha逐层量化；缓存模糊遮罩后统一透明合成 | 原生像素单调渐隐／透明边缘回归；不等于真实窗口通过 |
| 备份原图与回滚混淆 | 用户导出false与内部保真默认是不同消费者策略 | Application与完整恢复回归；不修改源账本／原图。[文件合同](../contracts/data-transfer-and-backup.md) |
| 普通通知／旧截图类被当生产入口 | 类和权限残留不证明Manifest注册或当前调用 | 检查组成根与Manifest；旧文案仍属债务，不自动删配置 |
| 偶发采集开关失效 | 原触发源UNKNOWN；有界诊断与控制器重试增强观察／恢复 | 无故障前证据不能宣布根治；主设备不使用UiAutomation接管 |
| 文档／测试绑定临时阶段 | 旧B4整句与现行所有权冲突；转向唯一读者／有界语义检查，16类合同问题已登记 | 文档维护工具与适用应用回归；结构绿灯不是全部语义／业务正确。[审计](../contracts/audit-2026-10-18.md) |

## 10. 测试资产与实际验证

本轮静态扫描：297个test及3个testDebug Kotlin／Java文件，共1723个@Test标记（1707／16）；androidTest25文件另有136个。实际最近运行是296 suites／1726项，二者统计口径不同，不能以静态标记代替执行数量。15个Debug源码属于隔离探针／预览，不能部署主设备。

| 测试边界 | 可定位资产与证明范围 |
| --- | --- |
| 分类编辑 | [ExpenseEditCategoryInteractionTest](../../app/src/test/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditCategoryInteractionTest.kt)：本地Robolectric／Native图形、真实组件→提交→Room→重开14项；无设备仪器执行 |
| 分类迁移／事故恢复 | FoodCategoryIdentitySafetyRoomTest、CategoryRenameSynchronizationRoomTest、CategoryMigrationRecoveryRoomTest；稳定键、精确旧名、自建保护、事务与后续修正 |
| 账本／查询／生命周期 | RoomLedgerMutationServiceRoomTest、LedgerQuerySqlTest、PageReadLifecycleBindingTest；真实存储、有界查询、可见性与订阅释放，非仅Fake |
| 采集／模型 | OneShotCaptureProcessorTest、CaptureSettingsNavigationTest、ScreenshotAiVisionModelPolicyTest、模型Provider及裁决回归；本地响应夹具不证明真实模型 |
| 文件／恢复／云 | OptionalTextFieldContractTest、FullBackupRestoreCoordinatorTest、RoomFullBackupRestoreStoreTest、NanfengCloudSyncCoordinatorTest；协议、失败回滚、认证／冲突分支，非远端部署证据 |
| 汇率／订阅／依赖 | ExchangeRateSnapshotServiceTest、SubscriptionCoordinatorTest、ModuleDependencyBoundaryContractTest；快照、周期发生项及边界，不等于真实后台长期验收 |
| UI／反馈 | CategoryIconCoverageTest、SpendingCalendarDataTest、FontPopupShadowTest、AppHapticFeedbackTest；路径、几何、像素或策略，不等于全页面／物理触感 |

源码声明与测试定位见[当前清单](../../verification/project-retrospective-20261019-work/source-declarations.json)，执行方法见[测试Skill](../../.agents/skills/test-nanfengji/SKILL.md)。

| 验证 | 实际结论与时间边界 |
| --- | --- |
| 最近应用门禁（本轮复用） | 2026-10-19 19:35 +08:00：1725通过／1既有私密ZIP夹具缺失跳过、0失败／错误；Android测试源码仅编译，Release Lint99 Warning／5 Information无Error、构建及验签PASS；792项输入匹配。[原回执](../contracts/checkpoint-regression-2026-10-19.json) |
| 最近安装（本轮仅读回执） | 2026-10-19装机6413b914…候选；账本／目录等已核对保留，学习原历史仍PARTIAL；未自动启动UI，不用安装替代分类操作或ANR验收。准确范围见状态 |
| 本轮新执行 | 第一方全量结构扫描、JSON／XML解析、Python AST／Shell语法、可达Git元数据与关键路径复核、维护工具／Skill／链接／输入保真；[复盘摘要](../contracts/project-retrospective-2026-10-19.json) |
| 本轮NOT RUN | 应用单测／构建、模拟器／主设备、物理手势／触觉、真实模型／账号云、SQL迁移部署／Edge Function执行及GitHub回读。纯文档无需重复这些动作，不能由源码存在推断通过 |

永久禁止connected*AndroidTest。旧2026-10-18的1714项／100 Warning与776项输入仍属当时报告，不冒充当前基线；缺失私密夹具不补造数据让跳过变通过。

## 11. 构建、签名与部署

准确步骤只由[交付合同](../contracts/build-and-delivery.md)及[质量参考](../development-reference/04-quality-and-delivery-reference.md)维护；以下是工程入口说明，不授予部署权限。

- JDK17兼容运行时、SDK35与wrapper；`local.properties`配置SDK及可选服务。实际私密值不进入档案。签名优先完整NANFENGJI_SIGNING环境变量，备用用户Gradle的App命名空间；旧项目signing.properties不被当前构建读取，示例已纠正。
- 日常相关测试；交付完整单测、Android测试源码编译、Release Lint／assembleRelease。主设备不接收Debug或仪器包，不能用签名不匹配充当隔离机制。
- 核验包名／版本／non-debuggable／现装兼容证书及SHA后，当前明确授权才可用临时APK加pm install -r --user 0保数据覆盖，回读并清理，不自动启动UI；安装不等于业务通过。
- 最终生成任务完成后冻结APK及逐文件输入；重建是新候选。提交前另核对Git索引覆盖及字节，核心文件不留在未跟踪状态。
- GitHub需独立历史源码快照、当前脱敏README图与正确版本Release APK，并反向核验；过滤／rsync --delete／force清理有风险，不能因为脚本存在自动执行。未查询远端不写PUSHED。

## 12. 文档与代码冲突登记

当前领域正文已在[2026-10-19合同审计](../contracts/audit-2026-10-19.md)统一。本次完整复盘再核对来源，记录以下处理；历史原文保留，不凭文档整齐暗改业务。

| 原来源／冲突 | 当前事实、处理与仍未知 |
| --- | --- |
| 档案目录仍写362主源码／702总源码、296本地test／16debug | 当前364／704、297本地test／15debug；全量结构清单重计。静态1723个本地@Test与执行1726项分别报告 |
| 历史档案混合776旧checkpoint、旧装机与最新增量 | 新代码792项已纳入Git；902b2d34构建／6413b914装机／56dd1565公开包分开，实时状态不在多份档案重复维护 |
| 采集旧三级入口／OCR诊断页残留描述 | SettingsScreen已直接一键采集、导入四项另归导入与导出；独立诊断页已删除。原文在归档，不恢复旧入口 |
| 图标Material／Tabler樱桃全表与实际定制资源不一致 | CategoryIconCatalog→FlatIcons先分发品牌／定制资源；分类合同不再复制全表，样式只路由UI合同。旧许可不删除、不自动归给新图形 |
| 学习只在保存时产生／安装全组不变的宽泛理解 | 启动可恢复pending或本地登记历史修正，生命周期状态可更新；学习审计PARTIAL不因账本一致而关闭 |
| 通用UI要求与当前实现差距 | 岛外点击收回未实现；导出白面板／选中文字按皮肤对比度解析，全皮肤及不要蓝色的全状态符合性未验收；保留目标与缺口 |
| Capture磁贴／widget类名与真实操作 | 代码只打开MainActivity，旧“消费捕获面板”文案不证明直接窗口采集；不在复盘中改文案或功能 |
| 依赖／SQL／权限存在被当能力交付 | 安装API29与主动取窗API34分开；无Release通知监听；服务端RLS／RPC与头像函数源码存在不证明部署、账号或跨设备验收 |

事实优先级为当前代码与适用验证；规则／用户目标与实现不同仍标缺口。未知最初动机、缺原值历史和未验收结果不从提交标题或旧聊天补造。

## 13. 已知问题、技术债与后续路线

以下是有证据的未完成项及建议，不是本轮实施授权：

1. 开关随机关闭原始触发源UNKNOWN。新复现时先取故障前后有界诊断，区分选择／授权／连接／回调／窗口／模型／写账，不擅自补授权。
2. 69条分类缺原值，新增饮食二级分类尚未命名／实现；按可靠原值及独立需求处理，不重跑分类猜恢复。
3. 岛外点击收回未实现；服务回调计数先于繁忙拒绝，不能把回调量当接纳量。现状与通用标准差距明确保留。
4. 当前完整皮肤×页面×字体、真实快捷手势／折叠、长期OEM、物理触觉及真实模型／账号云未全验收；仅在对应任务、账号、费用与设备边界具备时验证。
5. Activity、解析器、订单裁决、编辑／设置仍偏大；按触及概念抽出可验证所有者，保持门面和协议，不进行一次性重写。
6. Room exportSchema=false、Manifest旧权限／文案、旧UI启发式和发布过滤／强制清理风险仍在。先核对消费者与迁移成本，不为文档整洁直接改配置或删除兼容代码。
7. 学习原历史核对仍PARTIAL，原启动ANR及导出全皮肤符合性未闭环。后续发布先查独立Git根／源码等价和真实README图；本轮无push、PR、Release、图片导出或新安装。

## 14. 长期维护与跨项目复用入口

每次开发读[AGENTS](../../AGENTS.md)→当前状态／交接→[领域索引](../contracts/README.md)；开发、排错、测试、审查、文档同步分别使用[五类项目Skill](../../.agents/skills)。本档案保留事实、原因和证据，不复制领域规则为第二权威。

跨项目从[开发参考母版](../development-reference/README.md)及[可迁移开发经验](../可迁移开发经验.md)选择方法；重新确认目标产品、平台权限、数据合同与真实验收，不携带本项目模型／分类／设备／真实样本和完成结论。

## 15. 增量与维护索引

2026-10-19代码与回归固化见[checkpoint记录](../contracts/checkpoint-experience-audit-2026-10-19.md)；本次完整复盘见[机器摘要](../contracts/project-retrospective-2026-10-19.json)。长期规则在根AGENTS，开发／排错／测试／审查／文档同步是五个独立项目Skill；它们不保存版本、设备或测试数量。本轮文档尚未提交／推送，不能因引用已提交代码而写成远端已同步。
