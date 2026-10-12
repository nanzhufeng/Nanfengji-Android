<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 首页统计整合 Design QA

## 比较目标

- source visual truth path: `C:\Users\Administrator\.codex\generated_images\019f6401-91b4-7293-93cc-2137b2784733\exec-e5455aa3-42f5-4623-811e-341a257c7183.png`
- implementation screenshot path: `C:\Users\Administrator\.codex\visualizations\2026\07\15\019f6401-91b4-7293-93cc-2137b2784733\nanfengji-ux-audit\07-home-option2-implemented.png`
- viewport: Android 模拟器 `1080×2400`
- state: 首页、2026 年 7 月、金额模式；账本共 13077 条

## Full-view comparison evidence

参考图与实现截图已放入同一次比较输入。实现保留原首页 Hero、消费日历、底部导航、颜色与字体体系，只把四张纵向统计卡整合为一个两列面板。根据南烛枫后续确认，卡片顺序调整为“今天、本周、本年、全部”，这属于明确需求，不视为设计漂移。

## Focused region comparison evidence

全屏原分辨率已能清楚辨认四格标题、说明、金额、分隔线和日历方框，无需额外裁剪。长金额 `¥1079481.00` 保持单行完整显示，四格边界、内边距和图标均无裁切或重叠；日期格保持同一正方形比例。

## Findings

- 没有可执行的 P0、P1 或 P2 问题。
- 可接受差异：实现使用 App 当前真实字体密度和现有 `MoneyText` 金额格式；参考图中的卡片顺序已按用户新要求改为时间顺序。

## Required fidelity surfaces

- Fonts and typography: 继续使用当前 Material 字体层级；标题、说明和金额均清楚，长金额不换行。
- Spacing and layout rhythm: 四格等高、两列等宽，统一外圆角和内部十字分隔；日历日期格统一为 1:1。
- Colors and visual tokens: 复用 `SuishoujiColors` 与现有图标色，没有引入第二套颜色或组件风格。
- Image quality and asset fidelity: 没有新增图片资产；复用现有 `FlatIcon` 和 Hero 图形。
- Copy and content: 原有标题、说明、金额语义不变，仅按时间顺序重排。
- Accessibility and interactions: 四格各自保持 Button 角色并独立进入对应流水筛选；模拟器实测标题分别为“今天流水”“本周流水”“本年流水”“全部流水”。

## Comparison history

- Pass 0: 参考图顺序为“全部、今天、本周、本年”；南烛枫确认改为时间顺序并要求四格仍能独立进入详情。
- Pass 1: 模拟器覆盖安装后，取得同视口首页截图；没有 P0、P1 或 P2 视觉问题，四个入口均已点击核验。
- Pass 2: 检查点 `ab680a9` 的共享组件版覆盖安装到 `emulator-5554`，APK SHA-256 为 `36F80CC4BCE973C2D2445A5CFA402BE009F448E01A51936C62ECE2F753B0F164`。当前截图为 `08-home-shared-component.png`；与参考图及 Pass 1 同次对照后，首页布局、字体、间距、颜色、长金额与日期格均无可执行视觉漂移。
- Pass 2 功能证据：四格实际到达“今天流水”“本周流水”“本年流水”“全部流水”，系统返回后首页状态保留；`03-analytics.png` 与 `13-analytics-unchanged.png` 对照一致，饼图分类、扇区和金额未改变。

## Pass 2 evidence limits

- `emulator-5554` 已验证；Find N5 未验证。
- “全部流水”的 ADB 全屏截图两次出现底部图层合成黑块，但同一时刻 UI 层级仍包含“全部流水”标题及首页、流水、图表、设置节点；Windows 可见窗口采集又因系统接口不支持而失败。因此该张图不作为完整页面视觉证据，仅把目标标题与 UI 层级作为入口功能证据。
- 320dp / 1.3 字体比例的回落边界已由纯函数契约验证；本轮没有修改模拟器系统字号或窗口制造条件，窄屏/大字体真实运行效果仍待后续对应设备形态验收。

## Implementation checklist

- [x] 四张统计卡整合为一个两列面板。
- [x] 顺序为今天、本周、本年、全部。
- [x] 四格各自保留独立流水筛选入口。
- [x] 首页改为复用 `GroupedActionCard` / `GroupedActionCell` 唯一共享所有者。
- [x] 日期空白格与有效日期格复用同一 1:1 比例。
- [x] 定向契约测试和 Debug 构建通过。
- [x] 当前共享组件版已在模拟器覆盖安装、截图并完成四入口点击核验。
- [x] 图表前后对照一致，饼图语义保持不变。

final result: passed
