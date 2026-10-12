<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# Recurring Membership And Surface Design Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Deliver local recurring membership plans that safely create monthly/yearly expense rows, recover missed runs without duplication, preserve backups, and add the approved cool-grey four-screen surface treatment.

**Architecture:** Persist plans and their one-per-period occurrences in Room. A pure schedule calculator drives a transactional coordinator, called by a unique WorkManager worker and foreground reconciliation. The settings flow owns plan management; automatic rows stay ordinary expenses with a dedicated source. The shared root background exposes existing white cards while an existing launcher image remains a single low-opacity decorative watermark.

**Tech Stack:** Kotlin, Jetpack Compose, Room 2.6.1, WorkManager 2.10.5, coroutines, existing CSV/XLSX import/export, visible Android emulator.

## Global Constraints

- Preserve the dirty worktree and installed data. Never use reset, checkout, uninstall, clear-data, `pm clear`, `-wipe-data`, or default instrumentation.
- WorkManager schedules durable but inexact background work; foreground reconciliation is mandatory and must not claim exact-minute execution.
- Every due period creates at most one row, proved by a Room unique `(planId, periodKey)` index and a single transaction.
- A plan is `会员订阅` / `EXPENSE` / `includedInSpending=true`; notes contain only concise merchant, platform, and service detail.
- Existing screenshots/notifications remain evidence-first. A subscription match never overwrites a recorded amount and conflicts remain reviewable.
- Normal CSV/XLSX retain normal ledger rows. A separate portable ZIP archive preserves plan and occurrence metadata.
- UI stays bright and system-like: root `#F3F5F7`, white cards, existing icon asset only, one 3–5% corner watermark, no tiling or layout expansion.
- Existing JVM runner may still fail before assertions with `ClassNotFoundException`; compile test sources and distinguish that environment failure from an assertion result.
- Do not make a code commit from already-dirty shared files unless the user explicitly requests it. Stage only a new standalone document when a documentation commit is needed.

---

## File structure

| File | Responsibility |
| --- | --- |
| `domain/subscription/SubscriptionCadence.kt` | Monthly/yearly enum. |
| `domain/subscription/SubscriptionSchedule.kt` | Pure due-period and next-date calculation. |
| `data/db/SubscriptionPlanEntity.kt` | Persisted plan and stable backup key. |
| `data/db/SubscriptionOccurrenceEntity.kt` | One generated or restored period linked to a plan and expense. |
| `data/db/SubscriptionDao.kt` | Plan/occurrence flows, upserts, and atomic helpers. |
| `data/subscription/SubscriptionPlanRepository.kt` | CRUD, pause/resume, archive, summary. |
| `data/subscription/SubscriptionCoordinator.kt` | Transactional reconciliation and captured-row insurance. |
| `data/subscription/SubscriptionReconcileWorker.kt` | WorkManager entry point. |
| `data/subscription/SubscriptionScheduler.kt` | Unique periodic-work registration. |
| `data/importexport/PortableSubscriptionArchive.kt` | ZIP backup/restore for ledger, plans, and occurrences. |
| `ui/settings/SubscriptionPlansScreen.kt` | Plan list and create/edit sheet. |
| `viewmodel/SubscriptionPlansViewModel.kt` | UI state and repository actions. |
| `ui/common/AppSurfaceBackground.kt` | Shared neutral background and optional launcher watermark. |

## Task 1: Lock the source and pure schedule rules

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/domain/subscription/SubscriptionCadence.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/domain/subscription/SubscriptionSchedule.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/domain/model/SourceType.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/CapturePanelViewModel.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/SuishoujiStyle.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseEditScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/ImageLedgerExporter.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/domain/subscription/SubscriptionScheduleTest.kt`

**Interfaces:**
- Produces `SubscriptionCadence`, `SubscriptionDueOccurrence`, `SubscriptionSchedule.dueOccurrences`, and `SubscriptionSchedule.nextDueDate`.
- Adds `SourceType.SUBSCRIPTION_PLAN` and all current source-label/icon/accent switch branches.

- [ ] **Step 1: Write failing schedule tests**

```kotlin
class SubscriptionScheduleTest {
    @Test fun monthly_day31_uses_february_last_day() { /* plan day=31, 2026-02 -> Feb 28 */ }
    @Test fun yearly_february29_uses_february_last_day_in_non_leap_year() { /* 2027-02-28 */ }
    @Test fun overdue_months_are_returned_once_per_month_from_effective_start() { /* 2026-04..2026-07 */ }
    @Test fun next_due_date_is_after_today_when_this_period_is_already_due() { /* next billing period */ }
}
```

Use `LocalDate.of(2026, 7, 11)` and UTC in all assertions so host locale and current clock cannot change results.

- [ ] **Step 2: Compile the RED test source**

Run:

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME='C:\Users\Administrator\AppData\Local\Android\Sdk'
$env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
.\gradlew.bat :app:compileDebugUnitTestKotlin --no-daemon
```

Expected: compilation fails until schedule types are defined. If the existing runner is invoked separately and stops with `ClassNotFoundException`, record it as runner initialization, not as a failed assertion.

- [ ] **Step 3: Add the source and schedule implementation**

```kotlin
enum class SubscriptionCadence { MONTHLY, YEARLY }

data class SubscriptionDueOccurrence(
    val periodKey: String,
    val scheduledDate: LocalDate
)

object SubscriptionSchedule {
    fun dueOccurrences(
        cadence: SubscriptionCadence,
        billingMonth: Int?,
        billingDay: Int,
        effectiveStart: LocalDate,
        today: LocalDate
    ): List<SubscriptionDueOccurrence>

    fun nextDueDate(
        cadence: SubscriptionCadence,
        billingMonth: Int?,
        billingDay: Int,
        effectiveStart: LocalDate,
        today: LocalDate
    ): LocalDate
}
```

For monthly schedules, create a date with `YearMonth.atDay(minOf(billingDay, lengthOfMonth()))`; use `YYYY-MM` keys. For yearly schedules require `billingMonth in 1..12`, use `YearMonth.of(year, billingMonth)`, and use `YYYY` keys. Reject `billingDay !in 1..31` and missing yearly month with `require` before calculating.

Add `SUBSCRIPTION_PLAN` after `MANUAL` in `SourceType`; display it as `订阅计划`, give it the membership purple accent, `会` source mark, and the existing AI-knot flat icon. Keep it out of `recordMethodStatuses()` because it is not a manual input method.

- [ ] **Step 4: Re-run compile gate**

Run the Task 1 command. Expected: test source compiles and exhaustive source `when` expressions are complete.

## Task 2: Add Room tables, DAO, and a migration

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/SubscriptionPlanEntity.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/SubscriptionOccurrenceEntity.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/SubscriptionDao.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/Converters.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/ExpenseDao.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/db/SubscriptionDatabaseMigrationTest.kt`

**Interfaces:**
- `SubscriptionPlanEntity.planKey` is a unique stable UUID used by backups and `importEvidence`.
- `SubscriptionOccurrenceEntity` has unique `(planId, periodKey)` and stores `expenseId`.
- `SubscriptionDao.insertOccurrenceIgnore` returns `-1L` for an existing period.

- [ ] **Step 1: Write failing migration and DAO contract tests**

```kotlin
assertTrue(database.subscriptionDao().insertOccurrenceIgnore(first) > 0)
assertEquals(-1L, database.subscriptionDao().insertOccurrenceIgnore(first.copy(id = 0)))
assertEquals(1, database.subscriptionDao().occurrencesForPlan(planId).size)
```

Use a plan with `planKey = "plan-chatgpt"`, amount `20.0`, CNY, cadence monthly, day `11`, and period key `2026-07`.

- [ ] **Step 2: Add entities and DAO**

```kotlin
@Entity(tableName = "subscription_plans", indices = [Index(value = ["planKey"], unique = true)])
data class SubscriptionPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planKey: String,
    val displayName: String,
    val merchant: String,
    val normalizedMerchant: String,
    val amount: Double,
    val region: Region,
    val currencyCode: String,
    val accountName: String,
    val l2Category: String,
    val note: String,
    val cadence: SubscriptionCadence,
    val billingMonth: Int?,
    val billingDay: Int,
    val effectiveStartEpochDay: Long,
    val paused: Boolean = false,
    val archivedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "subscription_occurrences",
    indices = [Index(value = ["planId", "periodKey"], unique = true), Index(value = ["expenseId"])]
)
data class SubscriptionOccurrenceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long,
    val periodKey: String,
    val scheduledAt: Long,
    val expenseId: Long,
    val createdAt: Long = System.currentTimeMillis()
)
```

Expose `observeActivePlans()`, `observeAllPlans()`, `listRunnablePlans()`, `insertPlan`, `updatePlan`, `archivePlan`, `insertOccurrenceIgnore`, `updateOccurrenceExpenseId`, `occurrencesForPlan`, `findOccurrenceByExpenseId`, `findExpenseByImportEvidence`, `deletePlansAndOccurrences`, and `deleteAllOccurrences` with parameterized Room queries.

Add both converters before changing the database version:

```kotlin
@TypeConverter fun subscriptionCadenceToString(value: SubscriptionCadence): String = value.name
@TypeConverter fun stringToSubscriptionCadence(value: String): SubscriptionCadence = SubscriptionCadence.valueOf(value)
```

- [ ] **Step 3: Increment the schema**

Add both entities and `subscriptionDao()` to `AppDatabase`, increase version `11` to `12`, and append `MIGRATION_11_12` that creates both tables and both unique indexes. Include it in `MIGRATIONS`; do not alter existing evidence or expense data.

- [ ] **Step 4: Compile migration tests**

Run:

```powershell
.\gradlew.bat :app:compileDebugUnitTestKotlin :app:compileDebugAndroidTestKotlin --no-daemon
```

Expected: Room/KSP validates the new DAO and migration references. Do not state instrumentation passed unless it is explicitly executed later.

## Task 3: Build the repository and transactional reconciliation coordinator

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/subscription/SubscriptionPlanRepository.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/subscription/SubscriptionPlanRepositoryImpl.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/subscription/SubscriptionCoordinator.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/subscription/SubscriptionCoordinatorTest.kt`

**Interfaces:**

```kotlin
interface SubscriptionPlanRepository {
    fun observePlans(): Flow<List<SubscriptionPlanEntity>>
    suspend fun save(plan: SubscriptionPlanEntity): Long
    suspend fun pause(id: Long)
    suspend fun resume(id: Long, effectiveStartEpochDay: Long)
    suspend fun archive(id: Long)
}

data class SubscriptionReconcileResult(
    val createdExpenseIds: List<Long>,
    val alreadyRecordedPeriods: Int,
    val skippedPausedPlans: Int
)

class SubscriptionCoordinator(
    private val database: AppDatabase,
    private val subscriptionDao: SubscriptionDao,
    private val expenseDao: ExpenseDao,
    private val clock: Clock = Clock.systemDefaultZone()
) {
    suspend fun reconcile(now: Instant = clock.instant()): SubscriptionReconcileResult
    suspend fun findCapturedMatch(event: ParsedExpenseEvent): Long?
}
```

- [ ] **Step 1: Write failing coordinator tests**

```kotlin
@Test fun reconcile_twice_creates_one_expense_and_one_occurrence()
@Test fun reconcile_catches_up_every_due_period_after_effective_start()
@Test fun paused_plan_creates_nothing_and_resume_starts_from_resume_day()
@Test fun archive_leaves_historical_expense_unchanged_and_stops_future_periods()
@Test fun matching_membership_capture_returns_generated_expense_id()
@Test fun different_amount_or_merchant_never_matches_generated_expense()
```

Use a fixed `Clock` and an in-memory fake DAO or Room transaction wrapper. Assert generated rows have `SourceType.SUBSCRIPTION_PLAN`, `EventType.EXPENSE`, `L1Category.MEMBERSHIP`, `includedInSpending=true`, `timestamp=scheduledAt`, and `importEvidence="subscription:<planKey>:<periodKey>"`.

- [ ] **Step 2: Implement plan lifecycle methods**

Generate `planKey` with `UUID.randomUUID().toString()` only for a new `id == 0L` plan. Normalize merchant with `MerchantNormalizer.normalize`. Validate nonblank display name/merchant, positive finite amount, fixed membership L1 through the coordinator, valid category choice, and valid date fields before saving.

On resume, write `paused=false` and `effectiveStartEpochDay=LocalDate.now(clock).toEpochDay()`. On archive, write `archivedAt=clock.millis()` and keep every occurrence and expense row.

- [ ] **Step 3: Implement atomic reconciliation**

Inside `database.withTransaction`, list plans where `paused=0 AND archivedAt IS NULL`; calculate due occurrences; call `insertOccurrenceIgnore` with a temporary `expenseId = 0L`; if it returns `-1L`, increment `alreadyRecordedPeriods`. For a new occurrence, insert this expense and then update the occurrence with the real id:

```kotlin
ExpenseEntity(
    amount = plan.amount,
    merchant = plan.merchant,
    normalizedMerchant = plan.normalizedMerchant,
    rawText = listOf(plan.merchant, plan.displayName, plan.note).filter(String::isNotBlank).joinToString(" · "),
    l1Category = L1Category.MEMBERSHIP,
    l2Category = plan.l2Category,
    region = plan.region,
    currencyCode = plan.currencyCode,
    accountName = plan.accountName,
    importEvidence = "subscription:${plan.planKey}:${due.periodKey}",
    timestamp = due.scheduledAt,
    source = SourceType.SUBSCRIPTION_PLAN,
    confidence = 1.0,
    eventType = EventType.EXPENSE,
    includedInSpending = true,
    dedupGroupId = "subscription:${plan.planKey}:${due.periodKey}"
)
```

Derive `scheduledAt` from the due local date at noon in the system zone so the ledger groups it on the intended date through daylight-saving transitions.

- [ ] **Step 4: Implement capture insurance**

`findCapturedMatch` returns an existing generated expense id only when all conditions are true: incoming event is `EXPENSE`, its L1 is membership, amount matches within `0.01`, currency/region matches, normalized merchant matches, and its timestamp falls within the generated occurrence's local billing date plus/minus three days. Return `null` for empty merchant, non-membership, any mismatch, or no matching occurrence.

- [ ] **Step 5: Register dependencies in the application**

Create `subscriptionPlanRepository` and `subscriptionCoordinator` immediately after the Room database is built. Pass `database.withTransaction` through the coordinator rather than creating a second Room instance.

- [ ] **Step 6: Compile coordinator test source**

Run the Task 2 command. Expected: production and test sources compile. If `:app:testDebugUnitTest --tests ...` still stops at runner initialization, report that exact boundary and continue with device acceptance later.

## Task 4: Add WorkManager and foreground recovery

**Files:**
- Modify: `app/build.gradle.kts`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/subscription/SubscriptionReconcileWorker.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/subscription/SubscriptionScheduler.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/subscription/SubscriptionSchedulerTest.kt`

**Interfaces:**

```kotlin
object SubscriptionScheduler {
    const val UNIQUE_WORK_NAME = "subscription-reconciliation"
    fun ensureScheduled(context: Context)
}

class SubscriptionReconcileWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result
}
```

- [ ] **Step 1: Add the dependency and failing scheduler test**

Add:

```kotlin
val workVersion = "2.10.5"
implementation("androidx.work:work-runtime-ktx:$workVersion")
testImplementation("androidx.work:work-testing:$workVersion")
```

Write a test that asks `SubscriptionScheduler.ensureScheduled(context)` twice and asserts a single unique periodic request named `subscription-reconciliation` exists.

- [ ] **Step 2: Implement durable, inexact scheduling**

```kotlin
val request = PeriodicWorkRequestBuilder<SubscriptionReconcileWorker>(24, TimeUnit.HOURS, 6, TimeUnit.HOURS)
    .addTag(SubscriptionScheduler.UNIQUE_WORK_NAME)
    .build()
WorkManager.getInstance(context).enqueueUniquePeriodicWork(
    SubscriptionScheduler.UNIQUE_WORK_NAME,
    ExistingPeriodicWorkPolicy.KEEP,
    request
)
```

The worker casts `applicationContext` to `ExpenseCaptureApplication`, invokes `subscriptionCoordinator.reconcile()`, returns `Result.success()` for a completed reconciliation, and returns `Result.retry()` only for transient database/runtime errors. It must never show an overlay, notification, or exact-time promise.

- [ ] **Step 3: Invoke both reconciliation paths**

Call `SubscriptionScheduler.ensureScheduled(applicationContext)` in `ExpenseCaptureApplication.onCreate()`. In `MainActivity.onResume()`, launch `app.subscriptionCoordinator.reconcile()` on `lifecycleScope`; ignore only an exception after logging its class/message, never by swallowing it silently. Existing screenshot permission flows remain unchanged.

- [ ] **Step 4: Compile and inspect worker registration**

Run:

```powershell
.\gradlew.bat :app:compileDebugKotlin :app:compileDebugUnitTestKotlin :app:assembleDebug --no-daemon
```

Expected: the Debug APK is rebuilt with WorkManager and no manifest override is required because default AndroidX Startup initialization is sufficient.

## Task 5: Route screenshot and notification duplicates to an existing subscription row

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/notification/NotificationCapturePersistence.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/RoomScreenshotCapturePersistence.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/subscription/SubscriptionCaptureMatchTest.kt`

**Interfaces:**
- Both persistence classes receive `SubscriptionCoordinator`.
- Existing `NotificationLedgerWriteResult(expenseId, inserted)` remains unchanged; an insurance match returns `inserted=false`.

- [ ] **Step 1: Write failing duplicate-insurance tests**

```kotlin
assertEquals(NotificationLedgerWriteResult(planExpenseId, false), persistence.saveParsedEvent(matchingEvent))
assertNull(coordinator.findCapturedMatch(event.copy(amount = 20.01)))
assertNull(coordinator.findCapturedMatch(event.copy(normalizedMerchant = "other")))
```

Use an existing occurrence dated 2026-07-11 and a captured membership event on 2026-07-12; add a non-membership event to prove that generic platform spend is not absorbed.

- [ ] **Step 2: Make the match precede general deduplication**

At the top of both `saveParsedEvent` implementations, call `subscriptionCoordinator.findCapturedMatch(event)`. When it returns an id, return `NotificationLedgerWriteResult(id, false)`. Otherwise run the existing malformed-image repair and regular dedup logic unchanged.

- [ ] **Step 3: Preserve evidence explanations**

In `NotificationCaptureCoordinator`, change only the duplicate reason when the linked existing expense source is `SUBSCRIPTION_PLAN` to `已关联订阅计划流水，未重复入账`. In `ScreenshotEvidenceCoordinator`, use the same reason for its final duplicate decision. Do not update plan amounts, merchants, or notes from the captured event.

- [ ] **Step 4: Compile the capture regression source**

Run:

```powershell
.\gradlew.bat :app:compileDebugUnitTestKotlin :app:assembleDebug --no-daemon
```

Expected: all existing capture classes compile with the new constructor dependency and generated rows can remain visible in the all-ledger stream.

## Task 6: Preserve plans in a dedicated portable backup archive

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/PortableSubscriptionArchive.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/SubscriptionDao.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/PortableSubscriptionArchiveTest.kt`

**Interfaces:**

```kotlin
object PortableSubscriptionArchive {
    const val mimeType = "application/zip"
    fun export(expenses: List<ExpenseEntity>, plans: List<SubscriptionPlanEntity>, occurrences: List<SubscriptionOccurrenceEntity>): ByteArray
    fun parse(bytes: ByteArray): PortableSubscriptionArchiveData
}
```

- [ ] **Step 1: Write archive round-trip tests**

Test that the ZIP contains exactly `ledger.csv`, `subscription-plans.csv`, and `subscription-occurrences.csv`; parse it and assert plan key, cadence, date, pause/archive state, occurrence period key, and a subscription expense's `importEvidence` survive. Assert a normal CSV export contains only ledger rows and no `subscription-plans.csv` text.

- [ ] **Step 2: Implement the archive codec**

Use `ZipOutputStream`/`ZipInputStream` and existing CSV quoting rules. `ledger.csv` uses `PortableLedgerFormat`; `subscription-plans.csv` has named fields for every `SubscriptionPlanEntity` property; `subscription-occurrences.csv` stores `planKey`, `periodKey`, `scheduledAt`, and `expenseImportEvidence` rather than process-local database ids. Begin the archive with `manifest.properties` containing `format=nanfeng-portable-ledger` and `version=2`.

- [ ] **Step 3: Implement restore in one transaction**

On archive import, parse every entry before mutating Room. In `database.withTransaction`, upsert plans by `planKey`; insert ledger rows using existing safe ledger rules; look up each subscription expense by exact `importEvidence`; then insert occurrence rows with the mapped local plan id. A missing mapped expense leaves that occurrence out and returns an import diagnostic, never creates a fake amount or row.

- [ ] **Step 4: Add explicit UI entry points**

Add `便携账本` beside CSV/XLSX/图片 in the existing record-export panel and register a ZIP `CreateDocument`. Add ZIP MIME acceptance to the existing data-import launcher; dispatch `.zip` to the archive parser, while CSV/XLSX remain unchanged. The export range selector applies to ledger rows only; portable backup always contains all plans and all occurrences because partial plans cannot be safely restored.

- [ ] **Step 5: Compile archive tests and app**

Run the Task 4 command. Expected: ZIP import/export paths compile without affecting existing CSV/XLSX diagnostics.

## Task 7: Add the subscription-management screen and state wiring

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/SubscriptionPlansViewModel.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SubscriptionPlansScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/repository/DataClearSelection.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/SubscriptionPlansViewModelTest.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/ui/settings/SubscriptionPlansLayoutTest.kt`

**Interfaces:**

```kotlin
data class SubscriptionPlansUiState(
    val active: List<SubscriptionPlanEntity> = emptyList(),
    val paused: List<SubscriptionPlanEntity> = emptyList(),
    val nearestDueDate: LocalDate? = null,
    val editing: SubscriptionPlanEntity? = null,
    val message: String? = null
)

class SubscriptionPlansViewModel(
    private val repository: SubscriptionPlanRepository,
    private val coordinator: SubscriptionCoordinator
) : ViewModel()
```

- [ ] **Step 1: Write failing UI-state and layout tests**

```kotlin
@Test fun active_plan_is_sorted_by_next_due_date_and_paused_is_separate()
@Test fun save_rejects_blank_name_nonpositive_amount_and_invalid_yearly_month()
@Test fun plan_entry_uses_one_column_at_439dp_and_keeps_readable_two_column_summary_at_440dp()
```

- [ ] **Step 2: Implement the view model**

Combine `repository.observePlans()` with a current-date calculation; sort active rows by `SubscriptionSchedule.nextDueDate`; expose save/edit/pause/resume/archive operations. After save or resume, call `coordinator.reconcile()` so a plan that starts and is due today immediately produces its one valid row.

- [ ] **Step 3: Build the focused settings subpage**

Add a root `SettingCard` titled `会员订阅`, subtitle `按月或按年自动生成会员支出，延迟后会安全补记。`, active-plan count, nearest date, and `管理订阅` action. Keep it beside other configuration cards, not under record sources.

`SubscriptionPlansScreen` has active and paused sections. Each active card shows display name, merchant/platform, amount/currency, `每月 N 日` or `每年 M 月 N 日`, and next date. Use only existing flat icons, chips, and card system. Create/edit uses a modal sheet with service name, merchant/platform, amount, currency/account, cadence, date, membership L2 choice, concise note, and save/cancel. Archive requires an `AlertDialog` stating that historical ledger rows remain.

- [ ] **Step 4: Preserve navigation and data-clear semantics**

In `MainActivity`, add `subscriptionManagerOpen` beside `categoryManagerOpen`; system back or swipe back closes it and returns to the prior Settings state. Bottom navigation remains the only reset boundary.

Add `subscriptions: Boolean` to `DataClearSelection`. A new clear-dialog row `订阅计划和执行记录` removes plans and occurrences only when selected. Clearing ledger alone retains occurrences, preventing a background reconcile from recreating previously cleared history.

- [ ] **Step 5: Compile UI gates**

Run:

```powershell
.\gradlew.bat :app:compileDebugUnitTestKotlin :app:assembleDebug --no-daemon
```

Expected: the settings callback signature is updated everywhere and the edit sheet compiles at both narrow and expanded layout paths.

## Task 8: Apply the approved shared surface treatment

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/AppSurfaceBackground.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/theme/Color.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/common/SuishoujiStyle.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/home/HomeScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/CapturePanelScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/analytics/AnalyticsScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsScreen.kt`
- Test: `app/src/test/java/com/nanzhufeng/expensecapture/ui/common/AppSurfaceStyleTest.kt`

**Interfaces:**

```kotlin
val AppCanvas = Color(0xFFF3F5F7)

@Composable
fun AppSurfaceBackground(
    modifier: Modifier = Modifier,
    showWatermark: Boolean,
    content: @Composable BoxScope.() -> Unit
)
```

- [ ] **Step 1: Write failing color/layout tests**

```kotlin
assertEquals(Color(0xFFF3F5F7), SuishoujiColors.Background)
assertEquals(Color.White, SuishoujiColors.Surface)
assertTrue(AppSurfaceStyle.watermarkAlpha in 0.03f..0.05f)
```

Also assert the current expanded-width thresholds and bottom-navigation geometry tests remain present; do not rewrite them for decorative changes.

- [ ] **Step 2: Implement the shared canvas**

Set `AppBackground` and `SuishoujiColors.Background` to `#F3F5F7`; retain `PanelSurface`, `GlassCard`, category accents, and `warmHeroBrush`. Make `GlassCard` use a subtle cool outline and lower shadow opacity, not a new gradient or radius.

`AppSurfaceBackground` must load the existing `mipmap-xxxhdpi/ic_launcher.png` through Android resources, render a single enlarged image with `alpha = 0.04f`, and place it behind page content at a corner where it does not cover cards or text. Use `showWatermark=false` on dense ledger/chart pages if a same-size screenshot shows the mark crossing primary content; keep the neutral canvas in all four tabs.

- [ ] **Step 3: Apply it once at the root and remove page-local white canvases**

Wrap the `Surface`/`Scaffold` content in `MainActivity` with `AppSurfaceBackground`. Do not add separate wallpaper code to each page. Remove only page-level full-screen white backgrounds that would hide the shared canvas; keep white cards, modal sheets, and Home hero unchanged.

- [ ] **Step 4: Compile visual test source**

Run the Task 7 compile command. Expected: resource access and Compose imports compile without altering capture, chart, or settings logic.

## Task 9: Build, overlay-install, audit the emulator, and update handoff

**Files:**
- Modify: `docs/dev-handoff.md`
- Modify: `docs/decision-log.md`
- Modify: `docs/local-build-and-device-check.md`
- Add generated baseline/final screenshots under `verification/ui-baseline-2026-07-11/`

- [ ] **Step 1: Run final compile/build gate**

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
$env:ANDROID_HOME='C:\Users\Administrator\AppData\Local\Android\Sdk'
$env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
.\gradlew.bat :app:compileDebugUnitTestKotlin :app:assembleDebug --no-daemon
git diff --check
```

Expected: compile and APK assembly exit 0; diff check exits 0. If JVM execution remains blocked at runner initialization, report it separately from these results.

- [ ] **Step 2: Overlay-install every current change to the visible emulator**

```powershell
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' -s emulator-5554 install -r app\build\outputs\apk\nanfeng\南枫记-v0.1.0-debug.apk
& 'C:\Users\Administrator\AppData\Local\Android\Sdk\platform-tools\adb.exe' -s emulator-5554 shell am start -n com.nanzhufeng.expensecapture/.MainActivity
```

Expected: `Success`, app foregrounded, existing emulator data retained. Do not run `connectedDebugAndroidTest`.

- [ ] **Step 3: Perform deterministic device acceptance**

On the emulator create a monthly plan with today's day/start date and a yearly plan with today's month/day/start date. Confirm exactly one generated row for each, correct source/category/note, calendar and chart inclusion, and no new row after returning to foreground or reopening the app. Pause a plan, verify no next-period generation; resume it and verify only periods from resume forward are eligible. Edit a future plan and archive one; verify historical rows remain unchanged.

Export normal CSV/XLSX and verify subscription ledger rows appear. Export/import the portable archive and verify plans plus occurrence links restore without duplicating the two generated rows.

- [ ] **Step 4: Perform visual acceptance at the same viewport**

Capture Home, Ledger, Charts, and Settings after installation at `1080x2400`, alongside existing files `home-current.png`, `ledger.png`, `charts.png`, and `settings.png`. Inspect side-by-side: grey margins distinguish card groups; white cards remain clean; Home hero remains unchanged; watermark never crosses headline, amount, controls, list text, chart, or navigation; bottom-tab bounds and expanded-width rules stay stable.

- [ ] **Step 5: Update factual handoff records**

Append only verified outcomes to handoff, decision log, and local build/device check. State separately: production/test-source compile, JVM execution, overlay install, subscription plan first run, repeat run, backup restore, and visual inspection. Do not claim a screenshot/notification match unless an actual matching test was run.
