# 南枫记项目 Context

## 1. 项目身份

| 项目 | 当前事实 |
|---|---|
| 产品名称 | 南枫记 |
| 项目路径 | `/Users/nanzhufeng/CodexProjects/software-dev/ExpenseCaptureSystem` |
| 目标平台 | Android 手机与折叠屏 |
| 应用包名 | `com.nanzhufeng.expensecapture` |
| 当前分支 | `codex/nanfengji-v1-0-2-release-20260821` |
| 当前本地源码基准 | 2026-08-27 本地 checkpoint；最终候选 `1.0.4 / 6` 的 SHA-256 为 `47f33370f72fb1c0950fbdf2f8d760978ad81bd8b5f2fa134733c591f8f462ac`，精确提交号由 checkpoint 报告提供 |
| GitHub 正式源码 | `nanzhufeng/Nanfengji-Android` 的 `main` 当前脱敏快照；精确提交以远端 `main` ref 为准 |
| 正式产物 | `app/build/outputs/apk/nanfeng/20260810_南枫记-Android_v1.0.0_正式版.apk`（`95,117,622` 字节） |
| 当前本地正式 APK SHA-256 | `0279185e6cfcccce57b532556f19b87817cd6a7df8266b82ef88efd0ecf18f93`（2026-08-10 本轮冻结） |
| GitHub Release | `v1.0.0`：`20260810_Nanfengji-Android_v1.0.0_Release.apk` 与 `SHA256SUMS.txt` |
| GitHub Release APK SHA-256 | `0279185e6cfcccce57b532556f19b87817cd6a7df8266b82ef88efd0ecf18f93`（2026-08-10 已从 GitHub 反向下载核验） |
| OPPO 当前安装 APK SHA-256 | `e42449d5443d63888152ba1886147951183f298864cc2d565f7656f310d01064`（2026-08-27 上一视觉候选；同签名覆盖后 `firstInstallTime=2026-07-09 00:49:35`、数据目录未变） |

本文件描述当前正式基准与最新本地开发 checkpoint，不承担历史流水账。2026-08-27 的 `47f333…` 已完成全量 JVM/Release 门禁但尚未安装 OPPO，不能替代上表设备事实或 GitHub Release。跨项目复用从 [开发参考母版](development-reference/README.md) 开始；历史决策看 [decision-log.md](decision-log.md)，当前交接看 [CURRENT_HANDOFF.md](CURRENT_HANDOFF.md)，完整经验与证据分类看 [app-development-experience-audit.md](app-development-experience-audit.md)，通俗的问题时间线看 [项目问题复盘](project-problem-retrospective/README.md)。

## 2. 第一用户任务与完成定义

南枫记是本地优先的个人账本。第一用户任务不是“打开 App 手工记一笔”，而是用户在受支持平台完成订单后截图，App 在未打开前台的情况下捕获证据、识别订单、去重并给出可解释结果；明确可信的流水自动录入，冲突项带完整候选进入人工确认。

功能完成必须同时满足：

1. 真实截图或导入文件进入唯一业务入口。
2. 商户、实付金额、时间、分类和订单身份由统一裁决核心决定。
3. 成功、重复、待确认、失败和忽略是相互独立的结构化结果。
4. 后台提示、复核页、流水、图表、导出和历史读取同一账本事实。
5. 自动测试、构建、隔离模拟器与真实设备证据分层成立。
6. 真机覆盖安装保留数据，正式包不是可调试或测试包。

## 3. 技术栈

| 层级 | 技术 |
|---|---|
| 构建 | Gradle 单模块 `:app`、Android Gradle Plugin 8.5.2 |
| 语言 | Kotlin 2.0.20、Java/Kotlin 17 |
| UI | Jetpack Compose、Material 3、Navigation Compose、Lifecycle/ViewModel |
| Android 基线 | compile/target SDK 35、min SDK 29 |
| 数据 | Room 2.6.1、本地优先数据库、显式迁移 |
| 并发与后台 | Kotlin Coroutines 1.8.1、WorkManager 2.10.5、JobService、前台服务、Receiver |
| 识别 | ML Kit Text Recognition 与中文模型 16.0.1、多区域 OCR 证据合并 |
| 序列化与文件 | Kotlin Serialization 1.7.3、Zip4j 2.11.5、CSV/XLSX/图片与完整备份导出 |
| 代码生成 | KSP 2.0.20-1.0.25 |
| 测试 | JVM 单元/契约测试、Android 测试源码编译、隔离模拟器、OPPO 真机 |

稳定签名配置由 Git 忽略的本机 `signing.properties` 提供。本项目文档、Skill、测试和仓库不得写入签名密钥或口令。

## 4. 目录结构

```text
ExpenseCaptureSystem/
├── AGENTS.md                         # 项目安全、设备与验收规则
├── app/
│   ├── build.gradle.kts              # Android、依赖、签名与产物命名
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml   # 权限、服务、Receiver、Tile、Widget
│       │   ├── java/.../
│       │   │   ├── data/             # Room、查询、导入导出、证据与裁决
│       │   │   ├── domain/           # 领域模型与分类语义
│       │   │   ├── entry/            # Tile、Widget 等 Android 外部入口
│       │   │   ├── ui/               # Compose 页面、共享组件、主题与导航
│       │   │   └── viewmodel/         # 页面状态与领域用例协调
│       │   └── res/                  # 字体、图标、皮肤资源与 Android 配置
│       ├── test/                     # JVM 契约、真实样本回放与源码边界测试
│       └── androidTest/              # 隔离设备夹具与集成入口
├── docs/
│   ├── context.md                    # 当前技术与架构上下文
│   ├── architecture-governance.md    # 概念唯一所有者
│   ├── app-development-experience-audit.md
│   ├── CURRENT_HANDOFF.md
│   ├── decision-log.md
│   └── project-problem-retrospective/ # 按主题整理的通俗问题时间线
├── verification/                     # 可持久化的模拟器、真机、性能与视觉证据
├── design-qa.md                       # 视觉验收记录
├── build.gradle.kts
└── settings.gradle.kts
```

## 5. 架构与数据流

### 截图录入

```text
受支持平台截图
→ 系统截图事件 / 后台入口
→ 短扫描锁发现并原子认领媒体 ID
→ 快速提示通道（与历史维护、完整 OCR 分离）
→ 有序处理历史去重 + captureKey 单活动反馈会话
→ 私有原图证据库
→ 多区域、多来源 OCR 字段证据
→ ScreenshotOrderDecisionCore / MerchantEvidenceResolver
→ 金额、商户、时间、分类、订单身份统一裁决
→ LedgerMutationService 去重写入
→ 自动成功 / 重复 / 预填人工确认 / 可解释失败
```

OCR 适配器只能贡献带来源、角色和空间位置的证据，不能直接生成最终流水。商户冲突按页面语义角色、证据来源等级和空间位置裁决，禁止通过商家白名单补丁解决。已处理媒体使用有序有限历史承担幂等，提示按截图身份隔离；无关截图、迟到进度和旧终态不能关闭或覆盖当前会话。

截图阶段耗时由 `ScreenshotCaptureLatencyTrace` 统一记录，只保存时间点、来源和结果，不保存识别正文。系统信号、媒体可读、快速 OCR 排队/执行、浮层挂载、完整 OCR 与终态必须分别可测；历史账本维护不得出现在新截图发现的前置链上。

### 多图账单导入

```text
多图批次
→ 逐图 OCR 与列表候选
→ ImageImportDecisionCore 逐事件规范化
→ 自动写入 / 重复 / 待确认 / 失败 / 忽略
→ 批次仅汇总，不设整批总闸门
```

某张图或某条候选失败，不得回滚同批其他可信流水。月度总额只提供对账证据；没有订单证据时不得按差额虚构流水。

### 查询、展示与导出

普通页面统一从 `LedgerQueryRepository` 获取有界明细窗口和数据库汇总，写入、删除和修正统一经 `LedgerMutationService`。CSV、XLSX、图片和备份读取同一导出模型；格式、命名、进度和错误由共享导出流程输出。

### 直接操纵、触觉与皮肤预览

```text
手势 / 按键 / 选择 / 最终结果
→ 页面请求语义事件
→ AppHapticFeedback 映射到 Android 系统触觉
→ 设备按系统设置与硬件能力反馈
```

日期图和饼图在拖拽过程中每跨入一个新的离散槽位反馈一次；同槽位内像素移动不重复。皮肤滑轨把实时滚动距离只用于连续图层透视，跨入新皮肤时更新内存预览并反馈；只有“完成”才持久化，取消或系统返回恢复原皮肤。

### 悬浮主导航光学分层

```text
全高页面背景 / 可滚动内容 / 页面固定控件
→ 裁切到导航形状的折射与磨砂层
→ 页面无关的稳定皮肤色层
→ 不参与背景采样的文字、选中态与中央主操作
```

玻璃导航不再占用实体底栏位或铺设白色托底。Android 13 及以上由位置相关的局部折射保留直线弯曲和聚拢细节；低系统诚实降级为稳定综合色、克制模糊和局部柔光。中央圆形主操作的缺口、可见表面和按压反馈共享同一几何合同，避免抗锯齿白边、额外圆托和矩形 indication。

### 底部系统手势所有权

Android 根窗口由 `SystemGestureNavigationPolicy` 统一保持 edge-to-edge、透明可用导航栏和默认系统手势行为。精确底边 Home 手势归系统所有，App 不隐藏导航栏后等待首次上滑召回，也不创建私有上滑退出或手势排除区。系统行为与视觉几何分离：主导航继续保持已确认的原底部位置，修复系统手势不得顺带抬高主导航、筛选或页面内容。

页面根背景统一由 `AppSurfaceBackground` 提供顶部皮肤深度、快速衰减到灰白底的渐变与内容后方水印；页面本身不再覆盖第二层纯色底。流水与图表底部固定筛选保持独立覆盖层，滚动安全距离由内容自身拥有；需要分组时由唯一 `FilterBar` 绘制紧贴控件行的灰色承托板，不截短页面视口。

## 6. 关键所有者

- 分类目录与迁移：`CategoryCatalog` / Repository。
- 截图订单裁决：`ScreenshotOrderDecisionCore`。
- 商户证据裁决：`MerchantEvidenceResolver`。
- 自动分类：`AutomaticCategoryDecisionCore`。
- 人工确认预填与状态：Review Coordinator / Prefill。
- 多图导入：`ImageImportDecisionCore` 与数据传输编排器。
- 账本写入：`LedgerMutationService`。
- 账本查询：`LedgerQueryRepository`。
- 皮肤和共享 UI：`AppSkin` 与共享设计令牌/组件。
- 语义触觉反馈：`AppHapticFeedback` / `AppHapticPolicy`。
- 悬浮主导航综合色与圆形交互：`MainBottomBar`；折射能力：`LiquidGlassRefraction`。
- Android 底部系统手势：`SystemGestureNavigationPolicy`；不得反向拥有 App 底栏视觉几何。
- 页面渐变背景与水印：`AppSurfaceBackground` / `AppSkinVisualRecipe`。
- 流水与图表共享筛选表现：`FilterBar`；筛选状态与业务回调仍归各页面。
- 截图处理历史与提示会话：`ScreenshotCapturePreferences` / `ScreenshotCaptureOverlay`。
- 历史证据回补：唯一 WorkManager 任务，冷启动后延迟执行。

完整所有权表以 [architecture-governance.md](architecture-governance.md) 为准。

## 7. 构建与验证入口

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:compileDebugAndroidTestKotlin
./gradlew :app:lintRelease :app:assembleRelease
python3 ~/.codex/skills/design-apps-with-nanfengji-ui/scripts/audit_nanfengji_ui_baseline.py .
```

验证等级必须分别记录：源码/契约、构建、隔离模拟器、真机 UI、真实后台链路、数据不变核验。任何低等级结果不能替代更高等级。

Android 常规视觉基线是目标设备实际生效的外屏视口；折叠展开态必须单独验证可用空间分布和状态连续性。南枫记当前专项设备参数保留在项目规则中，不推广为其他产品固定像素。

## 8. 安装与数据安全

- 模拟器可显式指定序列号卸载、重装或清理测试 App，但不得把模拟器数据冒充用户真账本。
- OPPO 只安装通过门禁的正式验收 APK；先核对证书，再推送到设备临时目录并执行 `pm install -r --user 0`。
- OPPO 禁止卸载、`pm clear`、安装测试辅助包或直接修改数据库。
- 覆盖安装前后至少核对版本、可调试标记、包停止状态和数据保留；高风险数据变更还需全表逻辑哈希或等价证据。
- 后台截图验收不能使用 `am force-stop`，因为 stopped package 依法不会接收后台组件；使用受控进程回收并核对 `stopped=false`。

## 9. 当前正式基准

- JVM：1072 项强制重跑，0 失败、0 错误、1 项条件跳过。
- Android 测试源码编译、Release lint/build：通过。
- 六皮肤设计基线：19/19。
- 六套皮肤 × 七类状态矩阵：42/42。
- 真实 16 图生产回放：761 条自动可信、2 个完整预填候选组；最终 10 个复核项包含 2 个可确认订单与 8 个只读对账提醒。
- OPPO 已同签名覆盖当前正式包 `2f0f3e32…991e2933`；App 数据目录 inode `1663076` 未变，`stopped=false`，独立 `:screenshot_capture` 进程和 specialUse 截图前台服务正常。安装过程未切换当前淘宝前台画面，本轮未写入、删除、恢复或修改账本。
- 商家候选由 `ScreenshotMerchantTextRoleClassifier` 先统一排除页面操作、履约状态、服务承诺、营销、地址/联系、付款、平台标签和订单元数据，再交给 `ScreenshotMerchantEvidenceResolver` 做复合裁决；不存在强证据一票决定，真正多个商家继续人工核对。
- `ScreenshotActiveOrderRegionResolver` 只负责定位“结算区之前的当前订单主体角色”，不替代商家共识；店名箭头被 OCR 漏掉时仍可恢复主体，推荐、配送、商品、服务和支付方式不能跨角色投票。支付宝、微信支付、白条和银行卡等支付工具不得反向决定消费平台。
- Find N5 外屏已验证皮肤纵向滚筒、连续透视、实时预览、取消恢复与拖拽卡位状态；模拟器不证明物理马达强弱。
- 独立 Find N5 规格 AVD 已验证四页同材质导航、局部折射、圆形按钮亮底/遮挡/按压态；本轮 checkpoint 未占用 OPPO 或其他任务模拟器。
- 独立 Find N5 规格 AVD 已验证流水四项、图表三项共用边界完整且不透明的灰色筛选承托板；承托板不再通过透明渐隐掩盖圆球交界，列表内容仍可延伸到承托板和导航后方。
- 消费日历范围、标题、格子与翻页统一由 `SpendingCalendarCyclePolicy` 计算：年视图采用 7–6 十年段，月视图采用 2 月至次年 1 月；周/月/年金额字号按布局角色固定，密集日格才按长度分档。独立 AVD 已实看，当前包已安装 OPPO但本轮未重做真机日历视觉复验。

## 10. 尚存风险

1. ColorOS 与其他厂商的自启动入口和后台限制属于外部系统约束；App 只能提供最佳定位、可执行提示和回归证据，不能静默授权。
2. 真账本完整恢复/覆盖是高风险操作，不能用普通导入测试替代；系统权限也不属于 App 备份数据。
3. 超长图片完整 OCR 回放已验证正确性，但耗时和进度体验仍需持续以真实设备数据监测，不能用单次峰值宣称性能完成。
4. 当前为单 Gradle 模块；物理拆分已完成量化复评，但模型反向依赖尚未清零，当前收益不足以覆盖迁移风险。先治理逻辑边界，达到复评门槛后再评估提取稳定核心模块。
5. 其他 OEM 的系统设置深链、后台截图长期稳定性以及系统升级后的行为仍需按目标设备实测，不得从 ColorOS 结论外推。
6. Android 系统触觉会按厂商马达与用户设置映射；自动测试只能证明语义与触发时序，不能证明不同手机的主观强弱完全一致。
7. 根主题实时预览已在当前设备链稳定；其他 OEM 图形栈仍需按设备抽样，不能从单一机型外推绝对流畅度。
8. 液态玻璃的 RuntimeShader 折射当前只在 Android 13+ 与独立 AVD 完成定向验收；低系统降级和更多 OEM GPU 尚需抽样，不能把单一模拟器结果外推为全部设备一致。
