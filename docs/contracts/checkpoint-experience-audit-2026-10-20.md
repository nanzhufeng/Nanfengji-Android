<!-- nanfengji-contract-role: history -->
> 本地代码checkpoint及增量正式沉淀，不另立业务规则或授权；[合同索引](README.md)。

# 当前代码checkpoint与最终固化（2026-10-20）

## 范围与基线

用户要求建立当前代码checkpoint、跑最终回归和文档固化、更新合同并将核心新增文件纳入Git；已完成部分忽略。此前全部合同语义审计、UI实现／根因定位／装机已完成，仅复核输入与原回执，不重复审计、设计、模拟器、主设备安装或真实服务。

- Code baseline：`744ef6331e3334959aa4f99b52cdf52150a7c9f9`；分支fix/screenshot-cold-start-audit，实际Git根software-dev，App目录ExpenseCaptureSystem。只提交已验证40个代码变更，保留其他项目修改。
- [813项输入](checkpoint-source-inputs-2026-10-20.json)逐项核对工作树和Git索引／blob字节，覆盖源码、资源、测试、构建与发布脚本；比旧792项应用清单范围更广，不能把数量差直接当新增业务文件数。凭据、本机私密配置、APK、verification和其他项目均不进入候选。
- 六个新增文件已纳入代码提交：共享AppCalendarNavigation、AppDateRangePickerDialog、AppDateWheelPicker；AppDateRangePickerInteractionTest、ImageImportReviewInteractionTest；仅debug的ImportReviewPreviewActivity。Release manifest确认无该预览入口，不部署辅助包到主设备。
- 代码与文档分两个提交，文档引用真实代码SHA；不为了自引用文档提交再构建／重签，状态由[PROJECT_STATUS](../PROJECT_STATUS.md)持有。

## 新执行与复用

| 范围 | 本轮结论 |
| --- | --- |
| 最终应用回归 | `:app:testDebugUnitTest --rerun`实际重跑；298 suites／1763项，1762通过、1原私密ZIP夹具缺失跳过、0失败／错误；Android测试源码仅编译，无connected执行 |
| Release门禁 | Lint101 Warning／5 Info／0 Error，构建及兼容验签通过，non-debuggable；[完整机器回执](checkpoint-regression-2026-10-20.json) |
| 新冻结候选 | SHA `d483c44311efa1e4bb8ac93eb64cd3333ce6f1d547748a65c767609266285c9e`，120601195 bytes，1.0.19／code21，历史兼容证书一致，非独立生产身份；本轮未安装／发布 |
| 最近主设备包 | 原2b80c029…，2026-10-20T21:46:02+08:00保数据安装；[安装回执](../../verification/date-wheel-overlay-20261020-work/overlay-receipt.json)复用原日期，不用新构建冒充已装包 |
| 公开发布 | 原4a58ee8f…及原README四图绑定2026-10-19公开包，本轮未查询远端／更新标签资产 |
| 全面合同审计 | 复用[9类冲突及14权威入口审计](audit-2026-10-20.md)，不重跑完整语义复盘；本轮只登记checkpoint、最新验证和增量经验 |
| 文档维护门禁 | 对全部登记文档运行角色／权威链／源码绑定、链接／锚点和输入保真，并重跑14项维护工具隔离测试；这不替代应用或真机验收 |

新APK仅因提交后的构建身份成为独立候选，运行输入仍与此前已装源码一致；不能把源码等价宣称为APK字节相同，也不为本地checkpoint再安装手机。新建文档为有日期历史证据，现行规则仍在所属唯一正文。

## 增量正式沉淀

1. **选择草稿、浏览导航与提交三者分开。** 区间早晚排序、单日范围、跨月独立圆形高亮与最终确认由共享范围窗持有；年月滚轮只导航，不悄悄改变起点或已确认范围。几何固定由日历所有者处理，不能靠选中时增删说明撑高度。[UI](../development-reference/02-ui-design-reference.md)、[文件](data-transfer-and-backup.md)。
2. **有效日期是输入约束，不是报错后补救。** 年月改变时按闰年／当月天数修正日列，滚动停稳才能跳转；三列共享中心高亮、吸附、触觉和无障碍调节。回归用实际Compose滑动、边界及重建，而不是只断言有滚轮源码。逐帧透明度／缩放在绘制阶段，文本只随选中变化重组。
3. **已处理真相来自领域结果，点击只是意图。** 图片待办按引擎resolvedGroupIds移出并可撤销，保存等待正式写入和草稿持久化成功，失败保留。报告删除不扩张为账本或原图删除，内部交易对象空值按原业务边界保持，不新增必填项。[文件合同](data-transfer-and-backup.md)。
4. **显示语义分层。** 流水分类图标固有色、金额收支色、日期快捷主题色分别消费共享所有者；透明未选中、白底输入、金额灰底及胶囊按钮是各自明确范围，不能用一句“所有控件同色／同底／同圆角”相互覆盖。[UI合同](../development-reference/02-ui-design-reference.md)。
5. **诊断动作也可能是故障触发方。** 三次外部UiAutomation接管引发解绑的因果已在原调查闭环；主设备用screencap／只读元数据，不重演破坏性命令。三次结论不外推全部历史关闭，显示修正／短期连接不作根治证明。[采集](../one-shot-capture-implementation.md)、[交付](build-and-delivery.md)。
6. **验证、Git覆盖和安装是三张独立凭证。** 前轮六个新增源码已验证但仍未跟踪，本次用索引逐文件核对并提交；提交后新构建再冻结，手机与公开包维持原身份。文档固化只引用已存在代码提交，避免循环重建、漏文件和把LOCAL ONLY写成远端已同步。

以上只补本项目可追溯经验；跨项目方法增量更新[可迁移开发经验](../可迁移开发经验.md)，不复制分类名、固定设备、真实样本或完成结论到其他项目／全局Skill／记忆。原AGENTS与五类Skill已有适用路由，不再重复扩写。

## 未关闭事项

学习原历史核对PARTIAL、启动ANR、其他未定位关闭、69条缺原分类、新饮食分类待命名／实现、岛外收回、全皮肤／字体／物理手势／OEM及真实模型／账号云矩阵、导出暗色一致性和既有大文件／schema导出／发布过滤风险仍按[状态缺口](../PROJECT_STATUS.md#verification-gaps)保留。没有操作设备、请求模型／云、push、PR或Release；本地checkpoint不等于远端交付。
