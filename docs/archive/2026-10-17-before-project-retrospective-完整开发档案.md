<!-- nanfengji-contract-role: history -->
> 历史证据：全文中的“当前／最新”、版本、旧命令和能力描述只属于各自记录日期，不提供现行规则或操作授权；[合同索引](../contracts/README.md)。
> 当前实现与维护请从[现行入口](../contracts/README.md)和[项目状态](../PROJECT_STATUS.md)读取。原证据正文不改写。

# 南枫记完整开发档案

> 复盘日期：2026-10-11。工程名 ExpenseCaptureSystem，产品名南枫记，独立仓库 Nanfengji-Android。本文以实际源码、适用测试和可追溯Git为依据；聊天只提供查证线索。当前状态仍由 [PROJECT_STATUS](../PROJECT_STATUS.md) 维护，长期规则由 [AGENTS](../../AGENTS.md) 维护。

> 维护更新（2026-10-12）：第10节登记的活跃旧口径已按[合同统一记录](../contracts/audit-2026-10-12.md)处理，当前规则从[合同索引](../contracts/README.md)读取；本档案仍保留2026-10-11复盘时的观察，不冒充新的业务验收。

## 阅读导航与证据范围

本文依次记录目标、技术和目录、模块与数据流、关键决策、开发历程、事故、测试、交付、冲突与后续路线。[复盘证据目录](../复盘证据/2026-10-11/README.md)提供文件、结构、文档和两个Git历史的完整索引。

本地基线 `3d1f0a18b4332186fe41e043952206321ec33e6f`；实际验证代码基线 `727124a7fc8d2259a2dc4c1f78ea007667887325`，其后本地提交只改交付文档。独立GitHub构建基线 `1495d7baa12b5b1163c9f3af0d0930a01d096e41`，发布标签落点 `849e04a2ca000b326b74e16571602b99ec521c1f`，发布后文档HEAD `43f7810b65f9f0a0ddaaf9af2e5d118aa606d0f4`。这四种身份不可互相替代，等价性来自[716个构建输入](../releases/v1.0.16-source-inputs.json)，不是提交号相同。

扫描覆盖979个非验收文件（930文本、49二进制），本地238条和独立仓库61条HEAD可达提交。历史私有验收目录646个文件只计数，忽略的机器配置不读值；二进制只做元数据检查。文本全体结构扫描后按所有者和测试做语义复查，不等于逐行形式验证。未为复盘运行真实模型、账号、云同步、账本恢复或主设备操作。

原有同名档案主要针对8月修正学习专项，本轮将其完整保留在[历史学习档案](../archive/2026-10-11-before-full-retrospective-learning-archive.md)，旧方案/问题不自动视为当前事实或执行指令。

## 1. 项目目标与产品边界

南枫记是个人长期使用的本地优先Android账本：手工记账、主动一键采集、模型识别、图片及CSV/XLSX导入、人工复核、分类管理、流水搜索、支出统计、订阅、导出及完整备份。主要目标是可信入账与可修正，而不是追求无条件自动化。[产品简述](../product-brief.md)、[README](../../README.md)与应用组成入口共同支持这一定位。

当前主动输入为“一键采集”，采集前台目标应用窗口原图，交给用户配置的模型，再经过统一裁决与写入。普通系统截图不再自动代表记账意图；旧相册监听、原图自动删除和自动备注整理已退役。手动图片导入仍存在。当前入口和同意版本见[一键采集合同](../one-shot-capture-implementation.md)。

界面使用“分类、平台、备注”。内部交易对象是去重、学习和纠正所用的店铺、餐厅或服务方，不是新增用户输入项。历史源码字段仍可能名为 merchant，不因为沟通名称不同而迁移数据库。[分类系统](../category-system.md)、[第二轮复查](../category-second-audit-2026-10-10.md)。

收入、退款、转账/储值与是否计入支出的语义必须分开；原币事实和交易日汇率快照共同构成统计依据。云账号与加密同步已进入代码，但不是本地账本的强制前提，也不能把代码存在写成当前真实账号验收通过。[架构所有权](../architecture-governance.md)、[当前状态](../PROJECT_STATUS.md)。

## 2. 技术栈与工程配置

| 项目 | 当前代码依据与用途 |
| --- | --- |
| 工程 | Gradle 8.7，单模块 `:app`；[settings](../../settings.gradle.kts)、[wrapper](../../gradle/wrapper/gradle-wrapper.properties) |
| Android插件与语言 | AGP 8.5.2、Kotlin/Compose/Serialization插件2.0.20、KSP 2.0.20-1.0.25；[根构建](../../build.gradle.kts) |
| SDK与版本 | min29、compile/target35、Java/Kotlin目标17、v1.0.16/code18；[App构建](../../app/build.gradle.kts) |
| UI | Compose BOM2024.06.00、Material3、Lifecycle2.8.4、Navigation2.7.7、Haze0.7.3 |
| 存储与并发 | Room2.6.1、Coroutines1.8.1、WorkManager2.10.5，Room schema32 |
| 识别与文件 | ML Kit中文/拉丁16.0.1、Serialization1.7.3、Zip4j2.11.5、ZXing3.5.4；主动采集处理器不以本地OCR兜底模型失败 |
| 账号 | Credentials1.5.0、Google ID1.1.1、云API与客户端加密；构建时可选配置，不记录配置值 |
| 测试 | JUnit4.13.2、Coroutines Test、Robolectric4.16、Android测试源码与Compose测试；禁止connected任务执行 |

依赖版本均取自[App构建文件](../../app/build.gradle.kts)。不能由依赖名称推断对应服务已配置、可用或已经付费验收。Credentials1.5.0保留与AGP基线兼容，构建注释明确1.6.0要求更高AGP；这属于当前兼容决策，不是永久禁止升级。

Release非debuggable，目前未开启代码压缩；构建记录Git提交、工作区脏状态与构建时间，因此新构建不能天然保证APK字节一致。正式签名读取完整环境变量，备用为用户级Gradle App专属配置。缺完整配置即失败；不在项目内保存密钥或口令。[App构建](../../app/build.gradle.kts)。

## 3. 目录与职责

| 路径 | 职责与边界 |
| --- | --- |
| `app/src/main/java/.../ExpenseCaptureApplication.kt` | 依赖组成、数据库与服务初始化、采集/备份/云同步连接 |
| `MainActivity.kt` / `MainActivityDataTransfer.kt` | Android生命周期、系统选择器与根导航；数据转换由后者编排 |
| `domain/` | 领域模型、分类、金额/备注、裁决与写入/查询合同 |
| `data/db/` | Room实体、DAO和迁移；不得成为页面的直接访问层 |
| `data/capture/`、`data/screenshot/` | 当前窗口采集适配、证据协调、截图唯一裁决；也保留退役路径的兼容代码 |
| `data/ai/`、`data/repository/` | 模型调用与配置桥、学习、分类目录、账本写入和只读查询 |
| `data/importexport/`、`data/backup/` | 便携文件和完整备份，协议与展示导出分开 |
| `data/evidence/`、`data/exchangerate/`、`data/cloud/` | 私有证据、交易日汇率、账号与加密同步 |
| `data/notification/`、`data/subscription/`、`data/recovery/` | 辅助通知、定期扣款、显式证据纠错 |
| `ui/`、`viewmodel/`、`feedback/` | 共享界面、读取状态和导航、悬浮提示生命周期 |
| `app/src/debug/`、`androidTest/`、`test/`、`testDebug/` | 探针、Android测试源码、JVM/Room/Robolectric及变体测试；不得部署到主设备 |
| `app/src/main/res/`、`assets/` | 图标、皮肤、权限声明和字体；二进制文件本轮只索引 |
| `scripts/` | 分类清单、回归、演示数据、源码PR与Release工具 |
| `docs/` | 合同、历史设计/计划、验收、发布、checkpoint、开发参考与本档案 |
| `.agents/skills/` | 项目开发、排错、测试、审查和文档同步的重复流程 |
| `verification/`、`artifacts/` | 本地历史验收资产，不是发布源码或可迁移知识源 |

实际文件清单和大小见[文件索引](../复盘证据/2026-10-11/文件索引.tsv)，公开模块符号见[结构索引](../复盘证据/2026-10-11/代码结构索引.tsv)。单物理模块是已作出的风险选择，不等于各层边界已全部无债务。[物理模块评估](../physical-module-evaluation.md)。

## 4. 核心模块、所有者与数据流

| 概念 | 实际所有者 | 约束 |
| --- | --- | --- |
| 应用组成 | [ExpenseCaptureApplication.kt](../../app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt) | 依赖在组成根连接；旧相册管理器存在不等于当前启用。 |
| 当前采集 | [OneShotCaptureProcessor.kt](../../app/src/main/java/com/nanzhufeng/expensecapture/data/capture/OneShotCaptureProcessor.kt) | 保存私有原图和pending身份，再调用模型；取消、超时和中断保留复核，不另写账。 |
| 系统入口 | [CaptureSettingsNavigation.kt](../../app/src/main/java/com/nanzhufeng/expensecapture/data/capture/CaptureSettingsNavigation.kt) | SERVICE与SHORTCUTS有独立目标，跳转不是授权成功；状态须回读系统。 |
| 窗口安全 | [AccessibilityWindowCapture.kt](../../app/src/main/java/com/nanzhufeng/expensecapture/data/capture/AccessibilityWindowCapture.kt) | 只采目标应用窗口；前后目标一致性、安全遮罩与资源释放。 |
| 截图证据与最终裁决 | [ScreenshotEvidenceCoordinator.kt](../../app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinator.kt) | 适配输入贡献字段，终态统一交给订单裁决和账本写入口。 |
| 订单身份与去重 | [ScreenshotOrderDecision.kt](../../app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderDecision.kt) | 订单号存在时最强，缺失仍组合证据去重；生命周期状态不是录入或去重门槛。 |
| 当前分类 | [CategoryRuntimeCatalogFactory.kt](../../app/src/main/java/com/nanzhufeng/expensecapture/data/repository/CategoryRuntimeCatalogFactory.kt) | 有效实际名称优先，稳定键与展示排序分离，停用和自建同名保护。 |
| 账本修改 | [RoomLedgerMutationService.kt](../../app/src/main/java/com/nanzhufeng/expensecapture/data/repository/RoomLedgerMutationService.kt) | 新增/编辑/批量分类/删除通过写入门；账单保存与学习补偿分开。 |
| 只读查询 | [RoomLedgerQueryRepository.kt](../../app/src/main/java/com/nanzhufeng/expensecapture/data/repository/RoomLedgerQueryRepository.kt) | DAO查询、汇总与有界窗口统一，页面不得遍历全账本。 |
| 日期和生命周期 | [AppCurrentDateClock.kt](../../app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/AppCurrentDateClock.kt) | 统一相对日期；页面启动、隐藏及销毁管理读取生命周期。 |
| 证据关联 | [EvidenceLinkIntegrityService.kt](../../app/src/main/java/com/nanzhufeng/expensecapture/data/evidence/EvidenceLinkIntegrityService.kt) | 删除按关联身份解绑，保留可解释证据状态。 |
| 模型配置 | [SecureScreenshotAiSettings.kt](../../app/src/main/java/com/nanzhufeng/expensecapture/data/ai/SecureScreenshotAiSettings.kt) | 保护密钥、主备顺序与用户配置；独立进程通过私有Provider取快照。 |
| 完整恢复 | [FullBackupRestoreCoordinator.kt](../../app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupRestoreCoordinator.kt) | 检查、预览、确认；替换/合并有独立安全边界，不是事故全局反转工具。 |
| 云同步 | [NanfengCloudSyncCoordinator.kt](../../app/src/main/java/com/nanzhufeng/expensecapture/data/cloud/NanfengCloudSyncCoordinator.kt) | 账号状态、恢复码、冲突和上传下载编排，不覆盖本地事实优先。 |
| 定向纠错 | [VerifiedCategoryRecovery.kt](../../app/src/main/java/com/nanzhufeng/expensecapture/data/recovery/VerifiedCategoryRecovery.kt) | 逐笔身份/时间/当前值匹配，批次事务与小型撤销记录，只改授权字段。 |

```mermaid
flowchart TD
  A[主动采集：授权与前台窗口] --> B[私有原图与待处理身份]
  B --> C[模型字段证据]
  C --> D[证据协调与唯一订单裁决]
  E[手动图片与通知证据] --> D
  R[当前分类目录与来源有效学习] --> D
  D --> F{结果}
  F -->|充分且允许提交| G[LedgerMutationService]
  F -->|重复| H[零写入反馈]
  F -->|冲突或失败| I[完整预填复核]
  I --> G
  J[手工或文件确认] --> G
  G --> K[Room账本与证据关联]
  K --> L[统一只读查询与交易日汇率]
  L --> M[首页、流水、图表]
```

不同适配器的准入条件不同：主动采集是模型必需，不因本地OCR候选完整而跳过失败；手动月账单列表逐条裁决，可信项可以录入，冲突与对账差异单独复核。以上图为所有权图，不把所有入口误写为同一个算法。[模型录入合同](../screenshot-model-recording-contract.md)、[架构治理](../architecture-governance.md)。

写入后读取由统一Repository、分页窗口、日期时钟与页面生命周期接收更新。保存成功、学习完成、提示挂载、文件写完是不同提交点；不能用提示调用返回或进度100%代替业务完成。[读取复查](../read-refresh-audit-2026-10-09.md)、[操作响应](../operation-responsiveness-audit-2026-10-09.md)、[灵动岛](../dynamic-island-feedback.md)。

备份保存账本、可迁移目录和学习事实、证据元数据及可用私有原图；密码ZIP与无密码ZIP须如实区分。系统权限、旧媒体URI/ID和设备水位不可直接恢复。[完整备份历史决策](../decision-log.md)、[导出备份专题](../project-problem-retrospective/04-export-backup-and-delivery-timeline.md)。云负载客户端使用AES/GCM，密钥包裹使用PBKDF2WithHmacSHA256；具体参数由实现持有，不在其他平台复制参数就声称安全。[NanfengCloudCrypto.kt](../../app/src/main/java/com/nanzhufeng/expensecapture/data/cloud/NanfengCloudCrypto.kt)、[NanfengCloudSyncPolicy.kt](../../app/src/main/java/com/nanzhufeng/expensecapture/data/cloud/NanfengCloudSyncPolicy.kt)。

修正学习需要区分本地事实与真实外发：`CorrectionLearningWriter.recordSavedAutomaticCorrection`记录有意义的自动来源修正，不以原档案中的“首次且证据仍存在”概括所有当前路径；后续修正按来源关联处理原记忆/规则。账单先保存，再独立尝试学习；失败通过流水上的pending原值快照及backfill恢复，不能因为事件/任务失败回滚正确账单。`AiUsageDao`仅代表真实模型请求，本地事件与等待状态不伪造调用。依据：[Writer](../../app/src/main/java/com/nanzhufeng/expensecapture/data/repository/CorrectionLearningWriter.kt)、[写入服务](../../app/src/main/java/com/nanzhufeng/expensecapture/data/repository/RoomLedgerMutationService.kt)、[旧专项档案](../archive/2026-10-11-before-full-retrospective-learning-archive.md)与[真实Room回归](../../app/src/test/java/com/nanzhufeng/expensecapture/data/repository/RoomLedgerMutationServiceRoomTest.kt)。当前新版“编辑→事件→真实模型→规则→下一笔应用→再次反馈”的完整真实服务闭环仍未重验。

## 5. 关键决策、原因与适用边界

| 决策 | 原因与证据 | 不可误读为 |
| --- | --- | --- |
| 本地优先，保守自动化 | 真实账单容错低，需要可追溯原值与人工修正；[产品简述](../product-brief.md)、[裁决合同](../screenshot-model-recording-contract.md) | 所有未知候选都归“其他” |
| 多入口只贡献证据，唯一裁决/写入 | 分散平台补丁反复覆盖正确字段；[架构治理](../architecture-governance.md)、[截图问题专题](../project-problem-retrospective/01-screenshot-capture-ocr-timeline.md) | 所有入口共享同一准入门槛 |
| 用主动意图取代相册监听 | 系统截图不是必然记账指令，后台链路和手势能力需分开验证；[一键采集](../one-shot-capture-implementation.md) | 已完成全部物理手势/折叠/杀进程验收 |
| 分类持久身份与排序分离 | 展示重排不能迁移历史身份；[事故](../category-migration-incident-2026-10-10.md)、[分类合同](../category-system.md) | 可按位置反向恢复已合并类别 |
| 保存先成立，学习异步可恢复 | 学习失败不应撤销正确账单；[2026-08学习决策](../decision-log.md)、Room行为回归 | 模型调用返回即学习已生效 |
| 历史金额按交易日汇率快照 | 查询日汇率会改变历史统计；[架构治理](../architecture-governance.md)、汇率服务和测试 | 联网失败丢弃原币事实 |
| 查询有界、日期与生命周期统一 | 全量读取、过时窗口、重复分页造成卡顿/旧数据；[读取复查](../read-refresh-audit-2026-10-09.md) | 300行是所有软件固定上限 |
| 单Gradle模块先约束依赖 | 先解决跨层债务再搬模块；[物理模块评估](../physical-module-evaluation.md)、依赖契约测试 | 永久禁止模块化或历史规模仍是现在规模 |
| 六皮肤共享几何与语义，状态连续 | 局部素材修改反复波及导航/筛选/按压；[UI专题](../project-problem-retrospective/02-skins-and-ui-timeline.md)、[视觉验收](../../design-qa.md) | 必须把六种皮肤复制给其他产品 |
| Release冻结后以原字节发布 | 重建有不同Git/时间元数据；[v1.0.16](../releases/v1.0.16.md)、App构建 | 历史兼容证书等于独立生产身份 |

## 6. 开发过程与Git里程碑

Git作者时间只是提交时间，不保证等于事故发生或业务验收时间。阶段以源码变更、决策和验收记录共同定位；完整主题见两个历史索引。

| 阶段 | 主要演变 | Git或文档证据 |
| --- | --- | --- |
| 7月6日起 | Android脚手架、个人分类学习、随手记CSV账本 | `9371bb8`、`84c3d3`、`b26179e`，本地历史索引 |
| 7月上中旬 | 从通知/截图捕获走向可信导入、逐条诊断、原图证据、人工修正；建立完整备份区别于便携格式 | [7月决策](../decision-log.md)、[截图专题](../project-problem-retrospective/01-screenshot-capture-ocr-timeline.md)、[数据专题](../project-problem-retrospective/03-import-ledger-and-data-timeline.md) |
| 7月16—23日 | 六皮肤由换色发展为共享组件；字体/折叠、玻璃导航、底边系统手势、导出完成边界集中治理 | `a9898b5`、`2754771`、[UI专题](../project-problem-retrospective/02-skins-and-ui-timeline.md)、[工程专题](../project-problem-retrospective/05-engineering-device-and-quality-timeline.md) |
| 7月底—8月初 | 低延迟提示、字段角色/几何、订单裁决、采集进程隔离、统一备份保真 | `0b48501`、[架构治理](../architecture-governance.md)、[决策日志](../decision-log.md) |
| 8月8—14日 | 模型结构化证据、运行目录指纹、主备顺序、Google账号及云头像能力 | `d810f56`、`a3a7ba1`、`601f656`；[模型合同](../screenshot-model-recording-contract.md) |
| 8月21—27日 | 修正事实本地优先、AI补充泛化、学习审计与恢复 | [学习决策](../decision-log.md)、学习模块与备份测试 |
| 9月13—19日 | 学习与提示继续收敛，一键采集替代相册意图，窗口取图/模型/入账；入口导航与Shizuku方案边界反复确认 | `c55cdff`、`a08fc9e`、`57e7a1c`；[当前采集合同](../one-shot-capture-implementation.md)、[GitHub v1.0.15提交](https://github.com/nanzhufeng/Nanfengji-Android/commit/c3c125f) |
| 10月9—10日 | 读取/后台暂停、空窗口与销毁边界；采集设置跳转恢复；分类迁移事故取证与逐笔纠错 | [读取复查](../read-refresh-audit-2026-10-09.md)、[入口恢复](../capture-entry-restoration-2026-10-10.md)、[分类事故](../category-migration-incident-2026-10-10.md) |
| 10月11日 | 业务checkpoint、合同与状态固化、v1.0.16构建验证、独立源码PR22及Release下载回读 | `5eb1410`、`e488c4d`、`727124a`、`3d1f0a1`；[发布记录](../releases/v1.0.16.md) |

7月180条、8月30条、9月24条、10月4条本地提交只表示版本记录密度；许多10月修复统一进入10月11日checkpoint，不能据此推断10月仅做四次修改。独立GitHub多次快照/squash历史与本地不一一对应。

## 7. 踩坑、修复与仍然存在的边界

### 7.1 分类迁移事故

错误31→32迁移把显示位置当成历史持久槽位，随后顺序执行名称UPDATE产生连锁覆盖：零食水果被改为烟酒茶，外卖等被合并进零食水果。首次持久槽位是早餐0、正餐1、饮料咖啡2、零食水果3、外卖聚餐4；当前显示顺序与这些槽位不同。多对一迁移未保存逐笔原值，无法无证据全局反转。[事故记录](../category-migration-incident-2026-10-10.md)。

修复恢复稳定键，按同一级分类的精确退役名称兼容，保护当前有效名称和自建同名项；不改原始修正事件。运行目录、学习、复核、编辑、导入/导出逐入口同步；最新修正先检查有效性，旧来源或歧义不得复活过时缓存。[第二轮复查](../category-second-audit-2026-10-10.md)。

真实纠错使用既有归档和修正事实作为候选证据，不把旧归档当作全量最新真值。身份、updatedAt和当前类别逐笔匹配，通过现有写入门/Room事务只改L2，持久化小型撤销记录。历史报告证明10086条目标还原，全部14070条身份/时间及非目标分类保留；69条缺原值证据保持未确认。后续第二轮未得到新可证明修正，不能把这69条猜成任何类别，也不能再次盲跑逆变换。[事故](../category-migration-incident-2026-10-10.md)、[定向纠错实现](../../app/src/main/java/com/nanzhufeng/expensecapture/data/recovery/VerifiedCategoryRecovery.kt)。

授权退役名称包含外卖聚餐→外卖、饮料/饮料咖啡→烟酒茶、早餐/正餐→早中晚餐等精确映射；这是该用户分类治理决定，不是所有账本的通用含义。[分类合同](../category-system.md)。

### 7.2 采集入口跳转与能力误判

采集开关与手势/按键不能共用一个最终目的地。系统界面已打开、服务已绑定、回调已收到、窗口已取到、模型已成功、账单已保存是六种事实。源码区分SERVICE/SHORTCUTS并回读系统状态。10月10日现场恢复并未改源码或重新安装：对比旧包与当前导航方法相同，发现服务及双指目标为空后恢复既有系统配置，并实际核对两个App入口的目的地。当时绑定为何改变仍缺确证，不能归因某次更新一定重置了系统权限。[入口恢复](../capture-entry-restoration-2026-10-10.md)、[采集合同](../one-shot-capture-implementation.md)。

### 7.3 保存、删除与读取刷新

删除最后一条可见流水后，汇总重发曾重启分页；改为复用活跃空窗口。后台聚合暂停改为直接观察STARTED生命周期，最终销毁解除观察，普通编辑遮盖保留有界读取。保存与学习任务分开，避免学习失败使用户误以为未保存。[读取复查](../read-refresh-audit-2026-10-09.md)、[操作复查](../operation-responsiveness-audit-2026-10-09.md)。

### 7.4 导入、格式和证据完整性

月度总额不是每条明细真值，不能少数失败阻断整批；去重不能只按金额，跨币种、方向和退款语义独立。可空文本需要保留未设置与主动清空，导出展示回退不能污染可回导字段。删除流水按linkedExpenseId解除关联，完整恢复与便携导入不是一个协议。[数据专题](../project-problem-retrospective/03-import-ledger-and-data-timeline.md)、[导出专题](../project-problem-retrospective/04-export-backup-and-delivery-timeline.md)。

### 7.5 构建、视觉和发布工具

中文路径JVM运行器历史失败需要ASCII独立源码镜像验证，不能把镜像结果写成原路径通过。Noto字体、皮肤资源、底部手势和悬浮导航曾引发启动或视觉问题；构建通过不能代替当前设备截图与交互验收。[工程专题](../project-problem-retrospective/05-engineering-device-and-quality-timeline.md)、[视觉验收](../../design-qa.md)。

源码导出要用Git NUL分隔路径，避免中文文件名被C quoting误处理；不要盲目全目录复制，把已忽略但历史已跟踪的验收数据或未跟踪缓存带进交付。APK上传成功后必须下载核对大小、SHA与服务器digest。HTTP/1.1是本机历史传输选择，不保证其他网络更快。[发布记录](../releases/v1.0.16.md)、发布脚本及本轮文件索引。

## 8. 测试资产、验证结果与限制

| 检查对象 | 行为依据 |
| --- | --- |
| 稳定分类键、错迁移与自建保护 | [FoodCategoryIdentitySafetyRoomTest.kt](../../app/src/test/java/com/nanzhufeng/expensecapture/data/repository/FoodCategoryIdentitySafetyRoomTest.kt) |
| 来源歧义、最新有效修正 | [CategoryLearningSourceSafetyTest.kt](../../app/src/test/java/com/nanzhufeng/expensecapture/data/repository/CategoryLearningSourceSafetyTest.kt) |
| 运行目录与停用/别名 | [CategoryRuntimeCatalogFactoryTest.kt](../../app/src/test/java/com/nanzhufeng/expensecapture/data/repository/CategoryRuntimeCatalogFactoryTest.kt) |
| 定向纠错幂等、撤销与字段保真 | [CategoryMigrationRecoveryRoomTest.kt](../../app/src/test/java/com/nanzhufeng/expensecapture/data/repository/CategoryMigrationRecoveryRoomTest.kt) |
| 真实Room保存和学习失败分离 | [RoomLedgerMutationServiceRoomTest.kt](../../app/src/test/java/com/nanzhufeng/expensecapture/data/repository/RoomLedgerMutationServiceRoomTest.kt) |
| 分页过滤与绑定参数 | [LedgerQuerySqlTest.kt](../../app/src/test/java/com/nanzhufeng/expensecapture/data/repository/LedgerQuerySqlTest.kt) |
| 后台暂停与观察解除 | [PageReadLifecycleBindingTest.kt](../../app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/PageReadLifecycleBindingTest.kt) |
| 模型请求与字段解析 | [OpenAiCompatibleScreenshotAiProviderTest.kt](../../app/src/test/java/com/nanzhufeng/expensecapture/data/ai/OpenAiCompatibleScreenshotAiProviderTest.kt) |
| 模型配置身份与缓存 | [ScreenshotAiAnalysisIdentityTest.kt](../../app/src/test/java/com/nanzhufeng/expensecapture/data/ai/ScreenshotAiAnalysisIdentityTest.kt) |
| 主动采集取消、超时与中断 | [OneShotCaptureProcessorTest.kt](../../app/src/test/java/com/nanzhufeng/expensecapture/data/capture/OneShotCaptureProcessorTest.kt) |
| 系统设置不同终点 | [CaptureSettingsNavigationTest.kt](../../app/src/test/java/com/nanzhufeng/expensecapture/data/capture/CaptureSettingsNavigationTest.kt) |
| 证据关联完整性 | [EvidenceLinkIntegrityServiceTest.kt](../../app/src/test/java/com/nanzhufeng/expensecapture/data/evidence/EvidenceLinkIntegrityServiceTest.kt) |
| 交易日汇率 | [ExchangeRateSnapshotServiceTest.kt](../../app/src/test/java/com/nanzhufeng/expensecapture/data/exchangerate/ExchangeRateSnapshotServiceTest.kt) |
| 协议可空文本往返 | [OptionalTextFieldContractTest.kt](../../app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/OptionalTextFieldContractTest.kt) |
| 完整备份检查与恢复协调 | [FullBackupRestoreCoordinatorTest.kt](../../app/src/test/java/com/nanzhufeng/expensecapture/data/backup/FullBackupRestoreCoordinatorTest.kt) |
| 云冲突判定与编排 | [NanfengCloudSyncCoordinatorTest.kt](../../app/src/test/java/com/nanzhufeng/expensecapture/data/cloud/NanfengCloudSyncCoordinatorTest.kt) |
| 架构依赖债务限制 | [ModuleDependencyBoundaryContractTest.kt](../../app/src/test/java/com/nanzhufeng/expensecapture/architecture/ModuleDependencyBoundaryContractTest.kt) |

上述是测试资产和覆盖意图，不把文件名当作本轮执行结果。全量最新适用记录来自[v1.0.16验证JSON](../releases/v1.0.16-verification.json)：276套件、1592项，1591通过，1项缺真实ZIP夹具跳过，0失败/错误；Android测试源码编译、Release Lint和构建通过。Python清单13项通过是既有同范围证据复用。

已执行发布门禁为Android Studio JBR环境下的 `:app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :app:lintRelease :app:assembleRelease`，兼容签名属性使用已核验证书；禁用KSP增量是该次完整构建选择。Android测试编译不意味着仪器测试执行。本轮文档复盘不重跑业务门禁、不执行任何connected任务。

模拟器验收仅覆盖最终Release包、Android15独立环境、1140×2616/442dpi、3条合成CSV、四页及46.80元一致；没有登录或模型调用。[四页证据](../screenshots/README.md)。主设备历史cf6375dc包保数据安装与逐笔分类核验，不证明v1.0.16已在主设备安装，更不证明全部物理手势、内外屏和长期运行已通过。[第二轮复查](../category-second-audit-2026-10-10.md)。

## 9. 构建、安装与GitHub部署

1. 确认项目与Git根不同、当前源码及依赖；使用JDK17兼容运行时/Android SDK35。本机sdk.dir与签名仅保存在用户拥有的配置，档案不记录值。
2. 日常执行相关本地JVM/Room回归；交付运行完整单测、Android测试源码编译、Lint与Release构建。不能为了跑测试安装到主设备。
3. 区分独立正式签名和现装历史证书兼容更新。兼容更新属性必须匹配已核实证书；签名不匹配不能卸载/清数据绕过。
4. 验证包名、版本、非debuggable、证书与SHA，冻结APK和输入清单。已冻结并验收的包发布原文件，不重新签名替换字节。
5. 用户当前授权覆盖时，推送精确APK到设备临时目录，执行 `pm install -r --user 0 <apk>`，安装后回读实际包与保数据证据并清理精确临时文件；不自动启动UI。此处是流程，不是安装授权。
6. 发布从独立GitHub main建立干净快照，排除私有验收、配置、密钥、缓存和APK；任务分支→PR→合并main→新版本标签与Release，不推送monorepo分支冒充同一历史。
7. 用合成数据截图更新README；远端验证源码、标签、README四图、Release属性与附件，下载核验大小/SHA/digest。没有CI执行记录时只报告本地门禁。

流程依据：[README](../../README.md)、[发布脚本](../../scripts/publish-github-release.sh)、[源码PR脚本](../../scripts/prepare-github-draft-pr.sh)、[质量与交付母版](../development-reference/04-quality-and-delivery-reference.md)、[v1.0.16发布](../releases/v1.0.16.md)。脚本与合同的差异见下一节；本轮未执行脚本发布。

v1.0.16/code18发布资产 `20261011_Nanfengji-Android_v1.0.16_CompatibilityUpdate.apk`，119779403字节，SHA256 `5d5c3cd245466a6e688f238aa288f016352097e0542c9429e84c8d618807a03b`。这是非debuggable Release，沿用历史Android Debug证书以保持兼容，不称独立正式生产签名。[下载与证据](../releases/v1.0.16.md)。

## 10. 文档、代码与历史冲突登记

本轮不修改业务代码、发布脚本或历史报告。下列旧表述不得作为当前事实，后续开发从当前合同/源码读取。

| 冲突 | 实际证据与处理口径 |
| --- | --- |
| 原同名学习档案混有修复增量及更早目标建议 | 已归档。旧建议把编辑与学习放同一事务，当前保存先成立、学习第二原子阶段且可恢复；旧商户输入/schema27/重建发布步骤不可覆盖最新合同。其未验证真实服务边界继续保留 |
| product-brief顶部仍写P0不取图/不入账 | 当前OneShotCaptureProcessor保存原图、模型识别并交给证据协调；当前一键采集合同有真实旧包链路记录。P0是阶段历史，不能作为当前实现描述 |
| decision-log保留恢复自动删图、Shizuku宽手势提案 | 日志是历史决策；当前采集合同已退役旧相册/自动删除，最新入口改为系统双指与音量键。不得从旧日志重新启用 |
| 旧分类同步报告曾称迁移安全 | [旧同步报告](../category-synchronization-audit-2026-10-10.md)已标记被事故推翻；真实Room与事故身份证据优先。名称存在不证明语义正确 |
| 根AGENTS含固定模拟器号和“本任务不重复安装” | 是暂态任务信息，本轮移除；长期规则仅要求任务隔离、明确授权与逐次核验 |
| README称源码快照不会带入私密/缓存，PR脚本使用rsync --delete | 脚本明确排除verification/artifacts等，但没有覆盖所有缓存名称和未跟踪文件。现次发布用过滤的Git文件清单；不能盲跑该脚本或因.gitignore存在就认为历史已跟踪文件安全 |
| README给出发布脚本快捷命令，当前包为兼容更新 | 脚本默认寻找“正式版”命名并生成通用说明；当前CompatibilityUpdate冻结资产需要显式正确输入和签名披露，通用脚本不是原样重放说明 |
| 物理模块评估引用227生产Kotlin等“当前”规模 | 该表是7月19日测量，当前结构索引不同；保留阶段证据，不称最新性能基线 |
| 早期产品简述称账号/云同步不作为目标，现有实现已包含账号及加密同步 | 初稿产品边界具有阶段性，当前源码已实现相关能力；本轮未重验真实账号/云服务，不能据初稿否认实现，也不能据源码宣称服务已通过 |
| 状态文件PUSHED只对应此前发布 | 本次新增档案和Skills未提交/推送；更新状态为本轮文档LOCAL ONLY，保留此前发布事实 |
| 历史产物目录已加入gitignore | 当前仍有646个历史跟踪文件；ignore不等于取消跟踪。不得自动删除历史，也不得带入独立源码发布 |

## 11. 已知问题与后续路线

### 已确认缺口

- 69条事故后多对一分类仍缺逐笔原值；9条旧修正未关联这些记录。未知不等于恢复失败已解决，不自动分类或整库替换。[事故与第二轮复查](../category-second-audit-2026-10-10.md)。
- 新版主设备安装、物理手指、折叠切换、系统长期杀进程及真实模型/账号/云同步未在v1.0.16发布轮重验。[PROJECT_STATUS](../PROJECT_STATUS.md)。
- 一项真实ZIP回放缺夹具跳过，不能报告全量业务回放已通过。[验证JSON](../releases/v1.0.16-verification.json)。
- 单模块仍有登记依赖债务、大文件及历史退役实现；已有契约约束不等于已完成物理模块化。[模块评估](../physical-module-evaluation.md)、[结构索引](../复盘证据/2026-10-11/代码结构索引.tsv)。
- Room设置exportSchema=false，当前不提供完整导出schema快照；不是本轮发现的迁移失败，但将来是否开启并纳入治理尚未决定。[AppDatabase](../../app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt)。
- 发布脚本过滤、兼容包命名/说明和历史已跟踪验收资产需要单独治理授权；本轮只记录，不修改或清理。

### 后续建议（未实施、不是新增授权）

1. 优先补当前包的主设备与系统入口定向验收，分项记录目标窗口、回调、模型、账本、重复、内外屏与恢复；真实服务需按当前授权执行。
2. 仅在新增身份/时间匹配的原值证据时继续69条调查；对迁移追加稳定键、自建、精确旧名、幂等、失败回滚和学习来源回归，不用商品语义代替历史原值。
3. 文档和发布流程先消除冲突入口，再根据实际收益复评大文件、依赖减债与schema导出；不为统一形式直接搬模块、重建数据库或重写全部旧档案。

以上路线来自已登记缺口与实现约束，未声称已排期、已授权或已完成。可迁移经验另见[可迁移开发经验](../可迁移开发经验.md)。


### 2026-10-17 操作流畅度增量（LOCAL ONLY）

根切页连续平移与左右滑动；草稿编解码和包内头图移出界面线程，模型菜单减少无用读取，同批导入复用分类目录并为去重组新增非唯一索引。保留逐行当前事实校验，拒绝会扩大并发过期读取窗口的批次身份缓存方案。最终66960365，1687通过/1既有跳过，隔离AVD的14000条合成账单所有字段哈希不变；主设备未安装。环境渲染ANR对照与未验证范围见[最终证据](../contracts/interaction-performance-review-2026-10-17.json)。


### 2026-10-17 设置整合与共享图标（LOCAL ONLY）

用户要求减少设置碎片、放大去底框、再整体缩小15%，并修正备份/账号同步图形。现收拢为四个任务组，保留皮肤条，图标由共享FlatIcons维护79项差异映射；原54组主配色逐项保持。65556a16构建及1687通过/1既有跳过，主设备未安装、账单未操作；最终视觉范围及缺口见[验证JSON](../contracts/settings-icons-review-2026-10-17.json)。
