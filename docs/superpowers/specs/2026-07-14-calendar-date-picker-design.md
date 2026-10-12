<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 消费日历日期选择器设计

## 目标

把首页消费日历中间的周期标题（例如“2026年7月”）从只读文本改为可点击入口。点击后打开 Material 3 标准日期选择器；用户选择具体年月日并确认后，消费日历跳转到该日期所属的当前统计周期。

## 已确认交互

- 左右箭头继续保留，行为不变。
- 中间周期标题整块可点击，不要求用户精确点击文字。
- 点击后打开 Material 3 `DatePickerDialog`，默认定位到当前 `anchorDate`。
- 选择器允许选择具体年月日。
- 确认后只更新 `anchorDate` 并清除旧的 `selectedItem`，避免旧月份/周期的格子继续高亮。
- 当前 `visual`、`granularity` 和 `displayMode` 保持不变：
  - 日、周视图跳到所选日期所在月份；
  - 月视图跳到所选日期所在年份；
  - 年视图跳到包含所选年份的十年窗口。
- 取消、返回或点击弹窗外部时，不改变日历状态。
- 验收结束后不保存或修改任何流水数据。

## 视觉与可用性

- 周期标题继续保持居中、现有字号和字重，不增加新的重型卡片或底部抽屉。
- 标题区域使用完整中间宽度作为点击目标，并提供轻量圆角点击反馈；左右箭头的点击区域不变。
- 标题提供按钮语义和“选择日期，当前为……”的无障碍说明，确保可识别为可交互元素。
- 弹窗沿用当前 Material 3 主题，使用“取消”和“确定”操作。

## 状态与架构

### 唯一日期状态

`SpendingCalendarUiState.anchorDate` 继续作为消费日历日期导航的唯一状态。日期选择器不建立第二份业务日期，也不改变 `SpendingCalendarAggregator`。

新增一个小型状态入口：

```kotlin
fun selectDate(date: LocalDate) {
    anchorDate = date
    selectedItem = null
}
```

左右箭头和日期选择器最终都只影响 `anchorDate`；既有 Saver 已保存 `anchorDate`，因此所选日期继续参与内外屏状态保持。

### 弹窗状态

`SpendingCalendarCard` 只保存“是否显示日期选择器”的瞬时 UI 状态。打开弹窗时用当前 `anchorDate` 初始化 `DatePickerState`；确认或取消后关闭弹窗。弹窗状态不进入 Room、账本或统计模型。

### 日期转换

Material 3 DatePicker 使用 UTC 毫秒。新增明确的纯函数：

```kotlin
LocalDate -> UTC midnight millis
UTC millis -> LocalDate
```

两端均使用 `ZoneOffset.UTC`，不经过设备本地时区，避免中国时区和夏令时环境导致选择结果前后偏移一天。

## 错误与边界

- `selectedDateMillis == null` 时“确定”不可执行日期更新。
- 取消弹窗不清除当前格子选择，也不改变月份。
- 日期选择器使用 Material 3 支持的日期范围；本轮不增加最小/最大业务日期、快捷“今天”、月份列表或年份列表。
- 不修改左右箭头跨月/跨年/跨十年的现有规则。
- 不改消费统计口径、金额格式、分类、流水筛选或折叠屏配置。

## 测试策略

按 TDD 先写失败测试，再写生产代码：

1. `selectDate` 更新 `anchorDate`、清除 `selectedItem`，但保留 `visual`、`granularity` 和 `displayMode`。
2. `LocalDate` 转 UTC 毫秒再还原，结果不偏移一天；覆盖月初和闰日。
3. 源码契约或 Compose 编译验证确认 `PeriodNavigator` 暴露标题点击回调，并接入 `DatePickerDialog`。
4. 运行相关 JVM 测试、`assembleDebug` 和 Android 测试源码编译。
5. 只向 `emulator-5554` 覆盖安装，点击中间年月，确认弹窗可见；选择不同日期后周期跳转，取消不改变状态。

## 验收标准

- 点击“2026年7月”能打开标准日期选择器。
- 弹窗初始日期与当前消费日历日期一致。
- 选择一个其他年月日并确定后，日历显示该日期所属的当前统计周期。
- 当前视图、日/周/月/年粒度和金额/百分比模式不被重置。
- 旧格子选择被清除；取消弹窗时所有状态保持不变。
- 内外屏切换后已确认的日期仍由现有 Saver 保留。
- 模拟器 App 数据不清空，Find N5 不参与本轮安装或验证。

## 非目标

- 不制作自定义滚轮、月份面板或底部弹窗。
- 不把日期选择器用于“记一笔”或流水筛选。
- 不增加日期范围限制、节假日信息或农历。
- 不提交、清理或改写当前工作区的无关成果。
