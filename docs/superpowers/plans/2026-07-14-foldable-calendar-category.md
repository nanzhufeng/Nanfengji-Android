<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 分类顺序、折叠屏连续性与精确消费日历 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 调整饮食二级分类显示顺序，让 Find N5 内外屏切换保留当前画面，并让首页消费日历在内外屏完整显示两位小数。

**Architecture:** `CategoryCatalog` 作为分类显示优先级唯一入口，Repository 只按该规则组织数据库行而不批量改写真实分类。折叠屏通过 Activity 配置连续性保留复杂内存状态，简单壳层状态与日历状态另外使用可保存状态；消费日历把日格金额和汇总金额拆成两个明确格式函数，精度不再依赖屏幕宽度。

**Tech Stack:** Kotlin、Jetpack Compose、Android Activity/Manifest configuration changes、Room 分类仓储、JUnit4、Android instrumented test、Gradle。

## Global Constraints

- 单主代理、一次一事、增量读取、最小验证；不使用子代理。
- 保护当前大量未提交和未跟踪成果；禁止 reset、restore、checkout、clean、stash、删除未知文件或覆盖无关改动。
- 不创建提交，不批量更新真实分类表，不修改任何流水、证据、截图 OCR、平台判断或去重逻辑。
- 只允许 `adb install -r` 覆盖 Find N5；禁止卸载、清数据、`pm clear` 和 `-wipe-data`。
- 日历继续表达支出，不改成净收支；保留七列星期结构，金额固定保留两位小数。
- 内外屏切换保留业务页面与交互状态，但布局仍随新屏幕宽度自适应。
- 底部导航仍是显式重置边界。

---

### Task 1: 饮食二级分类统一显示顺序

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/domain/model/CategoryCatalog.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/repository/CategoryRepositoryImpl.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/domain/model/CategoryCatalogTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/repository/CategoryRepositoryImplTest.kt`

**Interfaces:**
- Produces: `CategoryCatalog.displayOrder(l1: L1Category, name: String, builtIn: Boolean, storedSortOrder: Int): Int`
- Consumes: `ManagedCategoryEntity.name`、`builtIn`、`sortOrder`

- [x] **Step 1: 写默认目录顺序失败测试**

```kotlin
@Test
fun foodOptionsPutDeliveryFirstAndBreakfastAndMealsLast() {
    assertEquals(
        listOf("外卖聚餐", "饮料咖啡", "零食水果", "早餐", "正餐"),
        CategoryCatalog.l2OptionsFor(L1Category.FOOD)
    )
}
```

- [x] **Step 2: 写旧数据库和自定义分类显示顺序失败测试**

先 `ensureSeeded()`，再把五个内置饮食行改回旧 `sortOrder`，添加自定义“夜宵”，断言输出为：

```kotlin
assertEquals(
    listOf("外卖聚餐", "饮料咖啡", "零食水果", "夜宵", "早餐", "正餐"),
    foodOptions
)
```

同时断言交通分类仍按原 `sortOrder`。

- [x] **Step 3: 运行分类测试并确认 RED**

Run:

```text
gradlew.bat :app:testDebugUnitTest \
  --tests "com.nanzhufeng.expensecapture.domain.model.CategoryCatalogTest" \
  --tests "com.nanzhufeng.expensecapture.data.repository.CategoryRepositoryImplTest"
```

Expected: 新增顺序断言失败；现有旧数据库仍以早餐开头。

- [x] **Step 4: 实现目录和显示优先级**

```kotlin
L1Category.FOOD to listOf("外卖聚餐", "饮料咖啡", "零食水果", "早餐", "正餐")

fun displayOrder(
    l1: L1Category,
    name: String,
    builtIn: Boolean,
    storedSortOrder: Int
): Int {
    if (l1 != L1Category.FOOD) return storedSortOrder
    return when (name) {
        "外卖聚餐" -> 0
        "饮料咖啡" -> 100
        "零食水果" -> 200
        "早餐" -> 10_000
        "正餐" -> 20_000
        else -> (if (builtIn) 500 else 1_000) + storedSortOrder.coerceAtLeast(0)
    }
}
```

Repository 统一排序：

```kotlin
.sortedWith(
    compareBy<ManagedCategoryEntity> {
        CategoryCatalog.displayOrder(l1, it.name, it.builtIn, it.sortOrder)
    }.thenBy { it.sortOrder }.thenBy { it.name }
)
```

- [x] **Step 5: 运行分类测试并确认 GREEN**

使用 Step 3 同一命令，Expected: PASS，0 failed。

---

### Task 2: 精确消费日历与参考图信息层级

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarCard.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarFormatTest.kt`

**Interfaces:**
- Produces: `formatCalendarTileAmount(amount: Double): String`
- Produces: `formatCalendarSummaryAmount(amount: Double): String`
- Produces: `calendarTileAmountFontSize(text: String, expandedLayout: Boolean): Int`

- [x] **Step 1: 用精确金额替换旧舍入测试并先确认 RED**

```kotlin
@Test
fun tileAmountsAlwaysKeepTwoDecimalsWithoutCurrencyOrAbbreviation() {
    assertEquals("5.00", formatCalendarTileAmount(5.0))
    assertEquals("34.10", formatCalendarTileAmount(34.1))
    assertEquals("2564.00", formatCalendarTileAmount(2564.0))
    assertEquals("12345.60", formatCalendarTileAmount(12345.6))
}

@Test
fun zeroSpendingLeavesTheTileAmountBlank() {
    assertEquals("", formatCalendarTileAmount(0.0))
}

@Test
fun summaryKeepsCurrencyGroupingAndTwoDecimals() {
    assertEquals("¥4,909.01", formatCalendarSummaryAmount(4909.01))
}
```

Run:

```text
gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.ui.home.SpendingCalendarFormatTest"
```

Expected: FAIL，三个新格式函数尚不存在或旧 `%.0f` 断言不符。

- [x] **Step 2: 实现两个互不混用的格式函数**

```kotlin
internal fun formatCalendarTileAmount(amount: Double): String =
    if (amount == 0.0) "" else String.format(Locale.US, "%.2f", amount)

internal fun formatCalendarSummaryAmount(amount: Double): String =
    String.format(Locale.US, "¥%,.2f", amount)
```

标题和选中摘要只用 `formatCalendarSummaryAmount`；日格金额模式只用 `formatCalendarTileAmount`。百分比仍使用 `%.1f%%`，但 0 支出日返回空字符串。

- [x] **Step 3: 先写外屏字号边界测试**

```kotlin
@Test
fun compactTileShrinksOnlyTheFontNotTheAmount() {
    assertEquals(12, calendarTileAmountFontSize("34.10", expandedLayout = false))
    assertEquals(10, calendarTileAmountFontSize("2564.00", expandedLayout = false))
    assertEquals(8, calendarTileAmountFontSize("12345.60", expandedLayout = false))
    assertEquals(15, calendarTileAmountFontSize("34.10", expandedLayout = true))
}
```

Expected: RED，字号策略函数尚不存在。

- [x] **Step 4: 实现七列自适应排版**

```kotlin
internal fun calendarTileAmountFontSize(text: String, expandedLayout: Boolean): Int = when {
    expandedLayout -> 15
    text.length <= 5 -> 12
    text.length <= 7 -> 10
    else -> 8
}
```

日格继续使用正方形、绿色强度底色和红色支出文字；金额 `maxLines = 1`、`softWrap = false`，日期和金额之间保留参考图式的清晰垂直间距。删除所有依屏幕宽度舍入、万元缩写和允许金额换两行的逻辑。

- [x] **Step 5: 运行日历格式测试并确认 GREEN**

使用 Step 1 同一命令，Expected: PASS，0 failed。

---

### Task 3: 折叠屏配置连续性和可保存页面状态

**Files:**
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarCard.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/ui/FoldableStateContractTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarDataTest.kt`

**Interfaces:**
- Produces: `SpendingCalendarUiState.snapshot(): SpendingCalendarUiSnapshot`
- Produces: `SpendingCalendarUiState.restore(snapshot: SpendingCalendarUiSnapshot): SpendingCalendarUiState`
- Produces: `SpendingCalendarUiStateSaver`

- [x] **Step 1: 写 Manifest 折叠配置契约失败测试**

沿用现有 JVM 测试读取 `src/main/AndroidManifest.xml` 的模式：

```kotlin
@Test
fun mainActivityHandlesFoldDisplayConfigurationWithoutRecreation() {
    val manifest = File("src/main/AndroidManifest.xml").readText()
    val activity = Regex("<activity[\\s\\S]*?android:name=\".MainActivity\"[\\s\\S]*?</activity>")
        .find(manifest)?.value.orEmpty()
    listOf("orientation", "screenSize", "smallestScreenSize", "screenLayout", "density")
        .forEach { flag -> assertTrue("missing $flag", activity.contains(flag)) }
}
```

Run: `gradlew.bat :app:testDebugUnitTest --tests "com.nanzhufeng.expensecapture.ui.FoldableStateContractTest"`

Expected: FAIL，`MainActivity` 没有 `android:configChanges`。

- [x] **Step 2: 声明折叠相关配置变化由 MainActivity 连续处理**

```xml
android:configChanges="orientation|screenSize|smallestScreenSize|screenLayout|density"
```

不加入 `fontScale`、`locale` 等无关配置，避免屏蔽正常资源和无障碍更新。

- [x] **Step 3: 写日历状态快照往返失败测试**

设置 `BAR_CHART / MONTH / PERCENTAGE / 2025-06-11 / selectedItem`，执行 snapshot + restore，逐项断言相等；再调用 `resetToDefaults()`，断言仍回到 `CALENDAR / DAY / AMOUNT / today / null`。

Expected: RED，快照与恢复接口尚不存在。

- [x] **Step 4: 实现日历 Saver**

```kotlin
internal data class SpendingCalendarUiSnapshot(
    val visual: String,
    val granularity: String,
    val displayMode: String,
    val anchorDate: String,
    val selectedLabel: String,
    val selectedStartDate: String,
    val selectedEndDate: String,
    val selectedAmount: Double,
    val selectedPercentage: Double,
    val hasSelection: Boolean
)
```

`snapshot()` 只保存 Bundle 可保存的字符串、数值和布尔值；`restore()` 用 `enumValueOf` / `LocalDate.parse` 恢复。`rememberSpendingCalendarUiState()` 改用 `rememberSaveable(saver = SpendingCalendarUiStateSaver)`。

- [x] **Step 5: 让简单壳层状态可保存**

`MainActivity` 增加 `rememberSaveable` import，并把以下简单状态从 `remember` 改为 `rememberSaveable`：

```text
selectedTab、ledgerDateFilter、categoryManagerOpen、subscriptionManagerOpen
```

`editingExpense`、`reportDetail`、导入结果、备份口令和备份执行对象继续保留普通 `remember`；折叠配置不销毁 Activity，因此这些复杂状态原样保留，不做危险或敏感序列化。

- [x] **Step 6: 运行折叠状态测试并确认 GREEN**

Run:

```text
gradlew.bat :app:testDebugUnitTest \
  --tests "com.nanzhufeng.expensecapture.ui.FoldableStateContractTest" \
  --tests "com.nanzhufeng.expensecapture.ui.home.SpendingCalendarDataTest"
```

Expected: PASS，0 failed。

---

### Task 4: 集成、构建和 Find N5 视觉验收

**Files:**
- Review all files changed by Tasks 1-3
- Create: `docs/superpowers/design-qa/2026-07-14-spending-calendar-design-qa.md`
- Update: this plan's checkboxes and actual results

- [x] **Step 1: 运行全部相关 JVM 测试**

```text
gradlew.bat :app:testDebugUnitTest \
  --tests "com.nanzhufeng.expensecapture.domain.model.CategoryCatalogTest" \
  --tests "com.nanzhufeng.expensecapture.data.repository.CategoryRepositoryImplTest" \
  --tests "com.nanzhufeng.expensecapture.ui.home.SpendingCalendarFormatTest" \
  --tests "com.nanzhufeng.expensecapture.ui.home.SpendingCalendarDataTest" \
  --tests "com.nanzhufeng.expensecapture.ui.FoldableStateContractTest"
```

Expected: BUILD SUCCESSFUL，0 failed。

- [x] **Step 2: 编译 Debug APK 和 Android 测试源码**

Run: `gradlew.bat :app:assembleDebug :app:compileDebugAndroidTestKotlin`

Expected: BUILD SUCCESSFUL。

- [x] **Step 3: 差异与边界审查**

Run: `git diff --check`

并确认：

```text
formatCalendarAmount / %.0f / 万 不再用于日历日格或总计
非 FOOD 分类仍只按原 sortOrder
没有修改 ExpenseEntity、截图裁决、账本 DAO 或真实数据库
Manifest 仅增加折叠相关 configChanges
```

- [x] **Step 4: 覆盖安装 Find N5**

构建产物必须来自当前源码的 ASCII 镜像，记录 SHA-256 后执行：

```text
adb -s 3B157F009E800000 install -r <current-app-debug.apk>
```

禁止卸载和清数据。安装后重新打开 App。

- [x] **Step 5: 真机检查分类与精确日历**

- 打开记一笔或编辑页，确认饮食分类为“外卖聚餐、饮料咖啡、零食水果、早餐、正餐”。
- 首页日历确认 `5.00`、`67.03`、`2564.00` 等保持两位小数，0 支出日不显示金额。
- 分别截取当前内屏和外屏日历；与用户参考图并排检查日期/金额层级、无裁切、无重叠。

- [x] **Step 6: 真机内外屏状态连续性**

由南烛枫在流水、设置或编辑页停留并输入未保存内容，然后切换一次内外屏。验收：仍是同一页面、输入未丢、筛选和日历状态未重置、布局已适配新宽度。

- [x] **Step 7: 写设计 QA 与实际结果**

`design-qa` 文档必须记录参考图、内屏截图、外屏截图、金额精度、七列布局、分类顺序和折叠状态；P0/P1/P2 为 0 才写 `final result: passed`。若真机无法完成内外屏切换证据，则写 `final result: blocked`，不得把编译或单测当真机通过。

#### 当前执行状态（2026-07-14）

- Step 1-3 已完成：5 组相关 JVM 测试已使用 `--rerun-tasks` 强制执行，26 个 Gradle 任务实际运行并 `BUILD SUCCESSFUL`；测试报告合计 48 tests、0 failures、0 errors、0 skipped。Debug APK 与 Android 测试源码编译成功；关键源码和 ASCII 构建镜像 SHA-256 一致，差异审查无空白错误。
- 真机验收 APK：SHA-256 `3A92556504CD9E73FE9B60CE3A1DAC5A813297B997F73A49FE229BD6B299B12D`；设备 `base.apk` 只读回拉哈希一致，并保存为 `C:\nfg-ecs-ledger-remark-20260714\app\build\outputs\apk\debug\app-device-verified-3A925565.apk`。
- Step 4-7 已完成：Find N5 恢复连接后已使用 `adb install -r` 覆盖安装；外屏 `1140×2616` 和内屏 `2248×2480` 均取得新版截图。饮食分类、精确两位小数、零支出留空和七列布局通过真机检查。
- 折叠连续性已双向验证：外屏“记一笔”未保存备注切到内屏后页面和文本保留；内屏“2026 年 6 月 + 百分比模式”切回外屏后月份和模式保留，ActivityRecord 始终为 `198147558`。验收后日历恢复“2026 年 7 月 + 金额模式”。
- App 私有数据库、WAL 和 SHM 对临时文本 `FOLD` 的只读搜索结果均为 0，测试备注没有落盘。
- 参考图与两个实现视口已放在同一次比较输入中，根目录 `design-qa.md` 为 `final result: passed`，没有 P0/P1/P2。
- 完成前强制重跑测试后，普通 `app-debug.apk` 被重新打包为 SHA-256 `61F4426AD6F4142CD6939215F5048DCE59DF36EFFEFB65D6D517E2DE2CADECB5`，5 个 DEX 二进制与已验收包不同。该包仅编译通过、未安装；未用它覆盖真机验收包，也未把两者验证等级混用。
