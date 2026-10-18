<!-- nanfengji-contract-role: history -->
> 历史研究／验收：本文只代表原记录日期，旧“当前”、颜色值和候选计划不覆盖现行实现；[合同索引](contracts/README.md)。
> 当前规则读[所属领域](dark-skin.md)，本轮不改写原历史证据。

# 功能配色收敛（2026-09-18）

## 范围

用户要求全局去掉刺眼亮绿，并授权选择替代主题色。仅调整功能配色；保留布局、材质、图片资产、动画与业务行为。本记录覆盖旧规范中的默认亮绿取值。

- 默认玄岩浮影：主强调由 `#6ECC54` 改为岩灰棕 `#756457`。账号页返回链接、管理账号、同步按钮与状态文案，以及 Material 按钮、开关、单选、多选、分类选择等共同跟随主题。
- 青林木语主强调改为低饱和松灰 `#486957`；铜棕弦影、青玉流岚的高饱和青色改为灰青 `#466D70`。两套酒红保持既有色相。
- 共用成功色改为灰蓝 `#536F7C`；旧 MossGreen 功能色同步改为灰蓝。分类/区域色、编辑器分类与来源图标、图表绿/青系列改为灰青、鼠尾草等柔和色。
- 灵动岛的采集成功图标使用黑色岛内的薄荷绿圆环与浅色勾；其余灵动岛状态仍使用既有暖金等功能色。错误、警告、主题原图、深色品牌标识不改。系统状态栏电池等系统绘制颜色不属于应用主题。

## 验证

- `JAVA_HOME='/Applications/Android Studio.app/Contents/jbr/Contents/Home' ./gradlew --max-workers=2 :app:testDebugUnitTest --tests 'com.nanzhufeng.expensecapture.ui.theme.*' --tests 'com.nanzhufeng.expensecapture.ui.settings.*Skin*' :app:assembleDebug :app:compileReleaseKotlin :app:lintRelease` 通过，58 项测试无失败。
- AppSkinTest 增加六皮肤主强调/成功文案在背景、卡片、抬升面和主按钮文字上的对比度验证，均 >= 4.5:1。默认主按钮约 5.49:1。
- UI baseline 审计 19/19；git diff --check 通过。
- 扫描 main Kotlin/XML 的颜色常量：绿色/青绿色色相（70°～185°）、HSV 饱和度 > 0.35 且亮度 > 0.6 的残留为 0。扫描不代表对栅格图片或系统 UI 重着色。
- 独立 emulator-5594（1140 × 2616 / 442dpi）核对六套皮肤账号页与选中控件。Debug 专用 SkinColorPreviewActivity 复用正式 ReadyCard，使用虚构账号、空头像加载和空动作，验证账号页及共用选中控件；Release manifest 无该入口。

## 边界与产物

模拟器图像在 `/Users/nanzhufeng/.codex/artifacts/nanfengji-muted-colors-20260918`；构建记录 `/tmp/nanfengji-muted-colors-build.log`。本增量不请求真实账号、云端同步或模型，不修改用户流水，不覆盖安装 OPPO。真机显示和完整页面矩阵未逐一实看。
