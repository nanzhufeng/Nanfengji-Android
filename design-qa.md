<!-- nanfengji-contract-role: history -->
> 历史证据：全文中的“当前／最新”、版本、旧命令和能力描述只属于各自记录日期，不提供现行规则或操作授权；[合同索引](docs/contracts/README.md)。
> 当前实现与维护请从[现行入口](docs/development-reference/02-ui-design-reference.md)和[项目状态](docs/PROJECT_STATUS.md)读取。原证据正文不改写。

# 2026-07-23 消费日历周期与筛选边界根因修复 Design QA

- [x] 年视图按尾数 7–6 的十年段展示；月视图按 2 月至次年 1 月展示。范围、格子、标题、查询和翻页均消费 `SpendingCalendarCyclePolicy`，没有页面与聚合器双算。
- [x] 周、月、年金额字号按窗口档位固定，不因五位数或六位数继续缩小；日视图因七列密度保留长度分档，并在本轮相对放大。
- [x] 流水四项与图表三项继续共用 `41dp` 筛选栏和既有位置；承托板恢复完整不透明边界，不再用底部透明渐隐、模糊或遮罩掩盖圆球问题。
- [x] 中央圆球底绘保持不透明，缺口、圆球和按压裁切继续由同一几何所有者控制；主导航左侧无法解释的杂色高光已从共享路径移除。
- [x] 独立 Find N5 规格 AVD 使用 13,865 条测试账本实看消费日历、流水与图表；筛选根因证据保存在 `verification/filter-plate-root-cause-20260723/`。未变页面不重复生成完整视觉矩阵。
- [x] JVM 979 项强制重跑，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤 19/19 与差异格式检查通过。
- [x] 最终正式 APK SHA-256 为 `c9b25e1302c7e5403ce08ca9d8ceb89e5ea67d2c71080230997441f6cf866ac2`；OPPO 同签名覆盖后设备包哈希一致、`ceDataInode=1663076`、`stopped=false`、截图前台服务运行。本轮未写账，也未把安装冒充日历真机视觉复验。

结论：本轮通过。筛选板不再承担“隐藏圆球缺陷”的职责；日历周期和字号由唯一策略及布局角色控制。已完成模块不重复验收。

# 2026-07-23 主导航轻量选中态与最终冻结 Design QA

- [x] 首页、流水、图表、设置继续共用 `MainBottomBar.BottomItem`；不存在页面专属透明度、颜色或位置分支。
- [x] 选中面透明度降为轻量玻璃层，完整拉丝白线、完整内倒角和重暗底已删除；文字保持清晰，中央 `+` 球体及缺口几何未改变。
- [x] 独立 Find N5 规格 AVD 完成四页同视口复核；OPPO 同源码链正式包完成真实流水与图表页实看，数据 inode 未变且未触发账本写入。
- [x] 最终 JVM 972 项强制重跑，0 失败、0 错误、1 条件跳过；Android 测试源码、Release lint/build、六皮肤 19/19 与 `git diff --check` 通过。
- [x] checkpoint 冻结正式包：`20260723_南枫记-Android_v1.0.0_正式版.apk`，SHA-256 `613b476dd3d9fb8d43de0050eeb4adaed180185491f0317b4edeb75e96e44e9c`。本轮未重复安装 OPPO，不把冻结构建冒充新真机验收。

final result: passed

---

# 2026-07-22 模态遮罩与圆球边缘 Design QA

## 架构验收

- [x] 页面背景、悬浮 App chrome、Dialog 前景为三个独立合成层；禁止根节点整体无边界模糊。
- [x] 页面内容单独柔化，主导航与中央圆球只统一压暗，导航文字和圆形边缘不参与背景模糊采样。
- [x] Dialog 窗口不再启用系统 `FLAG_DIM_BEHIND / FLAG_BLUR_BEHIND`；中性遮罩、模糊和退场进度由 `ModalBackdropHost` 唯一拥有。
- [x] 分类、设置和订阅确认窗统一走 `AppAlertDialog`，没有页面直接创建绕过共享协议的 Material `AlertDialog`。

## 同状态视觉证据

- [x] 普通状态：[04-current.png](verification/modal-backdrop-20260722/04-current.png)。
- [x] 皮肤 Dialog 遮罩状态：[05-settings-modal-current.png](verification/modal-backdrop-20260722/05-settings-modal-current.png)。
- [x] 共享确认窗遮罩状态：[08-alert-modal-current.png](verification/modal-backdrop-20260722/08-alert-modal-current.png)。
- [x] 两种遮罩下中央圆球均无白圈、白底或亮像素外溢；主导航均匀压暗但几何保持清晰。

## 最终门禁

- [x] JVM 960 项强制重跑，0 失败、0 错误、1 条件跳过。
- [x] Android 测试源码、Release lint/build、六皮肤基线 19/19 与 `git diff --check` 通过。
- [x] 当前正式 APK SHA-256：`198840faf90be78580d33eda170b7314ceb9604dc52465edbd18877bc33a8ff8`。
- [x] 只使用独立 `emulator-5580`；未操作 OPPO 或其他任务设备，未保存、导入或清除账目。

final result: passed

---

# 2026-07-22 系统手势所有权与稳定底部几何 Design QA

## 当前增量基准

- 根窗口保留 edge-to-edge，但不再隐藏系统导航栏或把首次上滑消费为临时召回；透明系统栏不等于 App 可以接管精确底边手势。
- 主导航仍使用此前确认的原几何，四个入口边界为 `y=2464–2597`；手势修复不得通过系统安全距把主导航、筛选或页面整体抬高。
- 精确底边上滑与内容区滚动分别验收：前者必须一次返回桌面，后者仍由页面正常滚动。
- 全页面根统一消费 `AppSurfaceBackground`：顶部主题深度在有限区域内快速衰减到灰白正文底；“南烛枫”大字水印位于顶部内容后方，相对局部暗底更亮且字面自身连续渐变。页面不再覆盖第二层纯色背景。
- 环形图中心球使用当前皮肤图表卡片的近白色相，亮心到暗边为连续单调径向过渡；选中分类只改变对应环段，不重新染色中心。
- 首页、流水、图表、设置的中央圆球共用页面无关的皮肤底材与半透明球面，页面内容不能在球内形成横向硬边；边缘暗部连续递增，不使用黑圈或硬分层。
- 流水滚动内容保持全高，底部安全距离只进入列表 `contentPadding`；流水四项与图表三项共用紧贴按钮行的灰色 `FilterBar` 承托板，不恢复页面级灰板或 98% 白色大胶囊。

## 视觉与真实设备证据

- 独立 Find N5 规格 AVD：底边上滑 5/5 直接进入 Launcher，内容区上滑保持 App 前台并滚动；主导航像素边界恢复原值。
- OPPO Find N5：正式包底边上滑一次进入 ColorOS Launcher，导航边界安装前后完全一致；13,868 条流水与数据 inode 未变化。
- 独立 Find N5 规格 AVD：`verification/filter-plate-20260722/03-ledger.png`、`04-reports.png`，空状态下两种筛选数量使用同一共享板体。
- OPPO Find N5：真实 13,868 条流水仍延伸到承托板和玻璃导航后方；图表九项图例、中心球、三项筛选与导航层级均保持完整。真机截图含真实商户与金额，只保留在项目外本地私有验收目录，不进入 Git 或共享 Skill。
- 本轮视觉操作均为只读；未保存、编辑、导入或删除账目。

## 最终门禁

- [x] JVM `953` 项强制重跑，0 失败、0 错误、1 条件跳过。
- [x] Android 测试源码、Release lint/build、六皮肤结构基线 `19/19` 与 `git diff --check` 通过。
- [x] checkpoint 冻结正式包 SHA-256：`3f6904ea5e109d11ac895e49b866e878e6dd34e398c9b0324e22e191e32a6d49`；连续 Release 重建不保证字节级哈希复现。OPPO 已验收同源码链正式包 `579967d0…7b43b`，当时设备哈希一致、`stopped=false`、截图前台服务运行，安装前后 13,868 条流水和数据 inode `1663076` 均不变；设备离线后未精确覆盖冻结包。

final result: passed

---

# 2026-07-21 底部主导航厚玻璃折射 Design QA

## 最终基准

- 参考目标：用户提供的 Apple 视频控制玻璃截图；只提取厚玻璃的局部放大、弯曲、磨砂扩散、连续明暗与清晰前景，不照搬视频页结构或无色主题。
- 设备视口：独立 `emulator-5580`，`1140×2616 / 442dpi / font scale 1.0`。
- 最终证据：`verification/glass-navigation-20260721/` 的折射滚动态，以及首页、流水、图表、设置四页统一材质截图。
- 排除：裁切顺序错误、整屏一起变色/位移的诊断帧，以及只有模糊没有局部折射的 v5–v7 预览。

## 同图对照结论

- P0/P1：无。背景标题、说明和线条只在导航胶囊内发生放大、聚拢和柔化，胶囊外保持原始位置与锐度；局部折射已从架构上成立。
- `+` 主题色球体的中心、过渡区与边缘明度连续，亮部和暗部均已收敛；没有黑色外圈、孤立白点、上下硬切或导航横条穿入。边缘厚度由原生模糊晕光和同一曲面上的局部细高光表达，不再叠加多圈等距弧线。
- 主条与选中胶囊保留原亮度峰值，但完整硬描边已降为柔和边缘厚度；高亮核心使用透明端点，底层使用宽泛原生模糊自然扩散。首页、流水、图表、设置四页实看中没有突兀亮线端点，高光不会随页面内容改变透明度。
- 主导航保留皮肤色偏，但页面实景只进入折射细节，不再改变玻璃主色和不透明度。铜棕弦影四页底色 RGB 最大通道差为 2；选中项最大通道差为 2，肉眼与数值均达到统一。导航文字、选中标签与 `+` 符号位于光学层之外，未被模糊。
- 流水页已从“筛选栏位于内容列内”重构为与图表相同的独立固定控件覆盖层；四个筛选和流水导航的语义边界重构前后完全一致。没有页面专属透明度、颜色或位置补丁。
- P2：浅色空白背景本身缺少可供折射的纹理，因此静态空白截图不能单独证明光学效果；完成判断以滚动内容真实穿过导航的截图为准。
- P2（非视觉阻断）：独立 AVD 清空数据后的首次冷启动出现一次 `failed to complete startup`，选择等待后约 2 秒恢复；堆栈在 Application 初始化，不在主导航调用链。本轮视觉与架构验收通过，但启动性能需单独诊断，不能由截图或导航测试代替。

## 最终门禁

- [x] JVM `944` 项，0 失败、0 错误、1 条件跳过。
- [x] Android 测试源码与 Debug APK 构建通过。
- [x] 六皮肤结构基线 `19/19`，相关契约 `57/57`。
- [x] 独立 Find N5 外屏模拟器完成四页同皮肤材质对照、静态与滚动中态实看，未保存账目。
- [x] Debug APK SHA-256：`6bd3e2e8f275487ba8d95a46353874915b61e8d4b5aeefca30ec725ff57bee5e`；模拟器安装包哈希一致。
- [x] 2026-07-22 最终回归另行强制重跑 JVM 944 项并通过；Android 测试源码、Release lint/build 通过。当前正式 Release `20260722_南枫记-Android_v1.0.0_正式版.apk` SHA-256 为 `b6eb0a7d9ba9db31fd1f944724832ace2f8f3bfa4d1e0d4c94a4943a97f3cf6e`。本轮未重跑视觉或安装真机，不用 Release 重建冒充新视觉证据。
- [x] OPPO 与其他任务模拟器未操作；本轮不以模拟器结果冒充真机图形栈覆盖。

final result: passed

---

# 2026-07-19 正式 Release 与全盘优化 Design QA

- viewport: Find N5 外屏模拟器 `1140×2616 / 442dpi / font scale 1.0`；OPPO 用于正式包和数据不变门禁。
- 授权与导入：页面副标题去重，运行状态可见，最近处理默认紧凑，内部枚举隐藏，完整证据可按需展开。
- 设置导出：展开后自动滚动，CSV/XLSX/图片三个操作在悬浮导航上方完整可见。
- 记一笔：默认分类保持三列、短标签单行；大字体自适应两列。币种显示中文，键盘除主操作外使用中性表面。
- 环图：底部接触阴影与环体交叠，白缝消失；选中扇区弹性放大后回落为轻强调，不长期脱离圆环。
- 流水：底部筛选条收敛为当前皮肤的单一主强调色；顶部支出摘要不再混合三种强调色。
- final gate: JVM `906` 项、0 失败、0 错误、1 条件跳过；Android 测试源码、验收包和正式 Release 均通过。正式包 SHA-256 为 `849f5890131ce5718b94d4fa3a59f3756bfd2f085420a32a0e5173d63069e0ec`。
- OPPO: 正式 `version 1.0.0 / debuggable=false`；覆盖前后流水均为 `13,863`，全字段逻辑哈希一致，其他核心表计数不变。

final result: passed

---

# 2026-07-19 分类面板、环图交互与流水减色 Design QA

- viewport: Find N5 外屏模拟器 `1140×2616 / 442dpi / font scale 1.0`；OPPO 用于安装包与真实数据不变门禁，不使用串台截图替代视觉证据。
- 支出分类：一级轨道为 `58dp`，二级固定三列 `68dp`，短标签单行；当前选择摘要为 `38dp`。一级轨道与面板背景低于二级白卡明度，层级由“一级导航 → 二级选择”明确建立。
- 分类环图：中心盘保持无分类染色的中性灰白球体，向外覆盖内圈缝隙；接触阴影与环底相交，从接触处向下、向外逐渐变淡和模糊。选中态只改变对应扇区的亮度、外扩、厚度与弹簧回落，不把交互色转移到中心球。图例默认显示 9 项。
- 流水：时间组卡在单套皮肤内统一主强调色，支出金额和图标统一次强调色；日期条效果降级为低透明度提示，展开后的白色支出行保持最高阅读优先级。
- evidence:
  - `verification/ui-polish-20260719-final/01-donut-selected.png`
  - `verification/ui-polish-20260719-final/02-ledger-unified.png`
  - `verification/ui-polish-20260719-final/03-category-compact.png`
- 最终门禁：JVM 898 项、0 失败、0 错误、1 条件跳过；Debug APK SHA-256 为 `ebb2d98e5b50e4d2c06669130fe62c69d6382c85a062e44cd76cd757a2553f89`；OPPO 覆盖前后 13,862 条流水和确定性账本哈希均不变。

final result: passed

---

# 2026-07-19 导出表格、分类环图与弹层 Design QA

- viewport: OPPO Find N5 外屏 `1140×2616 / 442dpi / font scale 1.0`。
- CSV/XLSX 真实导出：统一为 10 个中文字段，重复金额列和重复商家/备注列已移除；XLSX 表头与正文居中、冻结首行、自动筛选、自动列宽与换行均生效。CSV 仅保证相同字段和值，不伪造纯文本不支持的居中和列宽。
- 完整备份：默认名和实际文件均为 `20260719_南枫记_全部_完整备份_1208.zip`；创建期间持续显示处理状态，完成后保留结果页；备份通过 ZIP 完整性检查。
- 分类环图：亮色板与分段比例保留；所有阴影位于环体后方，外环没有上下压暗或双层侧壁，完整外沿使用分类色羽化高光与细长高光芯。中心盘覆盖内圈缝隙并形成左上亮、右下深的球体；回退基线已单独保存。
- 弹层：分类底表背景为中性灰并带轻微背景模糊，前景卡清晰；暖色皮肤未出现红棕遮罩。Activity 内容模糊为 1dp、系统窗口模糊为 2px；导出弹窗与底表的压暗、模糊和退场共用 140ms 节奏，不滞后也不过度模糊。
- 图片导出：OPPO 从 `3/386` 持续显示进度至完成；253,959,801 字节 ZIP 通过完整性检查并包含 386 张 PNG，第一页显示 13,862 条。
- 最终门禁：JVM 898 项、0 失败、0 错误、1 条件跳过；Android 测试源码和 Debug 构建、六皮肤基线 `19/19` 通过；OPPO 同签名覆盖前后流水均为 13,862 条，账本逻辑哈希一致。

final result: passed

---

# 首页消费日历与折叠屏 Design QA

## 比较目标

- source visual truth path: `C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem\docs\superpowers\design-qa\evidence\2026-07-14-foldable-calendar\reference-calendar.png`
- implementation screenshot paths:
  - 外屏首页金额模式：`C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem\docs\superpowers\design-qa\evidence\2026-07-14-foldable-calendar\outer-calendar-amount.png`
  - 内屏首页金额模式：`C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem\docs\superpowers\design-qa\evidence\2026-07-14-foldable-calendar\inner-calendar-amount.png`
  - 外屏记一笔切换前：`C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem\docs\superpowers\design-qa\evidence\2026-07-14-foldable-calendar\outer-editor-before-fold.png`
  - 内屏记一笔切换后：`C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem\docs\superpowers\design-qa\evidence\2026-07-14-foldable-calendar\inner-editor-after-fold.png`
  - 内屏日历状态切换前：`C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem\docs\superpowers\design-qa\evidence\2026-07-14-foldable-calendar\inner-calendar-state-before-fold.png`
  - 外屏日历状态切换后：`C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem\docs\superpowers\design-qa\evidence\2026-07-14-foldable-calendar\outer-calendar-state-after-fold.png`
  - 外屏分类顺序：`C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem\docs\superpowers\design-qa\evidence\2026-07-14-foldable-calendar\outer-category-order.png`
- viewport: Find N5 外屏 `1140×2616`；内屏 `2248×2480`
- state: 首页消费日历支出金额模式和“2026 年 6 月 + 百分比模式”；另在“记一笔”保留未保存备注完成外屏到内屏切换

## 当前证据

- 参考图表达日期优先、金额次级和精确两位小数的视觉层级；本实现保留南枫记既有七列星期结构、支出配色和控件体系，不采用参考图的净收益语义。
- 新版 APK 已通过 `adb install -r` 覆盖安装，SHA-256 为 `3A92556504CD9E73FE9B60CE3A1DAC5A813297B997F73A49FE229BD6B299B12D`；没有卸载或清数据。
- 参考图、外屏首页和内屏首页已放在同一次比较输入中检查。外屏显示 `5.00、199.44、67.03、2563.60` 等精确金额，零支出日留空；内屏同样无截断、重叠或换行。
- 分类选择页真实显示顺序为“外卖聚餐、饮料咖啡、零食水果、早餐、正餐”；“正餐”在外屏因宽度自然换到下一行，逻辑顺序不变。
- 外屏到内屏切换后 `MainActivity` ActivityRecord 始终为 `198147558`，仍停留“记一笔”，未保存备注 `FOLD—KEEP—20260714` 与分类保留。
- 内屏设置“2026 年 6 月 + 百分比模式”后切回外屏，ActivityRecord 仍为 `198147558`，月份、模式和百分比内容全部保留；验收结束后已恢复“2026 年 7 月 + 金额模式”。
- 验收结束后只读搜索 App 私有数据库、WAL 和 SHM，临时文本 `FOLD` 命中均为 0；测试备注未保存。

## Full-view comparison evidence

同一次比较输入包含参考图、外屏实现和内屏实现。日期/金额两级层次一致；南枫记保留七列网格和现有消费配色属于明确产品约束。外屏完整展示整月，内屏因横向展开而拥有更宽日格，金额均为单行两位小数，没有裁切、重叠或不必要的近似值。

## Focused region comparison evidence

全屏截图已足以读清日格金额和月度总计，无需额外裁剪：外屏的 `2563.60`、`718.46` 与内屏的 `2563.60` 均完整；`2026年7月 · 总支出 ¥4,909.01` 保留分组和两位小数；15 日后的零支出日格没有金额文本。

## Findings

- 没有可执行的 P0、P1 或 P2 问题。
- 可接受差异：参考图是净收益示例且只展示周一至周五区域；南枫记按已确认产品语义继续展示消费支出和完整七列。内屏高度较外屏短，首页使用既有 `LazyColumn` 正常滚动，不把单屏必须展示整月作为目标。

## Required fidelity surfaces

- Fonts and typography: 日期为主、金额为次；金额固定单行，两位小数在两个屏幕均可读，长金额使用自适应字号且未截断。
- Spacing and layout rhythm: 两种屏幕均保持七列、稳定间距和日格边界；内屏利用更宽区域，外屏完整展示整月。
- Colors and visual tokens: 沿用南枫记既有绿色日格、红色支出金额、橙/紫/绿色控制态，对比清晰且与首页其他卡片一致。
- Image quality and asset fidelity: 本界面无新增图片资产；参考图仅作为布局与数字层级参考。
- Copy and content: 月份、总支出、金额和分类名称均完整；饮食二级分类顺序符合需求。
- Accessibility and interactions: 触控切换金额/百分比和月份正常；两次折叠切换都保留页面和业务状态，未保存输入未丢失。

## Comparison history

- Pass 0: 参考图可用，但 Find N5 未连接；新版实现截图缺失，结果 blocked。
- Pass 1: 设备恢复后覆盖安装，取得外屏/内屏金额模式、编辑状态和日历状态截图；用户确认最初 `1140×2616` 为外屏，已纠正证据标签。参考图与两个实现视口同次比较后没有 P0/P1/P2，因此无需视觉修复迭代。

## Implementation checklist

- [x] 覆盖安装当前 APK 到 Find N5，不卸载、不清数据。
- [x] 取得新版内屏首页日历截图。
- [x] 取得新版外屏首页日历截图。
- [x] 将参考图与两张实现截图放入同一次比较输入。
- [x] 检查饮食二级分类顺序。
- [x] 检查精确两位小数、零支出留空、长金额无裁切。
- [x] 检查未保存输入在内外屏切换后仍保留且页面不跳转。
- [x] 检查月份和金额/百分比模式在内外屏切换后不重置，并恢复默认状态。

final result: passed

---

# 2026-07-19 全 App 扫读与省操作 Design QA

## 目标与证据

- viewport: OPPO Find N5 外屏与模拟器均为 `1140×2616 / 442dpi / font scale 1.0`。
- screenshots:
  - 模拟器流水空状态与搜索：`/tmp/nanfengji-full-optimization-verify/02-ledger.png`
  - 模拟器未保存“记一笔”：`/tmp/nanfengji-full-optimization-verify/04-entry.png`
  - OPPO 真实账本搜索结果：`/tmp/nanfengji-full-optimization-verify/08-oppo-search-final.png`

## Findings

- 金额：首页、流水摘要、月份卡和图表默认显示千分位；窄日历格不增加分隔符，仍完整显示两位小数。
- 搜索：真实 13,861 条账本输入 `starry` 后显示 `1 / 1`，月份自动展开并直接呈现对应话费流水；清除恢复完整账本。
- 防错：新建支出显示与支出匹配的说明；0.00 状态下保存容器 `enabled=false`，并显示最短修复提示。分类、平台、币种和日期均已预填。
- 视觉：搜索使用与白卡体系一致的圆角、描边和自然阴影；设置末端内容可滚动越过悬浮导航。
- P0/P1/P2：本轮范围内无遗留项。模拟器首次切页 ANR 已在后续性能专项中通过系统 trace 定位为历史原图补全与首帧/JIT 竞争，并以 30 秒延迟调度修复；不再保留为未解释的运行态异常。

## 验证

- JVM：863 项，0 失败、0 错误、1 条件跳过。
- Debug APK SHA-256：`aadd92d81da765688fe3c91873547b06a2b07d21155810088fa7f40b855d0b77`。
- OPPO 同签名覆盖前后均为 13,861 条流水；设备 `base.apk` 与本机构建哈希一致，未保存验收账目。

final result: passed

---

# 2026-07-19 六皮肤 6×7 与启动性能 Design QA

## 比较目标

- viewport: Find N5 外屏模拟器 `1140×2616 / 442dpi / font scale 1.0`。
- skins: 玄岩浮影、青林木语、枫绯凝霜、绛绡叠韵、铜棕弦影、青玉流岚。
- states: 首页、流水、图表、设置、皮肤选择器、记一笔、完整日期面板。
- evidence: `verification/six-skin-matrix-20260719/` 的 42 张全分辨率截图；`contact-sheets/` 的 7 张按页面横向对照和 6 张按皮肤纵向对照。

## Findings

- 42/42 截图均先通过对应页面的可访问性语义门禁，没有把过渡帧、错误页面或残留未保存表单计入证据。
- 六套头图完整，无黑边、额外托盘或关键图案裁切；明亮的绛绡和青玉头图文字保持可读。
- 首页、流水、图表、设置与记一笔的组件尺寸、卡片位置、底栏和触控几何一致；皮肤只改变材质、语义色和小面积强调。
- 暖色皮肤页面底保持接近中性的低色相灰白；绿色与青玉保留轻微身份色。普通卡、表单卡和消费日历均明显亮于页面底。
- 完整日期卡在六套皮肤中左右居中、圆角与高度一致，选中态仅使用当前主题强调色，无右侧露白或硬切。
- P0/P1/P2：本轮矩阵未发现新增共享视觉缺陷，无需追加产品代码修复。

## 启动性能证据

- 修复前 ANR trace：`verification/performance-20260719/anr-before-fix.txt`，主题为 `No response to onStartJob`。
- 历史原图补全首次执行延后 30 秒后，最差冷编译与普通冷启动复验均未再出现相同 ANR；OPPO 同构建系统首帧为 1.34 秒。
- 首帧前循环 `uiautomator` 的测试轮次因工具自身制造 Java 进程和系统锁竞争而作废，不计入 App 性能结论。

## 最终门禁

- [x] 六皮肤基线审计 `19/19`。
- [x] JVM 863 项，0 失败、0 错误、1 条件跳过。
- [x] 42/42 同视口页面/弹层证据与两种 contact sheet 审查完成。
- [x] Debug APK 与 OPPO `base.apk` SHA-256 均为 `aadd92d81da765688fe3c91873547b06a2b07d21155810088fa7f40b855d0b77`。
- [x] OPPO 覆盖安装前后流水均为 13,861 条，全表逻辑 SHA-256 均为 `7838a44c626e638f772261321eab9292fb0513587e63859c3492b22aa36e4230`。
- [x] 验收未保存账目、未导入、未卸载、未清数据。

final result: passed

---

# 2026-07-19 日期弹层、时间滚轮与流水层级 Design QA

## 比较目标

- source screenshot: `/var/folders/bn/4pttdwp96xj5mv8rbhdlscn40000gn/T/codex-clipboard-db3d627d-1442-4358-a71f-42419c5f6028.jpg`
- implementation screenshots:
  - Find N5 外屏模拟器日期卡：`/tmp/nzf-date-picker-final.png`
  - OPPO Find N5 日期卡：`/tmp/nzf-date-final-oppo.png`
  - OPPO Find N5 流水页：`/tmp/nzf-ledger-final-oppo.png`
- viewport: `1140×2616 / 442dpi / font scale 1.0`
- state: 记一笔未保存草稿的完整日期选择；真实账本按月展开的流水页。

## Full-view comparison evidence

- 旧系统日期窗右侧存在约一列白色硬切，标题区与日历区宽度不一致；新日期卡左右边距一致，圆角、阴影和内容均被同一容器裁切。
- 新网格按月份真实周数决定高度，2026 年 7 月只呈现五周，不保留固定第六周空行。
- OPPO 流水页顶部主指标已由“折算结余”改为“折算支出”；月度卡主显示支出、收入作为辅助，卡片左侧不再被灰绿渐变压暗。

## Findings

- P0/P1：无。
- P2：无待修复项。顶部摘要仍保留收入与结余，是总览的事实补充；月度列表已移除结余，避免派生指标在每卡重复争夺主层级。
- 可接受边界：日期月份导航使用清楚的“上个月/下个月”文字按钮，而非临时字符箭头；在未引入正式图标资产前保持可读性与触控语义优先。

## Implementation checklist

- [x] 日期入口不再依赖系统 `DatePickerDialog` 或 OEM 私有资源 ID。
- [x] 日期卡居中、左右对称、使用六皮肤语义令牌并按实际周数自适应。
- [x] 时间滚轮只允许正在滚动的列回写，滑动秒列不会改动小时/分钟。
- [x] 图片复核修改态复用日期卡与时间滚轮，不再手输 `HH:mm`。
- [x] 流水主指标、月度卡信息层级和统一亮白卡已在 OPPO 真实账本实看。
- [x] 验收未保存测试账目；OPPO 流水总数保持 13,861。

final result: passed
