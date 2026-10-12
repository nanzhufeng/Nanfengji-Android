<!-- nanfengji-contract-role: history -->
> 历史记录：仅作追溯，不执行其中旧指令；[合同索引](../../contracts/README.md)。

# 南枫记复合证据与异常人工复核 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use `superpowers:executing-plans` to implement this plan task-by-task. Project rule requires one main agent; do not dispatch subagents.

**Goal:** 统一截图商户与自动分类裁决，并把已经具备消费/订单特征但无法自动完成的结果转为可持久化、可解释、可由用户确认的复核任务。

**Architecture:** 来源适配器只贡献类型化证据；`ScreenshotMerchantEvidenceResolver` 与 `AutomaticCategoryDecisionCore` 分别收拢商户和自动分类，`ScreenshotOrderDecisionCore` 继续拥有截图最终动作。新增通用复核任务表只引用既有证据 ID，`CaptureReviewCoordinator` 负责呈现和提交用户选择，最终写账仍经过 `LedgerMutationService`。

**Tech Stack:** Kotlin、Android Compose、Room、Kotlin Coroutines/Flow、kotlinx.serialization、JUnit4、AndroidX instrumented tests、Gradle Android plugin。

## Global Constraints

- 项目固定为 `C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem`，Git 根目录固定为上一级 `C:\Users\Administrator\Documents\软件开发`。
- 保持单主代理、一次一事、增量读取、最小验证；不得使用子代理或并行修改。
- 当前未提交和未跟踪成果全部受保护；禁止 reset、restore、checkout、clean、stash、删除未知文件或覆盖无关改动。
- `ScreenshotFeedbackCoordinator` 仍是 0.8 秒首提示或静默的唯一所有者。
- `ScreenshotOrderDecisionCore` 仍是截图字段、订单身份、去重和最终自动动作的唯一所有者。
- `LedgerMutationService` 仍是普通流水写入与证据关联的唯一公开入口；UI、解析器和复核弹窗不得直接写 DAO。
- 美团平台只在没有更具体分类证据时兜底为 `食品 > 零食水果`；不能决定是否是订单、是否写账、金额、商户、订单身份或去重。
- 页面操作、权益、导航和状态文字不得进入商户候选竞争。
- 已具备消费/订单特征但字段冲突、缺失、分类强冲突或状态可疑时必须转人工复核；普通图片静默，确认重复不重复写账。
- 用户关闭复核弹窗等同稍后处理；只有明确选择“不录入”才把复核任务标为用户拒绝。
- 待核对任务和关联证据是业务数据，不是缓存；不得被临时缓存清理自动删除。
- 手工选择、CSV/XLSX 明确分类和备份原值精确保留；备份恢复不得按当前规则重分类历史记录。
- 设备验证只使用当次新截图；禁止删账、重录、重放旧图、改数据库、卸载或清数据。
- 安装只使用 `adb install -r`。OPPO 未连接时记录为未验证并继续；不得触碰 Find N5。
- 每个任务按 TDD 顺序执行并单独提交；失败测试未证明命中目标边界前不得写实现。

---

## File Map

### 新建职责文件

- `data/screenshot/ScreenshotMerchantEvidenceResolver.kt`：商户角色过滤、复合支持和合格候选冲突。
- `domain/model/CategorySemanticCatalog.kt`：商品与商户类型到分类证据的纯映射。
- `domain/model/AutomaticCategoryDecisionCore.kt`：自动分类唯一裁决。
- `domain/capture/review/CaptureReviewModels.kt`：复核草稿、问题、状态和操作结果。
- `domain/capture/review/CaptureReviewRepository.kt`：复核查询与状态变更接口。
- `data/db/CaptureReviewEntity.kt`、`CaptureReviewDao.kt`：Room 持久化。
- `data/review/RoomCaptureReviewRepository.kt`：Room 与领域合同映射。
- `domain/capture/review/CaptureReviewCoordinator.kt`：确认、修改、不录入和稍后处理。
- `ui/capture/review/CaptureReviewScreen.kt`、`CaptureReviewPromptPresenter.kt`：App 内复核与后台提示。
- `viewmodel/CaptureReviewViewModel.kt`：复核页面状态。

### 重点修改文件

- `ScreenshotOrderPageEvidence.kt`：移除商户私有优先级裁决和商品前三条截断。
- `ScreenshotOrderDecision.kt`：消费新商户/分类核心并生成复核草稿。
- `ScreenshotEvidenceCoordinator.kt`：证据保存后幂等创建复核任务。
- `ScreenshotAutoCaptureManager.kt`：最终待核对转交提示器，不改变首提示状态机。
- `CategoryCatalog.kt`：保留目录 API，自动分类委托新核心。
- `AppDatabase.kt`：加入复核实体、DAO 和 19→20 迁移。
- `ExpenseCaptureApplication.kt`：组装复核 Repository、Coordinator 和 Presenter。
- `HomeViewModel.kt`、`HomeScreen.kt`、导航文件和 `MainActivity.kt`：待核对入口与覆盖页。
- `data/notification/NotificationCaptureEvaluator.kt`、`NotificationCaptureCoordinator.kt`、`data/parser/NotificationParser.kt`：通知贡献标准复核与分类证据。
- `data/parser/ImageTextExpenseParsingEngine.kt`、`data/importexport/CsvImporter.kt`、`XlsxImporter.kt`、`ImportedExpenseCategoryResolver.kt`：手动图片与表格复用统一分类入口。
- `data/backup/FullBackupArchive.kt`、`RoomFullBackupRestoreStore.kt`：完整备份精确保留复核任务。
- `docs/architecture-governance.md`：登记新所有者与入口边界。当前已修改的 `CURRENT_HANDOFF.md` 和 `next-codex-prompt.md` 保持受保护，除非执行到最后时南烛枫另行允许合并。

---

### Task 1: 建立截图商户复合证据解析器

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotMerchantEvidenceResolver.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidence.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotMerchantEvidenceResolverTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidenceTest.kt`

**Interfaces:**
- Consumes: `List<OcrTextCandidate>`。
- Produces: `ScreenshotMerchantResolution(evidence, conflict, acceptedEvidence, rejectedEvidence)`。

- [ ] **Step 1: Write failing role-filter and composite-support tests**

```kotlin
@Test
fun page_action_never_competes_with_qualified_merchant() {
    val result = ScreenshotMerchantEvidenceResolver.resolve(
        listOf(sourceCandidate("商品费用\n满佳喜超市(相城中心店)>\n查看权益>\n实付款 ¥27.25"))
    )
    assertEquals("满佳喜超市(相城中心店)", result.evidence?.value)
    assertFalse(result.conflict)
    assertTrue(result.rejectedEvidence.any { it.contains("查看权益") })
}

@Test
fun unlabeled_merchant_needs_two_independent_dimensions() {
    assertNull(ScreenshotMerchantEvidenceResolver.resolve(
        listOf(sourceCandidate("随机标题>"))
    ).evidence)

    val supported = ScreenshotMerchantEvidenceResolver.resolve(
        listOf(
            sourceCandidate("商品费用\n小王手作>\n实付款 ¥18.00"),
            enhancedCandidate("订单信息\n小王手作\n共1件")
        )
    )
    assertEquals("小王手作", supported.evidence?.value)
}
```

- [ ] **Step 2: Run the focused test and confirm it fails**

Run from the project directory:

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotMerchantEvidenceResolverTest"
```

Expected: FAIL because `ScreenshotMerchantEvidenceResolver` is unresolved.

- [ ] **Step 3: Implement role filtering before candidate qualification**

```kotlin
internal data class ScreenshotMerchantResolution(
    val evidence: ScreenshotFieldEvidence<String>? = null,
    val conflict: Boolean = false,
    val acceptedEvidence: List<String> = emptyList(),
    val rejectedEvidence: List<String> = emptyList()
)

private val pageActionPattern = Regex(
    "^(?:查看(?:权益|详情|订单|物流)|申请退款|联系商家|再来一单|去评价|展开更多)[>＞〉]?$"
)
```

Implementation rules:

1. Explicit `商户/商家/收款方` label is direct evidence.
2. Page action is classified before arrow-title extraction.
3. Unlabeled merchant needs two distinct support dimensions from order location, entity semantics, cross-OCR agreement, or exact history.
4. Business marker is at most one semantic dimension.
5. Conflict exists only between two already-qualified normalized merchants.

- [ ] **Step 4: Delegate order-page extraction to the resolver**

```kotlin
val merchant = ScreenshotMerchantEvidenceResolver.resolve(candidates)
return ScreenshotOrderPageEvidence(
    completion = null,
    merchant = merchant.evidence,
    settlementAmount = settlement.evidence,
    timestamp = rawText.extractScreenshotTransactionTimestamp(capturedAt),
    platform = platformEvidence(lines),
    productHints = productHints(lines),
    merchantConflict = merchant.conflict,
    settlementAmountConflict = settlement.conflict
)
```

Delete the old business-marker priority adjustment.

- [ ] **Step 5: Run merchant contracts**

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotMerchantEvidenceResolverTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderPageEvidenceTest"
```

Expected: PASS; `满佳喜 + 查看权益 + 27.25` produces one merchant and no merchant conflict.

- [ ] **Step 6: Commit**

```powershell
git add -- ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotMerchantEvidenceResolver.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidence.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotMerchantEvidenceResolverTest.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidenceTest.kt
git commit -m "refactor: 统一截图商户复合证据"
```

---

### Task 2: 建立商品语义目录和自动分类唯一核心

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/domain/model/CategorySemanticCatalog.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/domain/model/AutomaticCategoryDecisionCore.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/domain/model/CategoryCatalog.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/domain/model/AutomaticCategoryDecisionCoreTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/domain/model/CategoryCatalogTest.kt`

**Interfaces:**
- Consumes: explicit category, full product texts, merchant, `SourceType` and stable exact-merchant preference.
- Produces: `AutomaticCategoryDecision.Resolved` or `ReviewRequired`.

- [ ] **Step 1: Write failing precedence tests**

```kotlin
@Test
fun meituan_without_specific_evidence_defaults_to_snack_fruit() {
    val result = AutomaticCategoryDecisionCore.decide(
        AutomaticCategoryDecisionInput(
            merchant = "满佳喜超市",
            productTexts = emptyList(),
            sourceType = SourceType.MEITUAN_MONTHLY_PAY
        )
    )
    assertEquals(CategoryChoice(L1Category.FOOD, "零食水果"), result.requireChoice())
}

@Test
fun specific_products_override_meituan_fallback() {
    assertMeituanChoice("洗发水", L1Category.SHOPPING, "个护清洁")
    assertMeituanChoice("抽纸", L1Category.SHOPPING, "日用百货")
    assertMeituanChoice("感冒药", L1Category.HEALTH, "药品")
}

@Test
fun qq_candy_spicy_strip_and_ice_cream_agree() {
    val result = decideMeituan(listOf("QQ糖", "辣条", "雪糕"))
    assertEquals(CategoryChoice(L1Category.FOOD, "零食水果"), result.requireChoice())
}
```

Also assert JD and Taobao never inherit the Meituan fallback.

- [ ] **Step 2: Run the new test and confirm it fails**

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.nanzhufeng.expensecapture.domain.model.AutomaticCategoryDecisionCoreTest"
```

Expected: FAIL because the new core is missing.

- [ ] **Step 3: Implement typed semantic evidence**

```kotlin
internal enum class CategoryEvidenceKind {
    EXPLICIT, PRODUCT, MERCHANT_TYPE, PERSONAL_PREFERENCE, PLATFORM_FALLBACK
}

internal data class CategoryEvidence(
    val choice: CategoryChoice,
    val kind: CategoryEvidenceKind,
    val snippet: String
)
```

`CategorySemanticCatalog` maps at least:

- QQ糖、辣条、雪糕、零食、水果 → `食品/零食水果`
- 药店、处方药、感冒药、退烧药、胃药 → `健康/药品`
- 洗发水、护发素、沐浴露、牙膏 → `购物/个护清洁`
- 抽纸、纸巾、垃圾袋、保鲜袋 → `购物/日用百货`

It returns evidence only; it never chooses the final category.

- [ ] **Step 4: Implement certainty tiers**

```kotlin
internal data class AutomaticCategoryDecisionInput(
    val explicitChoice: CategoryChoice? = null,
    val merchant: String,
    val productTexts: List<String>,
    val sourceType: SourceType,
    val personalPreference: CategoryChoice? = null
)

internal sealed interface AutomaticCategoryDecision {
    data class Resolved(
        val choice: CategoryChoice,
        val acceptedEvidence: List<CategoryEvidence>
    ) : AutomaticCategoryDecision

    data class ReviewRequired(
        val candidates: List<CategoryChoice>,
        val evidence: List<CategoryEvidence>
    ) : AutomaticCategoryDecision
}
```

Decision order is: explicit value → direct product/merchant type → non-conflicting stable preference → Meituan fallback. The fallback is added only for `SourceType.MEITUAN_MONTHLY_PAY`. Remove `text.contains("美团")` as a platform fact.

- [ ] **Step 5: Keep `CategoryCatalog` as compatibility facade**

Keep directory, ordering and income APIs unchanged. Delegate automatic expense classification to the new core. A legacy caller that cannot handle `ReviewRequired` receives `其他消费` but must not overwrite explicit stored/imported categories.

- [ ] **Step 6: Run category contracts**

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.nanzhufeng.expensecapture.domain.model.AutomaticCategoryDecisionCoreTest" --tests "com.nanzhufeng.expensecapture.domain.model.CategoryCatalogTest"
```

Expected: PASS and existing category display order remains unchanged.

- [ ] **Step 7: Commit**

```powershell
git add -- ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/domain/model/CategorySemanticCatalog.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/domain/model/AutomaticCategoryDecisionCore.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/domain/model/CategoryCatalog.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/domain/model/AutomaticCategoryDecisionCoreTest.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/domain/model/CategoryCatalogTest.kt
git commit -m "refactor: 统一自动分类复合证据"
```

---

### Task 3: 让截图最终核心生成结构化复核建议

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/domain/capture/review/CaptureReviewModels.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidence.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderDecision.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAnalysisSummary.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderDecisionTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidenceTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAnalysisSummaryTest.kt`

**Interfaces:**
- Consumes: merchant, amount, platform, timestamp and category decisions.
- Produces: `CaptureReviewDraft`, `CaptureReviewIssue` and `ScreenshotOrderDecisionResult.reviewSuggestion`.

- [ ] **Step 1: Write failing partial-draft tests**

```kotlin
@Test
fun merchant_conflict_keeps_amount_in_review_draft() {
    val result = decide(realOrderCandidatesWithTwoQualifiedMerchants())
    assertEquals(ScreenshotLedgerAction.REVIEW_REQUIRED, result.overallAction)
    assertEquals(27.25, result.reviewSuggestion?.draft?.amount)
    assertNull(result.reviewSuggestion?.draft?.merchant)
    assertEquals(CaptureReviewIssueCode.MERCHANT_CONFLICT,
        result.reviewSuggestion?.issues?.single()?.code)
}

@Test
fun category_conflict_keeps_resolved_order_fields() {
    val result = decide(meituanOrder(products = listOf("辣条", "抽纸")))
    assertEquals("满佳喜超市", result.reviewSuggestion?.draft?.merchant)
    assertEquals(27.25, result.reviewSuggestion?.draft?.amount)
    assertEquals(CaptureReviewIssueCode.CATEGORY_CONFLICT,
        result.reviewSuggestion?.issues?.single()?.code)
}
```

- [ ] **Step 2: Run and confirm the missing model failure**

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderDecisionTest"
```

Expected: FAIL because review types are missing.

- [ ] **Step 3: Define the domain review draft and issues**

```kotlin
@Serializable
data class CaptureReviewDraft(
    val amount: Double? = null,
    val merchant: String? = null,
    val timestamp: Long? = null,
    val l1Category: L1Category? = null,
    val l2Category: String? = null,
    val sourceType: SourceType = SourceType.UNKNOWN,
    val region: Region = Region.CN,
    val eventType: EventType = EventType.EXPENSE,
    val rawText: String = ""
) {
    val canConfirmDirectly: Boolean
        get() = amount != null && amount > 0.0 && !merchant.isNullOrBlank() &&
            timestamp != null && l1Category != null && !l2Category.isNullOrBlank()
}

@Serializable
enum class CaptureReviewIssueCode {
    MERCHANT_CONFLICT, AMOUNT_CONFLICT, MISSING_MERCHANT, MISSING_AMOUNT,
    CATEGORY_CONFLICT, STATUS_UNCERTAIN, EXTRACTION_DEFECT
}

@Serializable
data class CaptureReviewIssue(
    val code: CaptureReviewIssueCode,
    val message: String,
    val candidateValues: List<String> = emptyList()
)

@Serializable
data class CaptureReviewSuggestion(
    val draft: CaptureReviewDraft,
    val issues: List<CaptureReviewIssue>
)
```

- [ ] **Step 4: Remove the first-three product truncation**

Scan every eligible distinct OCR line. Do not place `take(n)` before semantic matching. Only matched semantic snippets are retained in the final trace.

- [ ] **Step 5: Build review suggestions from independently resolved fields**

Build the draft before the all-fields-ready check. Map conflicts and missing fields to stable issue codes. User messages must name the field and candidates, for example: `识别到多个结算金额：27.25 元、1.02 元，无法确认哪个是实付款`. Do not expose `同优先级字段证据冲突`.

`NOT_TRANSACTION` returns no review suggestion. A qualified transaction with unresolved facts returns `REVIEW_REQUIRED` or `EXTRACTION_DEFECT` plus the suggestion.

- [ ] **Step 6: Extend the analysis summary codec compatibly**

Add nullable/default-empty review fields. Keep `ignoreUnknownKeys = true` and prove old JSON without review fields still decodes.

- [ ] **Step 7: Run decision and codec tests**

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderDecisionTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderPageEvidenceTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotAnalysisSummaryTest"
```

Expected: PASS; partial facts survive into review drafts.

- [ ] **Step 8: Commit**

```powershell
git add -- ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/domain/capture/review/CaptureReviewModels.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidence.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderDecision.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAnalysisSummary.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderDecisionTest.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotOrderPageEvidenceTest.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAnalysisSummaryTest.kt
git commit -m "feat: 保留截图异常复核草稿"
```

---

### Task 4: 持久化通用复核任务

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/domain/capture/review/CaptureReviewRepository.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/CaptureReviewEntity.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/CaptureReviewDao.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/data/review/RoomCaptureReviewRepository.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/data/review/RoomCaptureReviewRepositoryTest.kt`
- Modify: `app/src/androidTest/java/com/nanzhufeng/expensecapture/data/db/ExpenseDatabaseMigrationInstrumentedTest.kt`

**Interfaces:**
- Produces one durable task per `(sourceKind, sourceEvidenceId)` and pending flows.

- [ ] **Step 1: Write failing idempotency/state tests**

```kotlin
@Test
fun same_evidence_creates_one_pending_case() = runTest {
    repository.createPending(reviewCase(taskKey = "screenshot:251"))
    repository.createPending(reviewCase(taskKey = "screenshot:251"))
    assertEquals(1, repository.listPending().size)
}

@Test
fun user_rejection_resolves_without_deleting_evidence_reference() = runTest {
    repository.createPending(reviewCase(taskKey = "screenshot:251"))
    repository.markUserRejected("screenshot:251", 2_000L)
    assertTrue(repository.listPending().isEmpty())
    assertEquals(251L, repository.get("screenshot:251")?.sourceEvidenceId)
}
```

- [ ] **Step 2: Run and confirm failure**

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.review.RoomCaptureReviewRepositoryTest"
```

Expected: FAIL because repository and entity are missing.

- [ ] **Step 3: Define durable models**

```kotlin
enum class CaptureReviewSourceKind { SCREENSHOT, NOTIFICATION, MANUAL_IMAGE, TABLE_ROW }
enum class CaptureReviewState { PENDING, IMPORTED_CONFIRMED, IMPORTED_EDITED, USER_REJECTED }

data class CaptureReviewCase(
    val taskKey: String,
    val sourceKind: CaptureReviewSourceKind,
    val sourceEvidenceId: Long,
    val state: CaptureReviewState,
    val reasonCode: CaptureReviewIssueCode,
    val reasonMessage: String,
    val draft: CaptureReviewDraft,
    val issues: List<CaptureReviewIssue>,
    val linkedExpenseId: Long? = null,
    val createdAt: Long,
    val updatedAt: Long
)
```

Repository methods: `observePending()`, `observePendingCount()`, `get()`, `createPending()`, `completeImported()` and `markUserRejected()`.

```kotlin
interface CaptureReviewRepository {
    fun observePending(): Flow<List<CaptureReviewCase>>
    fun observePendingCount(): Flow<Int>
    suspend fun get(taskKey: String): CaptureReviewCase?
    suspend fun createPending(case: CaptureReviewCase): Boolean
    suspend fun completeImported(
        taskKey: String,
        edited: Boolean,
        expenseId: Long,
        duplicate: Boolean,
        reason: String,
        now: Long
    )
    suspend fun markUserRejected(taskKey: String, now: Long)
}
```

- [ ] **Step 4: Add Room entity and DAO**

The entity stores task key, source kind/evidence ID, state, reason, `draftJson`, `issuesJson`, linked expense ID and timestamps. Indices:

```kotlin
@Entity(
    tableName = "capture_review_cases",
    indices = [
        Index(value = ["sourceKind", "sourceEvidenceId"], unique = true),
        Index(value = ["state", "createdAt"])
    ]
)
data class CaptureReviewEntity(
    @PrimaryKey val taskKey: String,
    val sourceKind: CaptureReviewSourceKind,
    val sourceEvidenceId: Long,
    val state: CaptureReviewState,
    val reasonCode: CaptureReviewIssueCode,
    val reasonMessage: String,
    val draftJson: String,
    val issuesJson: String,
    val linkedExpenseId: Long?,
    val createdAt: Long,
    val updatedAt: Long
)
```

DAO uses `INSERT OR IGNORE` and queries pending rows by `createdAt DESC, taskKey DESC`.

- [ ] **Step 5: Add database version 20 and migration 19→20**

Create `capture_review_cases` with the exact entity columns and both indices. Add the entity, `captureReviewDao()` and `MIGRATION_19_20` to `MIGRATIONS`.

```kotlin
val MIGRATION_19_20 = object : Migration(19, 20) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS capture_review_cases (
                taskKey TEXT NOT NULL PRIMARY KEY,
                sourceKind TEXT NOT NULL,
                sourceEvidenceId INTEGER NOT NULL,
                state TEXT NOT NULL,
                reasonCode TEXT NOT NULL,
                reasonMessage TEXT NOT NULL,
                draftJson TEXT NOT NULL,
                issuesJson TEXT NOT NULL,
                linkedExpenseId INTEGER,
                createdAt INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_capture_review_cases_sourceKind_sourceEvidenceId ON capture_review_cases (sourceKind, sourceEvidenceId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_capture_review_cases_state_createdAt ON capture_review_cases (state, createdAt)")
    }
}
```

- [ ] **Step 6: Verify JVM repository and Android migration compilation**

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.review.RoomCaptureReviewRepositoryTest" compileDebugAndroidTestKotlin
```

Expected: PASS; the instrumented migration test asserts table columns and indices.

- [ ] **Step 7: Commit**

```powershell
git add -- ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/domain/capture/review/CaptureReviewRepository.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/db/CaptureReviewEntity.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/db/CaptureReviewDao.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/review/RoomCaptureReviewRepository.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/db/AppDatabase.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/review/RoomCaptureReviewRepositoryTest.kt ExpenseCaptureSystem/app/src/androidTest/java/com/nanzhufeng/expensecapture/data/db/ExpenseDatabaseMigrationInstrumentedTest.kt
git commit -m "feat: 持久化自动录入复核任务"
```

---

### Task 5: 截图证据协调器幂等创建复核任务

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinator.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAutoCaptureManager.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinatorTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotPrivateEvidenceFlowTest.kt`

**Interfaces:**
- Produces: `ScreenshotCaptureFeedback(decision, userFacingReason, reviewTaskKey)`.

- [ ] **Step 1: Write failing coordinator tests**

Assert a qualified merchant conflict saves evidence first, creates exactly `screenshot:<evidenceId>`, and returns the task key. Assert an ordinary image returns `IGNORED` with no task.

- [ ] **Step 2: Run and confirm failure**

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinatorTest"
```

Expected: FAIL because feedback has no task key.

- [ ] **Step 3: Extend feedback and persist after evidence insertion**

```kotlin
data class ScreenshotCaptureFeedback(
    val decision: ScreenshotCaptureDecision,
    val userFacingReason: String,
    val reviewTaskKey: String? = null
)
```

When analysis needs review, update the evidence, create one pending case from the structured suggestion, then return its key. If evidence insertion fails, report system failure and do not create a dangling review task.

```kotlin
val suggestion = analysis.orderDecision.reviewSuggestion
val taskKey = suggestion?.let { "screenshot:$evidenceId" }
if (suggestion != null) {
    val issue = suggestion.issues.first()
    val now = nowMillis()
    reviewRepository.createPending(
        CaptureReviewCase(
            taskKey = taskKey!!,
            sourceKind = CaptureReviewSourceKind.SCREENSHOT,
            sourceEvidenceId = evidenceId,
            state = CaptureReviewState.PENDING,
            reasonCode = issue.code,
            reasonMessage = issue.message,
            draft = suggestion.draft,
            issues = suggestion.issues,
            createdAt = now,
            updatedAt = now
        )
    )
}
return@withWritePermit ScreenshotCaptureFeedback(
    decision = ScreenshotCaptureDecision.REQUIRES_REVIEW,
    userFacingReason = suggestion?.issues?.firstOrNull()?.message ?: analysis.reason,
    reviewTaskKey = taskKey
)
```

- [ ] **Step 4: Preserve first-feedback ownership**

Do not alter preflight OCR, `ScreenshotFeedbackCoordinator`, timing window or `showProcessingAt`. Only final `REQUIRES_REVIEW` handling may call the review prompt interface.

- [ ] **Step 5: Run evidence and 0.8-second contracts**

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinatorTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotPrivateEvidenceFlowTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotFeedbackCoordinatorTest"
```

Expected: PASS with unchanged first-prompt timing assertions.

- [ ] **Step 6: Commit**

```powershell
git add -- ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinator.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAutoCaptureManager.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotEvidenceCoordinatorTest.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotPrivateEvidenceFlowTest.kt
git commit -m "feat: 截图异常转持久化复核"
```

---

### Task 6: 实现确认、修改、不录入和稍后处理

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/domain/capture/review/CaptureReviewCoordinator.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/domain/capture/review/CaptureReviewCoordinatorTest.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/review/RoomCaptureReviewRepository.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/ScreenshotEvidenceDao.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/db/NotificationEvidenceDao.kt`

**Interfaces:**
- Consumes: review repository and `LedgerMutationService`.
- Produces: `Imported`, `Duplicate`, `NeedsFields`, `RejectedByUser` or `SystemFailure`.

```kotlin
sealed interface CaptureReviewActionResult {
    data class Imported(val expenseId: Long) : CaptureReviewActionResult
    data class Duplicate(val expenseId: Long) : CaptureReviewActionResult
    data class NeedsFields(val fields: Set<String>) : CaptureReviewActionResult
    data object RejectedByUser : CaptureReviewActionResult
    data class SystemFailure(val reason: String) : CaptureReviewActionResult
}

```

- [ ] **Step 1: Write failing action tests**

Test that incomplete drafts never write, direct confirmation writes through `recordAutomaticEvent` once, edited confirmation stores `IMPORTED_EDITED`, dismiss remains pending, and explicit rejection never calls mutations.

- [ ] **Step 2: Run and confirm failure**

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewCoordinatorTest"
```

Expected: FAIL because the coordinator is missing.

- [ ] **Step 3: Implement one guarded user-action use case**

```kotlin
suspend fun confirm(
    taskKey: String,
    editedDraft: CaptureReviewDraft? = null
): CaptureReviewActionResult = mutationGate.withWritePermit {
    val case = repository.get(taskKey)
        ?: return@withWritePermit CaptureReviewActionResult.SystemFailure("待核对记录不存在")
    if (case.state != CaptureReviewState.PENDING) {
        return@withWritePermit when (case.state) {
            CaptureReviewState.USER_REJECTED -> CaptureReviewActionResult.RejectedByUser
            CaptureReviewState.IMPORTED_CONFIRMED,
            CaptureReviewState.IMPORTED_EDITED -> case.linkedExpenseId
                ?.let { CaptureReviewActionResult.Imported(it) }
                ?: CaptureReviewActionResult.SystemFailure("已完成复核缺少关联流水")
            CaptureReviewState.PENDING -> error("unreachable")
        }
    }
    val draft = editedDraft ?: case.draft
    val missing = draft.missingRequiredFields()
    if (missing.isNotEmpty()) return@withWritePermit CaptureReviewActionResult.NeedsFields(missing)
    when (val result = mutations.recordAutomaticEvent(
        draft.toParsedExpenseEvent(), case.automaticPolicy()
    )) {
        is LedgerMutationResult.Created -> completeImported(case, result.expenseId, editedDraft != null)
        is LedgerMutationResult.Duplicate -> completeDuplicate(case, result.expenseId, editedDraft != null)
        is LedgerMutationResult.Rejected -> CaptureReviewActionResult.SystemFailure(result.reason)
        else -> CaptureReviewActionResult.SystemFailure("复核写入返回了不支持的结果")
    }
}
```

Add these exact conversion helpers beside the coordinator:

```kotlin
private fun CaptureReviewDraft.missingRequiredFields(): Set<String> = buildSet {
    if (amount == null || amount <= 0.0) add("amount")
    if (merchant.isNullOrBlank()) add("merchant")
    if (timestamp == null) add("timestamp")
    if (l1Category == null || l2Category.isNullOrBlank()) add("category")
}

private fun CaptureReviewDraft.toParsedExpenseEvent(): ParsedExpenseEvent = ParsedExpenseEvent(
    amount = requireNotNull(amount),
    merchant = requireNotNull(merchant),
    normalizedMerchant = MerchantNormalizer.normalize(requireNotNull(merchant)),
    rawText = rawText,
    l1Category = requireNotNull(l1Category),
    l2Category = requireNotNull(l2Category),
    region = region,
    timestamp = requireNotNull(timestamp),
    sourceType = sourceType,
    eventType = eventType,
    confidence = 1.0,
    ledgerNote = ""
)

private fun CaptureReviewCase.automaticPolicy(): AutomaticEventPolicy = when (sourceKind) {
    CaptureReviewSourceKind.SCREENSHOT -> AutomaticEventPolicy.SCREENSHOT_WINDOW
    CaptureReviewSourceKind.NOTIFICATION,
    CaptureReviewSourceKind.MANUAL_IMAGE,
    CaptureReviewSourceKind.TABLE_ROW -> AutomaticEventPolicy.STANDARD_WINDOW
}

private suspend fun completeImported(
    case: CaptureReviewCase,
    expenseId: Long,
    edited: Boolean
): CaptureReviewActionResult.Imported {
    repository.completeImported(
        taskKey = case.taskKey,
        edited = edited,
        expenseId = expenseId,
        duplicate = false,
        reason = "用户确认录入",
        now = nowMillis()
    )
    return CaptureReviewActionResult.Imported(expenseId)
}

private suspend fun completeDuplicate(
    case: CaptureReviewCase,
    expenseId: Long,
    edited: Boolean
): CaptureReviewActionResult.Duplicate {
    repository.completeImported(
        taskKey = case.taskKey,
        edited = edited,
        expenseId = expenseId,
        duplicate = true,
        reason = "用户确认后发现该流水已存在",
        now = nowMillis()
    )
    return CaptureReviewActionResult.Duplicate(expenseId)
}
```

`reject()` updates only review state. `dismiss()` must never mark rejection.

- [ ] **Step 4: Resolve review and source evidence atomically after successful mutation**

Implement `RoomCaptureReviewRepository.completeImported()` with `RoomDatabase.withTransaction`. In the same transaction, update the review state/link and the referenced screenshot or notification evidence to imported/duplicate with the supplied reason. Original OCR and analysis stay unchanged. If the transaction fails, return a system error and leave the review task pending for recovery.

- [ ] **Step 5: Run action and mutation boundary tests**

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewCoordinatorTest" --tests "com.nanzhufeng.expensecapture.data.repository.RoomLedgerMutationServiceTest"
```

Expected: PASS; double confirmation cannot insert twice.

- [ ] **Step 6: Commit**

```powershell
git add -- ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/domain/capture/review/CaptureReviewCoordinator.kt ExpenseCaptureSystem/app/src/test/java/com/nanzhufeng/expensecapture/domain/capture/review/CaptureReviewCoordinatorTest.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/review/RoomCaptureReviewRepository.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/db/ScreenshotEvidenceDao.kt ExpenseCaptureSystem/app/src/main/java/com/nanzhufeng/expensecapture/data/db/NotificationEvidenceDao.kt
git commit -m "feat: 统一待核对用户操作"
```

---

### Task 7: 增加 App 内待核对入口和轻量复核界面

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/CaptureReviewViewModel.kt`
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/review/CaptureReviewScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/HomeViewModel.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/home/HomeScreen.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ui/navigation/AppNavigationState.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/viewmodel/AppNavigationViewModel.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/CaptureReviewViewModelTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/HomeViewModelTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/viewmodel/AppNavigationViewModelTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/ui/home/HomeInteractionContractTest.kt`

- [ ] **Step 1: Write failing state and navigation tests**

Assert pending count 0 hides the entry, count 2 exposes `待核对 2 笔`, review overlay is singleton, system back closes the overlay without resolving tasks.

- [ ] **Step 2: Run and confirm failure**

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.nanzhufeng.expensecapture.viewmodel.CaptureReviewViewModelTest" --tests "com.nanzhufeng.expensecapture.viewmodel.HomeViewModelTest" --tests "com.nanzhufeng.expensecapture.viewmodel.AppNavigationViewModelTest" --tests "com.nanzhufeng.expensecapture.ui.home.HomeInteractionContractTest"
```

Expected: FAIL because pending count and review overlay are missing.

- [ ] **Step 3: Combine pending count into `HomeUiState`**

Inject `CaptureReviewRepository` into `HomeViewModel` and combine `observePendingCount()` with existing ledger reads. No composable may access DAO directly.

- [ ] **Step 4: Add conditional compact home entry**

Compose it only when count is positive. Copy: `待核对 N 笔` and `查看识别问题并决定是否录入`. Reuse shared cards, modal color and touch targets.

```kotlin
if (state.pendingReviewCount > 0) {
    item {
        PendingReviewEntry(
            count = state.pendingReviewCount,
            onClick = onOpenCaptureReviews
        )
    }
}
```

- [ ] **Step 5: Add singleton navigation overlay**

```kotlin
data object CaptureReviews : AppOverlay {
    override val saveableKey: String = "overlay:capture-reviews"
}
```

Handle it in `MainActivity`’s exhaustive overlay `when`; do not add an Activity boolean.

- [ ] **Step 6: Implement list and editable modal**

Newest first. Show the human reason before merchant, amount, time, category and source. Buttons:

- complete draft: `确认录入`
- incomplete draft: `补充后录入`
- always available: `修改后录入`、`不录入`
- closing: invoke dismiss and keep pending

The edit form owns text input only; `MoneyText` remains display-only.

- [ ] **Step 7: Run UI state contracts**

Use the same command as Step 2. Expected: PASS.

- [ ] **Step 8: Commit**

Stage only the listed UI, ViewModel, navigation and test files, then:

```powershell
git commit -m "feat: 增加待核对消费入口"
```

---

### Task 8: 后台可操作提示与通知降级

**Files:**
- Create: `app/src/main/java/com/nanzhufeng/expensecapture/ui/capture/review/CaptureReviewPromptPresenter.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotAutoCaptureManager.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/ExpenseCaptureApplication.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt`
- Create: `app/src/test/java/com/nanzhufeng/expensecapture/ui/capture/review/CaptureReviewPromptPolicyTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/screenshot/ScreenshotFeedbackCoordinatorTest.kt`

- [ ] **Step 1: Write failing prompt policy tests**

```kotlin
assertEquals(PromptSurface.IN_APP, policy.choose(true, true))
assertEquals(PromptSurface.OVERLAY, policy.choose(false, true))
assertEquals(PromptSurface.NOTIFICATION, policy.choose(false, false))
```

Also call `present("screenshot:251")` twice and assert one visible prompt.

- [ ] **Step 2: Run and confirm failure**

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.nanzhufeng.expensecapture.ui.capture.review.CaptureReviewPromptPolicyTest"
```

Expected: FAIL because prompt types are missing.

- [ ] **Step 3: Implement surface selection and bounded key dedup**

Foreground opens the in-App route. Background with overlay permission shows a separate touchable overlay. Without permission, post a notification. Room remains the truth after process death.

```kotlin
internal enum class PromptSurface { IN_APP, OVERLAY, NOTIFICATION }

internal object CaptureReviewPromptPolicy {
    fun choose(isForeground: Boolean, canDrawOverlay: Boolean): PromptSurface = when {
        isForeground -> PromptSurface.IN_APP
        canDrawOverlay -> PromptSurface.OVERLAY
        else -> PromptSurface.NOTIFICATION
    }
}
```

- [ ] **Step 4: Implement the background card**

Do not make `ScreenshotCaptureOverlay` touchable. The new card displays `这笔消费需要确认`, the first issue, `打开核对` and `稍后`. “稍后” removes only the view. “打开核对” launches `MainActivity` with `EXTRA_CAPTURE_REVIEW_TASK_KEY` and `NEW_TASK | SINGLE_TOP`.

- [ ] **Step 5: Add notification fallback and deep-link handling**

Notification copy: `南枫记：有一笔消费需要确认`. It may open the review task but never auto-confirm. `onCreate/onNewIntent` forwards the key into navigation.

On Android 8+, use channel ID `capture_review`, channel name `消费待核对`, and importance `HIGH`. Derive the notification ID from the stable task key so the same task replaces its earlier notification. If notification permission is unavailable, keep the Room task and home entry and do not report that the prompt was delivered.

- [ ] **Step 6: Run prompt and first-feedback tests**

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.nanzhufeng.expensecapture.ui.capture.review.CaptureReviewPromptPolicyTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotFeedbackCoordinatorTest"
```

Expected: PASS with unchanged 0.8-second timing tests.

- [ ] **Step 7: Commit**

Stage only Task 8 files and commit:

```powershell
git commit -m "feat: 增加截图复核交互提示"
```

---

### Task 9: 接通通知、手动图片、表格和完整备份

**Files:**
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/notification/NotificationCaptureEvaluator.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/notification/NotificationCaptureCoordinator.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/parser/NotificationParser.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/parser/ImageTextExpenseParsingEngine.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/CsvImporter.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/XlsxImporter.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/importexport/ImportedExpenseCategoryResolver.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/FullBackupArchive.kt`
- Modify: `app/src/main/java/com/nanzhufeng/expensecapture/data/backup/RoomFullBackupRestoreStore.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/notification/NotificationCaptureEvaluatorTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/notification/NotificationCaptureCoordinatorTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/parser/NotificationParserTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/parser/ImageTextExpenseParserTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/CsvImporterTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/XlsxImporterTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/importexport/ManualImagePrivateEvidenceTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/backup/FullBackupRepositoryTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/data/backup/RoomFullBackupRestoreStoreTest.kt`
- Modify: `app/src/test/java/com/nanzhufeng/expensecapture/architecture/ModuleDependencyBoundaryContractTest.kt`

- [ ] **Step 1: Write failing notification and backup tests**

```kotlin
@Test
fun pending_status_with_transaction_structure_requires_review() {
    val result = NotificationCaptureEvaluator.evaluate(
        payload(title = "支付处理中", text = "满佳喜超市 27.25元 订单号123")
    )
    assertEquals(NotificationCaptureDecision.REQUIRES_REVIEW, result.decision)
    assertEquals(CaptureReviewIssueCode.STATUS_UNCERTAIN,
        result.reviewSuggestion?.issues?.single()?.code)
}

@Test
fun full_backup_preserves_review_states() = runTest {
    val restored = roundTripBackup(listOf(pendingReview(), userRejectedReview()))
    assertEquals(
        listOf(CaptureReviewState.PENDING, CaptureReviewState.USER_REJECTED),
        restored.map { it.state }
    )
}
```

- [ ] **Step 2: Run and confirm failure**

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.notification.NotificationCaptureEvaluatorTest" --tests "com.nanzhufeng.expensecapture.data.notification.NotificationCaptureCoordinatorTest" --tests "com.nanzhufeng.expensecapture.data.backup.FullBackupRepositoryTest"
```

Expected: FAIL because state text hard-rejects and backup omits review rows.

- [ ] **Step 3: Convert qualified status anomalies to review**

A pending/failure word creates review only when the same payload also has transaction structure. A lone status word cannot trigger a popup. Save notification evidence first, then create one `notification:<evidenceId>` task.

- [ ] **Step 4: Reuse category and review contracts in other inputs**

Manual image uses the same category core and renders issues inside its existing review page, not a second system overlay. CSV/XLSX explicit categories remain exact; missing/conflicting rows receive row diagnostics and batch processing continues without per-row overlay.

- [ ] **Step 5: Extend full backup compatibly**

Add `captureReviews: List<FullBackupCaptureReview> = emptyList()`. Restore review rows after their source evidence. Preserve state, reason, draft JSON, linked expense and timestamps exactly; do not reclassify during restore.

```kotlin
// Add this parameter to the existing FullBackupPayload constructor.
val captureReviews: List<FullBackupCaptureReview> = emptyList()

@Serializable
data class FullBackupCaptureReview(
    val taskKey: String,
    val sourceKind: CaptureReviewSourceKind,
    val sourceEvidenceId: Long,
    val state: CaptureReviewState,
    val reasonCode: CaptureReviewIssueCode,
    val reasonMessage: String,
    val draftJson: String,
    val issuesJson: String,
    val linkedExpenseId: Long?,
    val createdAt: Long,
    val updatedAt: Long
)
```

- [ ] **Step 6: Add architecture assertions**

Use existing contract-test helpers to prove:

- review UI does not depend on DAO
- automatic production callers use `AutomaticCategoryDecisionCore`
- `CaptureReviewPromptPresenter` contains no field/category decision
- backup restore does not call automatic classification

- [ ] **Step 7: Run cross-entry contracts**

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.notification.NotificationCaptureEvaluatorTest" --tests "com.nanzhufeng.expensecapture.data.notification.NotificationCaptureCoordinatorTest" --tests "com.nanzhufeng.expensecapture.data.importexport.ManualImagePrivateEvidenceTest" --tests "com.nanzhufeng.expensecapture.data.backup.FullBackupRepositoryTest" --tests "com.nanzhufeng.expensecapture.architecture.ModuleDependencyBoundaryContractTest"
```

Expected: PASS; import and backup explicit categories remain unchanged.

- [ ] **Step 8: Commit**

Stage only Task 9 files and commit:

```powershell
git commit -m "feat: 统一自动录入复核入口"
```

---

### Task 10: 治理文档、完整构建、覆盖安装和新截图验收

**Files:**
- Modify: `docs/architecture-governance.md`
- Read only: `docs/CURRENT_HANDOFF.md`
- Read only: `docs/next-codex-prompt.md`
- Verify: focused JVM, all JVM, Android test compilation, Debug APK, emulator, OPPO when connected.

- [ ] **Step 1: Update the clean ownership map and protect dirty handoff files**

Add owners for screenshot merchant evidence, automatic category decision and capture review to `docs/architecture-governance.md`. Read the current handoff files only to detect conflicts. Do not modify or stage their protected pre-existing changes in this plan; report the new handoff facts in the final response unless 南烛枫 explicitly authorizes a later merge.

- [ ] **Step 2: Run focused regression in the source tree**

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotMerchantEvidenceResolverTest" --tests "com.nanzhufeng.expensecapture.domain.model.AutomaticCategoryDecisionCoreTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotOrderDecisionTest" --tests "com.nanzhufeng.expensecapture.data.screenshot.ScreenshotEvidenceCoordinatorTest" --tests "com.nanzhufeng.expensecapture.domain.capture.review.CaptureReviewCoordinatorTest" --tests "com.nanzhufeng.expensecapture.viewmodel.CaptureReviewViewModelTest" --tests "com.nanzhufeng.expensecapture.data.notification.NotificationCaptureCoordinatorTest" --tests "com.nanzhufeng.expensecapture.data.backup.FullBackupRepositoryTest"
```

Expected: PASS. A Chinese-path tooling failure is recorded separately from a product test failure.

- [ ] **Step 3: Create one fresh ASCII mirror without overwrite or deletion**

Target: `C:\nfg-ecs-composite-review-20260715`.

```powershell
if (Test-Path -LiteralPath 'C:\nfg-ecs-composite-review-20260715') { throw 'ASCII mirror already exists; stop instead of overwriting it' }
New-Item -ItemType Directory -Path 'C:\nfg-ecs-composite-review-20260715'
robocopy 'C:\Users\Administrator\Documents\软件开发\ExpenseCaptureSystem' 'C:\nfg-ecs-composite-review-20260715' /E /XD .gradle build app\build .git /XF local.properties
```

Copy `local.properties` separately only if present. Do not use `/MIR`, `/PURGE` or cleanup flags.

- [ ] **Step 4: Run complete build in the ASCII mirror**

```powershell
Set-Location 'C:\nfg-ecs-composite-review-20260715'
.\gradlew.bat testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug --rerun-tasks
```

Expected: all JVM tests pass, Android test Kotlin compiles, and `app\build\outputs\apk\debug\app-debug.apk` exists. Record test counts and SHA-256. This is not device validation.

- [ ] **Step 5: Cover-install and minimally verify emulator**

```powershell
adb -s emulator-5554 install -r 'C:\nfg-ecs-composite-review-20260715\app\build\outputs\apk\debug\app-debug.apk'
adb -s emulator-5554 shell am force-stop com.nanzhufeng.expensecapture
adb -s emulator-5554 shell monkey -p com.nanzhufeng.expensecapture -c android.intent.category.LAUNCHER 1
```

Use only App-owned temporary review fixtures created by the test and delete only those fixtures through the App test API. Verify: zero hides entry, one shows entry, close remains pending, explicit rejection resolves, confirmation writes once in the isolated fixture.

- [ ] **Step 6: Cover-install OPPO if connected**

Run `adb devices -l`. If `3B157F009E800000` is connected and authorized:

```powershell
adb -s 3B157F009E800000 install -r 'C:\nfg-ecs-composite-review-20260715\app\build\outputs\apk\debug\app-debug.apk'
```

If absent, record OPPO not connected and continue. Never target Find N5.

- [ ] **Step 7: Validate one new OPPO screenshot only after 南烛枫 captures it**

Read only the new MediaStore row, its `screenshot_evidence`, `analysisSummary`, `decisionReason`, matching review task and linked ledger result. Acceptance:

- `满佳喜超市 + 查看权益` resolves the merchant
- specific snack products or Meituan no-counterevidence fallback resolves `零食水果`
- one deliberately unresolved qualified order creates one clear prompt and one task
- close keeps pending; user confirmation/rejection applies exactly once
- no old image replay, ledger deletion, database edit or Find N5 interaction

- [ ] **Step 8: Final checks and documentation commit**

```powershell
git diff --check
git status --short
git diff --cached --name-status
```

Stage only `docs/architecture-governance.md`; leave both protected handoff files untouched. Commit:

```powershell
git add -- ExpenseCaptureSystem/docs/architecture-governance.md
git commit -m "docs: 记录复合证据与复核验收"
```

Final report must separate: implemented code, focused contracts, full JVM/Android compilation/build, emulator result, OPPO result and remaining risks. Stop after reporting.

---

## Completion Criteria

- Page actions are excluded before merchant competition; weak merchants need two independent dimensions.
- `AutomaticCategoryDecisionCore` owns automatic classification; Meituan fallback never overrides drugs, personal care, daily goods or explicit values.
- Qualified order conflicts, missing fields, category conflicts and suspicious status create review tasks instead of being dropped.
- Ordinary screenshots stay silent, duplicates do not write, system errors remain specific.
- Review tasks survive process restart, are idempotent, remain pending on close, reject without writing, and confirm once with evidence linking.
- Home shows the review entry only when needed; background presentation failure cannot lose the task.
- Notifications, manual images, tables and backup obey their entry contracts without parallel classification.
- Pending and rejected review states round-trip through full backup and are never treated as cache.
- Verification levels remain separate; no new OPPO screenshot means no real screenshot acceptance claim.
