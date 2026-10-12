<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](contracts/README.md)。

# Codex Skill 草案：南枫记开发标准

> [!WARNING]
> 本文件是早期历史草案，名称、路径和模块已经过时，不再作为开发入口或执行依据。当前跨项目参考统一从 [南枫记开发参考母版](development-reference/README.md) 开始；项目当前事实以 [AGENTS.md](../AGENTS.md) 与 [CURRENT_HANDOFF.md](CURRENT_HANDOFF.md) 为准。保留本文仅用于追溯早期思路。

## Skill 名称

`nanzhufeng-suishouji-app`

## 适用场景

当 Codex 继续开发、维护、调试或设计“南枫记” Android App 时使用。

适用任务：

- 修改首页、流水、报表、设置、记一笔页面。
- 调整消费分类体系。
- 调整自动捕获、通知解析、CSV 导入导出。
- 优化图表、筛选弹层、底部导航。
- 做模拟器验证、安装 APK、截图回归。
- 编写交接文档和产品规范。

## Codex 开发前必须读取的文件

必须先读：

- `docs/dev-handoff.md`
- `docs/product-brief.md`
- `docs/category-system.md`
- `docs/user-preference-rules.md`
- `docs/decision-log.md`

根据任务再读：

- UI 总体：
  - `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/SuishoujiStyle.kt`
  - `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- 首页：
  - `app/src/main/java/com/nanzhufeng/expensecapture/ui/home/HomeScreen.kt`
- 流水：
  - `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt`
  - `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseCard.kt`
  - `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditScreen.kt`
- 报表：
  - `app/src/main/java/com/nanzhufeng/expensecapture/ui/analytics/AnalyticsScreen.kt`
  - `app/src/main/java/com/nanzhufeng/expensecapture/ui/analytics/SimpleCharts.kt`
  - `app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/AnalyticsViewModel.kt`
- 设置：
  - `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
- 分类和来源：
  - `app/src/main/java/com/nanzhufeng/expensecapture/domain/model/L1Category.kt`
  - `app/src/main/java/com/nanzhufeng/expensecapture/domain/model/SourceType.kt`
- 金额：
  - `app/src/main/java/com/nanzhufeng/expensecapture/domain/finance/Money.kt`
- CSV：
  - `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/CsvImporter.kt`
  - `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/CsvExporter.kt`

## 开发时必须遵守的规则

- 默认用简体中文与用户沟通。
- 先给结论，再说明原因。
- 不要重新争论已经确认的产品方向。
- 不要把 App 改回传统手动记账 App。
- 不要把商户项目恢复为流水底部一级入口。
- 不要把通知读取、CSV、来源状态放回首页主区域。
- 不要用大面积纯蓝、纯黑、灰色、单一暖色。
- 不要让 UI 过度扁平。
- 不要牺牲信息密度。
- 每次改完必须至少执行：
  - `.\gradlew.bat :app:assembleDebug`
- 涉及 UI 必须安装到模拟器并截图验证。
- 如果模拟器掉线，先确认是模拟器/ADB 问题还是 App 崩溃，不要直接归因。

## UI/分类/数据结构的强约束

UI：

- 底部导航固定为：首页、流水、记一笔、报表、设置。
- 底部选中态使用亮橙色，参考圆形 `+`。
- 记一笔 `+` 保持圆形、悬浮、3D 层次。
- 页面背景明亮，卡片略亮于背景。
- 弹层白底应接近纯白，选中项才加对应色相。
- 图标和颜色必须按分类/来源区分，不能统一一个“项”或一种颜色。

分类：

- L1 使用生活行为分类。
- 商户保留为属性，不作为主分类层级。
- “其他”不再写成“异常”。
- 京东白条、美团月付等按实际消费用途分类，平台只是来源。

数据：

- Room 本地优先。
- 原币金额保留。
- 汇总统一折算人民币。
- CSV 导入数据要保留来源和置信度。
- 自动分类必须允许人工修正。

## 常见任务处理流程

### UI 修改

1. 读取相关页面文件和 `SuishoujiStyle.kt`。
2. 确认修改是否影响底部导航、弹层、图表或输入法。
3. 小范围修改，避免重写整页。
4. 编译。
5. 安装到模拟器。
6. 截图验证。
7. 向用户说明改了什么、验证了什么。

### 流水筛选修改

1. 优先改 `CapturePanelScreen.kt`。
2. 保持底部 4 项：时间、分类、平台、范围。
3. 分类用全量 L1。
4. 平台用全量 `SourceType` 中的可见来源。
5. 范围保留自定义日期。
6. 避免把商户项目加回一级入口。

### 报表修改

1. 优先改 `AnalyticsScreen.kt` 和 `SimpleCharts.kt`。
2. 保持饼图/条形图切换。
3. 保持分类、商户、平台、币种维度。
4. 图表项点击要能钻取流水。
5. 饼图高级效果必须先定位稳定性风险，不能粗暴取消现有可旋转效果。

### CSV 修改

1. 先读 `CsvImporter.kt` 和 `CsvExporter.kt`。
2. 导入必须逐行容错。
3. 导出必须标准 CSV escaping。
4. 不要吞掉错误，要能报告导入成功/跳过数量。

### 模拟器验证

1. 编译：
   - `.\gradlew.bat :app:assembleDebug`
2. 安装：
   - `adb install -r app\build\outputs\apk\debug\app-debug.apk`
3. 启动：
   - `adb shell am start -n com.nanzhufeng.expensecapture/.MainActivity`
4. 截图：
   - `adb shell screencap -p /sdcard/<name>.png`
   - `adb pull /sdcard/<name>.png verification\<name>.png`
5. 检查：
   - `adb devices`
   - 如果设备 offline 或消失，先恢复模拟器，不要误判 App 崩溃。

## 禁止重复犯的错误

- 不要从 Task 1 重新开始；要接着当前仓库状态做。

## 2026-07-08 Skill 补充规则

- 开发前必须先读 `docs/next-codex-prompt.md`，再读 `docs/dev-handoff.md`。
- 如果用户只要求交接或文档整理，不要改业务代码。
- 遇到 UI 崩溃、饼图崩溃、弹层点击错位时，必须先复现和定位根因，不能直接取消用户已确认的效果。
- 分类体系长期主轴是 L1 生活行为；L2 场景辅助；L3 商户学习暂不作为重点。
- 海外/跨境支出是长期必做方向：Apple、AI 订阅、PayPal、Wise、港卡、美区账号等要识别，但支付通道不能直接决定生活分类。
- OPPO 三指手势是产品方向，不是当前已实现能力；开发时要标注待验证。
- 图标方向固定为“南烛枫元素 + 记账功能 + 平面 UI 风格”，不要改成俗气 3D。
- 白底、卡片、筛选项要区分：用户说“白底提亮”时，优先理解为页面/弹层/筛选条背景，不要把所有白色卡片染色。
- 每次完成 UI 或逻辑改动后，至少执行 `.\gradlew.bat :app:assembleDebug`，能连模拟器时再安装并点开首页、流水、报表、设置验证。
- 不要忽略用户已经确认的 UI 方向。
- 不要把“增加暖色”理解成全局暖色。
- 不要把“改掉纯黑”理解成全局灰色。
- 不要把商户做成一级底部筛选。
- 不要只显示当前数据里出现过的分类，分类筛选应默认全量。
- 不要让弹层内容被底部手势条挡住。
- 不要把日期选择做成普通文本输入框，应使用日期选择 UI。
- 不要用统一图标和统一颜色糊弄分类/来源。
- 不要在没定位崩溃根因时直接删掉用户确认过的效果。
- 不要让金额输入和文字输入都走同一种奇怪键盘。
- 不要声称已安装或已验证，除非实际执行过编译、安装或截图。
