<!-- nanfengji-contract-role: history -->
> 当前任务接续；长期规则见[AGENTS](../../AGENTS.md)，领域规则从[合同索引](../contracts/README.md)进入，事实总表见[状态](../PROJECT_STATUS.md)。

# Current Handoff

## 最新任务与完成范围

用户要求把两处“跳转日期”的年／月／日输入框改为图二时分秒样式的上下滑动滚轮。已新增共享AppDateWheelPicker，AppDateJumpDialog消费，单日／导出范围两入口同时生效。138dp固定视口、44dp行高，居中高亮／字号及单位、边缘淡出、滑动吸附／触觉、点击邻项及无障碍调节；年1..9999、月1..12，日按年月／闰年自动收窄，31日切2月自动落到28／29日，无键盘；滚动停稳才启用胶囊“跳转”。逐帧透明度／缩放在绘制阶段读取，文字仅选中状态变化重组，新文件无Lint问题。

保持原语义：跳转只导航月份，不提交日期／范围；关闭还原原月份和草稿；新窗替换旧窗，关闭再返回；两种日历固定六行不跳动，最终“确认”才应用。日期快捷弹窗／完整日历原单弹窗及主题色保持。旧金额灰底、白底表单、图片复核、图标原色、条形全部分类／饼图13图例、账号精简、滚动清除、透明未选中和单行胶囊均保留。旧轮完整交接见[保存副本](../../verification/date-wheel-20261020-work/previous-CURRENT_HANDOFF.md)。

## 当前验证和冻结候选

父Git根software-dev，App目录/Users/nanzhufeng/CodexProjects/software-dev/ExpenseCaptureSystem，HEAD a486f75a458a2b887f4c81851d17b3b1797d8ff1，分支fix/screenshot-cold-start-audit无upstream。累计40源码／debug／测试输入、7文档，47路径（41修改、6新增）LOCAL ONLY。仅两个旧输入变更（共享跳转窗、日历交互测试）和一个新增滚轮源码，其余37个旧输入逐项相同，保护原WIP和父仓库AGENTS。

[本次回执](../../verification/date-wheel-20261020-final-work/verification.json)及[40输入](../../verification/date-wheel-20261020-final-work/source-inputs.json)：实际滑动用例先红（旧窗3个文本输入），替换滚轮后同例通过。18项真实Compose日历交互、15项Room编辑回归通过；完整298 suites／1763项：1762通过、1原私密ZIP夹具跳过、0失败／错误。Android测试源码仅编译，Release Lint101Warning／5Info／0Error、构建和兼容验签通过。首次构建的3项逐帧重组Lint问题已修正，新轮完整复测通过；两次候选分别冻结，前一份不覆盖。

冻结[APK](../../verification/date-wheel-20261020-final-work/Nanfengji-date-wheel-candidate.apk)，120601195 bytes，SHA 2b80c02967cad76b41e98597333d78d1a4cc03eff98b30911b0c71b559db8baa；1.0.19/code21，non-debuggable，无debug预览入口，历史兼容证书0f89bc92cb127895e6881cda9d3c3c641e0efc0f39a9728eedf2585f8e12fdf3，不是独立生产身份。本次已按用户当前“覆盖安装”授权保数据安装；未提交／推送／发布。模拟器／真机视觉、物理手势与真实导出／模型／云NOT RUN。[安装回执](../../verification/date-wheel-overlay-20261020-work/overlay-receipt.json)；不重复安装或重建冻结候选。

## 主设备和采集保护

前轮安装为手机3B157F009E800000／Find N5／PKH120／Android17的a63f18d6…／1.0.19 code21，2026-10-20T21:08:31.512761+08:00，[安装回执](../../verification/calendar-overlay-20261020-work/overlay-receipt.json)：14098账单、全部业务摘要、首装／CE／DE身份及5项无障碍设置保持，精确APK拉回一致，临时APK删除。本轮随后按用户明确“覆盖安装”授权于2026-10-20T21:46:02.660656+08:00覆盖到2b80c029…／1.0.19 code21，[本次回执](../../verification/date-wheel-overlay-20261020-work/overlay-receipt.json)；APK拉回SHA完全一致，全部业务数量／摘要、14098账单、数据身份与5项无障碍设置保持，临时APK删除。没有自动启动UI、写设置、采集、模型、卸载或清数据。

永久禁止connected*AndroidTest；主设备禁止Debug／仪器包、卸载／清数据、自动部署、uiautomator dump及接管无障碍的等价包装。覆盖须当前明确授权、验签Release、保数据pm install -r --user 0、回读和精确清理，不自动启动UI／改开关／采集／模型。其他任务emulator-5594不操作。

升级前三次解绑已逐次定位为另一南枫AI排错聊天对真机执行uiautomator dump，[最终调查](../../verification/capture-cause-20261020-continued-work/REPORT.md)。全局禁令及7项规则校验完成；规则需Codex重启加载且不解析任意脚本，不宣称所有历史故障同源。不得无授权向其他聊天发消息。
