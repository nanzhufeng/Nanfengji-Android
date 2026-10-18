<!-- nanfengji-contract-role: history -->
> 历史快照：不得作为当前规则或操作授权；[合同索引](../contracts/README.md)。

> docs/architecture-governance.md 在2026-10-17合同复查前的完整内容；下文“当前／最新”和旧命令仅属于原记录时间。现行正文见[原入口](../architecture-governance.md)。原始字节另保存在本轮before-docs.tar.gz，历史证据不因重定位刷新验收时间。

# 南枫记架构宪章与规则所有权地图

> 本文是长期稳定架构入口，记录“什么必须统一”和“当前由谁负责”。全项目状态与验证摘要见 `docs/PROJECT_STATUS.md`，任务接续见 `docs/CURRENT_HANDOFF.md`。

## 顶部动态提示（2026-09-18）

- `feedback/IslandNotice` / `DynamicIslandView` 统一状态展示；`DynamicIslandWindow` 只负责窗口和生命周期。业务层保留事实、期限、去重与写账权威，不允许反馈 UI 裁决交易。
- `AccessibilityIslandBridge` 仅在快捷服务已连接、已同意启用时提供状态栏可点击层；关闭或断开即清理。跨进程待核对由未导出的 `CaptureReviewPromptReceiver` 交回主进程；服务不可用时保留系统通知。
- 主界面、采集浮层、待核对与文件操作使用此公共平台展示边界，不复制底部提示或新 Toast。需要输入、授权或确认的对话框继续遵循既有模态协议。
- 行为边界、覆盖清单和动效审阅见 [顶部动态提示](../dynamic-island-feedback.md)。

## 一键采集输入适配（2026-09-18）

- `ShortcutProbe` 目前拥有用途同意、应用开关、服务连接与回调诊断；`supported` 只由 API 34 门槛产生，不表示宽范围手势可用。`ScreenCaptureAccessibilityService` 当前只注册系统快捷回调，不注册宽范围触摸识别。保留但未接线的 `FlexibleTwoFingerSwipeUpPolicy` 属于已否决方案，不是生产能力。
- 已实现截图/处理链路：服务调用 `AccessibilityWindowCapture`，再调用 `OneShotCaptureProcessor`；后者经私有证据、模型、裁决、复核与唯一账本入口处理。旧“P0 无截图、P1/P2 未接线”描述已失效，本条按当前代码更正。服务不得新增直接 DAO 或第二套裁决/写账路径。
- 系统入口绑定、服务运行、收到回调、接纳一次采集、成功入账是不同事实；当前代码仍有回调计数/震动先于繁忙拒绝的问题。设置“已设置”只能表示服务与至少一个系统快捷入口已配置，不能代表宽范围手势或采集成功。
- 输入安全边界：不得以触摸探索接管、等待第二指后补发单击来实现普通交互；不得以系统底部手势冒充自定义宽范围手势。宽范围能力仍缺已验证平台通道，设计与能力门槛见 [输入架构复核](../capture-entry-architecture-audit.md#第二轮审查与重新设计)。
- `CaptureSettingsNavigation` 是用户显式请求后的限时系统设置导航，不参与手势识别或账本采集；不代选权限，不扫描其他应用正文。与截图阶段读取窗口几何的边界分开。
- 当前验证与迁移状态只见 [实施记录](../one-shot-capture-implementation.md) 和 [交接](../CURRENT_HANDOFF.md)。

## 分类修改与外观所有者（2026-09-18）

- 批量分类只经 `LedgerMutationService` 验证并事务提交；本地选择记忆由 `BatchCategoryPreferenceStore` 持有，不能写入业务分类默认值。
- 编辑事务保留待学习快照，提交后异步记录/恢复学习；不能把旧文档的同步学习描述当保存必须等待的合同。连续修正和删除需防止旧版本学习覆盖当前事实。
- 暗色操作表面与可读强调色分离，由 `AppButton` 和 `AppSkinTokens` 消费；中央＋纯色、月份等时间汇总为无渐变的独立圆角小卡片。图标颜色由事件属性策略统一，不能将全部流水图标硬编码成支出橙色。

## 界面读取与设备草稿

采集授权与服务生命周期的本机诊断由CaptureServiceDiagnostics拥有，仅读自身授权/绑定与启用布尔值；公开读取复用ScreenshotPipelineAuditProvider的应用/shell权限门。它不持有系统授权写权限，不触发模型或账本动作，也不把观察状态当成用户启用选择。

根页面切换由AppNavigationViewModel与RootPageHost共同拥有；子控件横向手势优先，覆盖层及设置子页不触发根切页，返回保留来源状态。后台读取者按可见页面激活，不能为转场同时常驻读取四页数据。

图片复核草稿属于本机缓存，不是正式账本。解码/编码由AsyncImageImportReviewDraftStore后台串行执行；可替代的待写投影合并到最新代次，显式保存/清除保持顺序，页面退出不取消已提交的草稿保存；写入失败如实显示。启动恢复的结果不得覆盖较新的导入/清除状态。AI菜单只读取调用条数，进入历史页再读取完整历史；密钥输入不触发重复解密或模型刷新。

共享包内nodpi头图保持原尺寸和裁剪，由HeaderArtworkCache后台串行解码并按字节限制LRU缓存；排队中已失去页面消费者的请求取消，已开始的解码留给后续相同资源复用，换肤结果按资源身份隔离。界面不得在重组时同步解码整张头图。

同一批表格导入复用操作开始时已取得的有效分类目录；逐条去重、退款关联、汇率快照和写入仍经原LedgerMutationService，不为提速绕过事实校验或改写已有账单。 去重组标识使用非唯一索引加速定位，继续读取当前行；不以批次身份缓存扩大并发写入的过期窗口，历史重复组仍可保留。

设置分组由SettingsRootScreen拥有入口排序，SettingsActionGroup仅绘制共享单列组合卡；不在图标或分组组件持有导航和业务状态。FlatIcons集中语义图形与既有配色，LocalAppIconScale统一视觉缩放，触控命中几何保持原所有者。

分类展示由 CategoryPresentation 统一完整名称、一级身份图标和二级语义/平台图标；CategoryRepositoryImpl 唯一拥有目录展示排序（其他末位）及持久改名，管理页/记账选择器不各自缩写或重排。记账草稿以稳定二级key跟随目录改名。SecondaryPageHeader统一二级页对称避让和居中标题；HeaderArtworkContrast复用头图缓存及实际裁切/位置计算黑白前景，Window状态栏样式仍只由Theme拥有，不用暗色托底。流水列表视口统一持有连续底色及顶部圆角，滚动item不再定义分组外轮廓。

## 产品不可变量

- 完整、准确记录和查看支出是第一优先级；收入是次要能力。
- 金额精度、用户备注、分类、订单身份和真实账本不得为了界面便利而改变语义。
- 自动化结果必须可解释、可追溯、可人工修正；原始证据与用户展示字段分离。
- 系统返回保留页面状态；底部导航是显式重置边界。
- 已实现、定向测试、编译、模拟器、Find N5 真机验证必须分开陈述。

## 唯一所有者原则

一个业务概念只能有一个所有者和一个公开入口。输入适配器只贡献草稿或证据，协调器只编排，只读 Repository 只提供查询，变更服务持有普通写入规则，界面只展示；兼容路径不得覆盖或否决权威结果。

## 当前规则所有权地图

旧截图发现/首提示条目描述保留兼容代码的所有权，运行入口已退役；不得据此重新开启相册监听。当前阶段由一键采集实施记录定义。

| 概念 | 唯一所有者 / 公开入口 | 消费者 | 禁止行为 | 状态 |
|---|---|---|---|---|
| 用户备注 | `ExpenseEntity.userRemark`、`LedgerRemarkPolicy.resolve/withUserRemark` | 列表、两个编辑入口、手工记录、导出、备份恢复 | 页面直接拼接 `merchant/rawText` 作为另一套备注；保存备注时改写原始证据 | 已统一 |
| 模型最终备注 | `ModelLedgerRemarkRules` → `ScreenshotAiFieldCandidate.ledgerRemark` → 统一裁决/待核对的 `userRemark` → `LedgerMutationService` | 后续模型录入、待核对编辑与确认、既有统一备注读取 | 把商品语义当最终备注再拼交易对象；本地硬编码店铺或删词补模型；批量重写历史备注 | [备注合同](../screenshot-model-recording-contract.md#43-最终备注与商品语义分离2026-09-19)；12 组本地响应夹具覆盖解析至写入/展示，真实模型生成待验 |
| 分类目录、默认值和显示顺序 | `CategoryCatalog` / `CategoryRuntimeCatalog` / `CategoryRepository` | 编辑、管理、自动保存、学习、导入、默认初始化与兼容迁移 | 用视觉顺序推断存储槽位；静态别名覆盖真实自建名称；恢复默认目录顺带改旧账 | 规则与测试见 [分类体系](../category-system.md) |
| 分类事故修正 | `VerifiedCategoryRecovery` → `LedgerMutationService` / Room事务；只读取证与私有修正记录 | 经明确授权的逐笔纠错工具 | 缺证据全局反转、重复逆变换、改金额/日期/备注、重跑分类 | 保留原始审计；证明条件与69条缺口见 [复查](../category-second-audit-2026-10-10.md) |
| 来源协议值与公开展示名 | `SourceType` 保留协议身份；`SourceType.displayLabel/displayMark` 唯一输出公开名称与字标 | 流水、筛选、编辑、图表、录入来源状态、设置来源、展示型导出 | 页面、ViewModel 或输入适配器直接展示枚举名、历史产品名或自行维护来源标签；为改展示名重写旧账和备份协议 | 已统一：`JD_BAITIAO` 及“京东白条/白条支付”继续作为协议与输入兼容值，所有 App 展示统一为“京东 / 京” |
| 主动采集反馈与历史媒体发现 | OneShotCaptureProcessor、CaptureIslandFeedback、IslandNotice；历史发现为ScreenshotAutoCaptureManager | 当前窗口采集及历史兼容 | 重新启用相册监听、UsageEvents准入或OCR预筛；迟到反馈覆盖当前会话 | 当前主动动作启动窗口采集，实际阶段/反馈挂载独立；旧媒体发现规则只适用历史，正文见[采集](../one-shot-capture-implementation.md)/[反馈](../dynamic-island-feedback.md) |
| 截图字段、平台身份、订单身份、去重和最终动作 | `ScreenshotTransactionRoleClassifier`、`ScreenshotOrderPageEvidence`、`ScreenshotActiveOrderRegionResolver`、`ScreenshotMerchantEvidenceResolver`、`ScreenshotSettlementEvidenceResolver`、`ScreenshotPlatformEvidenceClassifier`、`ScreenshotOrderDecisionCore`、`ScreenshotEvidenceDao.listDedupHistory` | 截图分析、商城/支付/行程适配器、证据执行、删除后重新录入 | 平台适配器用整页固定模板同时输出交易对象和金额；任一标签缺失时清空全部字段；按来源优先级强选冲突字段；从另一 OCR 候选借标签后默认取多金额行第一个数；品牌词、订单号、联系交易对象、合计、售后或付款工具等单条/通用词组合直接决定平台；把顶部推荐当成整页尾部边界；页面状态参与去重；让已删除流水的孤立证据永久阻止重新录入 | 已统一：平台适配器只贡献平台、商品或专属角色语境；交易对象、结算额、平台分别由唯一字段裁决器独立收敛，已成立字段不因其他字段缺失而消失，真实冲突继续复核。当前订单主体区由结算与订单结构共同定位，推荐、履约、商品和支付方式不能跨角色竞争。平台不存在单证据 `STRONG` 等级，显式品牌也须与独立订单结构交叉确认，支付宝/微信支付/花呗/白条/银行卡等付款工具不决定消费平台；去重历史必须联表确认关联流水仍存在，删除后证据继续保留审计但立即退出去重；订单身份、字段冲突、去重和最终动作由同一核心裁决 |
| 历史OCR/手动图片支付成功页字段与广告边界 | `ScreenshotPaymentSuccessPageEvidenceExtractor` 分别输出交易对象、实扣和可空平台；`ScreenshotOrderPageEvidence` 统一排除广告区 | 支付宝等结果页、多路 OCR、底部广告与最终订单裁决 | 要求所有辅助线索同时出现；用优惠或奖励单独决定平台；因平台不确定而丢弃交易对象/金额；用全局广告尾部污染其他 OCR 候选；看到顶部推荐后把后续真实订单全部当广告；让广告品牌改写订单平台 | 已统一：三个字段独立成立，优惠/奖励/交易方式采用可替换组合；无优惠允许实扣等于原金额；平台不足时保留字段并使用图片来源；存在当前订单主体时排除主体上方推荐，没有主体时保留单候选底部广告尾部规则；广告边界不能覆盖订单主体或跨 OCR 候选传播 |
| 历史OCR/手动图片交易对象角色与复合证据 | `ScreenshotMerchantTextRoleClassifier` 先判页面角色；`ScreenshotMerchantEvidenceResolver` 再裁决交易对象 | 订单页 OCR 适配、标题/商品费用/结算候选入口、`ScreenshotOrderDecisionCore`、待核对候选 | 在任一候选入口绕过角色分类；先对含配送后缀的复合 OCR 整行判角色；仅凭权益、页面操作、履约状态、服务承诺、优惠、地址、付款字段、平台标签或订单元数据认定交易对象；把订单店铺、支付收款主体、交易对象小程序和 OCR 变体一律并列冲突；给某条所谓强证据最终决定权；按来源优先级或单一路 OCR 强行选中 | 已统一：OCR 空格、竖线和箭头变化先归一化；店铺标题与配送标签合并时先切出交易对象语义片段，角色与空间邻近均只判断该片段。页面操作、履约、服务承诺、营销、地址/联系、支付、平台和订单元数据在评分前退出竞争；只有潜在交易对象进入订单区域、结算上下文、实体语义与跨 OCR 一致性的共识裁决。通用解析只有在原始交易对象字段、唯一实付、金额和平台均一致时可作合议补充，不能虚构交易对象或覆盖真实冲突 |
| 聚合行程订单证据 | `ScreenshotRideOrderEvidenceExtractor` | 高德/聚合打车页面适配、平台分类、字段贡献、`ScreenshotOrderDecisionCore` | 用品牌词、完成状态、实时单、司机、路线或孤立金额中的任何一项直接判定平台和订单；按承运商或车型建立白名单；让优惠或附加价替代结算总额 | 已统一：品牌或聚合页结构、完成状态、路线/司机/车辆/行程动作、结算金额必须由不同角色相互印证；无品牌紧凑页、动态调价、预约单与不同承运商共用同一模型，角色不足或冲突时不自动写账 |
| 自动分类裁决 | `AutomaticCategoryDecisionCore`、`CategorySemanticCatalog` | 截图、通知、图片和导入适配器 | 平台或金额决定分类；页面或导入器复制分类优先级；为某个订单或店铺建立分类白名单；历史个人偏好覆盖当前明确商品/组织语义 | 已统一：当前商品、交易对象类型和组织缴费语义先于个人偏好；组织身份及党费、团费、工会/协会/商会会费统一为“组织会费”；湿厕纸、厕纸、卷纸与纸品等商品跨平台统一为“日用百货”；美团仅在无更强商品语义时作食品兜底 |
| 待核对消费及用户操作 | `CaptureReviewCoordinator`、`CaptureReviewRepository`、`CaptureReviewPrefillPolicy`、`ScreenshotPendingReviewReadPolicy` | 截图、通知、首页入口、提示器、完整备份 | 输入适配器直接写账或静默丢弃异常；提示层判断字段/分类；恢复时重分类；把规则升级前的错误候选永久当作当前页面真相；静默重写审计证据或自动确认旧任务 | 已统一：Room 原始任务保留不可变审计事实；未完成截图任务读取时才由当前规则生成待核对视图，单个有效交易对象补齐草稿和分类但仍等用户确认，两个真实交易对象继续完整呈现；读取策略不修改数据库、不自动写账 |
| 截图证据持久化与动作执行 | `ScreenshotEvidenceCoordinator` | `screenshot_evidence`、账本、最终提示 | 执行层替换核心动作或泛化具体失败原因 | 已统一 |
| 模态内容面与背景合成 | `ModalBackdropHost`、`modalBackdropContentLayer`、`ModalWindowBlurBehindEffect`、`AppAlertDialog`；模态表面读取共享皮肤令牌 | Compose Dialog、确认窗、底部浮层、悬浮主导航、原生日期窗 | 对整个 Activity 根节点做无边界模糊；页面直接创建 `AlertDialog` 或重新启用系统 `FLAG_DIM/BLUR_BEHIND`；让圆球、缺口、文字参与背景模糊 | 已统一为三层：页面内容单独柔化，主导航/圆球只接受全屏中性遮罩，Dialog 前景清晰；确认弹窗全部走共享入口，避免抗锯齿亮像素扩散成白边 |
| 语义触觉反馈 | `AppHapticFeedback`、`AppHapticPolicy` | 数字键盘、时间/皮肤滚轮、日期图、饼图、分类/来源/日期选择、保存、复核、导出与备份结果 | 页面直接调用原始 `HapticFeedbackConstants`；同槽位像素移动重复震动；只在拖拽结束时补一次反馈冒充连续卡位 | 已统一：页面只请求 `KEY_PRESS / SELECTION / SNAP / CONFIRM / SUCCESS / REJECT`；连续拖拽每跨入一个新日期或分类槽位反馈一次，同槽位不重复；设备负责具体波形与系统开关 |
| 六浅一暗皮肤、页面背景与卡片层级 | `AppSkin`（身份、稳定 ID、`AppSkinTokens`、`AppSkinVisualRecipe`）；`ExpenseCaptureTheme` 提供两个 Local；`AppSurfaceBackground` 统一顶部渐变/水印；`whiteCardShadow` 统一主要白卡阴影 | 首页、流水、图表、录入、设置、导入/恢复/复核、App 内弹层、皮肤选择器 | 页面解释皮肤 ID；私建页面纯色底、背景渐变/水印、白卡/日历颜色或阴影；用深色底衬或裁切替代正式头图 | 已统一：顶部主题深度快速衰减到灰白底，大字水印位于内容后方并消费皮肤配方；六张正式头图全幅呈现，主要白卡与日期格保持既有层级；系统悬浮窗、通知和系统权限仍排除 |
| 悬浮主导航液态玻璃与中央主操作 | `MainBottomBar` 的稳定色层、`LiquidGlassRefraction` 光学层、完整占用带输入盾牌与圆形命中合同 | 首页、流水、图表、设置及其页面底部内容 | 页面按路由修改导航/圆球透明度；用整体透明模糊冒充折射；光学层软化文字；缺口、圆球和按压反馈各自使用不同几何；把空白输入拆给多个 Spacer/inset；让根手势处理器抢走子按钮；让导航空白点击穿透页面；用圆形绘制裁切冒充圆形触控 | 已统一：四页共用稳定综合色；完整 `74dp` 占用带由单一低层盾牌吸收空白，四个标签和圆形主操作位于高层处理自己的动作，父子手势不竞争；中央操作按半径只接受真实圆面点击。圆球以页面无关底材覆盖略小缺口，无横向硬边、白边、托底、硬圆线或方形 indication；Android 13 以下走诚实降级 |
| Android 响应式布局分档 | `ExpandedLayout` 的 compact / standard / expanded 窗口语义；共享导航、网格和信息密度组件消费该语义 | 主导航、首页日历、分类面板、折叠屏内外屏及后续共享布局 | 按厂商、机型或物理像素写分支；页面各自定义断点；把整页缩放冒充适配；仅用单一设备截图宣称完成 | 已统一首批根因：紧凑手机导航保持单行，七列日历金额完整；标准外屏几何不变。回归覆盖 340/384/413dp、展开阈值和大字体，真机以三星 S23 Ultra 与 OPPO/Find N5 为代表样本而非代码条件 |
| Android 构建签名身份 | app/build.gradle.kts：完整环境变量优先、用户级Gradle专属备用 | Debug/Release配置、兼容覆盖 | 项目凭据、混用不完整配置、换签名卸载绕过 | 已实现凭据来源迁移；兼容历史证书不称生产身份，正文见[交付合同](../contracts/build-and-delivery.md) |
| 同类动作面板与交互分组 | 首页统计由 `HomeSpendingOverview/GroupedActionCard` 承担四范围同级布局；设置动作使用 `SettingsActionGroup`，`SettingsSourceScreen` 统一授权与导入子页，`SettingsBottomContentInset` 统一设置页底部安全距；筛选与弹层分别使用 `FilterBar`、`SelectionSheetOption`、`SectionHeader` | 首页、流水、图表、设置及授权/导入/报告子页 | 设置页复用统计宫格；子页继续使用大型卡片网格或私有底距；页面重复实现设置行、筛选项或弹层选项；为填满卡片制造说明和指标；共享组件持有业务导航、筛选状态、写入或裁决；让筛选承托板透明或模糊以掩盖圆球缺陷 | 已按任务语义分离共享表现层：首页以简短通栏材质题头呼应二级页面，今天/本周/本月/本年恢复原四格彩色图标及金额，日历/趋势仍是独立18dp卡片；不强制套入流水/图表连续内容面。设置动作始终单列、同高，说明和状态均可空；统计下钻由ReportDetailScreen复用SecondaryPageHeader的可选副标题和尾部图标，去掉标题“明细”后缀，连续账单行复用ExpenseCard嵌入模式；滑出动作组统一16dp圆角裁切，卡片阴影随内容位移；技术诊断与危险操作只在用户点击后出现；主导航仅首页保留；设置根页及子页仅保留内容安全距。`FilterBar` 保持边界完整且不透明，圆球交界只由 `MainBottomBar` 负责 |
| 消费日历日期与业务周期 | `SpendingCalendarUiState.anchorDate/selectDate` 拥有选择状态；`SpendingCalendarCyclePolicy` 唯一计算可见范围、格子序列、标题和翻页锚点；金额字号策略按视图角色集中定义 | 标题、左右翻页、日期选择器、查询范围、日/周/月/年格子、Saver | 日期选择器建立第二份业务日期；UI、聚合器分别私算月份顺序或十年边界；空间充足的周/月/年格子按金额位数持续缩字 | 已统一：十年段固定为尾数 7 开始、尾数 6 结束；月份周期固定为 2 月至次年 1 月；周/月/年按布局角色固定字号，密集日格才按长度分档 |
| 流水/图表材质头部与连续内容表面 | `MaterialPageHeader`、共享`MaterialStatusBarProtection`、`LedgerHeroHeader`、`CapturePanelScreen/AnalyticsScreen`及首页`HomeMasthead`；材质读取`AppSkinHeaderArtwork/AppSkinVisualRecipe`；状态栏明暗由`ExpenseCaptureTheme`集中设置 | 首页、普通流水、首页消费明细、图表、独立搜索 | 页面按皮肤ID分支；标题叠范围/条数；每笔再造独立阴影卡；搜索与材质头图叠放；页面直接修改Window图标样式 | 流水顶部和账单通栏；非逐日模式的时间汇总由LedgerGroupCard保留独立24dp圆角小卡片与中性底色间距，展开账单内容仍连续白面，最后一笔统一收底圆角；默认ExpenseCard仍供其他明细使用。图表总支出进入材质头部，下方图表/选中分类/13项图例组成连续内容面，时间/图表/维度仍走既有底部筛选。材质页状态栏按实际头图裁切区域明暗统一切换黑色或白色图标，不加深色衬底；独立搜索只用普通内容表面并恢复常规状态栏样式 |
| 首页概览与自适应卡片 | `HomeScreen`拥有日历/趋势排布与`rememberSaveable(currentDate)`趋势选日；`HomeViewModel`与日历状态仍是原数据所有者 | 手机、展开屏及大字体首页 | 为首页复制统计查询；按机型写布局分支；宽窄分支各自持有趋势选日；新增装饰标签挤占首屏 | 通栏材质品牌题头使用离屏DstIn透明度遮罩，按平滑曲线在题头下约112dp自然消隐，直接露出全局背景，避免固定目标色与实际背景不同形成横缝；四格消费保持同级、原图标色与日期/金额层次，内容轨道最大1040dp；轨道宽度达到740dp时日历与趋势并排。固定头部保留可读状态栏，正文独立滚动；趋势手势读取最新选日回调，布局重排不重置选择 |
| 中性卡面与分皮肤背景减色 | `AppSkinTokens.forHomeCardSurfaces/forMutedPageBackground`；`pageBackdropTintRetention`逐皮肤登记，`AppSurfaceBackground`仍为唯一背景所有者 | 首页卡片、普通日历格、共享页面底色 | 页面私写色值/私有主题；连按钮/数字原色一起覆盖；所有皮肤强套相同比例；重画第二层页面背景 | 首页浅色卡面纯白、日历格#FDFDFD，墨夜采用对应中性深灰；只覆盖6项结构表面字段；普通格细边透明，选中/按压边线仍按原设计。底色按皮肤减色，青林保留0.015，较玄岩0.08更少；顶部材质图、按钮、文字/金额与语义色均保留 |
| App 当前日期与相对日期范围 | `AppCurrentDateClock.currentDate/refresh/monitor`；`HomeUiState.currentDate` 承担首页读取模型日期 | 首页今天/本周/本月/本年汇总与文案、本月每日支出、流水相对日期筛选、图表相对日期范围 | 用一次跨整夜的协程长延时等待午夜；页面或 ViewModel 私自调用 `LocalDate.now()`形成第二时钟；只在筛选变化时计算 TODAY/WEEK/MONTH/YEAR；金额相同时省略日期状态更新 | 已统一：前台恢复立即按墙上时间校准，驻留时最多 60 秒检查一次并在午夜边界切换；首页、流水、图表消费同一日期流，日期本身进入 UI 状态并驱动查询重建 |
| 原图模型、配置、费用与录入 | ScreenshotAiEnrichmentCoordinator、SecureScreenshotAiSettings、私有SettingsProvider、ScreenshotEvidenceCoordinator | 主动采集/重试/人工核对/调用记录 | OCR兜底当前主动采集；模型直接写DB；固定旧型号覆盖配置；未请求伪造usage | 默认DeepSeek→智谱→OpenRouter，使用保存且有效的图片配置；来源和终态规则以[模型合同](../screenshot-model-recording-contract.md)为准，不再按旧千问入口或4秒方案概括所有当前路径 |
| App 导航与页面连续性 | `AppNavigationViewModel`、`AppNavigationState`、页面 `SaveableStateHolder` key | 首页、流水、图表、设置、编辑、分类、订阅、备份 | `MainActivity` 新增页面布尔开关；页面直接改根标签；系统返回清空下层状态 | 首页是唯一主导航承载页；流水/图表使用共享MaterialPageHeader（流水摘要由LedgerHeroHeader承接），设置使用SecondaryPageHeader，均居中标题及原生返回图标；搜索为AppOverlay.LedgerSearch独立二级页，页面返回与系统Back共用导航所有者。嵌套编辑/明细/设置子页先返回来源页，回首页保留状态；首页导航入口仍显式重置目标页 |
| Android 底部系统手势所有权 | `SystemGestureNavigationPolicy` | 根窗口、悬浮主导航、首页/流水/图表/设置底部内容与固定筛选 | 隐藏导航栏后用首次上滑临时召回；App 自造“上滑退出”；为修手势擅自抬高主导航或筛选；恢复不透明系统托板 | 已统一：系统导航栏透明可用且使用默认行为，Android 独占精确底边 Home 手势；首页保留原 `74dp` 主导航；流水/图表固定筛选移至navigationBars安全区上方6dp，滚动内容仅预留筛选空间，内容背景继续延伸到底部 |
| 金额展示与精度 | `MoneyText`（App 用户可见金额）；协议格式留在各自 P5 契约 | 日历、流水、图表、订阅、图片复核、设置、编辑 | 页面私有货币格式；为省空间缩写或改变真实金额；用展示文本参与计算或持久化 | P3 已统一 App 展示；导入导出与备份由 P5 治理 |
| 消费日汇率快照与人民币折算 | `ExchangeRateSnapshotService`、`ExpenseEntity` 的汇率快照字段；汇总只走 `LedgerQueryAggregation` | 手工、编辑、截图、通知、导入、订阅、备份恢复、流水、首页和图表 | 固定汇率；按查看当天重算历史；页面或导入器私自折算；以联网失败为由拒绝保存原币流水 | 已统一写入入口；USD/HKD 按交易日请求 ECB/Frankfurter，非工作日允许最近有效日；已锁定快照不可被后台任务覆盖，待汇率流水暂不进入人民币合计；缓存保留 400 天，历史快照随流水永久保留 |
| 流水只读查询、汇总和分桶 | `LedgerQueryRepository`；Room 实现为 `RoomLedgerQueryRepository` | 首页、流水、图表、图表详情、设置来源状态 | UI/ViewModel 绕过 Repository 访问 DAO；页面持有或遍历完整账本；复制金额换算或有效分类规则；用 `take(1)` 把可见流水窗口冻结成一次性快照 | B4 已统一；连续全量兼容入口已移除，流水与详情实体窗口上限为 300；当前可见窗口持续观察 Room，顶部新增自动进入、删除自动消失，中段窗口保持锚点；普通DAY入口与搜索复用未分组有界分页，不要求逐日展开 |
| 流水关键词搜索 | `LedgerQueryRepository` / `LedgerQuerySql` 拥有全表字段匹配；`LedgerViewModel` 拥有跨日期有界分页窗口 | 流水搜索框、结果总数、结果列表和继续加载 | UI 只过滤当前窗口；只查新版备注而漏掉列表仍显示的历史备注；按月份仅展开一个分组；关键词变化后停留在旧滚动位置 | 已统一：交易对象、规范交易对象、列表实际备注、二级分类和账户由数据库搜索；右上搜索打开无皮肤头图的独立LedgerSearchScreen，使用同一查询仓库的独立LedgerViewModel会话，继承入口日期/收支/分类/平台筛选；关键词结果扁平跨日期分页，紧凑显示真实总数并回到顶部；编辑先返回搜索，退出搜索保留原流水筛选、折叠与滚动状态 |
| 流水新增、修改、删除和证据关联 | `LedgerMutationService`；Room 实现为 `RoomLedgerMutationService` | 手工、编辑、截图、通知、导入、订阅和自动维护 | 新增未登记的 `ExpenseEntity` 构造或直接 DAO 写入；删除后留下悬空证据；输入层重新裁决 | P1 已统一；恢复、便携恢复和确认清空为登记特权通道 |
| 流水统一展示模型 | `LedgerItemPresentation`；备注语义仍由 `LedgerRemarkPolicy` 持有 | App 流水卡片 | 页面从底层字段重新拼标题、第二行、备注、净额或退款摘要 | P3 已统一 App 流水卡片；导出协议由 P5 治理 |
| Activity 文件数据转换 | `MainActivityDataTransfer` | 表格导入、图片预览/提交、CSV/XLSX/图片导出 | `MainActivity` 直接解析、批量写入或序列化文件 | P4 已拆分；系统选择器与生命周期仍由 Activity 持有 |
| 数据清理入口与删除范围 | `SettingsScreen`拥有二级路由及根页保存状态；`DataCleanupSettingsScreen`只展示选择；`AppTemporaryFileStore`持有闲置临时文件清理，既有`DataClearSelection`及清除流程持有五类本地数据删除 | 设置“数据清理”二级页、最终确认 | 根页再增加独立临时文件入口；把缓存删除混入账本删除范围；默认勾选、未选择即可确认；页面直接访问DAO；清理活动租约或已保存导出 | 临时容量卡与本地数据选择分区，默认全不选，底部动作显示项数，确认仅列所选范围；取消保留选择，根页返回保留滚动；不改变账本删除语义或自动临时文件回收策略 |
| 所有导出保存目录与新文档 | `RememberedExportDirectory`持有设备本地目录选择和SAF权限；`RememberedExportFilePicker`协调首次/失效选择与生命周期；既有写入器持有文件内容 | CSV、Excel、流水PNG、分页图片ZIP、完整备份 | 每入口自建选择器或路径偏好；按单文件授权猜父目录；覆盖旧文件；失败留下无说明空文件；迁移系统目录授权 | 统一设备本地持久目录，授权有效时跳过选择；同名新文件、失败精确清理；图片来源与人民币汇总仍消费既有唯一所有者 |
| 编辑金额输入规则 | `ExpenseAmountInputPolicy` | 记一笔、流水编辑页金额键盘 | 页面私有实现表达式、精度和提交格式 | P4 已拆分；现有输入行为原样保留 |
| 图片文字解析公开入口 | `ImageTextExpenseParser` 门面；`ImageTextExpenseParsingEngine` 包内实现 | 图片导入、截图与诊断 | 生产消费者直接依赖算法实现；解析器变成写账或最终订单裁决者 | P4 已拆分门面；算法内部继续增量拆解 |
| 手动图片分级复合导入 | `ImageImportDecisionCore` 区分月账单列表与单笔交易；列表消费 `ImageTextExpenseParser` 的逐条候选裁决，单笔交易委托 `ScreenshotOrderDecisionCore`；`MainActivityDataTransfer` 负责编排；`LedgerMutationService.recordAutomaticEvent` 逐条返回写入结果；`ImageImportReviewDraftStore` 保存剩余复核 | 多图选择器、最近导入报告、图片复核页、私有原图证据 | 任一失败阻断整批；用单笔订单页面门槛否定月账单明细；月度总额否决可信明细；普通导入调用整月替换；页面重新裁决 OCR 或账本结果 | 已统一并经真实 ZIP 验证：可信项立即逐条写入，重复跳过，冲突/拒绝/对账差异独立复核，OCR 失败保留，非账单忽略；复核队列可跨批次追加并凭证据 ID 恢复 |
| 可空用户文本文件语义 | `OptionalTextFieldContract`；完整备份使用 JSON 原生 nullable | 便携 CSV、XLSX、旧版便携 ZIP、完整备份 | 用展示回退文本代替真实协议值；把未设置与主动清空合并；各导入器私自解释状态 | P5 已统一；图片导出属于展示而非可回导协议 |
| 逻辑/物理模块边界 | `ModuleDependencyBoundaryContractTest`；评估见 `docs/physical-module-evaluation.md` | domain、data、UI、ViewModel、Activity | 建空壳模块；让 data 反向依赖展示；未消除模型循环就批量搬迁 | P6 已落实逻辑边界；物理拆分延期至复评门槛满足 |

### 2026-08-01 历史相册/OCR链路边界（不适用于当前主动采集）

- 具体图片 URI 的直达处理必须在快速预判前取得该媒体 ID 的唯一处理权；直达成功不允许顺手触发集合扫描。集合 URI、未发布行、直达失败和健康任务才进入增量补扫，重复启动监听不能重复申请初始 reconcile。
- 提示的提交点是系统窗口实际挂载，不是调用 `show`。挂载请求必须有 deadline 与取消身份，超时后迟到 runnable 永远无效；完整 OCR 不能抢在首提示实际可见前推进。
- 交易对象冲突与历史判重属于不同问题。交易对象冲突不能被兼容标量、平台优先级或 OCR 来源优先级治愈；只有仍绑定现存流水的精确订单号可以把整个结果收敛为零写入重复。已删除流水的孤立历史退出该例外，继续允许重新录入。

### 2026-08-08 分类与分析身份来源记录（当前录入按模型合同）

- `CategoryRuntimeCatalog` 是自动截图链的分类唯一运行时快照。管理分类改名、停用、自建和别名必须同时进入 AI 提示、`AutomaticCategoryDecisionCore`、待核对预填与编辑选项；截图链不得回退到静态 `CategoryCatalog` 生成正式分类。
- 普通消费没有当前可用具体分类时必须进入复核；“其他消费”只保留给非消费转账的数据库兼容占位，不能作为识别失败的自动写账出口。模型分类、模型备注语义、页面商品语义和历史偏好在同一个分类核心合议，任何来源都没有一票决定权。
- AI 缓存身份必须包含提示版本、运行时分类目录指纹、供应商、模型、兼容地址和输入方式。只复用相同身份且至少含一个有效字段的结果；失败、空结果和操作文案交易对象不进入成功缓存，同一身份使用有界重试，禁止以 `captureKey` 的一次调用永久封锁后续有效配置。
- 模型返回的备注、分类和其他有效字段必须随待核对草稿完整保存，即使流程因交易对象、金额或分类冲突提前返回。复核页只能补充和修改证据，不得让较早的局部冲突抹掉已经取得的独立字段。
- 支付成功页的几何同行只按当前 OCR 行高和坐标相交判断；禁止放大容差把顶部实扣与下方交易对象/原价错误配对。页面角色和字段解析可以提供候选，最终写账仍由唯一订单裁决和 `LedgerMutationService` 完成。
- 截图模型选路由 `ScreenshotAiProviderRouting` 定义完整且无重复的主备顺序，由 `SecureScreenshotAiSettings` 持久化，并经应用私有 `ScreenshotAiSettingsProvider` 交给独立截图进程。协调器只能按该顺序串行调用已启用且有密钥的服务；首个可用结果停止，失败、超时、无有效字段或达到重试上限才继续下一位。截图与修正学习默认均按 DeepSeek → 智谱 → OpenRouter 串行回退，各平台使用当前保存的型号、接口地址和输入模式；禁止用固定预设覆盖用户配置。

### 2026-08-21 旧学习记录器边界（不是全部当前修正链）

- `RoomLedgerCorrectionLearningRecorder`是旧兼容首次记录器；当前有意义的自动来源修正由`CorrectionLearningWriter`及保存后的恢复快照处理，不能把旧首次限制扩张为全部学习入口。`LedgerLearningCoordinator` 是待学习修正、外部归纳、个人规则提案和处理状态的唯一编排者；`AiUsageDao` 是真实模型调用的唯一审计写入处。设置页只展示 `SecureScreenshotAiSettings` 持久化的非敏感状态与既有调用账本，不能自行判定学习成功。
- 只有实际发起模型请求才写入 `ledger_correction_learning` 调用记录；关闭、未配置模型或没有合格分类修正只更新本地可诊断状态，绝不伪造调用。模型失败写安全错误类别；模型响应没有有效规则时写“未生成规则”并保留样本为 `PENDING`，只有实际被规则引用的修正才可标记 `ANALYZED`。
- `RoomLedgerMutationService` 只在后续自动录入中以“规范交易对象 + 全部商品语义关键词”的唯一命中应用个人规则；手工、CSV、XLSX 和冲突规则维持原裁决。学习任务、调用历史与规则应用不得直接改写已保存账本。

## 输入入口矩阵

| 入口 | 允许职责 | 必须复用 | 特殊边界 |
|---|---|---|---|
| 手工记一笔 | 收集用户输入并生成标准草稿 | 备注、分类、流水写入规则 | 默认备注为空，不制造 OCR 证据 |
| 流水编辑 | 修改明确的用户字段 | 备注策略、分类、统一变更入口 | 覆盖而非拼接；不得改原始证据 |
| 旧自动截图（已退役） | 仅保留历史证据及兼容代码 | 最终裁决核心、证据协调器 | 自动发现与删除固定关闭，升级取消遗留 Job；备份不能复活 |
| 一键采集（P0） | 系统回调计数、同意和连接诊断 | ShortcutProbe；未来复用模型/证据/统一变更服务 | 当前不取图、不识别、不入账；按钮可用性不等同手势绑定 |
| 手动图片导入 | 保存原图、OCR、图片类型分流、逐条写入、分级汇总、剩余人工复核 | `ImageImportDecisionCore`、`ImageTextExpenseParser` 候选裁决、`ScreenshotOrderDecisionCore` 单笔裁决、分类/备注、`LedgerMutationService`、复核草稿 | 月账单逐条证据不受单笔截图门槛否定；可信项立即入账；单图/单条失败不影响同批其他项；月度/逐日差异只产生复核提醒；普通导入禁止删除或替换历史月份 |
| 通知 | 保存受支持来源证据并辅助裁决 | 标准事件与持久化边界 | 当前是辅助通道，不阻塞截图 |
| CSV/XLSX | 解析行并给出行级诊断 | 分类、备注、标准流水语义、合法汇率快照 | 无效行不应中止整批；保留文件/表/行证据；旧文件缺少快照时按原交易日后台补齐 |
| 订阅计划 | 按周期键生成计划流水 | 分类、备注和流水写入边界 | `(planId, periodKey)` 是幂等边界 |
| 备份恢复 | 精确保真恢复快照 | 恢复格式、关联完整性、事务与回滚、已锁定汇率快照 | 不按当前规则重分类或按当前汇率重算历史记录 |
| 列表/编辑/图表/导出 | 展示统一领域事实 | 统一展示模型或领域策略 | 不得各自重新解释实体字段 |

## 依赖方向

`输入适配器 -> 领域规则/用例 -> Repository/证据存储 -> 统一展示模型 -> UI`。UI、持久化和兼容模块不得反向成为领域真源。

## 变更规则

- 新需求先登记概念所有者，再枚举入口。
- 新生产入口不得直接创建第二套业务结论。
- 旧路径暂未迁移时标为兼容过渡，不得假装已统一。
- 每次只迁移当前任务触及的边界；不为架构整齐顺带重写其他模块。
- 同一问题两次最小修复无效，停止补条件，回查所有权、入口和真实数据流。

## 验证等级

领域契约、入口契约和真实链路分别验证；结果明确标为已实现、定向测试、编译、模拟器、Find N5 真机或尚未验证。

## 文档路由

- 跨项目开发参考入口：`docs/development-reference/README.md`
- 执行步骤：`docs/architecture-governance-sop.md`
- 动态事实：`docs/CURRENT_HANDOFF.md`
- 稳定业务决策：`docs/decision-log.md`
- 本设计依据：`docs/superpowers/specs/2026-07-15-nanfengji-architecture-governance-design.md`
- 物理模块评估：`docs/physical-module-evaluation.md`

实底按钮最终表面与前景由AppButton/skinButtonColors集中解析，先应用皮肤的actionSurface再决定文字/图标颜色，浅色皮肤也不能跳过解析；页面不以静态黑字覆盖深色实底，数据清理走同一组件。

消费日历顶部控件轮廓由SpendingCalendarCard的CalendarControlShape统一持有；外组、选中面、日期及翻页控件均为50%圆角，按压指示先裁切再响应点击，不在各按钮重复固定半径。周期状态和聚合仍由原SpendingCalendarUiState/CyclePolicy持有。

普通页面背景减色由AppSkinTokens.forMutedPageBackground唯一计算；AppSurfaceBackground的渐变及Theme.appColorScheme.background必须复用同一结果。直接使用MaterialTheme.background的编辑页不能回落到未减色主题底，主次按钮强调令牌保留原值。

首页内屏并排卡片由MatchedHomeCardRow在同一measure pass中先测量日历，再以其实际高度约束趋势；日历传递最小高度，曲线不消费额外高度；HomeChartLayout按宽度提供自然绘图区、共同标题槽和日期轴，卡片多余空间留白，不以异步onSizeChanged状态追齐。外屏保留上下排列及原趋势比例。

内屏图表以HomeChartLayout为共同几何所有者，绘图区高度按列宽/1.85并限160–240dp，日期轴与选中标签由HomeChartDateAxis独占两行。日历为六周最大容量及摘要预留稳定空间，因此日周月年/日历柱状图/选中/空数据均不改变同视口卡片高度。曲线及柱图共用绘图区起止Y和42dp/4dp横向图轴内距；多余承载面直接留白。

图例与横向金额条共用ChartBarProportions.chartBarFraction，按金额/组内最大金额归一，零和非正数不画正向条，禁止3%可见下限歪曲真实比例。LegendRows统一测量名称、百分比及金额列宽，中间比例轨道同宽，最长条占轨道88%，右侧统一保留12%留白；名称在左且可换行，选中字体变粗不改变比例尺。前进导航AppForwardIcon与AppBackIcon由共享标题组件持有单折角矢量。

内置分类图标由CategoryIconCatalog持有逐项语义映射，CategoryPresentation负责共享投影，FlatIcons只负责成熟矢量/真实品牌资产与配色。一级及二级内置图形以实际path/资源去重，不以不同enum名冒充不同图形；主设备当前有效目录与内置覆盖逐项对照。此增量不触碰分类存储、排序或账本裁决。

首页HomeMasthead为品牌与年月的界面构图，按用户2026-10-17明确例外恢复左对齐及原始16dp顶部间距、8dp两行间隔、24dp底部间距；不消费SecondaryPageHeader的居中标题/48dp行高规则。真实状态栏安全区、AdaptiveHeaderForeground及业务摘要保持现有所有者。该例外限首页品牌区，不扩散到设置、编辑和其他导航页。

2026-10-17时间卡片还原：固定LazyColumn白色视口/顶部24dp裁切继续拥有外轮廓；LedgerGroupCard仅为年/季/月/周等时间摘要恢复24dp圆角，左右铺满已有视口，相邻间距8dp，展开时仅顶部圆角且下间距0，与同组日期/账单无缝连成整体，收起时恢复完整圆角/4dp下间距，不持有明细数据或展开状态；LedgerGroupExpander只绘制25.6dp圆角方框及16dp双折角状态（整体80%），整卡点击区域不变，点击与按压反馈仍由整个摘要卡持有。每笔ExpenseCard继续embedded=true，不改日期分隔、分页、groupHeaderIndex或折叠状态所有者。

2026-10-17设置增量：SettingsPage.EXPORT拥有导出二级路由，SettingsExportScreen复用既有ExportActionsPanel及业务回调；SaveableStateHolder保留根页/导出页状态，导出范围使用可保存状态。字体Popup仅消费SettingsActionRow实际窗口边界，不持有字体偏好写入；选择仍调用既有onFontSizeCommitted。OpenRouter候选由ScreenshotAiVisionModelPolicy统一过滤联网结果、旧缓存及选择器输入，复用已核验预设，不更改采集/学习调用顺序。

- 会员图形仍由共享FlatIcons所有：MEMBERSHIP为皇冠、MEMBER_CARD为人物星徽会员卡，CategoryPresentation映射不变。OpenRouter三项已批准模型的独立浅底/黑字由aiModelChoiceStyle提供，共用原选择弹层与点击回调，不派生第二套候选目录。
