<!-- nanfengji-contract-role: history -->
> 本次完整复盘前的历史原文；相对链接为归档位置调整，原字节另存本机证据。
> 项目完整档案与证据路由，不另立业务规则；[合同索引](../contracts/README.md)。

# 南枫记完整开发档案

## 1. 2026-10-18完整复盘范围与历史基准

本档案保留2026-10-18完整复盘及其当时基准，后续增量单独登记；版本／安装／验证的当前唯一快照见[PROJECT_STATUS](../PROJECT_STATUS.md)。2026-10-18按代码、配置、测试、文档及可达Git历史重新核对。应用目录为ExpenseCaptureSystem，Git根是父目录software-dev；独立GitHub仓库不能与本地monorepo历史混推。实时状态由[PROJECT_STATUS](../PROJECT_STATUS.md)持有，任务接续见[CURRENT_HANDOFF](../CURRENT_HANDOFF.md)。

- 盘点1,204个项目文件，结构扫描1,125个第一方UTF-8文本，解析实际JSON/XML并提取源码声明、包与静态测试标记；产物、构建、缓存、verification／artifacts不作为当前源码。公开二进制只盘点／摘要，2个私密配置仅查元数据、不读取内容。[文件清单](../../verification/project-retrospective-20261018-work/project-inventory.json)、[静态扫描](../../verification/project-retrospective-20261018-work/static-review.json)。
- 当前分支可达244条、全部本地41个引用可达245条限本项目提交，记录提交时间、主题及代表里程碑变更路径。没有读取不可达对象／完整reflog，没有查询远端。[当前分支历史](../../verification/project-retrospective-20261018-work/git-current.json)、[全部引用历史](../../verification/project-retrospective-20261018-work/git-allRefs.json)、[里程碑路径](../../verification/project-retrospective-20261018-work/git-milestone-files.json)。
- 全量结构扫描与核心入口／所有者重点语义审阅是两种覆盖；不是逐行安全审计，也不是所有功能的端到端验收。历史提交标题只证明当时变更记录，因果与功能结论另由代码和适用测试支持。
- 本轮只整理档案、规则和流程；没有修改业务代码、资源、构建配置或数据库，也没有触发应用构建、设备、账号、模型、云或发布。应用776项冻结输入保持；本轮新验证只针对文档与维护工具。

| 基准 | 可核验事实 |
| --- | --- |
| 2026-10-18复盘时底层HEAD | `04898803c13697b31dc0d4e15dc7c4396a87f9dd`；应用代码checkpoint为`652926d301e5ff7b7229332c164f341d96bef9c8`，两者应用输入一致 |
| 应用／数据库 | 1.0.18/code20，Room schema33；准确配置由[App构建](../../app/build.gradle.kts)与[数据库](../../app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt)持有 |
| 输入身份 | [776项已入Git清单](../contracts/checkpoint-source-inputs-2026-10-18.json)及索引核对；磁盘存在、已跟踪和已验证是三个事实 |
| 2026-10-18手机安装回执 | 56dd1565开头的冻结候选；完整摘要、证书和数据保留见[安装回执](../../verification/shadow-sync-overlay-20261018-work/overlay-receipt.json)，本轮未再次读取手机 |
| 2026-10-18门禁产物 | 前轮最终回归新构建为38f40a62开头候选，未安装；源输入相同不代表提交／脏状态／时间元数据及APK字节相同。[回归记录](../contracts/checkpoint-regression-2026-10-18.json) |
| 本地与远端 | 本轮文档为WORKTREE；当前分支无upstream，远端未查询，不能从提交标题或旧发布报告推断已同步 |

复盘前档案保留为[原文快照](2026-10-18-before-project-retrospective-完整开发档案.md)，更早演变与失败仍沿其链接可追溯，不改写原始证据日期。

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
| 测试 | JUnit4.13.2、Robolectric4.16、协程与Work测试；androidTest依赖存在不授权执行connected测试 |

具体依赖以[App构建](../../app/build.gradle.kts)为准，不因复盘升级。Release当前non-debuggable、未开启minify；RawTouchProbe是显式可选的Debug研究构建，不能归入正式主设备安装。[构建与交付合同](../contracts/build-and-delivery.md)。

## 4. 工程目录与源码边界

| 目录 | 职责／本次可核验范围 |
| --- | --- |
| `app/src/main/.../domain` | 模型、分类、订单／字段裁决、账本变更与查询合同；不依赖具体页面 |
| `.../data` | Room、采集、模型适配、学习、导入导出、备份、证据、订阅、汇率与云 |
| `.../ui`／`viewmodel` | 用户操作、导航、可见读取与共享表现；消费领域状态 |
| Application／Activity／DataTransfer | 组成根、平台权限与选择器、生命周期和文件转换编排，不能成为新规则旁路 |
| `app/src/main/res`／`assets` | 主题／字体／品牌资源、声明与许可；真实品牌路径保留，绘制例外由UI合同持有 |
| `app/src/test`／`testDebug` | 本地行为、真实Room／SAF及图形回归；分别296／3个Kotlin/Java源文件 |
| `app/src/androidTest`／`debug` | 分别25／16个Kotlin/Java源文件；前者只编译，后者为隔离探针／预览，不能部署主设备 |
| `docs`／`.agents/skills` | 领域正文、状态、历史证据及五类可重复流程；索引登记角色与权威 |
| `verification`／`artifacts` | 本机验证材料，发布显式排除，不当作公开源码依赖或当前规则 |

本次主源码Kotlin/Java362个，所有上述源码集共702个；这里不把资源、静态@Test或参数化运行项混作类／用例数量。[扫描清单](../../verification/project-retrospective-20261018-work/static-review.json)。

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
| 导航／状态 | [AppNavigationViewModel](../../app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/AppNavigationViewModel.kt) | 系统Back保留任务状态，底栏显式重置；可见性／代次控制读取 |
| 反馈 | [DynamicIslandWindow](../../app/src/main/java/com/nanzhufeng/expensecapture/feedback/DynamicIslandWindow.kt) | owner／计时器／挂载只消费真实业务阶段，不能裁决或写账 |
| 共享UI | AppSkinTokens、MaterialPageHeader、FlatIcons、HomeChartLayout、FontPopupShadow | 七皮肤共用结构、图标／日历容量／阴影／触觉共享所有者，参数不逐页复制 |

## 6. 核心数据流与失败边界

1. **主动采集**：系统快捷动作→授权／连接／窗口目标→私有原图与pending→已配置模型候选→结构化字段／有效学习→订单裁决→写入／重复／非交易／完整待核对。API、资源释放与会话取消由[采集合同](../one-shot-capture-implementation.md)限定；缺字段不自动猜账。
2. **手工／复核**：显式用户输入→当前目录及事实校验→LedgerMutationService→持久化→统一查询／列表／图表。人工备注／分类不被学习反向覆盖。[模型与人工边界](../screenshot-model-recording-contract.md)。
3. **图片／文件**：用户选择→解码／OCR或协议解析→逐项预览与领域裁决→统一写入→原始行／证据留存。可回导null／空值与可读展示分开，不能用总额替换整月。[文件合同](../contracts/data-transfer-and-backup.md)。
4. **学习**：保存真实修改→原始快照与版本→账本提交→可恢复后台学习→精确记忆或有usage的模型规则。过时、删除、冲突或来源歧义保守拒绝。[备注学习](../contracts/remark-category-learning.md)。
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

下表是本地可达历史索引，不代表每项已在真实环境验收。完整244／245条范围见本章证据清单，代表提交已核对变更路径。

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

更细的日期和失败过程见[历史复盘总览](../project-problem-retrospective/README.md)、[决策日志](../decision-log.md)、[本地完整历史](../../verification/project-retrospective-20261018-work/git-current.json)。没有当前可达提交佐证的操作不凭日期补造。

## 9. 踩坑、修复与证据边界

| 问题 | 已有根因／首个分叉与实现 | 验证与仍未知 |
| --- | --- | --- |
| 分类迁移事故 | 稳定槽位与展示顺序混用；精确退役名、自建保护、逐笔身份／时间／原值修正 | 真实Room／恢复回归；69条缺原分类不能猜改。[事故](../category-migration-incident-2026-10-10.md) |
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

静态扫描本地test／testDebug共1,711个@Test标记；androidTest另有136个。这不是实际运行数量：参数化／生成与源码集选择可能不同。2026-10-18真实执行回执为1,714运行项、1,713通过、1项既有私密ZIP夹具缺失跳过；本轮复盘没有重新执行它们。[最终回归](../contracts/checkpoint-regression-2026-10-18.json)。

| 测试边界 | 当前资产与可证明内容 |
| --- | --- |
| 分类／恢复 | FoodCategoryIdentitySafetyRoomTest、CategoryRuntimeCatalogFactoryTest、CategoryMigrationRecoveryRoomTest；稳定身份、有效目录／来源和事务恢复 |
| 账本／查询 | RoomLedgerMutationServiceRoomTest、LedgerQuerySqlTest、PageReadLifecycleBindingTest；真实Room与有界／可见读取，不仅Fake编排 |
| 采集／模型 | OneShotCaptureProcessorTest、CaptureSettingsNavigationTest、ScreenshotAiVisionModelPolicyTest；取消、设置终点、型号过滤；离线夹具不等于真实模型 |
| 文件／回滚 | OptionalTextFieldContractTest、FullBackupRestoreCoordinatorTest、RoomFullBackupRestoreStoreTest；协议往返、阶段失败及回滚 |
| 云／依赖 | NanfengCloudSyncPolicyTest、NanfengCloudSyncCoordinatorTest、ModuleDependencyBoundaryContractTest；冲突与认证分支／依赖，不等于云已部署 |
| UI／触觉 | CategoryIconCoverageTest、SpendingCalendarDataTest、FontPopupShadowTest、AppHapticFeedbackTest；共享投影／几何或像素与反馈策略，不等于手感／所有页面通过 |

测试路径由[源码声明清单](../../verification/project-retrospective-20261018-work/source-declarations.json)及[测试Skill](../../.agents/skills/test-nanfengji/SKILL.md)定位。完整门禁包含本地单测、Android测试源码编译、Release Lint及构建；永久禁止connected执行。

| 验证等级 | 适用结论 |
| --- | --- |
| 2026-10-18应用门禁（复用） | 2026-10-18 checkpoint回执：1,713通过／1跳过；Android测试只编译、Release Lint100 Warning／5 Information无Error、构建通过 |
| 2026-10-18手机安装（复用） | 56dd1565回读一致、同兼容证书／non-debuggable、14,089条账单／业务摘要／无障碍设置／首装身份保持；没有自动启动UI |
| 当前UI／模型／账号云 | 新阴影仅有原生像素证据；完整皮肤／字体／物理折叠／长期OEM、当前真实模型与账号云未全验收 |
| 本轮复盘（新执行） | 全量清单／JSON/XML结构、Git历史范围、关键路径审阅、文档角色／链接／锚点与维护工具／Skill元数据核对，776项应用输入保真；[机器汇总](../../verification/project-retrospective-20261018-work/retrospective-summary.json) |

## 11. 构建、签名与部署

准确步骤只由[交付合同](../contracts/build-and-delivery.md)及[质量参考](../development-reference/04-quality-and-delivery-reference.md)维护；以下是工程入口说明，不授予部署权限。

- JDK17兼容运行时、SDK35与wrapper；`local.properties`配置SDK及可选服务。实际私密值不进入档案。签名优先完整NANFENGJI_SIGNING环境变量，备用用户Gradle的App命名空间；旧项目signing.properties不被当前构建读取，示例已纠正。
- 日常相关测试；交付完整单测、Android测试源码编译、Release Lint／assembleRelease。主设备不接收Debug或仪器包，不能用签名不匹配充当隔离机制。
- 核验包名／版本／non-debuggable／现装兼容证书及SHA后，当前明确授权才可用临时APK加pm install -r --user 0保数据覆盖，回读并清理，不自动启动UI；安装不等于业务通过。
- 最终生成任务完成后冻结APK及逐文件输入；重建是新候选。提交前另核对Git索引覆盖及字节，核心文件不留在未跟踪状态。
- GitHub需独立历史源码快照、当前脱敏README图与正确版本Release APK，并反向核验；过滤／rsync --delete／force清理有风险，不能因为脚本存在自动执行。未查询远端不写PUSHED。

## 12. 冲突登记与处理

[2026-10-18合同审计](../contracts/audit-2026-10-18.md)已统一16类差异。本轮不重复改业务，只整理档案与长期流程：

| 旧来源／冲突 | 当前事实与处理 |
| --- | --- |
| 旧档案以“当前”维护1.0.17／774输入／14e包 | 当前checkpoint为1.0.18／776输入，手机56dd1565与新门禁产物分开；旧档案原文归档 |
| minSdk29被概括成所有采集能力最低版本 | App安装基线与API34窗口取图资源开关分别记录，不宣称Android10可主动取窗 |
| 固定六周、旧26dp留白与新布局并存 | 实际周期容量／模式共尺，非共享布局才底部补偿；唯一UI正文已同步 |
| 暗色圆底／品牌素材原样与用户局部例外不一致 | 图表返回也共用圆底；原始品牌资源保留与绘制圆角分开 |
| 签名示例旧命名空间／PR模板要求必重建 | 示例／模板已按实际构建与冻结规则修正，执行逻辑未变 |
| 静态@Test、运行项、安装成功被混称验收 | 每层绑定日期、候选和适用输入；本轮只新跑维护检查 |
| 源码仍有岛外收回等标准差距 | 保留未实现状态，不以“最新实现”抹掉已确认需求，不暗改窗口／数据 |

合同代表确认规则，代码和适用验证证明现状；用户未完成要求保持缺口。历史授权、旧参数和旧成功记录不提供当前执行权限。

## 13. 已知问题、技术债与后续路线

以下是有证据的未完成项及建议，不是本轮实施授权：

1. 开关随机关闭原始触发源UNKNOWN。新复现时先取故障前后有界诊断，区分选择／授权／连接／回调／窗口／模型／写账，不擅自补授权。
2. 69条分类缺原值，新增饮食二级分类尚未命名／实现；按可靠原值及独立需求处理，不重跑分类猜恢复。
3. 岛外点击收回未实现；服务回调计数先于繁忙拒绝，不能把回调量当接纳量。现状与通用标准差距明确保留。
4. 当前完整皮肤×页面×字体、真实快捷手势／折叠、长期OEM、物理触觉及真实模型／账号云未全验收；仅在对应任务、账号、费用与设备边界具备时验证。
5. Activity、解析器、订单裁决、编辑／设置仍偏大；按触及概念抽出可验证所有者，保持门面和协议，不进行一次性重写。
6. Room exportSchema=false、Manifest旧权限／文案、旧UI启发式和发布过滤／强制清理风险仍在。先核对消费者与迁移成本，不为文档整洁直接改配置或删除兼容代码。
7. 后续发布先查独立Git根／源码等价和真实README图；本轮无push、PR、Release、图片导出或新安装。

## 14. 长期维护与跨项目复用入口

每次开发读[AGENTS](../../AGENTS.md)→当前状态／交接→[领域索引](../contracts/README.md)；开发、排错、测试、审查、文档同步分别使用[五类项目Skill](../../.agents/skills)。本档案保留事实、原因和证据，不复制领域规则为第二权威。

跨项目从[开发参考母版](../development-reference/README.md)及[可迁移开发经验](../可迁移开发经验.md)选择方法；重新确认目标产品、平台权限、数据合同与真实验收，不携带本项目模型／分类／设备／真实样本和完成结论。

## 15. 2026-10-19增量固化

原完整复盘不重复执行；本轮只固化其后的设置重组、共享明暗表面、指定图标／图表配色及分类编辑修复。792项应用输入与代码checkpoint逐字节一致，17个新增核心文件已纳入Git，移除的独立OCR诊断页一并记录。实际提交和最终回归见[本轮checkpoint](../contracts/checkpoint-experience-audit-2026-10-19.md)、[回归回执](../contracts/checkpoint-regression-2026-10-19.json)。

分类显示新值但保存旧值的根因是rememberSaveable以可变分类作输入，替换状态容器而旧保存回调仍持有旧容器；改为按草稿身份保存。后续风险复查又修正收支选择串用、失效key被同名新项替代、新建不可用默认值以及回退目录key不一致。真实Compose→提交→Room→重开由[交互回归](../../app/src/test/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditCategoryInteractionTest.kt)证明，不能只凭源码字符串断言。无历史身份推断或迁移。

合同整理补齐直接一键采集入口、图标渲染分发及启动学习恢复边界，移除重复图标全表，历史原文归档；见[语义审计](../contracts/audit-2026-10-19.md)。最新安装与公开Release分开；学习核对PARTIAL、ANR及真实服务缺口仍由状态页持有。本轮没有设备、模型、云或远端动作。
