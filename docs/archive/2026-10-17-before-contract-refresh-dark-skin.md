<!-- nanfengji-contract-role: history -->
> 历史快照：不得作为当前规则或操作授权；[合同索引](../contracts/README.md)。

> docs/dark-skin.md 在2026-10-17合同复查前的完整内容；下文“当前／最新”和旧命令仅属于原记录时间。现行正文见[原入口](../dark-skin.md)。原始字节另保存在本轮before-docs.tar.gz，历史证据不因重定位刷新验收时间。

# 墨夜静谧暗色皮肤（2026-09-18）

## 使用方式

设置 → 当前皮肤 → 墨夜静谧 → 完成。沿用原有皮肤预览、取消回退与本地保存流程；原六套浅色及默认值不变。本轮只增加手动暗色选项，不引入自动跟随系统或定时切换。

## 实现

- 稳定 ID `midnight_slate`，独立暗色语义令牌；背景 `#171A1F`，卡片 `#23272E`，抬升/输入/弹窗 `#2D333C`，文字强调 `#A7BACB`；操作/导航选中底色 `#3C4C5B`，暖色仍用于独立业务语义。正文柔白、辅助文字灰蓝；成功、警告和错误分别使用低饱和浅蓝、暖沙、灰粉。
- 主题基于 Material darkColorScheme，明暗主题都显式映射前景、表面、描边、状态与强调色上的文字。系统状态栏/手势栏随当前皮肤切换图标明暗，保持原几何与系统手势策略。
- 复用正式玄岩材质头图，通过暗色配方保留材质轮廓；页面水印降低存在感，不另造业务页面。
- `decorativeSurface` 代替分类选择、流水分组与编辑区的装饰白底；分类管理行、图表中心、AI 列表弹层及供应商行跟随暗色表面。
- `onAccent` 区分深背景上的浅字与浅强调按钮上的深字。暗色分类标签通过 `readableAccent` 保留色相并提升对比；固定品牌/分类按钮独立计算其文字对比度。
- 皮肤选择器“完成”和编辑保存按钮适配暗色；按用户要求移除设置里的“功能审阅”说明。没有新增底栏或常驻快捷按钮。

## 验证与边界

命令（Android Studio JBR）：

```sh
./gradlew --max-workers=2 :app:testDebugUnitTest \
  --tests 'com.nanzhufeng.expensecapture.ui.theme.*' \
  --tests 'com.nanzhufeng.expensecapture.ui.settings.*Skin*' \
  --tests 'com.nanzhufeng.expensecapture.ui.settings.NanfengAiSettingsPresentationContractTest' \
  --tests 'com.nanzhufeng.expensecapture.ui.capture.ExpenseEditInteractionPolicyTest' \
  --tests 'com.nanzhufeng.expensecapture.ui.capture.CategoryGridAdaptationTest' \
  --tests 'com.nanzhufeng.expensecapture.ui.navigation.BottomNavigationGlassContractTest' \
  :app:assembleDebug :app:compileReleaseKotlin :app:lintRelease
```

最终命令通过：85 项测试无失败，Debug 组装、Release 编译和 Lint 通过。新增暗色层级与对比度测试；所有暗色内容表面亮度 < 0.10，正文和辅助文字 >= 4.5:1，按钮及分类标签的文字对比度 >= 4.5:1。原六套浅色层级测试保留，皮肤保存测试覆盖七套稳定 ID 的写入与重新读取。既有 UI 基线审计 19/19。

独立 emulator-5594（1140 × 2616 / 442dpi）复用正式组件，以虚构账号和内存 Room 262 条记录核对账号页、皮肤预览/取消、原生备注输入框、图表、明细和编辑页；没有保存演示编辑、调用真实云同步/模型或操作真实流水。测试入口只在 Debug manifest。

本轮一度遇到此前已记录的模拟器冷启动无响应，选择等待后页面恢复；不将主题验证称为冷启动问题修复。真机显示、键盘厂商主题、所有页面/字体/折叠状态组合尚未逐一验证，未覆盖安装主设备。

产物：`/Users/nanzhufeng/.codex/artifacts/nanfengji-dark-skin-20260918`；最终构建日志 `/tmp/nanfengji-dark-final.log`；视觉流程 `/tmp/nanfengji-dark-qa.log`。所有此前的批量分类/一键采集/灵动岛修改保持。

### 最终复核记录

- 最后两处调整中，“完成”按钮深色文字已单独截图复核（06-picker-final.png）；当时保存按钮使用香槟色通过 85 项测试；已由下述后续深色按钮规则取代。
- 本次最终重装后的演示明细夹具停在 0 条，没有继续保存按钮的视觉复核；先前 262 条流水与编辑页截图证明主要暗色表面，不能代表最终保存按钮颜色。保留 `/tmp/nanfengji-dark-editor-final-qa.log` 的失败事实，不将模拟器夹具/启动问题称为已修复。
- 最终联系表 `dark-contact-final.jpg` 的编辑按钮截图为最后香槟色调整之前的状态；仅用于页面表面核对，不能作最终按钮配色示例。

## 最新控件合同

13 个界面、43 处实心按钮共用 `AppButton`：暗色使用低明度操作底色及可读浅字，禁用状态使用抬升面/弱化文字；危险/警告保留语义并压低填充强度，无暗色凸起阴影。底部主导航使用 94% 稳定暗层，光学高光降至 18%，选中态不加玻璃体积感。中央＋纯色；月份汇总采用轻底色/描边区分流水，去掉渐变浮雕。皮肤仍是六浅一暗；系统电池等系统图标不归应用配色。流水左侧图标根据事件属性取色，储蓄转移/还款为蓝色，金额颜色不随此次图标修改。

暗色控件定向 208 项、平面化 55 项、图标 56 项阶段回归通过；最新真机全状态视觉待验证。阶段产物分别为 `~/.codex/artifacts/nanfengji-dark-controls-20260918`、`nanfengji-flat-surfaces-20260918`。最终统一回归见 [checkpoint](../final-checkpoint-2026-09-18.md)。
