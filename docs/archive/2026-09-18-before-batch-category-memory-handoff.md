<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

# 当前交接：南枫记

## 当前增量：暗色导航与按钮统一（2026-09-18）

- 最新用户指令：先集中修改效果，不再每次覆盖安装；只有再次明确要求安装时才更新手机。
- AppSkinTokens 将暗皮肤的小面积强调和大面积按钮分离：强调文字为浅蓝灰，actionContainer/centerAction/navSelected 为深蓝灰 #3C4C5B，保留警告/危险等语义色。
- 新共享 AppButton 统一 13 个 UI 文件中的 43 处实心按钮调用，包括保存、同步、登录确认、导入恢复、订阅、分类和人工核对。暗皮肤用低明度底色和可读浅色文字、统一禁用态、取消按钮阴影；浅色皮肤保留调用方原配色。
- MainBottomBar 暗色稳定层不再混白提亮，压低光学高光；选中项深蓝灰，未选项浅灰，中央＋继续纯色圆底。导航/点击/缺口几何不变。
- 筛选、选择项、WarmChip、导出操作文字提升对比度；WarmChip 暗皮肤改平面底并裁切点击反馈。Google 登录按钮补暗色表面与禁用态。
- 保存及日期按钮子文字移交共享按钮颜色，保存的浅色皮肤仍明确计算可读内容色。
- 208 项相关 UI/主题/导航/设置回归通过，0 失败/错误/跳过；Release Kotlin 编译、lintRelease、git diff --check 通过。验证命令：`:app:testDebugUnitTest --tests '*ui.theme.*' --tests '*ui.navigation.*' --tests '*ui.common.*' --tests '*ui.capture.*' --tests '*ui.settings.*' :app:compileReleaseKotlin :app:lintRelease`，Android Studio JBR，max-workers=2。
- 首轮发现 UiPolishSourceContractTest 仍要求上轮已删除的月份渐变/阴影，已按用户的平面化要求更新；最终回归通过。技能基础检查 19/19。
- 证据：`/Users/nanzhufeng/.codex/artifacts/nanfengji-dark-controls-20260918`。本次没有生成交付包、模拟器或主设备安装，没有真机/渲染视觉验收，不能宣称新效果已上手机。当前工作区未提交/上传。
- [上一交接](2026-09-18-before-dark-controls-handoff.md)：中央＋与月份汇总平面化也尚未覆盖安装。

## 持续边界

- 新一键采集仍为 P0 / WAITING_FOR_DEVICE_VALIDATION，P1 图像采集、P2 模型接入及 P4 真机全链路未完成；旧路径按用户最新要求提前停用，不能称新一键采集已可录入。
- 历史模拟器启动/渲染 ANR 仍无单一确定根因。真机完整动效、连续保存时延、新手势、真实模型与云同步未在此次安装中验收。
- 用户已删除“功能审阅”，不得重新加入设置。禁止 connected*AndroidTest、主设备 Debug/仪器测试、卸载或清数据。

## 停止范围

暗色控件统一和定向代码验证已完成；等待后续效果修改，按用户要求不覆盖安装。
