<!-- nanfengji-contract-role: state -->
> 状态快照：按记录时间和范围读取；[合同索引](contracts/README.md)。

# 当前交接：完整备份与所有记录导出修复

## 最新验证（2026-10-16，优先于下方历史记录）

### GitHub v1.0.17发布（2026-10-16，已完成）

- [v1.0.17正式Release](https://github.com/nanzhufeng/Nanfengji-Android/releases/tag/v1.0.17)已发布；[源码PR#25](https://github.com/nanzhufeng/Nanfengji-Android/pull/25)已合入main。Code baseline：`d7c1c5142f3adfad1918747c81acc6707350bf70`（发布标签指向该提交；后续仅文档回执）。本地monorepo原有WIP保留，未推送错误根目录历史。
- v1.0.17/code19，APK119894091字节；SHA256 `17fa3439f55cbae85d6b59d6e34c80ade95d0a5b6f0ff0dac3be166c5c5fec1c`。非debuggable Release，沿用历史Android Debug兼容证书。服务端摘要与完整下载回读均匹配冻结原件；最终仅1个APK资产，未覆盖旧版本。[发布回执](releases/v1.0.17-publication.json)。
- 733项构建输入与远端发布源码一致；完整1668项中1667通过、1既有真实ZIP夹具缺失跳过，Android测试源码编译、Release Lint与构建通过。冻结后未重建或重签；网络长连接重置后以29块暂存草稿，由GitHub服务器校验拼回相同原字节，临时分块与辅助分支已删除。
- README四张当前Release截图来自任务独立可见Android15模拟器：1140×2616/442dpi/font1.0；正常CSV导入3条合成账本，总支出46.80元，首页/流水/图表一致。白底导出面板本月选中清晰且有选中语义；未配目录导出不启动目录选择器。安装包回读一致，无真实消费/账号/模型请求，任务模拟器已关闭。
- 本发布阶段未安装主设备、未改写用户账单或真实云。主设备仍为此前2ce27dc0/code18；v1.0.17真机新UI、物理手势、真实模型和新云路径验收NOT RUN。后续安装须按当前明确授权和保数据门禁执行。[验证范围](releases/v1.0.17-verification.json)、[源码输入](releases/v1.0.17-source-inputs.json)。

### 最新增量（2026-10-16）

- 最新导出面板视觉调整：外层纯白；全部/本月/今年/自定义改为单选FilterChip，当前项用主题色填充、同形描边、勾选图标和加粗文字明确显示，具备选中语义；自定义仅在日期确认后选中，取消保留原范围。沿用日期范围与实际导出回调，无账单改写。相关11项回归通过；完整1667通过/1既有跳过、Android测试源码编译、Release Lint/构建通过，733输入冻结候选2ce27dc0。本次用户明确覆盖后已验签保数据安装，[安装回读](contracts/export-panel-overlay-2026-10-16.json)全部检查通过，14084条及摘要/采集设置/包身份保留，服务连接启用监听注册且空闲。未自动打开UI，真机视觉未验收。
- 最新局部布局请求已修正：导出保存位置位于“备份与恢复”下、“临时文件”上。仅SettingsScreen动作行顺序改变，compileDebugKotlin通过（/tmp/nanfengji-export-directory-before-temp-20261016.log）；已合入本次2ce27dc0并按当前明确授权完成安装。本次安装请求已完成，不重复安装或自动启动UI。
- 用户最终要求：所有导出仅“导出”，首次也不弹目录选择；统一“设置→数据→导出保存位置”管理目录。源码和行为测试已更新，RememberedExportFilePicker不再注册目录选择器；ExportDirectorySettings唯一设置选择入口，改目录不建文件、取消/失败保留原选项。红色“未设密码”提示已删。
- 用户导出排除截图原图，结构化数据全保留；withoutOriginalImages为唯一内容策略，导出/云端跳过原图读取，内部回滚captureSnapshot默认仍含原图。归档不新增序列化字段，按资源计数推导是否含原图，保持既有严格字段兼容。
- 真实bdb9c69f备份通过生产代码本地回放，14084账单/601截图证据/162规则及全部结构化字段往返一致，图片条目为0，压缩包1398390字节（1.334MiB）；源备份哈希不变。临时私密回放测试源仅/tmp/nanfengji-private-backup-replay，不在仓库；日志/tmp/nanfengji-real-structured-compatible-replay-20261016.log。已将新备份另存手机原目录，文件名南枫记_账本备份_不含原图_20261016_323b4622.zip，设备SHA回读匹配；这是生产代码本地回放结果传送，不冒充新APK手机导出入口验收。
- 云冲突已红绿复现264→提交265但回读中断、本机仍264，下次相同内容旧代码误报Conflict；现严格解密校验并比较内容，相同只补记基线，不再次上传/恢复，真正不同仍守卫。相关云回归通过；用户现场为何中断尚无设备证据，未操作真实云覆盖。
- 最终门禁已通过：1667通过/1既有夹具跳过，Android测试源码编译、Release Lint/构建/验签通过，733项输入冻结候选64448153；[最终证据](contracts/export-settings-cloud-review-2026-10-16.json)。用户随后明确“覆盖安装”，当前OPPO已安装64448153；[安装回读](contracts/export-settings-cloud-overlay-2026-10-16.json)全部通过，14084条账单/全部审计摘要/计数/采集设置/包身份一致，服务连接启用且空闲，监听正常注册，临时APK已清理。未自动启动UI，新UI/目录规则/云业务未在本轮复测。当前安装请求已完成，不重复安装或自动覆盖真实云/恢复账本；后续仅按用户指示继续验收。

### 实机导出与当前来源修复（2026-10-16，前一阶段）

- 以[状态顶部](PROJECT_STATUS.md)和[真实导出收据](contracts/real-export-acceptance-2026-10-16.json)为准：四种记录导出已在OPPO真实成功，重复/跨格式未再选目录，14084条账单及摘要设置不变。54568393真实完整备份被personal-rule:2来源映射错误阻断，不能以先前本地夹具声称已修好完整链路。
- 新增规则来源命名空间和旧数字双表解析，恢复两阶段映射并更新运行时投影；无主设备规则/账单迁移。bdb9c69f完整1663通过/1既有跳过、编译/Lint/构建/验签通过，731输入冻结。本次明确授权保数据覆盖完成，[安装回读](contracts/rule-source-overlay-2026-10-16.json)全部通过。
- 下一安全动作：当前手机完整备份预览正在汇总；完成真实备份、回读ZIP/清单/学习引用/原图哈希，复核原目录复用及全部账本摘要不变。禁止主设备恢复/清理/connected测试/uiautomator，保持用户账单。此前记录导出实现与新包一致，必要时新包最小CSV复测。私密文件只在.codex/artifacts，仓库仅脱敏证据。

### 完整备份与记录导出（2026-10-16，当前）

- [当前状态](PROJECT_STATUS.md)顶部与[完整修复证据](contracts/export-backup-review-2026-10-16.json)为准：ONE_SHOT_WINDOW备份校验修复；五种导出共用设备本地持久目录，授权有效不再弹选择；图像ZIP二次关闭、备注截断、来源错误和原币混加人民币汇总已修复。来源/汇总复用现有唯一所有者；目录授权不随备份迁移，旧版单文件授权可能需一次目录授权。
- 候选`54568393`已按用户“覆盖安装”授权同签名保数据覆盖；[安装回读](contracts/export-backup-overlay-2026-10-16.json)全部检查通过，安装前后14084条账单及分组摘要/设置/包身份不变，实际APK哈希匹配，采集服务连接且空闲。完整1661通过/1既有夹具跳过，Android测试源码编译、Release Lint及构建通过。SAF/ActivityResult/Native图像均为本地隔离夹具，不是OPPO真实导出；本轮无账单改写或真实备份。
- 下一安全动作：本次覆盖安装已完成；后续按授权范围验收真实导出目录及完整备份，不重复安装或自动导出真实账本。已知边界：超20000px单页明确失败并建议CSV/Excel，不静默截断；其他采集、模型及学习WIP保留，LOCAL ONLY。

### 一键采集监听恢复（2026-10-15，当前）

- 当前修复与验证以[PROJECT_STATUS](PROJECT_STATUS.md)顶部及[完整证据](contracts/shortcut-recovery-review-2026-10-15.json)为准：控制器临时异常后监听永久丢失的本地红灯已修复；不能宣称所有OPPO原始自动关闭均已归因。
- 候选`edb9383f`按用户“覆盖安装”授权完成同签名保数据覆盖；[安装回读](contracts/shortcut-recovery-overlay-2026-10-15.json)全部检查通过，安装前后14081条账单及摘要/设置/包身份不变，服务连接/启用且空闲。未触发真实采集、未改账单。94项相关回归及完整1639通过/1既有跳过；Android测试源码编译、Release Lint及构建通过，LOCAL ONLY。
- 下一安全动作：观察真实用户双指采集和异常恢复，保留长期稳定缺口；本次覆盖安装已完成，不重复安装或测速。所有已有备注学习/模型改动均保留。

### 采集遗漏风险审查（2026-10-15，当前）

- 用户停止重复测速，本轮仅本地源码审查与回归；未连接操作手机、调用真实模型、修改账单或覆盖安装。
- 修复两项经本地红灯复现的风险：显式异常finish_reason但合法JSON曾被接受，现拒绝所有显式非stop结束并进入原有备用路径；旧阶段/分类/用量诊断查询曾缺调用者限制，现统一在访问应用/数据库前仅允许本App或ADB shell。兼容缺失finish_reason的现有端点，正常stop保持可用，不改模型顺序或预算。
- 54项定向回归通过；完整1635项测试：1634通过、1缺夹具跳过。Android测试源码编译、Release Lint及构建通过。候选`de978d58`已验签、非debuggable、历史兼容证书；随后按用户“覆盖安装”授权完成保数据覆盖，[安装回读](contracts/capture-risk-final-overlay-2026-10-15.json)全部检查通过，14080条账单及摘要/设置保留，服务开启且空闲。未重复采集测速。本轮LOCAL ONLY，未提交/推送。
- [修复、红绿日志与源码摘要](contracts/capture-risk-review-2026-10-15.json)。检查覆盖回退、取消与迟到写入、重复订单写入、开关生命周期、临时入口和诊断权限，不宣称全软件无风险。
- 保留待确认：DeepSeek长尾服务端原因、新唯一订单插入计时；按用户要求暂停重复实测。本地费用估算表尚无glm-5.3-flash登记项，缺估算不能解释为零费用或实际扣费。

### DeepSeek传输对照与淘宝原入口验证（2026-10-15，当前）

- 同一真实淘宝图及冻结上下文，普通/流式/流式/普通四次完整请求分别3179/3565/2896/2742ms，关键金额、平台、分类、日期、订单号均正确。流式首内容2809/2047ms，结束标记至EOF仅2/1ms；没有证明完整识别提速，不采用流式改动。未观察到空白保活，服务端长尾等待内部原因仍UNKNOWN。
- 用户打开的原淘宝Activity完成一次系统快捷双触点采集：DeepSeek4172ms，系统回调至核对完成5760ms，取图617ms、原图保存17ms、识别4384ms、核对持久化703ms，其中ledger_write37ms。最终“已记录”，服务保持开启，14080条账单内容摘要及设置不变。分析阶段NEW_ORDER不等于实际新增；写入层去重，没有新增，因此新唯一订单插入耗时仍NOT RUN。未跳转用户订单页、未删除或隐藏账单。
- 保留首正文/首非空白正文/末正文时间及独立写入调用计时；临时传输测试类和入口已移除。最终兼容签名非debuggable包`98cf844d`已保数据覆盖，[回读](contracts/capture-transport-final-overlay-2026-10-15.json)全部检查通过。1632项单测：1631通过、1缺夹具跳过；Android测试源码编译、Release Lint和构建通过。原入口手势测试发生于临时测量包的普通路径，最终清理包未重跑手势，不混报。
- [脱敏对照证据](contracts/deepseek-transport-comparison-2026-10-15.json)。本轮是排除无收益方案和补全测量，不能宣布长尾延迟已经修复或达到最优。当前LOCAL ONLY。

### 五模型对比、Luna前置与连续采集（2026-10-15，最新）

- 用户要求继续三项剩余验收，并明确Luna排到Haiku前。最终源码/安装顺序为DeepSeek→智谱→Luna→Haiku→Sonnet；各候选仍完整30秒、全链90秒，不改保存配置或学习服务顺序。调度测试先红后绿。
- 同一淘宝原图及冻结分类/学习上下文、生产适配器v14提示单样本：DeepSeek2929ms、智谱5725ms、Haiku7274ms、Luna5064ms、Sonnet5907ms。金额、平台、分类、下单时间、订单号全部正确；Haiku补写原图隐藏的店名后缀，不能称全部文本准确。
- 备注规则v15明确截断仅保留可见文字，不补全隐藏后缀；版本进入识别缓存身份。Haiku同图复测5668ms，后缀不再虚构、关键字段保持正确。其他模型的横向成绩保留为v14对比，不冒充v15五模型全重测。
- 最终包`a32b1e37`已验签保数据覆盖，临时测速入口已删除；[安装回读](contracts/capture-visible-text-final-overlay-2026-10-15.json)全部检查通过。完整1631项回归：1630通过、1缺夹具跳过，Android测试源码编译/Release Lint/构建通过；日志`/tmp/nanfengji-five-remaining-final-build.log`。含61项网络异常、取消、冷却恢复、重复及开关保留相关回归。
- 最终包连续三次真实图片系统快捷手势均DeepSeek完成“已记录”，无备用接管，账单摘要和设置不变，开关保持开启。模型8387/7136/6329ms，全流程回调至核对结束10743/9105/8013ms；等待响应头7133/5834/5263ms。高缓存命中仍有慢请求，未解决远端等待波动，不能宣称稳定5秒或最优。
- 各阶段：取图736–1246ms（PNG编码669–1034ms），保存原图9–14ms，核对持久化640–742ms。全部保留原图与判断规则，未为测速牺牲识别信息。
- OpenRouter服务回执USD：Haiku0.0012671、Luna0.001120675、Sonnet0.024994；Haiku修复复测另0.0012673。智谱本次8146输入/165输出，按官方输入0.8/输出2.8元每百万、全未缓存估算0.0069788元，不冒充实扣。DeepSeek/智谱均无服务端费用金额，不能写零。
- [完整脱敏证据](contracts/five-model-remaining-validation-2026-10-15.json)。真机输入为相册中的真实淘宝账单、scrcpy双触点系统快捷操作；原淘宝Activity/人工手指/新唯一订单写入耗时NOT RUN。未在用户手机制造断网；异常仅本地注入验证，不代替长期真实弱网。账单无删除/隐藏/改写；当前LOCAL ONLY。

### DeepSeek重复上下文优化与延迟核对（2026-10-15，最新）

- 当前已安装验签非debuggable兼容Release `f90f6203`；[覆盖回读](contracts/capture-context-dedup-overlay-2026-10-15.json)全部检查通过，14080条账单及设置保留。历史兼容证书不等于独立生产签名。
- 仅合并选定学习上下文中完全相同的提示，保留不同分类/平台/币种等条件及原始事件；没有减少各模型预算、修改图标或账单。新增HTTP各阶段与服务端缓存token元数据，避免把全部等待混作模型计算。
- 同一真实淘宝账单，两次DeepSeek完整请求3109/3385毫秒，系统快捷手势回调至核对持久化5128/5010毫秒；输入5276 token，缓存命中1664/4096。两次均“已记录”，无备用接管，账单摘要及采集设置不变。前一基线请求6733毫秒，等待响应头4954毫秒；优化后等待1390/1829毫秒。样本不足以归因全部改善或保证长期稳定。
- 实际路由记录确认DeepSeek域名命中GeoIP(cn)→DIRECT，未改代理设置。服务端内部等待原因仍UNKNOWN；基线缓存字段空是诊断挂钩漏在截图分支，最终包已修正并回归，不误报服务端漏字段。
- 完整1631项测试：1630通过、1缺夹具跳过，Android测试源码编译/Release Lint/构建通过；日志`/tmp/nanfengji-context-dedup-final.log`。[脱敏阶段与源码证据](contracts/deepseek-variance-optimization-2026-10-15.json)。
- 真机测试仍为相册展示真实账单、scrcpy双触点上划触发系统快捷入口；去重分支不能代替新账单写入计时。本地新账单正确写入回归通过，但真机新订单插入性能NOT RUN；不改订单身份、不绕过去重，不删除测试账单。当前LOCAL ONLY。

### DeepSeek逐阶段性能实测（2026-10-15，本轮最新）

- 本轮只围绕DeepSeek测试：同一真实淘宝订单通过相册全屏、scrcpy双触点系统快捷手势，六次均由DeepSeek完成并返回“已记录”，没有备用模型接管、删除或隐藏账单。相同订单走去重分支，新账单插入耗时未单独实测。
- 原核对及持久化1078/854毫秒；复用单次采集不可变历史解析、仅缺字段才解码旧摘要后553/549毫秒。全部历史证据及判断规则保留，无跨采集缓存。取图、保存原图、识别、核对各阶段增加无账单内容的耗时记录。
- 不透明PNG通道试验未带来可验证收益，已撤掉对应源码和测试，恢复已验证Release `7defd05d`；[最终覆盖回读](contracts/capture-deepseek-stage-final-overlay-2026-10-15.json)各摘要/设置/安装身份检查通过。
- 保留版本两次模型请求6447/3112毫秒；系统回调到核对持久化结束8280/4596毫秒。试验版本另一次模型请求10040毫秒，其中客户端发送后等待响应头8816毫秒、读取正文1213毫秒。不能用最快样本声称长期稳定或全部最优，远端响应内部原因UNKNOWN。
- 完整1628项回归：1627通过、1缺夹具跳过；Android测试源码编译、Release Lint/构建通过。保留版本日志`/tmp/nanfengji-history-parsing-build.log`；之后仅撤销PNG试验恢复此实现，未宣称又重跑完整测试。[逐阶段收据](contracts/deepseek-stage-performance-2026-10-15.json)。
- 首次计时覆盖时correction学习事件448→449，来源未证实；ledger账单摘要及其他分组未变。保留失败检查并解释于[原收据](contracts/capture-stage-timing-overlay-2026-10-15.json)，后续覆盖全分组一致；不为消除差异恢复或删除数据。当前LOCAL ONLY。

### 速度优化与当前验收（2026-10-15）

- 已安装非debuggable兼容签名Release `2d7ef390`（v1.0.16/code18）；[安装核验](contracts/capture-priority-upload-overlay-2026-10-15.json)。临时模型测速入口已移除。
- 上传图仅对不透明大图采用同尺寸JPEG85且只在字节更小时替换传输载荷，原图证据不变；固定长度上传减少重复缓冲。五候选按DeepSeek→智谱→Haiku→Luna→Sonnet顺序，每个完整响应上限30秒，整体仍90秒；末位不再独享剩余预算。30秒是失败上限而非速度目标，也不保证90秒内全部五个都能尝试。
- 最终包两次系统快捷手势链路均由DeepSeek首选完成，模型耗时6.237秒、3.792秒，第二次系统回调到去重判定5.716秒，最终均“已记录”，采集开关保持开启，账本数量及设置未因两次重复采集改变。[实测记录](contracts/capture-optimized-gesture-2026-10-15.json)。测试输入为相册全屏显示的真实淘宝账单，通过scrcpy双触点上划触发真实系统回调；不是人工双指或淘宝原Activity验收。
- 完整单测1628项：1627通过、1缺夹具跳过，Android测试源码编译、Release Lint和构建通过，日志`/tmp/nanfengji-priority-upload-final.log`。没有执行connected测试。
- 用户最新要求：只继续采集测试；测试账单14954留给用户处理，禁止再删除或隐藏。此前误用“从列表移除”是隐藏，已恢复显示，不能声称清理完成；[更正记录](contracts/capture-performance-test-cleanup-2026-10-15.json)。
- 仍有边界：两次成功不能证明长期延迟稳定；DeepSeek此前服务端无正文的内部原因未证实。DeepSeek费用没有服务端实际金额回执，已有估算不能当实扣，本地旧价格表仍待核对。当前优化为LOCAL ONLY，未提交或推送。

### 13:30 后：OpenRouter 阻断已修复

- 已确认正式包 com.nanzhufeng.expensecapture / UID 10532 被 Clash 排除；南枫AI UID 10611 已包含。早前“均覆盖”使用了同名前缀另一包UID，是无效证据，已在原对照JSON追加纠正，保留历史观察。
- 用户表示已去掉排除项，但系统与列表仍显示正式包被排除；按完整包名取消这一项后重连，覆盖UID集合只新增10532，没有移除其他UID。App请求出口CN→US。见 [网络修复](contracts/capture-vpn-routing-fix-2026-10-15.json)。
- 同一真实淘宝图、原生产请求参数单样本全部成功：Haiku14.165秒、Luna10.597秒、Sonnet13.125秒；均完整返回40.8/淘宝/饮食消费·外卖。14079条账单摘要不变，无账本写入。[实测](contracts/real-taobao-vpn-fixed-2026-10-15.json)。这是独立生产适配器识别验证，不是物理手势自动入账验证，也不是长期延迟统计。
- 临时CaptureAccessProbe及两个源码挂钩已删除，恢复原清理源码；正式清理包dd20ec99覆盖回读见 [最终覆盖](contracts/same-key-final-overlay-2026-10-15.json)。完整回归沿用该未改字节包对应既有结果，本轮未重跑编译。
- 当前未重测DeepSeek/智谱；DeepSeek先前200空正文问题不能因OpenRouter修复宣布恢复。保持DeepSeek→智谱→Haiku→Luna→Sonnet。当前未提交/推送；停止扩展本轮范围。

### 以下为此前过程记录，已被上方结果更新


- 追加：用户先确认两App原先不是同一把Key，随后按要求将南枫AI可用Key保存到南枫记。当前同图复测仍403：Haiku19.222秒、Luna16.425秒、Sonnet16.972秒，14079账单摘要不变。[同Key测试](contracts/real-taobao-same-key-2026-10-15.json)。换Key未解决，不能归因旧Key。正在核验实际请求出口和拒绝元数据；当前临时定位包3ed965a4，结束后必须清除定位源码并覆盖回清理包。
- 南枫AI本轮图片响应已实际查看，正确读出40.8和10:32:23；选中Haiku5.5。另有网页来源校验未完成提示，这不否定图片识别成功。未独立读到返回API模型审计身份。停止反复截图点按，当前仅后台诊断。

- 用户反馈已重新填写OpenRouter Key，要求重新测试；按当前保存配置，使用同一真实淘宝图逐模型调用生产适配器。Haiku 9.903秒403；移除response_format单变量对照9.987秒仍403；Luna8.483秒403；Sonnet7.255秒403。HTTP诊断固定分类REGION_RESTRICTION。没有读取或展示密钥，也不能据此断言已核实两App密钥相同。[重测证据](contracts/real-taobao-rekey-2026-10-15.json)。
- 南枫AI正常使用是用户提供且屏幕观察到的反例；两App使用相同官方endpoint/model ID；当时声称均在VPN覆盖UID范围（已由上方完整包名证据推翻），但不证明账号、Key或实际出口完全一致。两App差异原因尚未确认，不能把地区分类当成确诊根因；移除结构化格式没有修复，不采用该变更。
- 较早同图五模型单样本：DeepSeek30秒200正文0字节；Haiku8.455秒403；Luna8.806秒403；智谱10.678秒完整识别，金额/平台/分类/时间/订单号匹配；Sonnet7.338秒403。[原始实测](contracts/real-taobao-five-model-2026-10-15.json)。DeepSeek官方事件7116348214287曾处于处理中，本轮Key重测未重查官方恢复状态，也未重测DeepSeek/智谱。
- 保留用户DeepSeek优先顺序：DeepSeek→智谱→Haiku→Luna→Sonnet；删除两段设置说明小字及收回短岛独立按钮。完整响应预算、取消传播、配置级避让及模型目录8MiB/单笔512KiB保护已实现。临时测速调用及参数绕过源码已经删除。
- 重测期间14079账单摘要不变，未生成或删除账单；真实截图1000162688保留。已保数据覆盖回正式清理包dd20ec99，回读APK摘要、账单、配置及包身份检查全部通过；收据rekey-final-overlay-2026-10-15.json。当前WORKTREE未提交/推送。
- 完整单测、Android测试源码编译、Release Lint/构建通过；最终清理包日志/tmp/nanfengji-capture-final-20261015.log，临时重测包日志/tmp/nanfengji-rekey-build.log。生产适配器实测不等于最终包完整双指手势验收，后者未执行。

## 历史阶段记录（不作为当前安装/可用性结论）

## 最新增量（2026-10-15）：删除收回按钮与模型实现进度

- 用户追加要求删除截图中的“收回短岛”按钮。IsletIsland已删除独立按钮及其高度，保留正常14dp底部内边距、点击岛面收起/展开、取消采集及实际操作；无障碍标签改为“收起详情”。动态岛权威合同已同步。定向DynamicIsland/CaptureIslandFeedback回归通过，日志`/tmp/nanfengji-island-remove-collapse-20261015.log`；UI基础审计19/19。尚未安装含此变化的新包。
- 下方11:40记录中的“五模型尚未实现”已被源码进展取代：五候选展开、Qwen→Haiku→Luna→DeepSeek→Sonnet、20/12/12/8秒及最终剩余预算、共享401/402跳过、Claude严格schema/参数和价格均已实现。最后五模型定向回归通过，日志`/tmp/nanfengji-five-model-final-focused-20261015.log`。当前仍需最终全量、Release/Lint/验签和实际原图重识别验收，不能引用旧1611项作为当前完整绿灯。手机仍是23190822。
- 后续优先补HTTP诊断model/task元数据、更新模型合同/路由口径和源码输入清单，再冻结交付；不得交付旧中间候选。不要让用户再次代做触发验收；安全边界及原待核对页面重识别入口见下文。

## 当前任务与重要边界（2026-10-15 11:40附近）

- 用户最新要求：加入OpenRouter Claude Haiku5.5/Sonnet5.5，按稳定/质量/价格安排五模型顺序，并检查整个采集流程；不要再要求用户自己触发测试，需代理自行验证。已向用户说明拟采用 智谱→Haiku5.5→Luna→DeepSeek→Sonnet5.5；尚未实现五模型展开，不要把方案当现状。
- 当前手机仍为23190822（非debuggable兼容Release，同证书）。此前ebbc0017真实成功新增1笔，后续速度版新捕获在11:22:25收到DeepSeek200，约3秒进入读正文，至11:23:55全链路90秒取消、人工核对，备用完全没执行。这个HTTP200正文长等待是新红灯；DeepSeek官方说明可能排队空行保活，尚无当笔空白字节证据，不能断言已证实排队。旧503可按官方错误码确认服务过载。
- 已在源码实现但尚未安装：阻塞HTTP取消（早前已安装）、每个非最终候选20秒/模型链90秒预算、异常局部捕获继续备用、超时费用UNKNOWN、60秒配置级避让、响应总字节/非空白字节元数据，以及仅app/shell可读 /model-config/current（provider/enabled/model/keyPresent，无密钥/端点）。最后候选使用剩余预算，取消传播，不拼模型字段、不重写历史账单。Coordinator中全链路预算用单调deadline计算，计时器仅包analyze；之前曾把90秒withTimeout包Room IO，导致runTest虚拟时间误推进，已撤掉该结构。当前定向绿灯 /tmp/nanfengji-all-fallback-modes-final-focused-20261015.log（15秒）。
- 0a7107a9仅是上一中间候选，后续源码又有变化，绝未安装，不可交付。最后完整1611项/1610通过1跳过是在全异常兜底最新变化之前，不能当当前全量验证。当前新增单模型异常到Luna红绿，需最后五模型改完再全量/验签/同签名覆盖，之后自己在应用“待核对→重新识别”使用已保留原图验证。
- 主设备无uiautomator！两次早先uiautomator dump疑似压制服务，已停。可用read-only dumpsys/content和exec-out screencap，后者stdout含[Warning]多显示器前缀，需找PNG签名再保存原图。UI截图>3先联系表，用make_contact_sheet.swift。私图目录 <local-artifact>，勿入Git或最终显示。用户似乎同时操作手机，页面会变；禁止基于数分钟前截图点坐标。曾只点到masked APIkey输入框，没有输入/保存/改模型；后一次页已回Launcher，未核实OpenRouter模型。优先无正文audit查询与精确Intent。
- 自行打开待核对可用 am start -n com.nanzhufeng.expensecapture/.MainActivity --es capture_review_task_key verify-existing-pending；MainActivity254行任何非空值只打开列表，不选择/修改账单。review界面有“重新识别”按钮，经app.retryScreenshotModel走原图/统一去重写入。当前首页有1笔待核对；禁止点确认/不录入或直接编辑账单。
- 模型研究已核验OpenRouter公开models API，JSON证据 docs/contracts/five-model-catalog-2026-10-15.json：Haiku id anthropic/claude-haiku-5.5，Sonnet anthropic/claude-sonnet-5.5，Luna openai/gpt-6-luna；三者均image输入、structured_outputs/response_format。Haiku/Luna标准$0.10/$0.50每百万input/output；Sonnet$2/$10，Sonnet thinking always-on须low effort，不能none；Haiku可关闭thinking。公开可用性Haiku3天99.95%，Luna99.16%只是站点聚合非手机质量证据。智谱实际保存模型glm-5.3-flash，预设旧glm-5v-turbo别擅自覆盖其选择。DeepSeek新官方峰谷定价与旧CostEstimator0.14/0.28不一致，不能拿OpenRouter价当官方直连价；新增Claude价格需有版本/来源，不改账单。
- 当前路由实现按providerId各1个，因此不能只加预设：需要明确OpenRouter同key的Haiku/Luna/Sonnet三个model目标，逐模型身份、缓存、重试、避让；鉴权401/余额402等共享通道失败不应反复同key，模型特定错误不能一概封整个OpenRouter。保留disabled/无key过滤，未配置不能假称Luna兜底可用。UI模型设置在 NanfengAiSettingsScreen.kt 902行，284行仍硬编码DeepSeek→智谱→OpenRouter，需跟权威路由统一；LedgerLearningCoordinator仍使用providersFor，学习不必自动扩成5次收费。

## 前轮记录（历史范围）

- 用户要求实际解决采集失败。同步HTTP取消红灯已复现，新增可取消传输工作者、取消时IO断开连接及最多12条无正文阶段记录；不改服务顺序、模型配置、90秒时限、分类或账本。详见[采集合同](one-shot-capture-implementation.md)末节。
- 全量277套件1604项，1603通过/1缺夹具跳过/0失败错误；Android测试源码编译、Release Lint/构建通过。候选v1.0.16/code18，SHA ebbc0017，同历史兼容证书非debuggable，不是新独立生产签名。收据[本轮验证](contracts/capture-network-verification-2026-10-15.json)，720个[源码输入](contracts/capture-network-source-inputs-2026-10-15.json)。
- 2026-10-15用户已明确授权覆盖安装并继续核对，ebbc0017已通过pm install -r --user 0安装并拉回核验。14079条账单指纹、目录、5项系统设置、应用身份/数据目录一致；服务已连接、内部开关与同意均true。见[安装收据](contracts/capture-network-overlay-2026-10-15.json)。未启动UI、未代触发采集或调用模型；原手势实际入账已核对，结果与最新速度优化状态见下节。新诊断URI /http-diagnosis/recent 仅app/shell读取；不得再用uiautomator dump。

## 真实采集与速度优化（最新）

- ebbc0017已由用户原双指手势完成真实采集，显示录入成功；账本14079→14080，旧14079摘要不变，用户确认成功但慢。DEEPSEEK 503耗时2759ms，备用智谱200耗时6548ms，网络链路9380ms；网络结束到新账单创建1450ms，首请求到写入10830ms，不包含更早的取图/准备。见[实际核对](contracts/capture-network-device-acceptance-2026-10-15.json)。不能据此反推此前卡住的唯一原因。
- 新增同一配置明确502/503/504后60秒进程内避让，过期恢复原优先级，配置/凭据变化隔离；未知/取消/鉴权/字段不足不触发避让。权威规则见模型合同。首次请求、备用模型本身约6.5秒和模型返回后约1.45秒尚无提速证据；不改默认模型、不并发付费、不降低质量。
- 新回归先红后绿，完整277套件1608项：1607通过/1夹具缺失跳过；Android测试源码编译、Release Lint/构建通过。[速度验证](contracts/capture-latency-verification-2026-10-15.json)，720个[新源码输入](contracts/capture-latency-source-inputs-2026-10-15.json)。
- 用户再次明确授权，23190822已保数据覆盖并拉回核验；14080账单/目录/5项设置/包身份数据目录一致，服务连接且enabled=true；[安装收据](contracts/capture-latency-overlay-2026-10-15.json)。已请求用户再触发一次，速度比较仍待反馈；不得宣称真机整体提速。无代触发采集、自动模型调用、账单改写或Git推送。

## 前轮开关保护检查

- 2026-10-15：用户要求启用选择只由本人改变。已确认当前失败/中断/解绑路径不调用ShortcutProbe.disable，新增两项Robolectric回归覆盖失败、反馈中断、解绑/重连/销毁后持久选择保留，以及手动关闭后不得自动重开。三套定向测试26项通过，日志 /tmp/nanfengji-user-switch-stability-20261015.log；仅本地测试/合同变化，无业务代码/设备/账单操作。规则见[一键采集合同](one-shot-capture-implementation.md)。
- 手机诊断曾使用两次uiautomator dump，随后服务重绑并取消采集，属于高度怀疑的诊断干扰；禁止再次使用。系统回读开启、绑定保留，无新崩溃。原始识别卡住仍未解决：同步网络IO的取消/总时限及当前采集阶段记录存在缺口，具体阻塞环节UNKNOWN；不得宣称原始故障已修好。本轮无安装/模型调用/提交/推送。

## 前轮备注分类修复（保留）

- 用户明确只改分类、备注不变；旧写入用原始证据优先、raw null与展示文本直接比较，制造“空→备注”差异及语义空。已统一读取策略，分类保存保留旧备注存储，真实备注修改仍留事实及原输入到最新目标。
- [备注分类合同](contracts/remark-category-learning.md)是新权威：备注精确记忆主匹配、交易对象仅辅助上下文，冲突不按多数票、不同备注不依对象强套。旧空语义样本只读使用已确认备注/分类关系，旧审计字段不改；分类记录展示备注依据，不假称用户改备注。
- [回归记录](contracts/remark-category-verification-2026-10-12.json)记录红灯、当前源码指纹、完整JVM/Android测试源码编译/Release Kotlin/Lint。仅虚构夹具，已按新授权验签并覆盖，安装前后14072账单指纹、目录/5项设置及包身份保留；未改账单、启动UI、触发模型、发布或推送。[安装证据](contracts/remark-category-overlay-2026-10-12.json)。状态见[PROJECT_STATUS](PROJECT_STATUS.md)。
- 本轮WORKTREE未提交；原13领域文档同步是历史，新领域登记后共14领域/234文档。69条原值与主设备/真实服务缺口不在此次修复完成范围。
- 主设备当前修复包d51cc59a/v1.0.16/code18；与GitHub旧同版本资产区分，不再次自动安装。用户正常体验后再按反馈复查；禁止connected、卸载、清数据、批量重分类与旧审计改写。安装不代替真实学习功能验收。
