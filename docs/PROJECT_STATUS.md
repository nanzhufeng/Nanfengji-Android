<!-- nanfengji-contract-role: state -->
> 当前事实快照；领域规则见[合同索引](contracts/README.md)，此前混合阶段原文见[2026-10-20整理前快照](archive/2026-10-20-before-contract-unification-PROJECT_STATUS.md)。

# Project Status

## Verified

- Last verified: 2026-10-21T14:26:21.468337+08:00；v1.0.20发布门禁新执行，完整应用回归／源码编译／Lint／构建及验签通过；独立模拟器安装精确冻结包、真实CSV文件选择导入和四页截图通过，主设备及真实模型／云NOT RUN。
- Branch: fix/screenshot-cold-start-audit；App目录ExpenseCaptureSystem，实际Git根为父目录software-dev，无upstream。
- Code baseline: `12d4e83caad8595478a81db820cd48723b1a14cc`；Verification scope: COMMIT（813项业务／构建输入）；[发布输入清单](releases/v1.0.20-source-inputs.json)逐项核对工作树／提交，生产逻辑沿用此前checkpoint，本轮仅版本号1.0.20／code22变化。
- Status: Active；完整复盘checkpoint `839e2ab`已完成；v1.0.20／code22通过PR31合入独立GitHub main，正式Release已发布，APK下载回读／验签匹配；[正式发布回执](releases/v1.0.20-publication.json)。主设备未更新，其他未验收边界保留。

## Current

本地优先账本支持手工、主动窗口原图模型、图片／表格导入及复核、分类、流水搜索／图表、订阅、导出备份和可选账号云。通知仅保留兼容解析，Release未注册实时监听；相册自动发现、自动删图、自动备注整理、功能审阅及Shizuku实验维持退役。稳定规则由[13领域合同及AGENTS](contracts/README.md)唯一持有。

| 当前实现 | 唯一规则及保留边界 |
| --- | --- |
| 单日／范围日历及年月日滚轮 | [UI合同](development-reference/02-ui-design-reference.md#3-单一轮廓与层级)：固定六行、圆形区间高亮、单模态返回、同皮肤色；[文件合同](contracts/data-transfer-and-backup.md#导入与导出)：先完成范围草稿，底部确认才应用，跳转仅导航 |
| 表单／选项／图标 | [UI合同](development-reference/02-ui-design-reference.md)：浅色输入白底，金额区继承灰底；指定网格未选中透明；单行按钮胶囊；流水固有图标色与金额色分离，日期快捷项主题色 |
| 图片导入复核 | [文件合同](contracts/data-transfer-and-backup.md)：只显示待办、可撤销、保存成功才退出、失败留草稿；报告移除不删账本／原图，不要求内部交易对象必填 |
| 分类图表 | [UI合同](development-reference/02-ui-design-reference.md#9-日历趋势和比例)：条形显示全部传入分类，饼图图例保持13项，排序／占比／查询不变 |
| 账号／清理 | [账号合同](contracts/accounts-and-sync.md)：正常页保留身份、操作及同步时间，错误／确认不省略；[UI合同](development-reference/02-ui-design-reference.md#7-设置选择与模态分流)：清除所选跟随本地勾选组滚动，原确认与范围不变 |
| 采集状态与解绑原因 | [实施合同](one-shot-capture-implementation.md)：授权、快捷绑定、连接及用户意图分开显示；三次升级前解绑已确认外部UiAutomation接管，其他历史故障不自动同源 |

| 身份 | 已有证据与边界 |
| --- | --- |
| 当前发布冻结候选 | 1.0.20／code22，SHA `0695959a7e5043a1656c70a5c45913a5f047c395d3cea711fec4582ce0495e59`，120601195 bytes；non-debuggable Release，历史兼容证书；[发布门禁](releases/v1.0.20-verification.json)。本任务独立模拟器安装后回读匹配，未安装主设备。 |
| 前轮已装冻结应用 | 1.0.19／code21／schema33，SHA `2b80c02967cad76b41e98597333d78d1a4cc03eff98b30911b0c71b559db8baa`，120601195 bytes；non-debuggable Release，沿用历史兼容证书，不是独立生产身份。[冻结回执](../verification/date-wheel-20261020-final-work/verification.json) |
| 最近主设备安装，2026-10-20T21:46:02+08:00 | Find N5／PKH120，已授权保数据覆盖上行包，回读精确匹配；14098账单、全部已检查业务数量／摘要、首装／CE／DE身份和5项无障碍设置保持，临时APK删除，未自动启动UI／采集／模型。[安装回执](../verification/date-wheel-overlay-20261020-work/overlay-receipt.json)。本次合同审计未重新读取手机 |
| 最近已核验GitHub正式发布，2026-10-21 | 私有仓库v1.0.20／code22，SHA `0695959a7e5043a1656c70a5c45913a5f047c395d3cea711fec4582ce0495e59`；PR31／标签精确指向 `e09b96c920f7ece203ff61bcc4bb174b8beabb37`，813输入和1248源码／文档快照文件匹配、当前四图及APK全量下载回读／签名通过；[发布回执](releases/v1.0.20-publication.json)。v1.0.19附件保持原样。 |

## In Progress / Blocked

完整复盘与15项文档／合同／Skill本地checkpoint及v1.0.20正式发布已完成；本轮仅版本号与发布文档／截图更新，未改生产逻辑、安装主设备或运行真实模型／云。原有验证缺口继续保留。

## Tests

| 范围 | 结论与原时间 |
| --- | --- |
| v1.0.20发布门禁，2026-10-21T13:54:11.355054+08:00 | 298 suites／1763项：1762通过、1原私密ZIP夹具缺失跳过、0失败／错误；Android测试源码仅编译，未执行connected测试；Release Lint101 Warning／5 Info／0 Error，构建及历史兼容证书验签通过。独立Android15模拟器安装回读匹配，实际文件选择导入3条合成账本、总支出46.80元，四页当前截图通过。[回执](releases/v1.0.20-verification.json)；不替代主设备／服务矩阵。 |
| 本次完整复盘（2026-10-20—21） | 起始1246文件／1189文本、710 Kotlin／Java源文件；55XML／123JSON无解析错误，8 Python AST及3 Shell语法通过；父仓库254／255条项目提交、独立发布checkout71／76条本地历史分开。14权威／79条绑定、全量文档链接及五类Skill检查见[摘要](contracts/project-retrospective-2026-10-21.json)。结构扫描／源码阅读不等于逐行安全审计、应用重跑或远端部署。 |
| 前轮checkpoint新执行（2026-10-20） | 完整应用回归见下行，另运行全部登记文档／角色／权威链／79条源码绑定、链接／锚点、14项维护工具测试、diff及813输入保真；[最终固化记录](../verification/checkpoint-20261020-work/final-verification.json)。此前9类合同冲突全面审计复用原回执，不重跑语义复盘 |
| 应用门禁，2026-10-20T23:04:13.431121+08:00 | 298 suites／1763项：1762通过、1原私密ZIP夹具缺失跳过、0失败／错误；含18项真实Compose日历交互及15项Room编辑回归。Android测试源码仅编译；Release Lint101 Warning／5 Info／0 Error、构建及兼容验签通过。[本次回执](contracts/checkpoint-regression-2026-10-20.json)，实际重跑testDebugUnitTest；前轮21:41回执保留原日期 |
| 安装保真，2026-10-20T21:46:02+08:00 | APK拉回与已核对业务摘要／数据身份／系统设置保持；不代表物理滚轮、模型或云业务验收；原学习历史PARTIAL另保留 |
| 早期视觉／公开发布 | 原图片复核两视口14项合成状态、早期范围窗7种状态及公开四页46.80元合成账本，仅对各自候选成立；[历史状态快照](archive/2026-10-20-before-contract-unification-PROJECT_STATUS.md#tests)保留全部原回执／命令／数量 |

## Verification Gaps

- 本轮源码新确认：头像代理arrayBuffer完整读取后才检查实际长度，未在流中强制2MiB上限；未部署超限样本，实际环境／内存影响仍待验证。边界已登记[账号合同](contracts/accounts-and-sync.md#头像代理的当前实现边界)，本轮不修改函数。

- 最新滚轮、日期快捷项、透明网格、固有图标色、全分类条形、清除按钮滚动及账号文案未完成当前checkpoint候选的模拟器／真机像素、全皮肤／大字体及物理手势矩阵；本地Compose／几何通过不冒充OEM触感／性能。
- 图片复核既有视觉为合成回调；真实用户图片／模型、正式写入、真实账本导出、Google／云跨设备、后台长期OEM与折叠／触觉未全验收。导出固定白面板及选中文字与全暗色／无蓝色目标的全状态符合性仍待核验。
- 原学习历史核对仍PARTIAL：此前452→453为HISTORICAL_BACKFILL，后续454／revision2为PERSONAL_HISTORY；原STOPPED不撤销，未取得旧行完整基线就不能宣称历史学习组完全不变。最近覆盖摘要一致不消除此历史缺口。
- 原启动ANR未闭环；升级前08:13／08:17／08:38三次外部接管已定位，其他历史关闭不外推。用户级命令规则需Codex重启加载且不解析任意脚本，不宣称全面硬拦截。
- 新饮食二级分类尚未命名／实现，69条缺原分类不得猜改；岛外点击收回尚未实现。服务回调计数先于繁忙拒绝，不当接纳量。
- Activity／解析器／裁决／编辑／设置大文件、Room exportSchema=false、Manifest旧说明、旧UI启发式和发布过滤／强制清理风险继续登记；本轮不改运行配置或兼容代码。

## Sync & Safety

- Sync checked at: 2026-10-21T16:46:15.460167+08:00；独立GitHub源码PR31已合入main，版本标签／Release目标均为 `e09b96c920f7ece203ff61bcc4bb174b8beabb37`，813项输入、4截图及完整APK回读通过；本地父仓库与独立GitHub历史分开，发布后回执另作纯文档提交，不修改标签／APK。
- GitHub仓库为private；“正式发布”指非draft／非prerelease，不代表匿名公开访问。原v1.0.19附件／标签未覆盖；当前正式发布为v1.0.20。
- Rollback point: 前轮合同审计前全部登记文档逐字快照保存在[before-docs](../verification/contracts-unification-20261020-work/before-docs)，被精简正文另有[状态历史](archive/2026-10-20-before-contract-unification-PROJECT_STATUS.md)、[交接历史](archive/2026-10-20-before-contract-unification-CURRENT_HANDOFF.md)和[完整档案历史](archive/2026-10-20-before-contract-unification-南枫记完整开发档案.md)。不是设备降级或数据恢复授权。
- Secrets/config risk: 私密配置只计元数据，未读值；未做全历史秘密审计。没有改全局规则、记忆、其他项目、真实账本或原图。

## Next

1. 后续开发先读本页、合同索引和所属唯一正文；已定位事件按因果报告处理，新故障另建有证据的调查，不通过手动重开或显示修正冒充根治。
2. 后续若明确要求发布，重新核对独立Git根、checkpoint输入／Git覆盖、源码候选及新版本；保留当前已验安装包，不覆盖旧标签／资产或自动重建。
