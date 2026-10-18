<!-- nanfengji-contract-role: history -->
> 历史快照：2026-10-18完整复盘前正文；当前事实见[完整开发档案](../南枫记完整开发档案.md)，规则见[合同索引](../contracts/README.md)。仅调整归档角色、入口和相对链接，原始字节另存本轮documents-before.json。
> 项目事实与开发历史档案，更新于2026-10-17；不另立业务规则；[合同索引](../contracts/README.md)。

# 南枫记完整开发档案

> 本档案主体是2026-10-17的复盘与里程碑；下文数量、版本和设备属于各自日期，不能当作最新装机快照。最新能力／安装只读[项目状态](../PROJECT_STATUS.md)，2026-10-18的合同差异与保真验证见[最新审计](../contracts/audit-2026-10-18.md)。

## 阅读方式与复盘边界

南枫记是本地优先、允许人工修正的Android个人账本。当前已实现手工记账、主动窗口采集与模型识别、图片及CSV/XLSX导入、复核、分类、流水统计、定期扣款、导出备份和可选账号云同步；代码存在与真实服务通过验收必须分开。[产品简述](../product-brief.md)、[组成根](../../app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt)。

本文记录“目前做成什么、怎样演进、证据能证明什么”。长期要求读[AGENTS](../../AGENTS.md)，实时状态读[PROJECT_STATUS](../PROJECT_STATUS.md)，接续读[CURRENT_HANDOFF](../CURRENT_HANDOFF.md)，规则只由合同索引的领域正文持有。前版档案完整保留为[复盘前历史稿](../archive/2026-10-17-before-project-retrospective-完整开发档案.md)，更早学习专项保留在[学习档案](../archive/2026-10-11-before-full-retrospective-learning-archive.md)。历史中的命令和授权不能直接执行。

本次只改文档、规则入口和项目Skill，没有修改业务代码、资源、构建配置或运行设备／外部服务。盘点范围与方法：

- 全项目先枚举文件和大小，再扫描1,127个第一方UTF-8文本，解析其中XML/JSON语法，提取包、测试与结构信息；按组成根、领域所有者、配置、关键测试及历史冲突做重点语义复查。扫描无语法错误不等于全部业务正确，更不是逐行安全审计。[文件清单](../../verification/project-retrospective-20261017-work/project-inventory.json)、[扫描范围与结果](../../verification/project-retrospective-20261017-work/static-inventory-review.json)。
- `app/src/main`430个文件、`test`295、`androidTest`25、`debug`18、`testDebug`3，均是该次目录盘点，含资源／夹具，不是类或用例数量。`test`和`testDebug`共298个Kotlin/Java源文件、静态匹配1,708个@Test；参数化／生成用例会影响实际运行数量，不与历史JUnit总项数混用。
- 产物、构建和缓存不作源码；二进制仅盘点／摘要。私密本机配置只看文件存在与元数据，不读取值；不打开原始账单和验收图片来补内容。旧报告只复核其记录，不刷新运行时间。
- Git根为父目录software-dev；复盘开始时当前分支HEAD可达、限本项目路径共240条提交；本地全部41个引用可达、限本项目路径共241条。额外一条是`92dd776`的v1.0.4调试快照。未查询远端、未审查不可达对象／完整reflog；其他软件提交不属于本档案。[当前分支历史](../../verification/project-retrospective-20261017-work/project-git-history.txt)、[全部本地引用历史](../../verification/project-retrospective-20261017-work/project-git-all-refs-history.txt)、[引用快照](../../verification/project-retrospective-20261017-work/git-refs.json)。

## 后续checkpoint增量（2026-10-18）

本轮界面／图表／触觉与新增阴影回归只补[增量审计](../contracts/checkpoint-experience-audit-2026-10-18.md)及[最终回归](../contracts/checkpoint-regression-2026-10-18.json)，既有完整复盘不重做。当前源码、提交和安装仍分别见项目状态。

## 同日checkpoint增量

前述完整复盘已完成；后续本地checkpoint和最终回归见[增量正式审计](../contracts/checkpoint-experience-audit-2026-10-17.md)、[提交与回归记录](../contracts/checkpoint-regression-2026-10-17.json)。最终回归发现旧架构文档测试绑定B4阶段文案，已改为所有者／有界接口检查并全量通过。生产行为不变，原774项中仅该测试及FlatIcons末尾空行摘要变化；下表原14e输入／安装是先前冻结事实，当前checkpoint摘要另存Git，不把本次新构建冒充已安装包。

## 1. 2026-10-17阶段定位快照

| 对象 | 已确认事实与依据 |
|---|---|
| 代码提交 | App目录ExpenseCaptureSystem；分支fix/screenshot-cold-start-audit；代码checkpoint为a3d471092fbab0a2ccb1d3becce0b5223d58380d，含此前WORKTREE成果。构建时HEAD为be25b10，后续文档回执与代码提交分开 |
| 应用配置 | v1.0.17／code19，minSdk29，compile／target35，Java/Kotlin目标17；[App构建](../../app/build.gradle.kts) |
| 数据库 | Room schema33；完整MIGRATIONS登记；32→33仅新增非唯一dedupGroupId索引；exportSchema=false，当前未导出Room schema历史JSON；[AppDatabase](../../app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt) |
| 当时冻结输入 | 774项逐文件摘要；[checkpoint清单](../contracts/checkpoint-source-inputs-2026-10-17.json)。相对原14e只改一个文档测试及FlatIcons末尾空行，生产行为不变；最终回归与本地门禁新APK另记 |
| APK | SHA256为14e548880a49a0fe1c2b7c41c16b9d6e1477e1789da82f8a515576181b1b80d8；非debuggable Release，沿用现装历史兼容证书，不能称独立生产签名身份 |
| 安装与远端 | 该包此前获“覆盖安装”授权并保数据回读通过；本次不重装、不启动UI。GitHub/Release本次未查询或同步；本轮文档LOCAL ONLY。[覆盖证据](../contracts/ledger-joined-overlay-2026-10-17.json) |

这些是带日期的事实，不能复制进AGENTS或Skill作为永久版本／数量常量。

## 2. 目标、功能与非目标

核心目标是可信入账、事实保真、结果可解释和可修正。金额、币种、交易日期、方向、分类身份、最终备注与原始证据分别有所有者；用户界面使用“分类、平台、备注”，内部交易对象用于身份与学习，不因此新增输入项。[产品](../product-brief.md)、[架构](../architecture-governance.md)、[分类](../category-system.md)。

当前主动采集链是系统快捷操作→唯一目标应用窗口原图→私有证据→配置模型→唯一裁决→账本或复核。不是普通截图自动记账，也不以本地OCR兜底主动模型失败。手动图片OCR导入是独立入口。旧相册发现、UsageEvents准入、Shizuku宽手势、自动删原图、自动备注整理及已删除功能审阅均不作为当前能力。[采集合同](../one-shot-capture-implementation.md)、[模型合同](../screenshot-model-recording-contract.md)。

实时通知监听不在Release manifest注册；通知解析、证据和兼容测试仍存在，不能由类名或依赖推断已开启系统通知录入。[Manifest](../../app/src/main/AndroidManifest.xml)。本地记账不强制云账号；真实账号、收费模型和长期OEM行为不因代码存在自动视为验收通过。[账号合同](../contracts/accounts-and-sync.md)。

## 3. 技术栈与工程目录

| 技术 | 当前选择与用途 |
|---|---|
| 工程 | 单Gradle模块:app；Gradle8.7；AGP8.5.2；Kotlin/Compose/Serialization插件2.0.20；KSP2.0.20-1.0.25；[settings](../../settings.gradle.kts)、[根构建](../../build.gradle.kts)、[wrapper](../../gradle/wrapper/gradle-wrapper.properties) |
| UI和状态 | Compose BOM2024.06.00、Material3、Lifecycle2.8.4、Navigation2.7.7、Haze0.7.3；实际根路由由AppNavigationViewModel／RootPageHost管理，依赖存在不等于全由NavController驱动 |
| 存储和后台 | Room2.6.1、Coroutines1.8.1、WorkManager2.10.5；多进程Room invalidation、私有证据文件、偏好／Keystore配置 |
| 识别和文件 | ML Kit中文／拉丁16.0.1、ZXing3.5.4、Serialization1.7.3、Zip4j2.11.5；主动采集与手动OCR边界分开 |
| 账号和云 | Credentials1.5.0、Google ID1.1.1；Supabase网关、客户端加密、revision冲突策略；Credentials版本与当前AGP兼容决策见构建注释 |
| 测试 | JUnit4.13.2、Coroutines Test、Robolectric4.16、Room及Android／Compose测试源码；Android测试只编译，不执行connected任务 |

上述依赖版本均见[App构建](../../app/build.gradle.kts)。Release未开启压缩，记录构建提交、脏状态与时间，新构建不天然字节一致。NDK rawTouchProbe为Debug显式opt-in研究路径，不是正常构建或主设备功能。

| 目录 | 责任 |
|---|---|
| app/src/main/java/.../ExpenseCaptureApplication.kt | 应用组成根：初始化DB、Repository、采集、学习、备份和云；截图独立进程分支及ML Kit初始化 |
| MainActivity.kt、MainActivityDataTransfer.kt | 生命周期、系统选择器、根页面与文件操作协调；仍有大文件债务 |
| domain/ | 金额／日期／分类／备注、订单身份、写入和查询接口、复核模型 |
| data/db、data/repository | 实体、DAO、迁移、统一写入与读取、分类目录和修正学习 |
| data/capture、data/screenshot、data/ai | 系统窗口适配、采集会话、证据裁决、模型配置／调用／诊断；含退役兼容代码 |
| data/importexport、data/backup | 手动图片、文件解析、协议往返、SAF保存位置、完整备份与回滚 |
| data/evidence、data/exchangerate、data/cloud | 原图／证据关联、交易日汇率、账号密钥与同步 |
| data/notification、data/subscription、data/recovery | 通知兼容、定期扣款、授权定向纠错 |
| ui、viewmodel、feedback | 共享主题／图标／布局、可见页读取、根导航、灵动岛窗口 |
| app/src/main/res、assets | 声明、权限资源、图片和字体；二进制本次不重新渲染 |
| app/src/test、testDebug、androidTest、debug | JVM/真实Room/Robolectric、变体回归、Android测试源码和隔离探针 |
| supabase/ | 云表/RLS/RPC迁移与google-avatar Edge Function源码；不证明远端部署状态 |
| scripts/ | 分类恢复清单与回归、合成演示账本、PR快照及Release辅助工具 |
| docs、.agents/skills | 领域合同、状态、历史证据、开发参考及五种重复工作流程 |
| verification、artifacts | 本地验收、冻结输入和产物，不是可公开源码附件 |

## 4. 模块所有权与数据流

完整入口矩阵由[当前架构地图](../architecture-governance.md)维护。单物理模块下先有逻辑边界，没有把现状写成已物理模块化；[依赖合同测试](../../app/src/test/java/com/nanzhufeng/expensecapture/architecture/ModuleDependencyBoundaryContractTest.kt)约束UI→DAO和data→展示层依赖，不证明历史债务为零。

| 核心概念 | 代码所有者与当前职责 |
|---|---|
| 输入到写账 | ScreenshotEvidenceCoordinator／ScreenshotOrderDecision进行截图订单裁决；RoomLedgerMutationService拥有普通写入、批量分类、重复、退款和删除事务 |
| 分类和备注 | CategoryRepositoryImpl／CategoryRuntimeCatalogFactory持有有效目录；CategoryPresentation统一名称、顺序和图标；LedgerRemarkPolicy区分null、显式空串和历史回退 |
| 读取和日期 | LedgerQueryRepository／RoomLedgerQueryRepository提供有界查询、汇总与游标；AppCurrentDateClock、PageReadLifecycleBinding负责相对日期和可见性 |
| 主动采集 | ScreenCaptureAccessibilityService／AccessibilityWindowCapture处理快捷回调及窗口；OneShotCaptureProcessor持有同意、pending身份、取消和结果；CaptureServiceDiagnostics保留有界事件 |
| 模型和学习 | SecureScreenshotAiSettings保护配置；ScreenshotAiEnrichmentCoordinator负责串行候选与预算；CorrectionLearningWriter记录事实，LedgerLearningCoordinator处理真实请求和派生规则 |
| 文件／恢复 | ImageImportDecisionCore提供图片逐条判定；FullBackupRestoreCoordinator负责预览、写入门、回滚和文件generation；EvidenceLinkIntegrityService维持来源关联 |
| 云和导航 | NanfengCloudSyncCoordinator处理revision/fingerprint冲突；AppNavigationViewModel／RootPageHost保留返回来源；DynamicIslandWindow管理提示所有权，不裁决账本 |

以上每项源码链接集中于[所有权地图](../architecture-governance.md)，避免复制另一套易失效清单。主要数据流如下：

1. **主动采集**：系统快捷回调→同意与唯一窗口安全检查→私有PNG／pending证据→模型串行候选→唯一订单裁决→普通写入、重复、非交易、失败、取消或完整待核对。API34+窗口能力与App min29不是同一门槛；键盘、多应用歧义、锁屏和安全遮罩不能变成错误入账。[处理器](../../app/src/main/java/com/nanzhufeng/expensecapture/data/capture/OneShotCaptureProcessor.kt)、[窗口实现](../../app/src/main/java/com/nanzhufeng/expensecapture/data/capture/AccessibilityWindowCapture.kt)。
2. **手工／导入**：用户输入或手动文件→来源适配和字段证据→当前分类目录／协议校验→统一写入→统一查询→界面。图片OCR、CSV/XLSX协议、第三方原分类分别处理，不能套用主动模型准入。原始文本和最终userRemark分开。[文件合同](../contracts/data-transfer-and-backup.md)。
3. **修正学习**：用户保存先提交正确账单→修正事件／pending原值→后台可恢复学习→本地精确记忆或真实模型归纳→后续输入应用。学习失败不撤销正确账单；AiUsage只代表真实请求，不能把本地记忆冒充调用。[Writer](../../app/src/main/java/com/nanzhufeng/expensecapture/data/repository/CorrectionLearningWriter.kt)、[Room回归](../../app/src/test/java/com/nanzhufeng/expensecapture/data/repository/RoomLedgerMutationServiceRoomTest.kt)、[备注学习合同](../contracts/remark-category-learning.md)。
4. **恢复／同步**：备份检查与预览→暂停写入和调度→校验私有回滚快照→DB／证据generation／设置提交→验证或回滚；云同步先校验远端摘要和解密，再用revision与fingerprint判定上传、下载或冲突。[恢复协调器](../../app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupRestoreCoordinator.kt)、[云协调器](../../app/src/main/java/com/nanzhufeng/expensecapture/data/cloud/NanfengCloudSyncCoordinator.kt)。用户导出完整备份不含原图，内部回滚仍按可用私有资产保护现场。

## 5. 关键决策、原因与边界

| 决策 | 可核查原因与证据 | 维护时不能误读为 |
|---|---|---|
| 稳定分类身份与显示排序分离 | 按位置迁移造成历史语义错配；[分类事故](../category-migration-incident-2026-10-10.md)、FoodCategoryIdentitySafetyRoomTest | 所有多对一旧映射都可逆，或可以猜69条缺失原值 |
| 输入提供证据、单一裁决和写入 | 多入口对同一账单解释不同会造成分叉；[架构地图](../architecture-governance.md)、RoomLedgerMutationService | 所有入口必须使用同一预筛算法 |
| 订单号强身份、缺失继续组合证据 | 缺订单号仍有可信交易；[ScreenshotOrderDecision](../../app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderDecision.kt) | 同金额就是重复，或配送完成才可录入 |
| 保存与学习两阶段 | 学习失败不应丢失正确账单；真实Room保存／补偿回归及[历史决策](../decision-log.md) | 模型返回即规则已保存、账单必须等学习完成 |
| 当前主动窗口模型不以OCR兜底 | 用户主动意图、目标窗口和完整证据由当前采集合同确定 | 手动图片OCR也应删除，或可以复活相册自动监听 |
| 请求取消、总预算与迟到结果约束 | 网络等待不能阻塞终止或在取消后写账；[CancellableAiHttpRequest](../../app/src/main/java/com/nanzhufeng/expensecapture/data/ai/CancellableAiHttpRequest.kt)、模型合同 | 本地离线测试证明所有真实服务均能在预算内完成 |
| 统一导航／共享分类投影／主题令牌 | 多页面重复名称、图标、排序和高度造成修一处漏一处；[UI合同](../development-reference/02-ui-design-reference.md)、[UI复核](../contracts/ledger-joined-ui-review-2026-10-17.json) | 首页品牌区也必须套导航标题，或所有图表应拉伸等高 |
| 有界读取、草稿后台串行、头图缓存 | 页面不可见读取、同步IO、重复解码会拖慢交互；[读取复查](../read-refresh-audit-2026-10-09.md)、AsyncImageImportReviewDraftStore／HeaderArtworkCache | 已消除全部性能问题，或固定窗口数适合所有项目 |
| 保留逻辑边界，暂不强拆物理模块 | [物理模块评估](../physical-module-evaluation.md)记录构建／迁移收益风险；依赖测试约束新增债务 | MainActivity等已完成职责拆分 |
| 冻结输入／APK与逐层验收 | 两套Git历史、工作区和构建时间不能靠版本号证明同一产物；[交付合同](../contracts/build-and-delivery.md) | 重新构建、签名相同或测试编译就代表同一包／真机通过 |

模型当前顺序与超时、错误码策略只由[模型合同](../screenshot-model-recording-contract.md)持有：主动链DeepSeek→智谱→OpenRouter三候选；学习链不等于五次调用。官方端点的已知模型可内存扩展，自定义端点／模型保持单项；当前三款OpenRouter的价格、可用性本轮没有联网确认，不能把预设当实时市场结论。

## 6. 开发过程与Git里程碑

以下由本地Git元数据、相关文件统计与已登记报告相互核对；checkpoint标题说明保存范围，不自动证明每项功能已验收。复盘开始时当前分支240条提交按月为7月180、8月30、9月24、10月6。十月后续WORKTREE成果另用冻结输入／报告标识，不能补造成已提交历史。

| 阶段 | 记录与演进 |
|---|---|
| 2026-07-06起步 | 9371bb8建立Android工程；5fe0baa引入领域模型，c587853归一交易对象名称。原始目标与后来的能力须按阶段阅读 |
| 7月中下旬 | 通知／截图、人工修正、文件导入、证据与完整备份逐渐形成；e48e793保存截图、视觉和问题复盘，9553634记录合成账本演示；具体原因见[决策日志](../decision-log.md)和[问题专题](../project-problem-retrospective/README.md) |
| 7月底至8月初 | 0b48501统一截图设置／备份保真；5377b7f在8月2日保存采集进程和通用订单裁决改动（31文件）；不是本轮新做的架构重构 |
| 8月10日至27日 | d810f56加入Google账号与头像云同步；88c5375统一AI路由／发布；a49c4e3、d3d28e8与32c2772记录修正学习、v1.0.4及设置稳定化 |
| 9月13日至18日 | 5c1e4d9等修正学习与提示时序；92fbfb9固化模型录入合同；a08fc9e／57e7a1c保存采集探针、灵动岛、流水及检查点；6e459e3记录v1.0.14覆盖证据 |
| 10月9日至12日 | 读取生命周期／采集入口复查和分类事故取证；5eb1410保存222文件安全修复，e488c4d固化恢复合同；727124a准备v1.0.16，3d1f0a1记录发布；dfdd05c统一文档及Skill，be25b10记录当时GitHub同步 |
| 10月15日至17日WORKTREE | 快捷诊断／有限恢复、共享UI与图标、流水连续分组、趋势及设置整理；精确候选与分层结果读[快捷复核](../contracts/shortcut-recovery-review-2026-10-15.json)、[最新UI证据](../contracts/ledger-joined-ui-review-2026-10-17.json)。不把随机关闭原触发源写成已解决 |
| 10月17日文档治理 | [合同审计](../contracts/audit-2026-10-17.md)记录18组冲突、14领域所有权、历史保留与维护工具反例；本次再整理开发档案、长期规则和五类Skill，不改变功能 |

完整历史检索从本次Git索引与[2026-10-11复盘证据](../复盘证据/2026-10-11/README.md)进入；独立GitHub历史只对已记录发布成立，本次没有重新取远端状态。

## 7. 踩坑、修复和复验边界

| 问题 | 已落实处理与证据 | 仍不能声称 |
|---|---|---|
| 分类显示调整误迁移历史身份 | 稳定键、有效目录、自建／停用保护、最新有效来源及逐笔身份恢复；[事故](../category-migration-incident-2026-10-10.md)、[第二轮复查](../category-second-audit-2026-10-10.md)、CategoryMigrationRecoveryRoomTest | 缺原值也已恢复；69条未知仍保留 |
| 设置目的地和授权状态混淆 | SERVICE／SHORTCUTS不同目标，回读授权、绑定、回调分别表达；CaptureSettingsNavigationTest与[入口恢复](../capture-entry-restoration-2026-10-10.md) | 打开设置或serviceConnected就证明真实手势成功 |
| 开关间歇关闭 | 有界重试、持久诊断及同签名覆盖已做；[快捷复核](../contracts/shortcut-recovery-review-2026-10-15.json) | 原10:35故障前证据不足，触发源UNKNOWN；不能称彻底根治 |
| 保存／刷新／后台等待 | 主写入与学习补偿分开，统一查询／可见生命周期，后台草稿与有界缓存；Room和生命周期回归 | 全部OEM、慢HTTP和所有页面性能已验收 |
| 文件看似可读但不能保真回导 | 区分展示与协议，null／空串／来源保真、预览和恢复回滚；OptionalTextFieldContractTest、FullBackupRestoreCoordinatorTest | 便携导出等于完整备份，或导出不含原图就可删私有证据 |
| 同一UI概念多处写死 | 名称／顺序／图标统一投影，导航头和主题统一；首页品牌区保留设计例外，流水分组头连接明细，图表自然布局；[UI证据](../contracts/ledger-joined-ui-review-2026-10-17.json) | 旧启发式脚本17/19就是产品回归；不可为凑分恢复旧HeroCard／painterResource假设 |
| 首次包回读与候选不一致 | 原日志保留，后续独立回读匹配后才接受；最新UI报告记录该事实 | 已查明初次不一致原因；不得删除失败证据只留成功截图 |
| 发布快照复制范围错误 | 双Git根、显式候选筛选和冻结字节分别验证；[交付合同](../contracts/build-and-delivery.md) | ignore能移除历史跟踪资产；PR脚本含rsync --delete／强制worktree清理，不可盲跑 |

## 8. 测试资产与实际验证

| 范围 | 可定位测试资产／意义 |
|---|---|
| 分类和事故恢复 | FoodCategoryIdentitySafetyRoomTest、CategoryRuntimeCatalogFactoryTest、CategoryLearningSourceSafetyTest、CategoryMigrationRecoveryRoomTest：真实Room、稳定身份、当前目录、来源歧义、幂等和撤销 |
| 账本和查询 | RoomLedgerMutationServiceRoomTest、LedgerQuerySqlTest、PageReadLifecycleBindingTest：真实事务、学习失败、绑定查询、隐藏／销毁停止观察 |
| 采集与模型 | OneShotCaptureProcessorTest、CaptureSettingsNavigationTest、ScreenshotAiVisionModelPolicyTest：取消／超时保留复核、不同设置终点、批准模型过滤；离线provider测试不等于真实付费服务 |
| 文件和恢复 | OptionalTextFieldContractTest、FullBackupRestoreCoordinatorTest、RoomFullBackupRestoreStoreTest：协议往返、写入门、回滚、目录／来源／资产兼容 |
| 云和架构 | NanfengCloudSyncPolicyTest、NanfengCloudSyncCoordinatorTest、ModuleDependencyBoundaryContractTest：冲突／重入／校验、依赖边界；不能替代真实云部署及账号验收 |

源码位置与静态统计见[测试索引](../../verification/project-retrospective-20261017-work/static-inventory-review.json)，历史档案保留各文件直接链接。本次没有重跑这些应用测试，文件名说明覆盖意图，不代表本轮执行结果。

| 验证层 | 2026-10-17阶段适用证据；不刷新时间 |
|---|---|
| 应用本地门禁 | 最终14e54888阶段记录1,711项，0失败／错误、1项既有私密ZIP夹具缺失跳过，即1,710通过；testDebugUnitTest、compileDebugAndroidTestKotlin仅编译、lintRelease、assembleRelease。见[记录](../contracts/ledger-joined-ui-review-2026-10-17.json) |
| 模拟器／UI | 42333192阶段布局与120行合成CSV导出；最终14e仅3个输入不同，其余771相同，并定向复核字体、模型、会员、流水／趋势／导出。不同候选不合并冒充同一次全量验证；任务AVD已精确停止删除 |
| 主设备 | 14e此前获授权保数据覆盖、APK回读／证书一致；14,089条账单、5组业务摘要和5项无障碍设置等保留。不自动启动UI；真实手势和模型NOT RUN。[安装回执](../../verification/ledger-joined-group-20261017-14e54888/device-overlay-receipt.json) |
| 真实外部服务 | 本次NOT RUN；历史记录只对原版本／配置／样本成立，不保证当前价格、模型、Google账号或云行为 |
| 本次文档复盘 | 全量盘点、格式／注册／链接／锚点、维护工具回归、五Skill元数据、774输入及APK不变；最终机器结果见[复盘验收](../../verification/project-retrospective-20261017-work/retrospective-summary.json) |

本次五个Skill的基础frontmatter／调用元数据检查通过；标准quick_validate因本机缺PyYAML未运行，不把基础检查冒充完整YAML解析。维护工作流审计无硬错误。

永久禁止任何connected*AndroidTest；Android测试源码编译不是仪器执行。真机、模拟器、真实存储、Fake编排、构建和业务验收分别报告。[测试Skill](../../.agents/skills/test-nanfengji/SKILL.md)。

## 9. 构建、配置与部署方式

这是可复用流程说明，不授予安装、发布或修改远端权限；本次未执行部署。

1. 确认App与Git根、当前源码／WIP、JDK17兼容运行时和SDK35。Gradle8.7由wrapper提供。本机local.properties、用户Gradle签名与环境变量不写入档案；项目内旧signing.properties文件存在也不代表当前构建读取它。
2. 签名读取完整NANFENGJI_SIGNING环境变量，否则读取用户级nanfengji.signing命名空间；缺项失败。verifyReleaseSigningIdentity拒绝默认Debug身份；兼容更新必须显式核对现装证书摘要。历史兼容例外不等于通用生产签名策略。[App构建](../../app/build.gradle.kts)。
3. 日常只跑相关本地行为测试；交付才完整执行`:app:testDebugUnitTest`、`:app:compileDebugAndroidTestKotlin`、`:app:lintRelease`、`:app:assembleRelease`。原中文路径与ASCII镜像若不同，须证明逐文件输入等价；不因补档重建应用。
4. 冻结APK、包名／版本／非debuggable／证书／SHA及源码输入；构建输出位于app/build/outputs/apk，面向用户副本由Gradle复制到nanfeng目录。已验收产物用原字节交付，新构建就是新候选。
5. 主设备仅在用户当前明确授权下，对兼容Release通过唯一临时文件执行`pm install -r --user 0 <apk>`；回读实际包和保数据证据、清理本次文件；不自动启动UI、不卸载清数据绕过签名。具体门禁以[交付合同](../contracts/build-and-delivery.md)和AGENTS为准。
6. GitHub源码从独立仓库基线建立显式过滤的快照，先核对Git根和源文件候选；PR／main／标签／Release／README合成截图及下载回读各自核验。`prepare-github-draft-pr.sh`、`publish-github-release.sh`有历史默认路径／命名／清理假设，只作待审查工具，不原样复制执行。
7. 云源码在supabase/migrations和functions/google-avatar：SQL包含用户RLS与revision写入逻辑，头像函数检查Bearer并验证用户。部署需单独确认目标项目、配置、密钥生命周期和真实服务结果；本次没有证明远端已应用当前源码。[SQL](../../supabase/migrations/202608090001_nanfeng_cloud_foundation.sql)、[函数](../../supabase/functions/google-avatar/index.ts)。

## 10. 新旧文档与代码冲突登记

以当前代码和适用验证为准，记录旧来源与处理；不为统一文字改业务。完整18组领域冲突见[合同审计](../contracts/audit-2026-10-17.md)，本次主要整理如下：

| 旧来源／表述 | 实际依据与处理 |
|---|---|
| 前版完整档案v1.0.16／schema32／1,592项 | 当前构建和DB已是1.0.17／33；最近最终候选记录1,711项。本次改为带日期的当前表，旧稿归档不删证据 |
| 旧档案“辅助通知”、通知类和测试存在 | Release manifest未登记通知监听器；本次明确兼容解析≠实时生产入口 |
| 早期P0不取图不入账、相册／Shizuku／自动删除计划 | OneShotCaptureProcessor及当前合同已形成模型写账链；旧计划只保留阶段历史，不复活退役入口 |
| 旧分类同步报告称安全、名称和顺序当身份 | 真实事故／Room回归推翻该范围结论；恢复只用逐笔来源事实，不自动反演已合并值 |
| UI标题一律居中被套用首页、暗底黑字和模型同色 | 当前共享导航头规则与首页品牌区例外分别登记；字体Popup四周阴影、OpenRouter三浅色黑字以最新UI证据为准；不删业务月消费信息 |
| 旧资料将连接／回调／安装成功当故障根治 | 原故障前日志不足；triggerCapture仍先记录回调／触觉后处理繁忙，回调数不等于接纳数。诊断完善保留，不补造原始根因 |
| 通用标准要求岛外点击收回 | DynamicIslandWindow未实现外部点击监听，当前仅点岛面收回；这是标准与实现的已知差距，不声称已交付 |
| Manifest的UsageStats及旧截图监听文案 | 权限／兼容服务声明仍在，不证明当前路径使用相册自动发现；说明文字与退役边界有历史残留，本次不改配置。后续若精简，须先核对全部消费者及OEM能力 |
| signing.properties.example曾指示复制到项目signing.properties | App构建只读完整环境变量／用户级Gradle命名空间；2026-10-18已修正示例说明及命名空间，不改构建读取逻辑，也未读取真实私密值 |
| 当前DB exportSchema=false | 没有Room导出schema JSON，不能声称有完整机器schema档案；迁移源码和真实Room测试是现有依据，未来补导出须单独验证 |
| 旧README演示图版本号同为1.0.17 | 图是2026-10-16阶段样本，不等于最终14e全部布局；本次不额外出图。[截图说明](../screenshots/README.md) |
| be25b10标题含GitHub同步、旧状态PUSHED | 只证明当时记录；当前功能及本轮文档未提交，远端未重新查询，不宣布已同步 |

## 11. 已知问题、技术债与后续路线

以下是证据支持的未完成项与维护建议，不是新增实施授权，也不修改既有功能：

1. **故障闭环优先**：原开关随机关闭触发源UNKNOWN。后续若再现，先取覆盖故障前后的有界诊断，分开查系统选择／授权／绑定／回调／窗口／模型／写入；不擅自重授权、不以主设备仪器测试接管。
2. **历史数据保守处理**：69条缺原分类事实不能猜改；饮食新增二级分类名称与边界未确认、尚未实现。保留现值与证据，后续按具体用户目标处理。
3. **明确标准与实现差距**：岛外点击收回尚无窗口实现；回调计数先于繁忙拒绝；完整皮肤×页面×字体、物理折叠、长期OEM和当前真实服务未全验收。
4. **按触及概念减债**：MainActivity、ImageTextExpenseParsingEngine、ScreenshotOrderDecision、ExpenseEditScreen和SettingsScreen仍偏大；优先抽出可独立验证的所有者，保持公开行为和数据合同，不做一次性重写。[架构债务](../architecture-governance.md)。
5. **维护工具与配置治理**：旧全局UI脚本假设待更新；发布脚本的候选过滤／强制清理风险需在发布任务中解决；Manifest旧文案、退役权限与schema导出缺口先列消费者和迁移风险，不在本次文档任务暗改。
6. **验证再扩大有条件**：涉及核心语义先复现回归；涉及设备、云、模型或发布再按具体授权和成本执行。新功能、未来依赖升级、签名身份迁移和物理模块拆分都需要独立范围与验收信号。

## 12. 后续维护入口

五个独立Skill分别负责[开发](../../.agents/skills/develop-nanfengji/SKILL.md)、[排错](../../.agents/skills/debug-nanfengji/SKILL.md)、[测试](../../.agents/skills/test-nanfengji/SKILL.md)、[审查](../../.agents/skills/review-nanfengji-code/SKILL.md)、[同步](../../.agents/skills/sync-nanfengji-docs/SKILL.md)。跨项目提炼见[可迁移开发经验](../可迁移开发经验.md)，既有可复用母版入口仍为[development-reference](../development-reference/README.md)。修改规则只回写领域唯一正文；档案更新事实与原因，历史快照保留原适用范围。
