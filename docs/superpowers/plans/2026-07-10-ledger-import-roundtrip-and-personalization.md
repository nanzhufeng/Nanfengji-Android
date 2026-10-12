<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# CSV/XLSX 导入导出与分类个人化实施计划

> For agentic workers: use superpowers:subagent-driven-development or superpowers:executing-plans task by task. Steps use checkbox syntax for tracking.

Goal: 修复 CSV/XLSX 可回导闭环，保留外部账本证据，并把历史随手记分类安全映射到当前 App 分类目录。

Architecture: 导入器按表头路由到 App 可回导格式、旧随手记格式或简易格式。旧随手记格式仅通过显式别名映射和当前 CategoryCatalog 产出类别；同一标准商户连续两次一致人工修正后，对后续通知和图片解析作为最高优先级规则。账目实体保存原始币种、账户和导入证据，CSV/XLSX 使用同一版本化字段集。

Tech Stack: Kotlin、Room 2.6.1、Jetpack Compose、Android instrumentation、JDK ZIP/XML APIs。

## Global Constraints

- 当前 CategoryCatalog L1/L2 是唯一分类标准，旧随手记分类不能在 UI 中出现。
- 具体商品或服务词优先；金额、支付方式、地区和单字宽词不能决定 L1。
- 原始账本目录只读，不复制到仓库，不写入、删除或覆盖其中的任何文件。
- Room 迁移只能增列并保留已有数据；不得卸载、清空或重置设备 App 数据。
- 设备验证使用 emulator-5554 的直接 instrumentation；完成后覆盖安装并重新打开 App。
- JVM 单元测试当前有类加载初始化问题，导入导出回归以目标 instrumentation 测试为主，编译任务作为基础门槛。

---

### Task 1: 为账目增加可回导的原始字段

Files:
- Modify: app/src/main/java/com/nanzhufeng/expensecapture/data/db/ExpenseEntity.kt
- Modify: app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt
- Modify: app/src/main/java/com/nanzhufeng/expensecapture/domain/finance/Money.kt
- Modify: app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt
- Test: app/src/androidTest/java/com/nanzhufeng/expensecapture/data/db/ExpenseDatabaseMigrationInstrumentedTest.kt

Interfaces:
- Produces ExpenseEntity.currencyCode: String, accountName: String, importEvidence: String.
- Produces AppDatabase.MIGRATION_7_8, which initializes old rows as CNY, HKD or USD by Region.

- [ ] Step 1: Write the failing migration test

    @Test
    fun migrationFrom7AddsPortableLedgerFieldsWithoutDroppingRows() {
        val migrated = openVersion7DatabaseWithOneExpense(region = Region.HK)
        val row = migrated.expenseDao().findByDedupGroupId("legacy-row")

        assertEquals("HKD", row?.currencyCode)
        assertEquals("", row?.accountName)
        assertEquals("", row?.importEvidence)
    }

- [ ] Step 2: Run it and confirm RED

    adb shell am instrument -w -r -e class 'com.nanzhufeng.expensecapture.data.db.ExpenseDatabaseMigrationInstrumentedTest#migrationFrom7AddsPortableLedgerFieldsWithoutDroppingRows' com.nanzhufeng.expensecapture.test/androidx.test.runner.AndroidJUnitRunner

Expected: migration fails because MIGRATION_7_8 or the new fields are missing.

- [ ] Step 3: Implement the smallest migration

    data class ExpenseEntity(
        @PrimaryKey(autoGenerate = true) val id: Long = 0,
        val amount: Double,
        val refundAmount: Double = 0.0,
        val refundNote: String = "",
        val refundUpdatedAt: Long? = null,
        val merchant: String,
        val normalizedMerchant: String,
        val rawText: String,
        val l1Category: L1Category,
        val l2Category: String = "",
        val region: Region,
        val currencyCode: String = Money.currencyCode(region),
        val accountName: String = "",
        val importEvidence: String = "",
        val timestamp: Long,
        val source: SourceType,
        val confidence: Double,
        val userCorrected: Boolean = false,
        val eventType: EventType,
        val includedInSpending: Boolean,
        val dedupGroupId: String,
        val createdAt: Long = System.currentTimeMillis(),
        val updatedAt: Long = System.currentTimeMillis()
    )

    val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE expenses ADD COLUMN currencyCode TEXT NOT NULL DEFAULT 'CNY'")
            db.execSQL("ALTER TABLE expenses ADD COLUMN accountName TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE expenses ADD COLUMN importEvidence TEXT NOT NULL DEFAULT ''")
            db.execSQL("UPDATE expenses SET currencyCode = CASE region WHEN 'HK' THEN 'HKD' WHEN 'US' THEN 'USD' ELSE 'CNY' END")
        }
    }

Add Money.currencyCode(region), change Room to version 8, and register MIGRATION_7_8.

- [ ] Step 4: Re-run the migration test

Expected: OK (1 test); the original row survives with expected defaults.

- [ ] Step 5: Commit

    git add app/src/main/java/com/nanzhufeng/expensecapture/data/db/ExpenseEntity.kt app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt app/src/main/java/com/nanzhufeng/expensecapture/domain/finance/Money.kt app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt app/src/androidTest/java/com/nanzhufeng/expensecapture/data/db/ExpenseDatabaseMigrationInstrumentedTest.kt
    git commit -m "feat: preserve portable ledger source fields"

### Task 2: 定义 App 自有的 CSV/XLSX 可回导格式

Files:
- Create: app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/PortableLedgerFormat.kt
- Modify: app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/CsvExporter.kt
- Modify: app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/XlsxExporter.kt
- Test: app/src/androidTest/java/com/nanzhufeng/expensecapture/data/importexport/PortableLedgerFormatInstrumentedTest.kt

Interfaces:
- Produces PortableLedgerFormat.schemaVersion = "1" and shared ordered headers.
- Produces PortableLedgerFormat.row(expense: ExpenseEntity): List<String>.
- Produces UTF-8 BOM CSV and XLSX rows with identical logical fields.

- [ ] Step 1: Write the failing exporter test

    @Test
    fun exportersWriteTheSamePortableLedgerFields() {
        val expense = fixture(
            currencyCode = "USD",
            accountName = "Wise",
            importEvidence = "账本.xlsx / 支出 / 第 23 行"
        )

        assertTrue(CsvExporter.export(listOf(expense)).startsWith("\uFEFFschemaVersion,timestamp"))
        val xml = readZipEntry(XlsxExporter.export(listOf(expense)), "xl/worksheets/sheet1.xml")
        assertTrue(xml.contains("schemaVersion"))
        assertTrue(xml.contains("账本.xlsx / 支出 / 第 23 行"))
    }

- [ ] Step 2: Run it and confirm RED

    adb shell am instrument -w -r -e class 'com.nanzhufeng.expensecapture.data.importexport.PortableLedgerFormatInstrumentedTest#exportersWriteTheSamePortableLedgerFields' com.nanzhufeng.expensecapture.test/androidx.test.runner.AndroidJUnitRunner

Expected: old exports lack BOM, schemaVersion, or source fields.

- [ ] Step 3: Implement the shared schema

    object PortableLedgerFormat {
        const val schemaVersion = "1"
        val headers = listOf(
            "schemaVersion", "timestamp", "amount", "refundAmount", "netAmount",
            "currencyCode", "accountName", "merchant", "normalizedMerchant", "rawText",
            "l1Category", "l2Category", "region", "source", "eventType",
            "includedInSpending", "refundNote", "userCorrected", "importEvidence"
        )
    }

Make both exporters consume this object. CSV prepends the UTF-8 BOM. XLSX keeps valid inline strings because Task 3 makes them readable.

- [ ] Step 4: Re-run the exporter test

Expected: OK (1 test).

- [ ] Step 5: Commit

    git add app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/PortableLedgerFormat.kt app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/CsvExporter.kt app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/XlsxExporter.kt app/src/androidTest/java/com/nanzhufeng/expensecapture/data/importexport/PortableLedgerFormatInstrumentedTest.kt
    git commit -m "feat: add portable ledger export format"

### Task 3: 让 CSV/XLSX 同时兼容自有格式与原始随手记格式

Files:
- Modify: app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/CsvImporter.kt
- Modify: app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/XlsxImporter.kt
- Modify: app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt
- Test: app/src/androidTest/java/com/nanzhufeng/expensecapture/data/importexport/PortableLedgerRoundTripInstrumentedTest.kt

Interfaces:
- Consumes PortableLedgerFormat.headers and an optional external display name.
- Produces CsvImporter.parse(csv, sourceName) and XlsxImporter.parse(bytes, sourceName).
- Produces ExpenseEntity with currencyCode, accountName, and importEvidence.

- [ ] Step 1: Write failing round-trip tests

    @Test
    fun csvRoundTripPreservesPortableLedgerFieldsIncludingQuotedNewlines() {
        val original = fixture(rawText = "第一行\n第二行", currencyCode = "HKD", accountName = "港卡")
        val restored = CsvImporter.parse(CsvExporter.export(listOf(original)), "备份.csv").single()

        assertEquals(original.amount, restored.amount, 0.001)
        assertEquals(original.l1Category, restored.l1Category)
        assertEquals(original.currencyCode, restored.currencyCode)
        assertEquals(original.accountName, restored.accountName)
        assertEquals(original.rawText, restored.rawText)
    }

    @Test
    fun xlsxRoundTripReadsInlineStringsAndPreservesPortableLedgerFields() {
        val original = fixture(importEvidence = "旧账本.xlsx / 支出 / 第 17 行")
        val restored = XlsxImporter.parse(XlsxExporter.export(listOf(original)), "备份.xlsx").single()

        assertEquals(original.importEvidence, restored.importEvidence)
        assertEquals(original.eventType, restored.eventType)
        assertEquals(original.refundAmount, restored.refundAmount, 0.001)
    }

- [ ] Step 2: Run tests and confirm RED

    adb shell am instrument -w -r -e class 'com.nanzhufeng.expensecapture.data.importexport.PortableLedgerRoundTripInstrumentedTest' com.nanzhufeng.expensecapture.test/androidx.test.runner.AndroidJUnitRunner

Expected: CSV has routing or newline loss; XLSX is empty or loses inline strings.

- [ ] Step 3: Implement routing and evidence

    fun parse(csv: String, sourceName: String = "CSV 导入"): List<ExpenseEntity> {
        val records = parseCsvRecords(csv)
        val header = records.firstOrNull().orEmpty().map(::normalizeHeader)
        return when {
            header.contains("schemaVersion") -> parsePortableRows(records.drop(1), header)
            header.contains("交易类型") && header.contains("日期") -> parseSuishoujiRows(records.drop(1), header, sourceName)
            else -> parseSimpleRows(records.drop(1), sourceName)
        }
    }

parseCsvRecords must retain quoted commas, escaped quotes, and quoted line breaks. In XlsxImporter.readCellValue add:

    "inlineStr" -> cell.getElementsByTagNameNS("*", "t").asElements().joinToString("") { it.textContent }

Parse workbook.xml plus workbook.xml.rels so evidence uses the visible worksheet name. Original 随手记 rows receive currencyCode from 账户币种, accountName from 账户1, and evidence in the form sourceName / sheetName / 第 rowNumber 行. MainActivity obtains a URI display name and passes it to importers.

- [ ] Step 4: Re-run round trips and format regression

    adb shell am instrument -w -r -e class 'com.nanzhufeng.expensecapture.data.importexport.PortableLedgerRoundTripInstrumentedTest,com.nanzhufeng.expensecapture.data.importexport.XlsxImporterTest,com.nanzhufeng.expensecapture.data.importexport.CsvImporterTest' com.nanzhufeng.expensecapture.test/androidx.test.runner.AndroidJUnitRunner

Expected: OK; self exports, old 随手记 files, and simple CSV retain their intended semantics.

- [ ] Step 5: Commit

    git add app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/CsvImporter.kt app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/XlsxImporter.kt app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt app/src/androidTest/java/com/nanzhufeng/expensecapture/data/importexport/PortableLedgerRoundTripInstrumentedTest.kt
    git commit -m "fix: make ledger exports round trip safely"

### Task 4: 将历史随手记分类兼容到当前目录

Files:
- Create: app/src/main/java/com/nanzhufeng/expensecapture/domain/model/LegacySuishoujiCategoryMapper.kt
- Modify: app/src/main/java/com/nanzhufeng/expensecapture/domain/model/CategoryCatalog.kt
- Modify: app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/CsvImporter.kt
- Modify: app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/XlsxImporter.kt
- Test: app/src/androidTest/java/com/nanzhufeng/expensecapture/domain/model/LegacySuishoujiCategoryMapperInstrumentedTest.kt

Interfaces:
- Produces LegacySuishoujiCategoryMapper.map(primary: String, secondary: String): CategoryChoice?.
- Consumes old L1/L2 only and never returns a category outside CategoryCatalog.

- [ ] Step 1: Write failing mapping and priority tests

    @Test
    fun legacyMealAliasesResolveToCurrentFoodMeal() {
        assertEquals(
            CategoryChoice(L1Category.FOOD, "正餐"),
            LegacySuishoujiCategoryMapper.map("食品酒水", "早午晚餐")
        )
    }

    @Test
    fun broadSingleCharactersDoNotOverrideSpecificProductEvidence() {
        val category = CategoryClassifier.classifyExpense(
            primaryCategory = "衣",
            merchant = "苹果 40W 电源适配器"
        )
        assertEquals(CategoryChoice(L1Category.SHOPPING, "数码硬件"), category)
    }

    @Test
    fun paymentAndRegionTermsDoNotDecideLifeCategory() {
        assertEquals(
            L1Category.OTHER_ABNORMAL,
            CategoryClassifier.classifyExpense(merchant = "Wise 美区账号").l1
        )
    }

- [ ] Step 2: Run tests and confirm RED

    adb shell am instrument -w -r -e class 'com.nanzhufeng.expensecapture.domain.model.LegacySuishoujiCategoryMapperInstrumentedTest' com.nanzhufeng.expensecapture.test/androidx.test.runner.AndroidJUnitRunner

Expected: legacy alias mapping fails because the mapper does not exist.

- [ ] Step 3: Implement explicit compatibility mappings

    object LegacySuishoujiCategoryMapper {
        fun map(primary: String, secondary: String): CategoryChoice? = when (normalize(primary) to normalize(secondary)) {
            "食品酒水" to "早午晚餐",
            "食" to "中餐",
            "食品" to "早中晚餐" -> CategoryChoice(L1Category.FOOD, "正餐")
            "行车交通" to "公共交通",
            "行" to "打车租车" -> CategoryChoice(L1Category.TRANSPORT, "打车公交")
            "出行" to "地铁" -> CategoryChoice(L1Category.TRANSPORT, "地铁高铁")
            else -> null
        }
    }

Implement only high-confidence aliases. The initial table must cover these verified legacy groups: food labels 食品酒水/食/食品 with breakfast, meal, drinks, snacks, takeaway and alcohol subcategories; transport labels 行车交通/行/出行 with taxi, public transit, subway, rail, flight, fuel, parking and shared-mobility subcategories; housing and living labels 居家物业/居家生活/住/住房; shopping labels 购物消费/衣/衣服/衣服饰品; communication labels 交流通讯; learning labels 学习/学习进修; medical labels 医疗保健; social labels 人情费用/人情往来/送; entertainment labels 休闲娱乐/玩/娱乐; donation labels 捐赠; and finance labels 金融保险. Each target must be a current CategoryCatalog L2. Ambiguous pairs such as 玄学/法器和符 and 其他杂项/烂账损失 return null and are listed by the audit for manual review. Call the mapper before keyword classification only for the original 随手记 route. Remove one-character decisive keywords from CategoryClassifier; retain complete phrases such as 手机壳、奶茶、滴眼液、火车票.

- [ ] Step 4: Run mapping and classification regression

    adb shell am instrument -w -r -e class 'com.nanzhufeng.expensecapture.domain.model.LegacySuishoujiCategoryMapperInstrumentedTest,com.nanzhufeng.expensecapture.domain.model.CategoryCatalogInstrumentedTest,com.nanzhufeng.expensecapture.data.notification.NotificationCaptureSimulationInstrumentedTest' com.nanzhufeng.expensecapture.test/androidx.test.runner.AndroidJUnitRunner

Expected: OK; no test output exposes old category names as new categories.

- [ ] Step 5: Commit

    git add app/src/main/java/com/nanzhufeng/expensecapture/domain/model/LegacySuishoujiCategoryMapper.kt app/src/main/java/com/nanzhufeng/expensecapture/domain/model/CategoryCatalog.kt app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/CsvImporter.kt app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/XlsxImporter.kt app/src/androidTest/java/com/nanzhufeng/expensecapture/domain/model/LegacySuishoujiCategoryMapperInstrumentedTest.kt
    git commit -m "feat: map legacy ledger categories to current catalog"

### Task 5: 让两次一致人工修正成为最高优先级规则

Files:
- Modify: app/src/main/java/com/nanzhufeng/expensecapture/data/db/MerchantLearningDao.kt
- Modify: app/src/main/java/com/nanzhufeng/expensecapture/data/db/MerchantProfileEntity.kt
- Modify: app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt
- Modify: app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt
- Modify: app/src/main/java/com/nanzhufeng/expensecapture/data/repository/ExpenseRepositoryImpl.kt
- Test: app/src/androidTest/java/com/nanzhufeng/expensecapture/data/db/MerchantProfileMigrationInstrumentedTest.kt
- Test: app/src/androidTest/java/com/nanzhufeng/expensecapture/data/repository/ExpenseRepositoryPersonalLearningInstrumentedTest.kt

Interfaces:
- Produces MerchantLearningDao.profileForMerchant(normalizedMerchant): MerchantProfileEntity?.
- Produces `MerchantProfileEntity.consistentCorrections` through a Room 8-to-9 migration.
- Produces a highest-priority personal rule only when `consistentCorrections >= 2` for the same selected L1.
- Produces a personal rule for later notification/image parsed events regardless of their automatic L1, assigning `CategoryCatalog.defaultL2(preferredCategory)`.

- [ ] Step 1: Write failing learning threshold tests

    @Test
    fun twoConsistentCorrectionsOverrideLaterAutomaticMerchantCategory() = runTest {
        val merchant = fixtureExpense(merchant = "个人固定商户", category = L1Category.OTHER_ABNORMAL)
        repeat(2) { repository.correctCategory(merchant.copy(id = it.toLong() + 1), L1Category.LEARNING) }

        repository.saveParsedEventIfNew(
            fixtureParsedEvent(merchant = "个人固定商户", category = L1Category.FOOD, l2 = "正餐")
        )

        assertEquals(L1Category.LEARNING, dao.findByDedupGroupId("new-event")?.l1Category)
    }

    @Test
    fun oneOrInconsistentCorrectionDoesNotCreatePersonalOverride() = runTest {
        val merchant = fixtureExpense(merchant = "证据不足商户", category = L1Category.OTHER_ABNORMAL)
        repository.correctCategory(merchant, L1Category.LEARNING)
        repository.correctCategory(merchant.copy(id = 2), L1Category.FOOD)

        repository.saveParsedEventIfNew(
            fixtureParsedEvent(merchant = "证据不足商户", category = L1Category.OTHER_ABNORMAL, dedup = "other-once")
        )
        repository.saveParsedEventIfNew(fixtureParsedEvent(merchant = "证据不足商户", category = L1Category.FOOD, l2 = "正餐", dedup = "food-fixed"))

        assertEquals(L1Category.OTHER_ABNORMAL, dao.findByDedupGroupId("other-once")?.l1Category)
        assertEquals(L1Category.FOOD, dao.findByDedupGroupId("food-fixed")?.l1Category)
    }

- [ ] Step 2: Run tests and confirm RED

    adb shell am instrument -w -r -e class 'com.nanzhufeng.expensecapture.data.repository.ExpenseRepositoryPersonalLearningInstrumentedTest' com.nanzhufeng.expensecapture.test/androidx.test.runner.AndroidJUnitRunner

Expected: before implementation, later automatic categories are not overridden even after two consistent corrections.

- [ ] Step 3: Implement conservative learning retrieval

    private suspend fun applyPersonalCategoryIfEligible(event: ParsedExpenseEvent): ParsedExpenseEvent {
        if (event.normalizedMerchant.isBlank()) return event
        val profile = merchantLearningDao.profileForMerchant(event.normalizedMerchant) ?: return event
        if (profile.consistentCorrections < 2) return event
        return event.copy(
            l1Category = profile.preferredCategory,
            l2Category = CategoryCatalog.defaultL2(profile.preferredCategory)
        )
    }

When correcting, increment totalCorrections, set preferredCategory to the user-selected L1, and set consistentCorrections to the previous value plus one only when the previous preferredCategory matches; otherwise reset it to one. Add MIGRATION_8_9 with default zero consistentCorrections and register it through AppDatabase.MIGRATIONS. Reset the corrected expense L2 to the selected L1 default. Use the helper in normal notification/image parsed-event saves and image replacement writes, but never in App CSV/XLSX portable re-import paths.

- [ ] Step 4: Re-run personal-learning and notification regression

    adb shell am instrument -w -r -e class 'com.nanzhufeng.expensecapture.data.repository.ExpenseRepositoryPersonalLearningInstrumentedTest,com.nanzhufeng.expensecapture.data.notification.NotificationCaptureSimulationInstrumentedTest' com.nanzhufeng.expensecapture.test/androidx.test.runner.AndroidJUnitRunner

Expected: OK; two consistent manual corrections override a later automatic specific category, while one or inconsistent correction creates no override.

- [ ] Step 5: Commit

    git add app/src/main/java/com/nanzhufeng/expensecapture/data/db/MerchantLearningDao.kt app/src/main/java/com/nanzhufeng/expensecapture/data/repository/ExpenseRepositoryImpl.kt app/src/androidTest/java/com/nanzhufeng/expensecapture/data/repository/ExpenseRepositoryPersonalLearningInstrumentedTest.kt
    git commit -m "feat: apply conservative personal merchant learning"

### Task 6: 真相层只读核对、完整回归与设备恢复

Files:
- Create: verification/ledger_import_audit.ps1
- Modify: docs/local-build-and-device-check.md

Interfaces:
- Consumes the truth CSV through an explicit local path parameter.
- Produces console-only count, date, amount and mapping-coverage audit; does not copy source rows or write to the source directory.

- [ ] Step 1: Write the failing script check

    & .\verification\ledger_import_audit.ps1 -TruthCsv 'D:\does-not-exist.csv'

Expected: explicit missing-file failure, with no replacement file or empty report.

- [ ] Step 2: Implement read-only audit

    param([Parameter(Mandatory)] [string]$TruthCsv)
    if (-not (Test-Path -LiteralPath $TruthCsv -PathType Leaf)) {
        throw "找不到真相层 CSV：$TruthCsv"
    }
    $rows = Import-Csv -LiteralPath $TruthCsv -Encoding utf8
    $expenses = $rows | Where-Object { $_.'交易类型' -eq '支出' }
    [pscustomobject]@{
        totalRows = $rows.Count
        expenseRows = $expenses.Count
        distinctLegacyPairs = @($expenses | Group-Object { "$($_.'一级分类'.Trim()) / $($_.'二级分类'.Trim()) }).Count
        legacyPairs = @($expenses | Group-Object { "$($_.'一级分类'.Trim()) / $($_.'二级分类'.Trim()) } | Sort-Object Count -Descending | ForEach-Object { "$($_.Name):$($_.Count)" })
    }

The script may only print aggregate counts and category-pair names. It must not duplicate Kotlin mapping logic, modify input, or emit personal row data into the repository.

- [ ] Step 3: Run the truth-layer audit

    & .\verification\ledger_import_audit.ps1 -TruthCsv 'D:\CodexProjects\随手记消费档案\02_结构化主库_真相层\个人消费总流水_随手记合并版_修正版.csv'

Expected: totalRows = 13090, expenseRows = 12988, and the complete aggregate legacy-pair inventory for mapper review.

- [ ] Step 4: Build, test, and reopen the visible App

    $env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
    .\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest
    & 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' install -r app\build\outputs\apk\debug\app-debug.apk
    & 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' install -r app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
    & 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' shell am instrument -w -r -e class 'com.nanzhufeng.expensecapture.data.importexport.PortableLedgerFormatInstrumentedTest,com.nanzhufeng.expensecapture.data.importexport.PortableLedgerRoundTripInstrumentedTest,com.nanzhufeng.expensecapture.domain.model.LegacySuishoujiCategoryMapperInstrumentedTest,com.nanzhufeng.expensecapture.data.repository.ExpenseRepositoryPersonalLearningInstrumentedTest,com.nanzhufeng.expensecapture.data.importexport.ImageImportInstrumentedTest' com.nanzhufeng.expensecapture.test/androidx.test.runner.AndroidJUnitRunner
    & 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' shell am start -n com.nanzhufeng.expensecapture/.MainActivity

Expected: build succeeds, targeted instrumentation has no failures, and the visible App is reopened. The direct instrumentation flow may temporarily replace the test package; it must not uninstall, clear, or reset user data.

- [ ] Step 5: Commit

    git add verification/ledger_import_audit.ps1 docs/local-build-and-device-check.md
    git commit -m "test: document ledger import verification"

## Plan Self-Review

- Spec coverage: Tasks 1-3 cover source preservation and round trip; Task 4 covers current-catalog legacy mapping; Task 5 makes personal learning effective with a hard safety boundary; Task 6 validates the truth layer and Android regression surface.
- Placeholder scan: no open TODOs or unspecified implementation paths remain; Task 4 explicitly permits only high-confidence mappings and keeps ambiguous legacy pairs out of automatic classification.
- Type consistency: all importers return ExpenseEntity; personal learning applies only to ParsedExpenseEvent before conversion to ExpenseEntity; new portable fields have defaults for existing constructors and migration support for persisted rows.
