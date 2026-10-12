<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 模态浮层统一白底 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 将 Compose 与 Android 原生日期选择器、确认弹窗和底部浮层的内容容器统一为纯白色。

**Architecture:** 在 `SuishoujiColors` 定义唯一的 `ModalSurface` 令牌。Compose 弹窗和底部浮层显式使用它；Android 原生日期选择器由单一 `showWhiteDatePicker` 入口和 XML 样式覆盖，避免各页面散落主题或暖灰容器色。

**Tech Stack:** Kotlin、Jetpack Compose Material 3、Android XML styles、JUnit 4、Gradle Android。

## Global Constraints

- 仅改模态内容容器为 `#FFFFFFFF`，不改页面背景、普通卡片、页内浅色分组、遮罩、文字、按钮强调色或业务逻辑。
- 覆盖 `DatePickerDialog`、`AlertDialog`、`ModalBottomSheet` 和 Android 原生 `DatePickerDialog`。
- 按 TDD：先写失败测试并观察失败，再写最小实现；仅向 `emulator-5554` 执行 `adb install -r`。
- 不创建 worktree、不提交、不清理、不回退或覆盖受保护工作区中的无关成果。

---

### Task 1: 为统一模态颜色建立失败契约测试

**Files:**
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/ui/ModalSurfaceContractTest.kt`

**Interfaces:**
- Consumes: `SuishoujiColors.ModalSurface` 与各模态组件源文件。
- Produces: 对白底令牌、Compose 模态接线和原生日期窗统一入口的回归约束。

- [x] **Step 1: 写失败测试**

```kotlin
@Test
fun modalSurfaceTokenIsPureWhite() {
    assertEquals(Color.White, SuishoujiColors.ModalSurface)
}

@Test
fun composeAndNativeModalEntrypointsUseTheSingleWhiteSurface() {
    assertTrue(source("ui/home/SpendingCalendarCard.kt").contains("DatePickerDefaults.colors(containerColor = SuishoujiColors.ModalSurface)"))
    assertTrue(source("ui/capture/ExpenseEditBottomSheet.kt").contains("containerColor = SuishoujiColors.ModalSurface"))
    assertTrue(source("ui/common/AppDatePickerDialog.kt").contains("R.style.Theme_ExpenseCaptureSystem_WhiteDatePicker"))
}
```

测试还要覆盖分析、记一笔、编辑、设置和订阅的原生日期入口均调用 `showWhiteDatePicker`。

- [x] **Step 2: 运行失败测试**

Run: `gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.ui.ModalSurfaceContractTest"`

Expected: FAIL，原因是 `ModalSurface`、原生日期选择器统一入口与 Compose 白底接线尚不存在。

### Task 2: 实现单一白底令牌和 Compose 模态接线

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/SuishoujiStyle.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarCard.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditBottomSheet.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/analytics/AnalyticsScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/CategoryManagerScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SubscriptionPlansScreen.kt`

**Interfaces:**
- Consumes: `SuishoujiColors.ModalSurface: Color`。
- Produces: 所有 Compose `DatePickerDialog`、`AlertDialog`、`ModalBottomSheet` 的白色 `containerColor`。

- [x] **Step 1: 添加颜色令牌**

```kotlin
object SuishoujiColors {
    val ModalSurface = Color.White
}
```

- [x] **Step 2: 接入 Compose 模态容器**

```kotlin
DatePickerDialog(
    onDismissRequest = { showDatePicker = false },
    colors = DatePickerDefaults.colors(containerColor = SuishoujiColors.ModalSurface),
    confirmButton = {
        TextButton(enabled = datePickerState.selectedDateMillis != null, onClick = {
            datePickerState.selectedDateMillis?.let { millis ->
                state.selectDate(datePickerUtcMillisToLocalDate(millis))
            }
            showDatePicker = false
        }) { Text("确定") }
    },
    dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("取消") } }
) { DatePicker(state = datePickerState) }

AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = SuishoujiColors.ModalSurface,
    title = { Text(request.title) },
    text = { NativeFormTextField(label = "分类名称", value = text, onValueChange = { text = it }) },
    confirmButton = { TextButton(onClick = { onDone(text) }) { Text("保存") } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
)

ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = SuishoujiColors.ModalSurface
)
```

删除仅用于旧暖灰/功能色浮层背景的 `sheetBackgroundTint` 私有函数；保留页面内 option 的强调色。

- [x] **Step 3: 记录原子补丁执行方式**

Compose 容器和原生日期入口在同一最小补丁中完成；未单独制造中间失败状态。此前已观察到令牌缺失导致的红灯，随后在完整补丁后运行同一契约测试并通过。

### Task 3: 统一 Android 原生日期选择器

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/AppDatePickerDialog.kt`
- Modify: `app/src/main/res/values/themes.xml`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/analytics/AnalyticsScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SubscriptionPlansScreen.kt`

**Interfaces:**
- Consumes: `showWhiteDatePicker(context, initialDate, onDateSelected)`。
- Produces: 所有原生日期选择入口共用的白色对话框样式。

- [x] **Step 1: 添加统一入口和 XML 样式**

```kotlin
fun showWhiteDatePicker(
    context: Context,
    initialDate: LocalDate,
    onDateSelected: (year: Int, month: Int, day: Int) -> Unit
) {
    DatePickerDialog(
        context,
        R.style.Theme_ExpenseCaptureSystem_WhiteDatePicker,
        { _, year, month, day -> onDateSelected(year, month, day) },
        initialDate.year,
        initialDate.monthValue - 1,
        initialDate.dayOfMonth
    ).show()
}
```

```xml
<style name="Theme.ExpenseCaptureSystem.WhiteDatePicker" parent="android:style/Theme.Material.Light.Dialog.Alert">
    <item name="android:colorBackground">#FFFFFFFF</item>
    <item name="android:windowBackground">#FFFFFFFF</item>
</style>
```

- [x] **Step 2: 替换五处原生日期窗调用**

分别替换：

```kotlin
showWhiteDatePicker(context, date) { year, month, dayOfMonth ->
    onValueChange(LocalDate.of(year, month + 1, dayOfMonth).format(formatter))
}
```

该形式用于 `AnalyticsScreen.kt` 和 `CapturePanelScreen.kt`。`ExpenseEditScreen.kt` 的回调为：

```kotlin
showWhiteDatePicker(context, selected) { year, month, day ->
    onValueChange(LedgerEditDateTime.withDatePreservingTime(value, LocalDate.of(year, month + 1, day)))
}
```

`SubscriptionPlansScreen.kt` 将 `startDate` 传入，并在回调中继续写入 `startDateEpochDay`。`SettingsScreen.kt` 外层选择起始日期，内层以该 `start` 再调用一次 `showWhiteDatePicker`，原有 `!end.isBefore(start)` 判断保持不变。

- [x] **Step 3: 运行契约测试确认通过**

Run: `gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.ui.ModalSurfaceContractTest"`

Expected: PASS。

### Task 4: 最小构建、模拟器验收与交接

**Files:**
- Modify: `docs/CURRENT_HANDOFF.md`
- Modify: `docs/next-codex-prompt.md`

**Interfaces:**
- Consumes: Task 2/3 的白底 APK。
- Produces: 明确的模拟器验证边界和下一轮交接。

- [x] **Step 1: 运行相关回归与构建**

Run: `gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.ui.ModalSurfaceContractTest" --tests "com.nanzhufeng.expensecapture.ui.home.SpendingCalendarDataTest" --tests "com.nanzhufeng.expensecapture.ui.FoldableStateContractTest" :app:assembleDebug :app:compileDebugAndroidTestKotlin`

Expected: BUILD SUCCESSFUL。

- [x] **Step 2: 覆盖安装与视觉核验**

Run: `adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk`

Expected: `Success`。模拟器核验日期选择器、一个确认对话框、一个底部浮层和一个原生日期窗内容面均为白色；不触碰 Find N5。

- [x] **Step 3: 更新交接文档**

记录统一范围、已验证组件、构建与模拟器边界；不把模拟器结论写成 Find N5 真机验证。
