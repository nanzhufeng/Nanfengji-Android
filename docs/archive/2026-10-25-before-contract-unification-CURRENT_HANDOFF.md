<!-- nanfengji-contract-role: history -->
> 2026-10-25合同复查前快照；以下“当前／本轮”均指归档当时，不提供新操作授权。现行状态见[PROJECT_STATUS](../PROJECT_STATUS.md)。
> 当前任务接续；长期规则见[AGENTS](../../AGENTS.md)、[合同索引](../contracts/README.md)，历史发布和未确认问题见[状态](../PROJECT_STATUS.md)。

# Current Handoff

## 当前任务

本轮14平台采集恢复已按用户2026-10-25最新验收标准收口：中行、工行、招商、滴滴、高德、美团、支付宝、微信、淘宝、京东、抖音、拼多多共12个平台有用户实测通过，部分另有后台写账／去重证据；用户明确免除去哪儿／携程逐项手测，以代码检查及本地回归验收。后两者检查当前采集→模型→裁决→日期→去重→写账公共链路无阻断，现有真实Room测试涵盖14平台标签，属于合成模型候选回归，未做这两个平台真实截图／模型／页面验证。[14平台矩阵](../../verification/capture-final-20261025-work/platform-matrix.json)／[代码复核](../../verification/capture-final-20261025-work/travel-code-review.json)。不再继续要求用户逐项验证。

用户最后明确“把功能审阅删除了，没让你加”。已删除设置入口／弹窗／状态并同步合同；本项目不保留该入口。最终候选SHA `8f580ffca674fcebfc9325744f58c3100e9ef5b45947d765815f3c6cb5ded288`，823输入，1.0.20／code22、non-debuggable Release／历史兼容证书。完整1802项（1801通过／1既有夹具跳过）、Android测试源码仅编译、Release Lint／构建／验签通过；于2026-10-25T13:03:06.638360+08:00保数据覆盖Find N5，安装前后14110笔及已检查摘要／数据身份／无障碍设置保持，临时APK清理。最终包相比已实测46d74仅删除设置功能审阅，采集业务输入未变；[输入差异](../../verification/capture-final-20261025-work/source-delta.json)／[构建](../../verification/capture-final-20261025-work/build.json)／[覆盖](../../verification/capture-final-20261025-work/phone/overlay-receipt.json)。未自动启动UI／手势，无任何connected测试，代码LOCAL ONLY，未提交／推送／发布。

关键修复与真实证据：
- 微信：已装8.0.76 WebViewUI调用smartDisableAccessibility关闭自身无障碍状态，现场缺应用窗口编号与代码路径吻合；没有私有执行插桩，不夸大来源证明。仅缺窗口时允许本次系统手势直接截当前屏幕，去掉二次确认，仍拒绝锁屏／键盘／大系统面板／保护页面、无后台截图及自动重试。用户通过，后台证据755去重关联已有账单14982，日期2026-10-24 14:49:36、正常可见。[实际结果](../../verification/capture-wechat-direct-20261025-work/phone/wechat-result.json)／[原调查](../../verification/capture-four-platforms-20261025-work/investigation.json)。
- 淘宝：e890把同窗口恢复事件当页面变化，是本轮新引入的回归。系统日志和真实服务红灯复现；46d74改为等待前锁定窗口并核对实际身份／几何，缺窗口模式单独保留事件防护。原41.90订单用户通过，后台证据756去重关联旧账14960，TAOBAO、正常可见。旧账2026-10-16 15:27:55.991比原图付款15:27:50晚5991ms，身份指纹证明本轮前已存在并保持，未自动覆盖旧账；模型候选秒数现有诊断未暴露，不宣称精确到秒一致。[真实结果](../../verification/capture-taobao-20261025-work/phone/taobao-result.json)／[原有差异](../../verification/capture-taobao-20261025-work/phone/taobao-existing-time.json)。
- 京东／抖音／拼多多用户随后明确通过；后台追加观察累计6次接纳／6次取图、含2次新增和其余去重。没有以次数推定平台对应关系，逐平台通过依据用户明确回复；[追加记录](../../verification/capture-taobao-20261025-work/phone/remaining-progress.json)。

此前规则保持：缺分类但其他可靠字段齐全，按“其他消费”入账并保留原图；只有日期则补录入时分秒，缺年份默认本年，明确历史年份保留。滴滴用户已确认通过并只删除错年记录；正确行ID／日期未独立匹配，不能推定其自动丢失。之前入口NEW_TASK拉起账本的根因与空taskAffinity修复见[操作复盘](../capture-foreground-regression-2026-10-25.md)。最终总回执见[本轮验证](../../verification/capture-final-20261025-work/verification.json)。

后续只按新反馈继续；旧ANR、原学习PARTIAL、历史解绑上游调用者UNKNOWN及长期OEM稳定性缺口继续保留，不由本轮验收自动关闭。原图、真实记录和APK只在ignored verification，未改全局规则／记忆／其他项目。

## 10月23日既有任务

2026-10-23，用户明确要求继续修复反复丢失快捷绑定。现场和上游调用者未知边界保留在[调查回执](../../verification/capture-switch-20261023-work/investigation.json)，不将10月20日原因套用。已从当前手机框架确认request-button服务解绑时的目标清理分支，并改成受BIND_ACCESSIBILITY_SERVICE保护的NoDisplay系统活动入口；alias沿用服务ComponentName，既有绑定不改名，服务移除request-button标志。仍须无障碍授权，用户主动关闭不可自动恢复；入口仅投递到当前服务，不排队／自启／改设置。

独立原型先红（旧服务目标删除）后绿（同名alias升级及三次解绑重连均保留，系统分发可达服务且前台窗口不变、外部shell启动被拒绝）。正式实现92项采集定向通过；完整1780项回归（1779通过／1既有夹具跳过）、Android测试源码仅编译、Release构建／Lint／兼容证书核验通过，[构建回执](../../verification/capture-switch-fix-20261023-work/build-verification.json)。正式应用在独立AVD旧包红灯复现，新包同标识升级／三轮解绑重连均保留目标并成功取图，重启解锁后无需打开应用即可再次触发；初次重启探测早于用户解锁／服务绑定，原失败保留，不冒充应用失败。新候选与821输入已冻结，并于2026-10-23T12:27:24.223116+08:00保数据覆盖主设备：14103账单及本次已检查全部业务摘要／身份／无障碍设置保持，真实手势绑定／授权／连接true；未启动手机UI或采集，[快捷绑定修复回执](../../verification/capture-switch-fix-20261023-work/verification.json)。不宣称OPPO物理手势／长期全因稳定。没有新增系统权限或恢复已撤销授权。

后续读取本轮verification.json、app-isolated-verification.json、app-reboot-verification.json及主设备覆盖回执；只用任务所有者记录指定的AVD。主设备按当前授权与正式包保数据覆盖门禁，永远不重放抑制操作。原ANR、学习历史PARTIAL及外部解绑具体调用者的未知项保留，不因新的绑定保留策略自动关闭。

## 前轮已完成功能

2026-10-22，用户新增单笔消费金额排行，并明确选择“展示方式”菜单入口；后续要求删除图表页顶部支出／总额摘要、标题跟随类型、删除排行排序说明和页码范围两行。已实现：菜单饼图／条形图／单笔排行；原时间范围与金额升降序；统一SQLite全局排序后50笔分页，点账单进入既有编辑，返回保留上下文；顶部与小字按反馈精简。

## 实现与证据

唯一查询仍由LedgerQueryRepository／RoomLedgerQueryRepository／LedgerQuerySql持有；新ExpenseRanking请求与页面数据不另立DAO入口，复用隐藏账单权限。按退款后实付及已解析的锁定汇率比较，未解析外币不混排；日期／排序变化重置页码，末页删空回退前页，失败可重试。没有schema、写账、导出或权限配置变更。

新增4项真实Room、3项ViewModel及2项真实Compose行为回归通过；精简前完整1772项（1771通过／1既有夹具跳过），精简后20项定向回归及Release构建／Lint通过，实际输入与候选见[构建回执](../../verification/single-expense-ranking-20261022-work/build-verification.json)。本任务独立Android15模拟器导入66条合成账本，检查旧大额首位、升降序、翻页与编辑返回；最终标题／小字精简后的页面与下载包分别留本轮证据，不冒充主设备验收。

## 边界与接续

当前源码改动仍LOCAL ONLY，尚未提交／发布；用户随后明确要求“覆盖安装”，已于2026-10-22T15:41:49.508258+08:00将最终候选保数据覆盖到Find N5／PKH120，[主设备覆盖回执](../../verification/single-expense-ranking-overlay-20261022-work/overlay-receipt.json)记录APK回读精确匹配、14101账单及本次已检查业务摘要／身份／5项无障碍设置保持，临时APK删除，未自动启动UI；新候选虽仍为1.0.20／code22，但SHA不同于GitHub正式包，不覆盖旧冻结产物／标签。本任务独立模拟器可继续用于界面审阅，所有ADB操作限定任务所有者记录；不使用其他任务模拟器；主设备后续操作继续遵守明确授权及正式包保数据覆盖边界。原ANR、学习PARTIAL及完整皮肤／大字体／OEM／真实模型云矩阵缺口不因本轮关闭；后续只按用户新反馈推进，不自动发布或安装。
