<!-- nanfengji-contract-role: history -->
> 当前能力与验证快照；旧阶段原文见[归档](../archive/2026-10-19-before-contract-refresh-PROJECT_STATUS.md)，规则见[合同索引](../contracts/README.md)。

# Project Status

## Verified

- Last verified: 2026-10-20T21:46:02.660656+08:00；按用户当前“覆盖安装”授权，日期滚轮版已保数据覆盖主设备，回读APK SHA 2b80c029…与冻结字节一致；14098账单、全部业务数量／摘要、首装／CE／DE身份及5项无障碍设置保持，临时安装APK已删除。未自动启动UI／采集或调用模型；此前本地测试日期不刷新。
- Branch: fix/screenshot-cold-start-audit；App目录ExpenseCaptureSystem，Git根为父目录software-dev。
- Code baseline: `a486f75a458a2b887f4c81851d17b3b1797d8ff1`；Verification scope: WORKTREE，累计40个源码／debug／测试输入、快照及补丁见[最新回执](../../verification/date-wheel-20261020-final-work/verification.json)。本次滚轮2b80c029…已按授权覆盖且回读一致，[安装回执](../../verification/date-wheel-overlay-20261020-work/overlay-receipt.json)；未发布，前轮a63f18d6…回执保留。
- Status: Active；代码checkpoint纳入全部17个新增核心文件及旧OCR诊断页删除，GitHub独立历史不混推。

## Current

本地优先账本、手工／主动窗口采集／图片与表格导入／人工复核、分类、统一查询图表、订阅、导出备份和可选账号云已有实现。通知仅保留解析兼容，Release不注册实时监听；退役相册自动采集、自动删图、自动备注整理、功能审阅和Shizuku实验保持退役。准确行为由[14领域合同](../contracts/README.md)持有。

上一轮固化此前已完成的设置重组与四项导入入口、导出先选后提交、明暗表面、指定图标和16色图表，以及分类编辑状态／稳定身份修复；不新增业务功能。规则、根因及增量证据见[checkpoint记录](../contracts/checkpoint-experience-audit-2026-10-19.md)。

此前白底输入修正（本轮6个相关源码指纹逐项保持）：六套浅色皮肤的文本框、流水搜索及表单选择框统一纯白，聚焦／错误／禁用不再染灰或染色；含订阅编辑的独立选择框。暗色皮肤保留深色表面与可读文字。仅修改视觉，不改账本数据、提交或分类语义。

当前导出范围默认本月或已确认范围；两次点击按早晚排序仅完成草稿，底部胶囊“确认”才应用，半选禁用、关闭不提交。范围只显示一行首尾，不保留说明／计数小字；日期独立圆形高亮、无色带。单日／范围共用可点击年月标题与年／月／日上下滚动吸附跳转窗（居中高亮、边缘淡出，自动适配闰年／当月天数，无键盘，滚动停稳才允许跳转）、48dp导航和固定六行，翻月／选择尺寸稳定。跳转只导航并保留起点；新窗替换旧窗，关闭回原窗。导出仍须显式点击原按钮，不因日期确认创建文件。

本轮图片导入复核只显示待处理项，已确认／忽略项退出待办并支持撤销；底部固定“保存并完成”，异步保存必须成功才退出，失败保留草稿并可重试。完成报告一键移除，未完成报告确认后结束；仅清除该报告与复核草稿，不删除账本或原图。重新分析收进更多菜单，按批次隔离草稿，完成报告不恢复旧草稿。原引擎要求交易对象非空、UI及正式写入允许为空的冲突已统一：允许空且保持空；有效金额／原图识别依据缺失时明确反馈，原候选与复核来源门禁保留。正式保存沿用原数据传输与账本服务。

流水卡片此前useIntrinsicPalette=false将分类图标统一染成支出色；本轮恢复true，使用共享FlatIcon原有分类配色与多色素材，水果／红包等不再丢失双色。不改金额色、分类身份或账单数据。

条形分类排行显示当前筛选结果中的全部分类，取消前10项绘制截断，沿用外层滚动、原排序与占比；饼图图例保持前13项，不改变查询及数据。

账号正常页去掉切换／绑定／退出的重复副文、常驻成功回执、调度间隔和加密技术段落，保留身份、操作、上次成功同步时间／“尚未同步”。同步进度、错误、恢复码、冲突与退出／覆盖确认的页面和回调未改变，真实同步策略保持。

数据清理页“清除所选”跟随本地数据勾选组滚动，不再固定页底；未选择禁用，原确认列表与实际清除回调保持。本轮未执行清除。

本轮记账分类二级选项与共享收入／平台／币种图标选项未选中时改为透明且不绘制阴影；选中底色／阴影、固有图标、尺寸／网格／点击反馈保持。编辑页除此两绘制函数外逐段不变，之前白底输入修正保留。

日期快捷项未选中透明／无阴影，今天／昨天／前天／本月1日保留各自成熟图形，当前与完整日历共同使用皮肤primaryAccent，移除MistBlue及日期图标固有蓝色覆盖。完整日历替换快捷弹窗，取消／确认后回到快捷弹窗并保留草稿；原时分秒计算保持。

| 产物身份 | 最近有效证据及边界 |
| --- | --- |
| 本轮正式发布，主设备未安装 | 1.0.19／code21，schema33；SHA-256 `4a58ee8f1b92d1c605c359605df657d2f086472dbba14237e20a0d7122cc1bf2`，非debuggable、沿用已核验历史兼容证书，非独立生产签名。[发布验证与冻结信息](../releases/v1.0.19-verification.json) |
| 本次滚轮包，已覆盖安装 | 1.0.19／code21，2b80c029…，120601195 bytes；non-debuggable Release，历史兼容证书一致；[冻结回执](../../verification/date-wheel-20261020-final-work/verification.json)。 |
| 最近实际安装，2026-10-20 | Find N5／PKH120，1.0.19/code21，2b80c029…；2026-10-20T21:46:02.660656+08:00已按用户授权保数据覆盖，两个日期跳转滚轮已装入。14098账单、全部业务数量／摘要、首装／CE／DE身份与5项无障碍设置保持，APK拉回一致、临时文件删除。[本次回执](../../verification/date-wheel-overlay-20261020-work/overlay-receipt.json)；[前轮a63f18d6…](../../verification/calendar-overlay-20261020-work/overlay-receipt.json)保留。 |
| 最近远端发布回执，2026-10-19 | v1.0.19包4a58ee8f…／792项应用输入；源码PR29已合并，1230项过滤快照与README四图逐项回读；正式Release仅保留APK，下载与冻结SHA及兼容证书一致。[发布回执](../releases/v1.0.19-publication.json) |

## 当前发布增量

用户明确要求打包上传GitHub。版本1.0.19／code21，应用功能不变；最新完整回归／Release构建验签通过，独立模拟器实际导入3条合成记录并核对四页46.80元。源码PR29已合入main，正式Release已发布，APK实际下载／验签与冻结字节一致；84个传输分块及临时远端分支均已清理。源目录与独立GitHub历史分开，原标签／附件不覆盖。

## In Progress / Blocked

本次两处日期跳转已改三列滚轮；上下滑动、点击邻项、无障碍调节及恢复状态共用一套组件，自动限制有效日期，尺寸固定。2b80c029…已通过完整本地门禁，现按用户授权完成保数据覆盖并回读一致，[回执](../../verification/date-wheel-overlay-20261020-work/overlay-receipt.json)；未发布。上一轮a63f18d6…安装证据保留原日期。此前表单／确认／配色／胶囊行为保留。

最新日历／单弹窗／日期配色／胶囊按钮修改及此前金额灰底已通过完整本地门禁并冻结a63f18d6…候选，现已按用户授权保数据覆盖主设备，[本次回执](../../verification/calendar-overlay-20261020-work/overlay-receipt.json)。下方早期阶段“第二次立即应用／无需确认／日期蓝色”均已由当前用户新要求替代；早期测试及装机回执保留其原日期与适用输入，不作为当前交互语义。

本次追加：记账大金额显示区已恢复原页面灰底，只移除新增白色承载和阴影；组件与原始HEAD精确一致，已随a63f18d6…候选安装到手机。没有为此低风险纯视觉恢复新增测试或执行设备操作。[回执](../../verification/amount-gray-background-20261020-work/verification.json)。

2026-10-20本次授权覆盖已完成：以下各轮UI／状态修改均已累计包含在主设备c2288b86…包中；下方旧阶段“未安装”仅描述各自当时边界，以[本次回执](../../verification/ui-status-overlay-20261020-work/overlay-receipt.json)为当前安装事实。安装不代替真实手势／导入／云同步业务验收。

一键采集误报修复已完成：旧判定只看应用同意／启用及系统服务授权，忽略快捷绑定和实时连接；现缺绑定显示“未设置”、连接未完成显示“连接中／连接异常”，必要系统读取失败显示“状态未知”，完整满足条件才显示“已开启”。共享入口及前台设置通知／返回回读已回归。本地候选未装机；这不修复系统撤权。

升级前三次反复解绑已闭环到具体触发操作：08:13:12／08:17:19／08:38:26，另一南枫AI排错聊天明确对3B157F009E800000执行uiautomator dump，逐次对应服务解绑／销毁／重连；第一次清除手势后重连未恢复。此前遗漏10月15日创建的活动聊天导致UNKNOWN，现已更正。独立Android35镜像两次复现同进程解绑／重连，但保留gesture键；OEM16删除由原手机记录证明，不冒充全环境复现。全局AGENTS与交付SOP已禁此类主设备操作，新增命令规则7用例通过，需Codex重启加载且不解析任意脚本。无需更新南枫AI或以手动开关验证；未改手机权限／数据。本结论不外推所有历史或其他类型故障。[最终调查](../../verification/capture-cause-20261020-continued-work/REPORT.md)。

本轮日期快捷图标区分与透明未选中态已完成本地实现和完整门禁，最新候选已冻结；本轮未执行模拟器／真机视觉、未安装主设备／发布。

本轮未选中选项透明修正及完整本地门禁完成，最新候选已冻结；未执行本轮模拟器／真机视觉、未安装主设备／发布。

本轮清除按钮滚动／短名称修正完成本地实现及完整门禁，最新候选已冻结；未执行实际清除／模拟器／真机，未安装主设备／发布。

本轮账号正常页小字精简已完成本地实现及完整门禁，最新候选已冻结；未执行本轮模拟器／真机视觉与真实云，未安装主设备／发布。

本轮条形排行已完整展示传入分类，饼图限制按用户确认保持；本地完整门禁通过，候选已冻结，未安装主设备／发布。

流水图标恢复固有配色已完成本地实现与完整门禁，候选已冻结；未执行本轮模拟器／真机视觉验证，未安装主设备或发布。

图片导入复核流程已完成本地实现、完整门禁、真实Compose回归和两种视口14项合成UI检查；最新候选已冻结。当前LOCAL ONLY，未提交／推送／发布／安装主设备。模拟器保存为合成回调，未使用真实图片／模型，也未执行正式账本写入；不能将UI通过作为真实导入验收。

白底及日期范围修正已完成本地源码、完整门禁、12项组件交互回归、7个实际模拟器状态及圆形像素／固定坐标检查。当前LOCAL ONLY，未提交／推送／发布／安装主设备。此前代码固化、合同整理、完整复盘、五类Skill与v1.0.19正式发布已完成；复盘检查范围见[复盘汇总](../contracts/project-retrospective-2026-10-19.json)。没有继续实施新功能。学习原历史核验因上轮手机断开仍未完成，不在本轮重放设备动作。

## Tests

| 检查 | 结论与适用范围 |
| --- | --- |
| 本次日期滚轮（2026-10-20，WORKTREE） | 298 suites／1763项：1762通过、1原私密ZIP夹具跳过、0失败／错误；含18项真实Compose日历交互及15项Room编辑回归，实际滑动、闰年及月份日数修正、边界、重建和关闭保留草稿通过。Android测试源码仅编译；Release构建／兼容验签通过；Lint101 Warning／5 Information／0 Error，新增滚轮无Lint问题。[40输入与冻结回执](../../verification/date-wheel-20261020-final-work/verification.json)。未做设备／模拟器视觉或真实导出。 |
| 前轮日历确认／年月跳转／单弹窗／胶囊（2026-10-20，WORKTREE） | 298 suites／1760项：1759通过、0失败／错误、1原私密ZIP夹具跳过；含32项实际Compose／Room编辑回归，新增范围／弹窗替换红绿。Android测试源码只编译、Release Lint／构建／验签PASS，101 Warning／5 Information／0 Error。39输入及APK已冻结；模拟器／真机视觉、实际导出及再次装机NOT RUN。[回执](../../verification/calendar-confirm-jump-20261020-work/verification.json) |
| 升级前反复解绑溯源（2026-10-20，只读真机＋独立模拟器） | 3次真实主设备命令与3次解绑逐次匹配；独立镜像标准／OEM命令各复现一次解绑／重连，授权保持，模拟器gesture未丢。7项命令规则校验通过；AVD精确清理。应用源码34输入与APK冻结字节保持，未在手机重跑触发命令。[回执](../../verification/capture-cause-20261020-continued-work/verification.json) |
| 本轮一键采集状态（2026-10-20，WORKTREE） | 298 suites／1756项：1755通过、0失败／错误、1项原私密ZIP夹具跳过；两项误报先红后绿，真实Settings通知／返回回读回归通过。Android测试源码只编译、Release Lint／构建／验签PASS，101 Warning／5 Information／0 Error。候选未安装，原自动关闭NOT FIXED。[回执](../../verification/capture-status-20261020-work/verification.json) |
| 本轮日期快捷图标（2026-10-20，WORKTREE） | 298 suites／1754项：1753通过、0失败／错误、1项原私密ZIP夹具跳过；Android测试源码只编译、Release Lint／构建／验签PASS。Lint 101 Warning、5 Information、0 Error。无新增／修改测试；编辑页只改变快捷项规格列表，原透明选项组件与日期时间回调保持。模拟器／真机视觉NOT RUN。[最新回执](../../verification/date-shortcut-icons-20261020-work/verification.json) |
| 本轮未选中选项去灰底（2026-10-20，WORKTREE） | 298 suites／1754项：1753通过、0失败／错误、1项原私密ZIP夹具跳过；Android测试源码只编译、Release Lint／构建／验签PASS。Lint 101 Warning、5 Information、0 Error。原28项输入不变，仅两个选项绘制函数及过时阴影断言改变，无新增测试。模拟器／真机视觉NOT RUN。[最新回执](../../verification/unselected-option-backgrounds-20261020-work/verification.json) |
| 本轮清除按钮滚动／短名称（2026-10-20，WORKTREE） | 298 suites／1754项：1753通过、0失败／错误、1项原私密ZIP夹具跳过；Android测试源码只编译、Release Lint／构建／验签PASS。Lint 101 Warning、5 Information、0 Error。原29项输入及确认／清除回调不变，无新增测试；实际清除、模拟器／真机视觉NOT RUN。[最新回执](../../verification/cleanup-scroll-button-20261020-work/verification.json) |
| 本轮账号页文案（2026-10-20，WORKTREE） | 298 suites／1754项：1753通过、0失败／错误、1项原私密ZIP夹具缺失跳过；Android测试源码只编译、Release Lint／构建／验签PASS。Lint 101 Warning、5 Information、0 Error。仅Ready展示内容改变，前轮27输入完全保持；修正既有合同测试的过时文案断言和函数截取边界，无新增测试。模拟器／真机／真实云NOT RUN。[最新回执](../../verification/account-copy-20261020-work/verification.json) |
| 本轮完整条形分类排行（2026-10-20，WORKTREE） | 298 suites／1754项：1753通过、0失败／错误、1项原私密ZIP夹具缺失跳过；Android测试源码只编译、Release Lint／构建／验签PASS。Lint 101 Warning、5 Information、0 Error。饼图与前轮26源输入不变，最终只改条形遍历一处；本轮无模拟器／真机视觉检查。[最新回执](../../verification/all-chart-categories-20261020-work/verification.json) |
| 本轮流水图标配色（2026-10-20，WORKTREE） | 298 suites／1754项：1753通过、0失败／错误、1项既有私密ZIP夹具缺失跳过；Android测试源码编译、Release Lint／构建／验签PASS。Lint 101 Warning、5 Information、0 Error；删除要求单色的过时源码断言，无新增测试。前轮24源码指纹完全保持。本轮无模拟器／真机视觉检查。[最新回执](../../verification/category-icon-colors-20261020-work/verification.json) |
| 本轮图片复核流程（2026-10-20，WORKTREE） | 298 suites／1754项：1753通过、0失败／错误、1项既有私密ZIP夹具缺失跳过；含12项真实图片复核Compose交互与此前12项范围组件回归。Android测试源码编译、Release Lint／构建／验签PASS；Lint 101 Warning、5 Information、0 Error。独立模拟器两视口14种合成UI状态通过，保存锚点稳定；本地草稿Store清理／重试已检查。Release无debug预览入口。[最终构建](../../verification/import-review-flow-20261020-work/final-verification.json)、[最终UI](../../verification/import-review-flow-20261020-work/ui-final-results.json) |
| 本轮日期范围与圆形／稳定布局（2026-10-20，WORKTREE） | 297 suites／1738项：1737通过、0失败／错误、1项既有私密ZIP夹具缺失跳过；含12项真实范围组件／导出回调回归。Android测试源码编译、Release Lint／构建／验签PASS；Lint 100 Warning、5 Information、0 Error。独立模拟器7种状态日历锚点完全一致；首尾与中间日期圆内有填充、圆角外及间隙无色带。[本轮回执](../../verification/date-range-circles-20261020-work/verification.json) |
| 本轮白底输入（2026-10-20，WORKTREE） | 296 suites／1726项：1725通过、0失败／错误、1项原私密ZIP夹具缺失跳过；Android测试源码编译、Release Lint／构建／验签PASS。Lint 99 Warning、5 Information、0 Error。七皮肤同页与浅色备注焦点已检查，全部使用本轮独立模拟器与空白合成草稿；[验证回执](../../verification/white-inputs-20261020-work/verification.json)、[UI结果](../../verification/white-inputs-20261020-work/ui-results.json) |
| 本地全量单测（2026-10-19 20:07，发布门禁新执行） | 296 suites／1726项：1725通过，0失败／错误，1项既有私密ZIP夹具缺失跳过；含14项真实Compose→提交→Room→重开回归 |
| Android测试源码 | 编译PASS；未执行仪器／connected测试，永久禁用该类执行 |
| Release Lint／构建／验签 | 2026-10-19 20:07：99 Warning、5 Information、0 Error；Release构建及验签PASS，99个任务中45实际执行、54 up-to-date，见[发布验证](../releases/v1.0.19-verification.json)；[旧checkpoint回归](../contracts/checkpoint-regression-2026-10-19.json)保留原日期 |
| 本轮文档维护 | 增量同步项目状态／交接、导入合同、UI参考和架构归属；校验合同注册、链接／锚点与最新31项源码指纹。原发布与完整复盘保留原日期，不刷新历史验收。 |
| 模拟器／远端 | v1.0.19冻结包独立模拟器实际CSV导入3/3、四页46.80元；源码／四图／Release下载回读PASS，模拟器与临时传输资源已清理 |
| 主设备／真实模型／云 | 本次发布NOT RUN；旧主设备安装和真实服务不刷新日期 |

## Verification Gaps

- 本次滚轮2b80c029…已保数据安装并拉回验证，但未做模拟器／真机像素或物理手势验收；JVM Compose真实触摸、吸附和边界测试不代表OEM触感／性能或全皮肤／大字体矩阵。未触发真实导出、账本写入、模型或云服务。

- 日期快捷图标本轮核验共享图形分发、原透明选项复用与日期计算／回调不变，完整本地门禁通过；模拟器／真机／多皮肤实际可见及按压NOT RUN。

- 未选中选项透明本轮只核验两个共享绘制函数、消费者、其余编辑源码不变及完整本地门禁；实际选中／未选中／按压的模拟器／真机与多皮肤视觉NOT RUN，不声明视觉矩阵完成。

- 清除按钮本轮仅核验LazyColumn内布局／名称、原确认与回调不变及完整本地门禁；模拟器／真机滚动视觉NOT RUN，未执行真实数据清除。

- 账号页文案本轮只核验Ready展示差异、原状态／回调不变及完整本地门禁；模拟器／真机视觉与真实Google／同步NOT RUN，不以构建代替服务验收。

- 完整条形排行本轮只核验实际分类投影、外层滚动及共享绘制路径、完整测试／构建；模拟器／真机与长列表视觉NOT RUN。

- 本轮图标恢复配色只核验实际调用参数、共享绘制路径、完整测试及构建；本轮模拟器／真机／全皮肤视觉NOT RUN。通用基线审计17/19，两项头图静态规则未匹配当前未改动的头图实现，本轮未调整该范围。

- 图片复核最终UI已检查1080×2400／420dpi和1160×1280／240dpi、14项合成状态；真实用户图片、真实模型、正式写入账本、物理设备／OEM／输入法、全皮肤／字体未执行。保存完成反馈在模拟器为合成回调，不代替正式导入链路验收。

- 日期范围新窗已在1160×1280／240dpi的当前浅色皮肤检查7种状态；全皮肤／字体／视口和物理设备矩阵未穷尽。测试与模拟器不代表真实账本导出验收；本轮未触发真实导出。

- 学习核对PARTIAL：上轮安装后事件452→453，453为HISTORICAL_BACKFILL；后续另见454／revision2／PERSONAL_HISTORY。严格门禁保留STOPPED；仅排除453仍含后来新增454，不能证明旧记录被改写。断连后未完成原学习组完整一致性核对，也不宣称该组不变。
- 原启动ANR未闭环；本次升级前三次解绑已确认外部uiautomator触发并补跨项目防护，其他历史关闭不自动判为同源。命令规则须Codex重启加载，不宣称任意脚本都被硬拦截；应用安装／本地回归不代替真实手势或长期验收。
- 饮食新分类尚未命名／实现；69条缺原分类不猜改。岛外点击收回未实现。
- 完整皮肤×页面×字体、物理折叠／手势／触觉、长期OEM及真实模型／账号云未全验收。导出面板固定白底、选中文字按皮肤对比度解析，与全暗色／不要蓝色目标的全状态符合性仍欠验证。
- 大文件、Room exportSchema=false、Manifest旧说明、旧UI启发式及发布过滤／强制清理风险保持登记，不借文档整理重构。

## Sync & Safety

- Code/docs: 源码过滤快照已通过PR29合入独立GitHub main，Release指向d3591b9db6dea9da8b2b0e35ade68c8363219d8a；792项应用输入一致。本回执／状态随后走独立文档PR，不混推父仓库历史。
- Git working tree: 2026-10-20；累计40个源码／debug／测试与7个文档，共47项目路径（41修改、6新增）LOCAL ONLY，未提交／推送。父仓库HEAD及分支保持；本次仅新增日期滚轮并改共享跳转窗及对应行为测试，其他旧输入指纹保持。未改全局规则、其他项目或设备。
- Rollback point: 代码历史保留652926d旧checkpoint及本轮完整代码提交；不是设备回滚或历史数据恢复授权。
- Secrets/config risk: 未读取私密配置值；公开提交排除verification、APK、账本与凭据。本轮检查限显式候选，未做整仓历史秘密审计。

## Next

1. 后续排错遵守主设备禁止uiautomator／接管无障碍的跨项目门禁；新增规则须Codex重启加载。三次升级前触发源已查明，不再沿用旧UNKNOWN；如出现无此操作的新故障，保留新的因果证据。不自动安装、重试学习核对或调用真实服务。
2. 后续发布重新核对独立Git根／远端和新候选，不覆盖任何已发布标签或资产。
