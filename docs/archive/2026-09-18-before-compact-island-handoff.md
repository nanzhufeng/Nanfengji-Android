<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../contracts/README.md)。

# 当前交接：南枫记

## 当前增量：批量分类选择记忆（2026-09-18）

- 用户要求图表明细的批量分类面板记住上次选择；只修改该入口，不覆盖安装。
- 新 BatchCategoryPreferenceStore 使用专用本地 SharedPreferences 保存一级枚举名、二级稳定 key。选择一级或二级时保存偏好；关闭/取消面板也保留，流水仍仅由“应用”触发写入。
- ReportDetailScreen 下次打开分类面板优先恢复上次选择，未保存过时沿用当前选中流水的分类。二级分类改名跟随 key；删除/停用时回退同一级可用默认项；整个一级不可用时回退当前流水或首个可用组。
- 新 BatchCategoryPreferenceStoreTest 6 项覆盖首次打开、新 store 恢复/切换、稳定 key 改名、删除/停用、空分类目录、无效选择不覆盖。
- 实际验证：17 项相关测试通过，0 失败/错误/跳过；Release Kotlin 编译、lintRelease、git diff --check 通过。命令：`:app:testDebugUnitTest --tests '*BatchCategory*' --tests '*ReportDetail*' :app:compileReleaseKotlin :app:lintRelease`，Android Studio JBR，max-workers=2。
- 证据：`/Users/nanzhufeng/.codex/artifacts/nanfengji-batch-category-memory-20260918`。未生成交付包、未安装、未真机验证；未提交/上传。
- [上一交接](2026-09-18-before-batch-category-memory-handoff.md)：暗色按钮、纯色＋和月份汇总平面化也尚未安装。继续遵守“先统一改效果，用户再次明确要求时才覆盖安装”。

## 持续边界

- 新一键采集仍为 P0 / WAITING_FOR_DEVICE_VALIDATION，P1 图像采集、P2 模型接入及 P4 真机全链路未完成；旧路径按用户最新要求提前停用，不能称新一键采集已可录入。
- 历史模拟器启动/渲染 ANR 仍无单一确定根因。真机完整动效、连续保存时延、新手势、真实模型与云同步未在此次安装中验收。
- 用户已删除“功能审阅”，不得重新加入设置。禁止 connected*AndroidTest、主设备 Debug/仪器测试、卸载或清数据。

## 停止范围

本轮分类记忆及定向验证完成，不覆盖安装。
