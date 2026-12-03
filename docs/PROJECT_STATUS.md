<!-- nanfengji-contract-role: state -->
> 当前事实快照；领域规则见[合同索引](contracts/README.md)，此前混合阶段原文见[2026-10-20整理前快照](archive/2026-10-20-before-contract-unification-PROJECT_STATUS.md)。

# Project Status

## Verified

- 2026-12-03 v1.0.25／code27 发布核验。应用输入 831 项逐文件匹配 [冻结清单](releases/v1.0.25-source-inputs.json)。11 月 16 日完整单测 1,823 通过、1 跳过，Android 测试源码编译、Release Lint 和构建通过。沿用 v1.0.21 的历史兼容证书，APK 为不可调试的 Release 构建。发布阶段复用原 APK、未操作主手机或真实模型／云服务。[验证记录](releases/v1.0.25-verification.json)与[模拟器预览](screenshots/README.md)。

- Release v1.0.21 local gates, 2026-10-29T14:44:38.392885+08:00：当前828输入仅较10月28日已验中性炭黑版升级版本至1.0.21/code23；1810项（1809通过、1既有跳过），Android测试源码仅编译、Release Lint／构建／兼容验签通过。SHA `573537efa8cc79a0b10692651e6df62d0a97cc3065d5a3f201d1ce33dc2eed02`；独立Android15安装回读匹配，正常导入3条合成数据，当前首页／流水／导出截图见README。已通过PR33合入GitHub main并正式发布v1.0.21；唯一APK完整下载回读通过，临时片段与上传辅助分支已清理。仓库为private；主手机仍为10月28日已装1.0.20候选，本轮未覆盖。[发布回执](releases/v1.0.21-publication.json)。[发布验证](releases/v1.0.21-verification.json)。

- Latest palette correction: 2026-10-28用户反馈暗色偏蓝后，按参考图将暗色承载面改为中性炭黑／灰，强调改暖杏；保留明暗层级、品牌及业务语义色。仅AppSkin暗色配方变化，828输入、1810测试（1809通过、1既有跳过）、Android测试源码仅编译、Release构建／Lint／兼容验签通过；导出及原生弹窗组件渲染复核通过，未新增模拟器或主设备UI验收。最终SHA `11588c6044c35be9769b2c9c552922f32e1f5bf5ea34d964d8737225698438c3`，沿用同一暗色任务当前覆盖授权，已于2026-10-28T19:31:14.450503+08:00保数据覆盖Find N5。14116笔及全部已审计业务摘要、数据身份和5项无障碍设置保持，8项核对通过，临时APK已清理；采集授权／手势保持，服务绑定未显示（安装前后相同）。[色相修正回执](../verification/dark-neutral-hue-20261028-work/verification.json)／[安装回执](../verification/dark-neutral-hue-20261028-work/phone/overlay-receipt.json)。

- Previous blue-gray candidate local UI verification: 2026-10-28T18:47:18.421132+08:00；暗色层级最终WORKTREE共828输入，1810项测试（1809通过、1既有跳过），Android测试源码仅编译、Debug／Release构建、Lint及兼容验签通过。最终SHA `7357045e69fb7036421d4bd2722f0fa3507e43dfc046976982f1ae46a4570b21`；隔离模拟器首页／导出目视通过、12笔合成数据保持，原生验证弹窗由真实控件渲染与交互回归覆盖。主手机已于2026-10-28T19:26:50.654763+08:00按当前明确授权保数据覆盖；14116笔及全部已审计业务摘要、数据身份和5项无障碍设置保持，8项检查通过，临时APK清理。[安装回执](../verification/dark-skin-polish-20261028-work/phone/overlay-receipt.json)。[暗色回执](../verification/dark-skin-polish-20261028-work/verification.json)。

- Previous capture-source device verification: 2026-10-28T14:57:21.401572+08:00；本轮“一键采集／图片导入”来源拆分的WORKTREE共825项输入；1807项测试（1806通过、1既有跳过）、Android测试源码仅编译、Release Lint／构建／历史兼容证书验签通过。候选SHA `3110079fa7008eca1528a90f9a91a4ddb3b6513fa43597c102cf124db29dbbe4`，1.0.20／code22已保数据覆盖Find N5；14116笔保持，15笔来源IMAGE→ONE_SHOT_CAPTURE，除对应更新时间外所有账单字段逐笔保持，17项覆盖／核对检查通过，临时APK已清理。[本轮回执](../verification/capture-source-separation-20261028-work/verification.json)／[安装核对](../verification/capture-source-separation-20261028-work/phone/overlay-receipt.json)。

- 合同复查：2026-10-25；本轮仅文档／注册信息，应用验证时间仍为下行原回执。冲突与覆盖见[合同审计](contracts/audit-2026-10-25.md)，早期阶段原文见[复查前快照](archive/2026-10-25-before-contract-unification-PROJECT_STATUS.md)。

- 上轮主设备候选验证: 2026-10-25T13:03:06.638360+08:00；最终候选SHA `8f580ffca674fcebfc9325744f58c3100e9ef5b45947d765815f3c6cb5ded288`、823输入，完整1802项（1801通过／1既有跳过）、Android测试源码仅编译、Release门禁通过；保数据覆盖前后14110笔及已检查摘要／身份／设置保持。删除用户拒绝的功能审阅入口／弹窗，采集代码与已验46d74一致。[构建](../verification/capture-final-20261025-work/build.json)／[覆盖](../verification/capture-final-20261025-work/phone/overlay-receipt.json)。
- Branch: fix/screenshot-cold-start-audit；App目录ExpenseCaptureSystem，实际Git根为父目录software-dev，无upstream。
- Code baseline: v1.0.25 对应 [冻结输入](releases/v1.0.25-source-inputs.json)，构建时本地父仓库 HEAD `804fa7ed4c5e0cef08648a55f0f9cdbecf5e2832`，使用工作区 831 项输入。GitHub 独立仓库按清单逐项核对。
- Status: Active；10月25日前轮采集修复已按用户调整后的验收标准完成：12平台有用户实测通过，去哪儿／携程由用户明确接受代码检查与本地公共链路回归，未冒充真机实测。[矩阵](../verification/capture-final-20261025-work/platform-matrix.json)。历史ANR／学习PARTIAL／长期OEM等缺口保留；代码已提交本地checkpoint，未推送／发布。

## Current

本地优先账本支持手工、主动原图模型、图片／表格导入及复核、分类、流水搜索／图表、订阅、导出备份和可选账号云。通知仅保留兼容解析，Release未注册实时监听；相册自动发现、自动删图、自动备注整理、功能审阅及Shizuku实验维持退役；前轮已按用户最新要求删除功能审阅入口和弹窗。稳定规则由[领域合同及AGENTS](contracts/README.md)唯一持有。

| 当前实现 | 唯一规则及保留边界 |
| --- | --- |
| 单日／范围日历及年月日滚轮 | [UI合同](development-reference/02-ui-design-reference.md#3-单一轮廓与层级)：固定六行、圆形区间高亮、单模态返回、同皮肤色；[文件合同](contracts/data-transfer-and-backup.md#导入与导出)：先完成范围草稿，底部确认才应用，跳转仅导航 |
| 表单／选项／图标 | [UI合同](development-reference/02-ui-design-reference.md)：浅色输入白底，金额区继承灰底；指定网格未选中透明；单行按钮胶囊；流水固有图标色与金额色分离，日期快捷项主题色 |
| 采集来源区分 | [采集合同](one-shot-capture-implementation.md#当前入口与安全边界)：具体平台保留；主动采集通用回退为“一键采集”，手动导图仍为“图片导入”；编辑平台、筛选、状态和可读导出一致。历史仅修正有独占原始采集证据、未人工修改的IMAGE来源；真机已修正15笔；207笔人工修改／待恢复学习的图片来源记录保留，该数量不代表均为采集账单。 |
| 图片导入复核 | [文件合同](contracts/data-transfer-and-backup.md)：只显示待办、可撤销、保存成功才退出、失败留草稿；报告移除不删账本／原图，不要求内部交易对象必填 |
| 分类图表 | [UI合同](development-reference/02-ui-design-reference.md#9-日历趋势和比例)：条形显示全部传入分类，饼图图例保持13项，排序／占比／查询不变 |
| 单笔消费排行 | [UI合同](development-reference/02-ui-design-reference.md#9-日历趋势和比例)：展示方式菜单含单笔排行；原时间范围＋金额升降序，SQLite全局排序后每页50笔，点行进入既有编辑；退款后实付／锁定汇率／隐藏账单规则保留。顶部删除支出摘要，标题随展示方式切换，榜单不重复标题／排序说明／页码范围。 |
| 账号／清理 | [账号合同](contracts/accounts-and-sync.md)：正常页保留身份、操作及同步时间，错误／确认不省略；[UI合同](development-reference/02-ui-design-reference.md#7-设置选择与模态分流)：清除所选跟随本地勾选组滚动，原确认与范围不变 |
| 采集状态与解绑原因 | [实施合同](one-shot-capture-implementation.md)：授权、快捷绑定、连接及用户意图分开显示；三次升级前解绑已确认外部UiAutomation接管，其他历史故障不自动同源 |

| 身份 | 已有证据与边界 |
| --- | --- |
| 当前主设备候选，2026-10-28 | 1.0.20／code22，SHA `3110079fa7008eca1528a90f9a91a4ddb3b6513fa43597c102cf124db29dbbe4`，120683683 bytes；825输入，历史兼容证书non-debuggable Release。保数据覆盖14116笔，修正15笔来源，17项核对通过；[本轮安装回执](../verification/capture-source-separation-20261028-work/phone/overlay-receipt.json)。 |
| 上轮主设备候选，2026-10-25 | 1.0.20／code22，SHA `8f580ffca674fcebfc9325744f58c3100e9ef5b45947d765815f3c6cb5ded288`，120667299 bytes；non-debuggable Release／历史兼容证书，823输入。已删除功能审阅并保数据覆盖14110笔；各平台证据分别绑定原验证候选，最终设置改动不影响采集输入。[总回执](../verification/capture-final-20261025-work/verification.json)。 |
| 前轮快捷绑定修复候选（存在任务栈回归），未发布 | 1.0.20／code22，SHA `9e4d944acd2bbea45692d8ea3a528422240697f1fb78e3ddd805e9935b3fb637`，120650887 bytes；non-debuggable Release，历史兼容证书。独立AVD及主设备均回读一致，GitHub未更新；[快捷绑定修复回执](../verification/capture-switch-fix-20261023-work/verification.json)。 |
| 前轮单笔排行候选，未发布 | 1.0.20／code22，SHA `1c7a09f182771ed12f392c35fe77787f2d59d96eab0479b6d03fd0e0212b24a7`；non-debuggable Release，历史兼容证书。已安装本任务独立模拟器，并于2026-10-22T15:41:49.508258+08:00保数据覆盖主设备；GitHub未更新；[本轮回执](../verification/single-expense-ranking-20261022-work/build-verification.json)。 |
| 历史主设备安装，2026-10-23T12:27:24.223116+08:00 | Find N5／PKH120，本轮明确修复要求及此前覆盖授权下保数据更新；APK／证书回读精确匹配，14103账单、全部已检查业务数量／摘要／首装／CE／DE身份／5项无障碍设置保持。绑定、授权、连接、用户选择true，requestA11yBtn=false；没有自动启动UI／触发采集、没有系统设置写入，临时APK已删除。[本轮主设备安装回执](../verification/capture-switch-fix-overlay-20261023-work/overlay-receipt.json)。 |
| 历史主设备安装，2026-10-22T15:41:49.508258+08:00 | Find N5／PKH120，按本轮明确授权从1.0.19／code21保数据覆盖到上行单笔排行候选；回读APK／证书精确匹配，14101账单、全部本次已检查业务数量／摘要、首装／CE／DE身份及5项无障碍设置保持；临时APK已删除，未自动启动UI／采集／模型。[主设备覆盖回执](../verification/single-expense-ranking-overlay-20261022-work/overlay-receipt.json)。安装保真不等于真机业务／触感验收。 |
| 前轮已装冻结应用 | 1.0.19／code21／schema33，SHA `2b80c02967cad76b41e98597333d78d1a4cc03eff98b30911b0c71b559db8baa`，120601195 bytes；non-debuggable Release，沿用历史兼容证书，不是独立生产身份。[冻结回执](../verification/date-wheel-20261020-final-work/verification.json) |
| 历史主设备安装，2026-10-20T21:46:02+08:00 | Find N5／PKH120，已授权保数据覆盖上行包，回读精确匹配；14098账单、全部已检查业务数量／摘要、首装／CE／DE身份和5项无障碍设置保持，临时APK删除，未自动启动UI／采集／模型。[安装回执](../verification/date-wheel-overlay-20261020-work/overlay-receipt.json)。本次合同审计未重新读取手机 |
| 历史GitHub正式发布，2026-10-21 | 私有仓库v1.0.20／code22，SHA `0695959a7e5043a1656c70a5c45913a5f047c395d3cea711fec4582ce0495e59`；PR31／标签精确指向 `e09b96c920f7ece203ff61bcc4bb174b8beabb37`，813输入和1248源码／文档快照文件匹配、当前四图及APK全量下载回读／签名通过；[发布回执](releases/v1.0.20-publication.json)。v1.0.19附件保持原样。 |

## In Progress / Blocked

- 2026-10-28暗色整体层级优化：828输入完整门禁通过（1809通过／1既有跳过）；[本轮回执](../verification/dark-skin-polish-20261028-work/verification.json)。本地代码与有限页面QA已收口，主手机候选已保数据覆盖并核验；不把上轮采集来源装机回执当本轮UI验收。

本轮代码checkpoint与文档固化收口；应用输入与已完成最终回归相同，不重复构建或设备动作。前轮合同语义审计复用原记录，本轮补核Git覆盖、文档门禁及增量沉淀。12平台实测、两旅行平台代码／本地回归的用户认可边界保持；历史未知见下方Verification Gaps。

## Tests

- 2026-10-28 WORKTREE：1807项（1806通过／1既有跳过），Android测试源码仅编译、Release Lint／构建／历史兼容验签通过；[回执](../verification/capture-source-separation-20261028-work/verification.json)／[完整日志](../verification/capture-source-separation-20261028-work/audited-full-build.log)。真实Room覆盖入口区分、去重、历史来源限定／幂等／保护、旧学习兼容、备份往返、私有回执与失败回滚。主设备同签名Release保数据覆盖及逐笔来源／字段／数量／已检查设置核对通过；未跑本候选模拟器UI、主设备UI自动化／真实新采集手势或真实模型。

本轮新执行Git输入／索引／提交保真、维护工具及全量文档门禁；[增量固化](contracts/checkpoint-experience-audit-2026-10-25.md)明确新执行与复用。下表旧阶段保留原日期；最新应用门禁以Verified的v1.0.21发布回执为准。本轮合同检查见[审计](contracts/audit-2026-10-25.md)，未重跑应用门禁或设备。

| 范围 | 结论与原时间 |
| --- | --- |
| 快捷绑定修复，2026-10-23 | 92项采集定向与302 suites／1780项全量（1779通过／1既有夹具跳过）；Release Lint101 Warning／5 Info／0 Error，构建与兼容验签通过；Android测试源码仅编译。实际旧包红灯、新包升级及三次系统解绑后接纳／取图各3次；AVD重启解锁后无需打开应用即可再次取图。主设备覆盖数据保真及真实绑定／授权／连接核验通过。[快捷绑定修复回执](../verification/capture-switch-fix-20261023-work/verification.json)。 |
| 单笔排行及精简后的定向门禁，2026-10-22T15:32:23.433292+08:00 | 20项排行／Analytics测试通过，包括新增4项Room、3项ViewModel、2项真实Compose交互／恢复；Android测试源码仅编译，Release构建通过，Lint101 Warning／5 Info／0 Error。[回执](../verification/single-expense-ranking-20261022-work/build-verification.json)。 |
| 单笔排行完整回归，2026-10-22T15:25:51.408343+08:00 | 301 suites／1772项：1771通过、1既有私密ZIP夹具缺失跳过、0失败／错误；后续仅2份UI和1份UI测试按用户反馈调整，查询／领域输入未变，已补上行定向门禁，未把旧全量时间刷新。 |
| v1.0.20发布门禁，2026-10-21T13:54:11.355054+08:00 | 298 suites／1763项：1762通过、1原私密ZIP夹具缺失跳过、0失败／错误；Android测试源码仅编译，未执行connected测试；Release Lint101 Warning／5 Info／0 Error，构建及历史兼容证书验签通过。独立Android15模拟器安装回读匹配，实际文件选择导入3条合成账本、总支出46.80元，四页当前截图通过。[回执](releases/v1.0.20-verification.json)；不替代主设备／服务矩阵。 |
| 本次完整复盘（2026-10-20—21） | 起始1246文件／1189文本、710 Kotlin／Java源文件；55XML／123JSON无解析错误，8 Python AST及3 Shell语法通过；父仓库254／255条项目提交、独立发布checkout71／76条本地历史分开。14权威／79条绑定、全量文档链接及五类Skill检查见[摘要](contracts/project-retrospective-2026-10-21.json)。结构扫描／源码阅读不等于逐行安全审计、应用重跑或远端部署。 |
| 前轮checkpoint新执行（2026-10-20） | 完整应用回归见下行，另运行全部登记文档／角色／权威链／79条源码绑定、链接／锚点、14项维护工具测试、diff及813输入保真；[最终固化记录](../verification/checkpoint-20261020-work/final-verification.json)。此前9类合同冲突全面审计复用原回执，不重跑语义复盘 |
| 应用门禁，2026-10-20T23:04:13.431121+08:00 | 298 suites／1763项：1762通过、1原私密ZIP夹具缺失跳过、0失败／错误；含18项真实Compose日历交互及15项Room编辑回归。Android测试源码仅编译；Release Lint101 Warning／5 Info／0 Error、构建及兼容验签通过。[本次回执](contracts/checkpoint-regression-2026-10-20.json)，实际重跑testDebugUnitTest；前轮21:41回执保留原日期 |
| 本轮安装保真，2026-10-22T15:41:49.508258+08:00 | APK拉回SHA／证书匹配最终候选；14101账单、已检查业务摘要／数据身份／5项无障碍设置保持；未自动启动UI，无真机业务验收。[主设备覆盖回执](../verification/single-expense-ranking-overlay-20261022-work/overlay-receipt.json)。 |
| 历史安装保真，2026-10-20T21:46:02+08:00 | APK拉回与已核对业务摘要／数据身份／系统设置保持；不代表物理滚轮、模型或云业务验收；原学习历史PARTIAL另保留 |
| 早期视觉／公开发布 | 原图片复核两视口14项合成状态、早期范围窗7种状态及公开四页46.80元合成账本，仅对各自候选成立；[历史状态快照](archive/2026-10-20-before-contract-unification-PROJECT_STATUS.md#tests)保留全部原回执／命令／数量 |

## Verification Gaps

- 当前暗色候选已保数据覆盖主手机，未执行主手机UI／真实新采集；仅首页／导出最终页面与原生组件完成视觉核验，不宣称所有页面、字体、折叠及真实认证通过。

- 2026-10-28来源修复候选：主设备安装与14116笔账单核对已通过，但新平台选择／筛选的真实视觉和新的手势→模型采集未执行；不能把数据库及安装回读当UI／真实服务验收。最近20项采集中2项仍关联IMAGE，均为DUPLICATE关联已有旧账单，不据重复证据改写原始入口。

- 本轮两旅行平台按用户认可的代码／本地回归验收，未做真实页面／模型验证；12平台真机反馈分别来自矩阵记录的候选，不承诺所有未来页面。淘宝旧账14960与原图付款时间差5991ms，指纹确认是本轮前旧值并未改写；滴滴正确保留行ID／日期回读未独立匹配。

- 快捷绑定修复已在独立Android15完成可复现清理路径的红绿、升级／重连／重启后取图；OPPO当前已装且手势目标保持，但没有在主设备执行破坏性解绑实验或自动化物理手势，长期／折叠／OEM全矩阵仍需实际验证。10月22日18:08上游调用者仍UNKNOWN，不把阻断损害链路说成找到了调用者。

- 本轮排行已在独立Android15标准字体／玄岩浮影下验证66条合成账本、旧大额首位、50笔翻页、金额升降序、本月过滤、编辑返回及三类标题／说明删除；精确安装包回读匹配。主设备仅完成保数据覆盖／精确包回读，未运行主设备UI业务、全皮肤／大字体／折叠和真实服务矩阵，[本轮回执](../verification/single-expense-ranking-20261022-work/verification.json)。

- 本轮源码新确认：头像代理arrayBuffer完整读取后才检查实际长度，未在流中强制2MiB上限；未部署超限样本，实际环境／内存影响仍待验证。边界已登记[账号合同](contracts/accounts-and-sync.md#头像代理的当前实现边界)，本轮不修改函数。

- 最新滚轮、日期快捷项、透明网格、固有图标色、全分类条形、清除按钮滚动及账号文案未完成当前checkpoint候选的模拟器／真机像素、全皮肤／大字体及物理手势矩阵；本地Compose／几何通过不冒充OEM触感／性能。
- 图片复核既有视觉为合成回调；真实用户图片／模型、正式写入、真实账本导出、Google／云跨设备、后台长期OEM与折叠／触觉未全验收。暗色导出白面板／文字问题已修复并完成组件及隔离页面核验；全皮肤／全状态矩阵未完成。
- 原学习历史核对仍PARTIAL：此前452→453为HISTORICAL_BACKFILL，后续454／revision2为PERSONAL_HISTORY；原STOPPED不撤销，未取得旧行完整基线就不能宣称历史学习组完全不变。最近覆盖摘要一致不消除此历史缺口。
- 原启动ANR未闭环；升级前08:13／08:17／08:38三次外部接管已定位，其他历史关闭不外推。用户级命令规则需Codex重启加载且不解析任意脚本，不宣称全面硬拦截。
- 新饮食二级分类尚未命名／实现，69条缺原分类不得猜改；岛外点击收回尚未实现。服务回调计数先于繁忙拒绝，不当接纳量。
- Activity／解析器／裁决／编辑／设置大文件、Room exportSchema=false、Manifest旧说明、旧UI启发式和发布过滤／强制清理风险继续登记；本轮不改运行配置或兼容代码。

## Sync & Safety

- Sync checked at: 2026-10-25T13:29:52.454623+08:00；代码checkpoint `d2a94bcb179796e954a5946e264942f956d231d1`已提交，文档由随后独立checkpoint纳入；仅本地，未推送／发布／查询远端。823项输入与原已验最终候选一致，父仓库其他项目修改保留。状态记录代码基线，不追逐状态文档自身提交SHA。

- 历史同步检查（2026-10-23T12:31:02.610748+08:00）：快捷修复主设备覆盖已核验，源码LOCAL ONLY；本轮排行改动为LOCAL ONLY、未提交／推送／发布，主设备覆盖保真已核对，父仓库其他修改保持；已发布v1.0.20仍为原PR31／标签／冻结SHA，本轮不复用发布回执证明新候选。
- GitHub仓库为private；“正式发布”指非draft／非prerelease，不代表匿名公开访问。原v1.0.19附件／标签未覆盖；当前正式发布为v1.0.21。
- Rollback point: 前轮合同审计前全部登记文档逐字快照保存在[before-docs](../verification/contracts-unification-20261020-work/before-docs)，被精简正文另有[状态历史](archive/2026-10-20-before-contract-unification-PROJECT_STATUS.md)、[交接历史](archive/2026-10-20-before-contract-unification-CURRENT_HANDOFF.md)和[完整档案历史](archive/2026-10-20-before-contract-unification-南枫记完整开发档案.md)。不是设备降级或数据恢复授权。
- Secrets/config risk: 私密配置只计元数据，未读值；未做全历史秘密审计。没有改全局规则、记忆、其他项目、真实账本或原图。

## Next

本轮checkpoint与文档固化完成后只按新任务继续；核心新增文件已纳入Git，原已完成回归／合同审计不重复执行。

1. 后续开发先读本页、合同索引和所属唯一正文；已定位事件按因果报告处理，新故障另建有证据的调查，不通过手动重开或显示修正冒充根治。
2. 后续若明确要求发布，重新核对独立Git根、checkpoint输入／Git覆盖、源码候选及新版本；保留当前已验安装包，不覆盖旧标签／资产或自动重建。
