# 六皮肤中央主操作与青玉头图专项验证

## 验收目标

- 以绛绡叠韵当前柔金球体为体积基准，六套共享同一光照和几何，不因深色底材产生更夸张的明暗。
- 六套中央主操作统一使用红、橙、橙红、黄色的高明度暖色家族；色相、饱和度和明度彼此不同，但不直接复制皮肤主色。
- 青玉流岚顶部卡片改为冷中性近白并提亮，保留原叶片、流线、裁切与资产几何。

## 六套配色与证据

| 皮肤 | 中央主操作 | 同视口证据 |
|---|---|---|
| 玄岩浮影 | 雾金 `#DCA966` | [charcoal_relief.png](final-palette/charcoal_relief.png) |
| 青林木语 | 枫橙 `#EDAA45` | [forest_maple.png](final-palette/forest_maple.png) |
| 枫绯凝霜 | 珊瑚绯 `#F38F7E` | [burgundy_frost.png](final-palette/burgundy_frost.png) |
| 绛绡叠韵 | 柔金 `#F9D46C` | [burgundy_ribbon.png](final-palette/burgundy_ribbon.png) |
| 铜棕弦影 | 赤陶橙红 `#F58F55` | [brown_contour.png](final-palette/brown_contour.png) |
| 青玉流岚 | 琥珀杏橙 `#F4A060` | [jade_satin.png](final-palette/jade_satin.png) |

青玉最终首页见 [jade_satin.png](final-palette/jade_satin.png)，设置长条见 [09-jade-settings-synced.png](09-jade-settings-synced.png)，滚筒预览见 [10-jade-picker-synced.png](10-jade-picker-synced.png)。三处均消费共享头图渲染器；滚筒和长条只额外传入皮肤配方拥有的裁切对齐，不再绕过冷白提亮层。验收设备为本任务独立 AVD `emulator-5580`，`1140 × 2616 / 442dpi / font scale 1.0`；验收后恢复青玉偏好，没有写入测试账目。本轮未操作 OPPO。

## 自动门禁

- JVM 955 项强制重跑，0 失败、0 错误、1 条件跳过。
- Android 测试源码、Release lint/build、六皮肤基线 19/19 与 `git diff --check` 通过。
- `AppSkinTest` 固定六套独立中高明度中央主操作色和青玉冷白洗色配方。
- `BottomNavigationGlassContractTest` 固定中央圆球只消费 `centerAction`，不重新绑定导航选中色。
- `HomeSkinLayoutContractTest` 固定共享头图组件消费整体色温/亮度配方，页面不得按皮肤 ID 分支。
- `AppSkinPickerContractTest` 禁止设置入口和滚筒直接 `painterResource` 绕过共享头图渲染器。
