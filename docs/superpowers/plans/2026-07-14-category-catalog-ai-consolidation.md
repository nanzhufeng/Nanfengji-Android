<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 分类目录 AI 整合与截图误判修复 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 将“AI 工具会员”统一为“AI”，消除其在目录、解析和历史数据中的遗留，并阻止截图 OCR 噪声把餐饮错误归为 AI 会员。

**Architecture:** `CategoryCatalog` 是唯一的有效二级分类目录；分类器只能返回目录中的组合。数据库升级把历史 `expenses`、`subscription_plans` 与 `managed_categories` 的旧名称迁移为 `AI`，而运行时兼容归一化保证旧备份或旧导入不会重新显示遗留名称。截图分类仅将明确的 AI 服务商或中文语义作为 AI 证据，不再把孤立的 ASCII `AI` OCR 片段当作会员信号。

**Tech Stack:** Kotlin、Room、JUnit4、AndroidX Room migration、Compose 现有分类选择器。

## Global Constraints

- 工作区受保护且已有脏改动；只修改本计划列出的文件，不清理、重置、覆盖或暂存其他改动。
- 不卸载应用、不清空应用数据；设备安装只允许 `adb install -r`。
- 历史账目金额、时间、商家、证据和去重键不变；本次只将二级分类文字 `AI 工具会员` 改为 `AI`。
- `AI` 是 `会员订阅` 下的有效二级分类；`其他会员` 保持不变。
- `数字平台会员` 是已退役的历史别名，继续映射为 `其他会员`，不重新加入目录。
- 每一项生产代码改动前，先写并运行对应失败测试；只在测试红灯原因符合预期后实施最小修复。
- 验证边界为 JVM 分类测试、迁移测试、编译，以及保留数据的真实设备覆盖安装后截图回查。

---

## 已核对的分类盘点

- 当前目录和设备 `managed_categories` 都有 51 个内置二级分类、没有自定义二级分类。
- 唯一仍在当前目录、快捷项、分类器、图片文本候选白名单中共同出现的过时名称是 `AI 工具会员`。
- `数字平台会员` 仅存在于 v6→v7 历史迁移中，已被映射至 `其他会员`；它不应回到目录或解析输出中。
- 现有类别如 `数字内容`、`学习工具` 是当前目录的有效项目，即便分类器尚无自动命中词，也不是本次要删除的遗留分类。

## 文件结构与职责

- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/domain/model/CategoryCatalog.kt`
  - 唯一目录、旧名称别名归一化、AI 与餐饮分类边界。
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt`
  - 数据库升至 v17，并迁移历史账目、订阅计划和管理分类表。
- 修改：`app/src/main/java/com/nanzhufeng/expensecapture/data/parser/ImageTextExpenseParser.kt`
  - 图片文本候选二级分类白名单改用 `AI`。
- 修改：`app/src/test/java/com/nanzhufeng/expensecapture/domain/model/CategoryCatalogTest.kt`
  - 目录、历史兼容、真实 AI 与 OCR 噪声餐饮回归测试。
- 修改：`app/src/test/java/com/nanzhufeng/expensecapture/data/db/EvidenceAssetEntityTest.kt`
  - v17 迁移注册与 SQL 合约测试。
- 创建：`app/src/androidTest/java/com/nanzhufeng/expensecapture/data/db/CategoryCatalogMigrationInstrumentedTest.kt`
  - 在临时 SQLite 数据库上验证 v16→v17 的三类历史记录实际被迁移。
- 修改：`docs/CURRENT_HANDOFF.md`
  - 仅在实现与验证结束后记录本次事实、测试结果和真实设备状态。

### Task 1: 锁定目录与分类器行为

**Files:**
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/domain/model/CategoryCatalogTest.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/domain/model/CategoryCatalog.kt:29-136`

**Interfaces:**
- Consumes: `CategoryCatalog.l2OptionsFor(l1)`, `CategoryCatalog.normalizeStoredChoice(l1, l2)`, `CategoryClassifier.classifyExpense(...)`。
- Produces: 所有运行时调用可使用的目录值 `AI`；旧值 `AI 工具会员` 归一化为 `AI`；餐饮商户面对 OCR `Ai-!` 仍返回 `FOOD / 外卖聚餐`。

- [ ] **Step 1: 写入失败测试**

```kotlin
@Test
fun `membership catalog exposes AI but not legacy AI tools name`() {
    val options = CategoryCatalog.l2OptionsFor(L1Category.MEMBERSHIP)

    assertTrue(options.contains("AI"))
    assertFalse(options.contains("AI 工具会员"))
}

@Test
fun `legacy AI tools membership normalizes to AI`() {
    assertEquals(
        CategoryChoice(L1Category.MEMBERSHIP, "AI"),
        CategoryCatalog.normalizeStoredChoice(L1Category.MEMBERSHIP, "AI 工具会员")
    )
}

@Test
fun `Meituan restaurant ignores isolated AI OCR noise`() {
    val result = CategoryClassifier.classifyExpense(
        merchant = "南枫记·示例餐厅(星河中心店)",
        note = "订单已完成 商品费用 合计¥24.8 Ai-!",
        sourceType = SourceType.MEITUAN_MONTHLY_PAY
    )

    assertEquals(CategoryChoice(L1Category.FOOD, "外卖聚餐"), result)
}

@Test
fun `explicit AI provider uses AI membership`() {
    val result = CategoryClassifier.classifyExpense(merchant = "ChatGPT Plus")

    assertEquals(CategoryChoice(L1Category.MEMBERSHIP, "AI"), result)
}
```

- [ ] **Step 2: 运行失败测试，确认红灯原因**

Run: `./gradlew :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.domain.model.CategoryCatalogTest`

Expected: `AI` 目录与别名断言失败；`Ai-!` 餐饮样本被当前裸 `AI` 正则误判为 `AI 工具会员`。

- [ ] **Step 3: 实施最小目录与解析修复**

```kotlin
private val legacyL2Aliases = mapOf(
    L1Category.MEMBERSHIP to mapOf(
        "AI 工具会员" to "AI",
        "数字平台会员" to "其他会员"
    )
)

fun normalizeStoredChoice(l1: L1Category, l2: String): CategoryChoice {
    val canonicalL2 = legacyL2Aliases[l1]?.get(l2) ?: l2
    val allowedL2 = if (l1 == L1Category.INCOME) incomeGroups.values.flatten() else l2OptionsFor(l1)
    return CategoryChoice(l1, canonicalL2.takeIf { it in allowedL2 } ?: defaultL2(l1))
}
```

将会员目录改为 `listOf("AI", "其他会员")`，所有 AI 快捷项的 `l2` 改为 `AI`。删除 `Regex("""(?i)(^|[^a-z])ai([^a-z]|$)""")` 条件；保留 `chatgpt`、`claude`、`openai`、`midjourney`、`runway` 与 `人工智能` 的明确服务语义，并返回 `CategoryChoice(L1Category.MEMBERSHIP, "AI")`。`effectiveExpenseCategory` 对已有 `storedL1/storedL2` 返回前必须调用 `normalizeStoredChoice`，避免旧导入或旧备份重新显示遗留名。

- [ ] **Step 4: 运行分类测试，确认绿灯**

Run: `./gradlew :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.domain.model.CategoryCatalogTest`

Expected: 通过；福来魏样本为 `FOOD / 外卖聚餐`，明确 ChatGPT 为 `MEMBERSHIP / AI`。

### Task 2: 迁移设备历史数据并收紧文本候选目录

**Files:**
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/db/EvidenceAssetEntityTest.kt`
- Create: `app/src/androidTest/java/com/nanzhufeng/expensecapture/data/db/CategoryCatalogMigrationInstrumentedTest.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt:9-22,428-451`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/parser/ImageTextExpenseParser.kt:1994`

**Interfaces:**
- Consumes: Room `Migration(16, 17)` 和三张包含 `l2Category`/`name` 的表。
- Produces: 升级后账目、订阅计划、分类管理表均无 `AI 工具会员`；图片文本候选不接受该旧名称。

- [ ] **Step 1: 写入失败迁移测试**

```kotlin
@Test
fun `database v17 migration renames legacy AI membership everywhere`() {
    assertEquals(17, AppDatabase.MIGRATIONS.last().endVersion)
    assertEquals(16, AppDatabase.MIGRATION_16_17.startVersion)
    assertEquals(17, AppDatabase.MIGRATION_16_17.endVersion)
}
```

在新的 Android 仪器测试中创建仅含 `expenses`、`subscription_plans`、`managed_categories` 的临时 SQLite 表；分别插入 `AI 工具会员`，执行 `MIGRATION_16_17.migrate(database)`，并断言三张表均返回 `AI`、金额与其它字段未变。

- [ ] **Step 2: 运行迁移测试，确认红灯原因**

Run: `./gradlew :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.data.db.EvidenceAssetEntityTest`

Expected: 因 v17 与 `MIGRATION_16_17` 尚不存在而失败。

- [ ] **Step 3: 实施 v16→v17 最小迁移**

```kotlin
val MIGRATION_16_17 = object : Migration(16, 17) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("UPDATE expenses SET l2Category = 'AI' WHERE l1Category = 'MEMBERSHIP' AND l2Category = 'AI 工具会员'")
        db.execSQL("UPDATE subscription_plans SET l2Category = 'AI' WHERE l1Category = 'MEMBERSHIP' AND l2Category = 'AI 工具会员'")
        db.execSQL("UPDATE managed_categories SET name = 'AI' WHERE l1Category = 'MEMBERSHIP' AND name = 'AI 工具会员'")
    }
}
```

把 `@Database(version = 16)` 改为 `17`，将该迁移追加至 `MIGRATIONS`。图片解析器的已知二级分类列表把 `AI 工具会员` 替换为 `AI`。不得删除 `数字平台会员` 的旧迁移，因为旧版本数据库仍可能需要它。

- [ ] **Step 4: 运行 JVM 迁移合约测试与仪器迁移测试**

Run: `./gradlew :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.data.db.EvidenceAssetEntityTest`

Expected: PASS，且 SQL 合约包含三处 `AI 工具会员 → AI` 更新。

Run: `./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.nanzhufeng.expensecapture.data.db.CategoryCatalogMigrationInstrumentedTest`

Expected: PASS，三张临时表的旧名称都迁移为 `AI`，账目金额保持原值。

### Task 3: 端到端回归与安全交接

**Files:**
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinatorTest.kt:906-934`
- Modify: `docs/CURRENT_HANDOFF.md`

**Interfaces:**
- Consumes: 截图协调器的福来魏多笔订单样本。
- Produces: 真实截图形态在完整截图链路中稳定写入 `外卖聚餐`；交接文档明确迁移状态与设备验证边界。

- [ ] **Step 1: 为真实截图样本写入失败断言**

```kotlin
assertEquals(L1Category.FOOD, store.savedEvents.first().l1Category)
assertEquals("外卖聚餐", store.savedEvents.first().l2Category)
```

在同一 `recognizedCandidates` 中加入实际的低可信片段 `Ai-!`，确保测试覆盖本次根因，而不是只覆盖干净 OCR。

- [ ] **Step 2: 运行截图协调器测试，确认红灯原因**

Run: `./gradlew :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinatorTest`

Expected: 在 Task 1 修复前，福来魏首笔会得到会员分类；修复后应通过。

- [ ] **Step 3: 运行最小完整验证**

Run: `./gradlew :app:testDebugUnitTest --tests com.nanzhufeng.expensecapture.domain.model.CategoryCatalogTest --tests com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinatorTest --tests com.nanzhufeng.expensecapture.data.db.EvidenceAssetEntityTest`

Expected: PASS。

Run: `./gradlew :app:assembleDebug`

Expected: BUILD SUCCESSFUL。

随后以 `adb install -r` 覆盖安装到现有设备，打开分类管理与旧流水，确认：

- “会员订阅”仅显示 `AI`、`其他会员`；
- 无 `AI 工具会员` 或 `数字平台会员`；
- 原有金额、时间、商家与证据未变化；
- 福来魏账目显示为 `餐饮 / 外卖聚餐`。

- [ ] **Step 4: 更新动态交接**

在 `docs/CURRENT_HANDOFF.md` 记录：目录盘点结论、v17 迁移覆盖的表、已跑测试、真实设备验证结果和仍未验证的边界。不要把编译或 JVM 测试写成真实设备验证。

## 自检

- 目录、快捷项、分类器、图片解析白名单、数据库迁移、订阅计划、旧备份兼容均有对应任务。
- 不删除有效目录；只处理当前遗留 `AI 工具会员` 与已存在的 `数字平台会员` 历史别名。
- 所有生产改动均有先失败、再最小实现、后通过的测试步骤。
- 不包含工作区清理、卸载、清空数据或无关重构。

