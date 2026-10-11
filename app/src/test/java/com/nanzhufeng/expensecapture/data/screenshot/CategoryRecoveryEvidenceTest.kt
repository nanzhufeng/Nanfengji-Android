package com.nanzhufeng.expensecapture.data.screenshot

import android.app.Application
import com.nanzhufeng.expensecapture.data.db.ExpenseEntity
import com.nanzhufeng.expensecapture.data.db.CaptureReviewEntity
import com.nanzhufeng.expensecapture.domain.capture.review.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import com.nanzhufeng.expensecapture.domain.model.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34])
class CategoryRecoveryEvidenceTest {
    private fun row() = ExpenseEntity(id = 7, amount = 12.34, merchant = "PRIVATE_MERCHANT",
        normalizedMerchant = "PRIVATE_MERCHANT", rawText = "PRIVATE_NOTE", l1Category = L1Category.FOOD,
        l2Category = "零食水果", region = Region.CN, timestamp = 1000, source = SourceType.CSV,
        confidence = 1.0, eventType = EventType.EXPENSE, includedInSpending = true, createdAt = 900, updatedAt = 950, dedupGroupId = "fixture")

    @Test fun preservedLegacyCorrectionsAndRepairRecordsAreAvailableWithoutBusinessText() {
        val legacy = com.nanzhufeng.expensecapture.data.db.LedgerLearningCorrectionEntity(id = 8, expenseId = 7,
            evidenceId = 0, originalL1 = L1Category.FOOD, originalL2 = "外卖", correctedL1 = L1Category.FOOD,
            correctedL2 = "早中晚餐", normalizedMerchant = "PRIVATE_MERCHANT", merchantSemantic = "PRIVATE_MERCHANT",
            productSemantic = "PRIVATE_NOTE", changedFields = "CATEGORY", createdAt = 20)
        val patch = com.nanzhufeng.expensecapture.domain.ledger.mutation.CategoryMigrationRecoveryPatch(7,
            CategoryChoice(L1Category.FOOD, "烟酒茶"), CategoryChoice(L1Category.FOOD, "零食水果"), 950, row().categoryRecoveryIdentity())
        val lines = categoryRecoveryEvidenceLines(listOf(row()), emptyList(), legacyCorrections = listOf(legacy), repairRecords = listOf(patch)).toList()
        val header = org.json.JSONObject(lines.first()); assertEquals(1, header.getInt("legacyCorrectionRows")); assertEquals(1, header.getInt("repairRows"))
        val restored = lines.map { org.json.JSONObject(it) }.single { it.getString("kind") == "repairRecord" }
        assertEquals("零食水果", restored.getString("restoredL2")); assertEquals(7, restored.getInt("expenseId"))
        val original = lines.map { org.json.JSONObject(it) }.single { it.getString("kind") == "legacyCorrection" }
        assertEquals("早中晚餐", original.getString("correctedL2"))
        assertFalse(lines.joinToString().contains("PRIVATE_MERCHANT")); assertFalse(lines.joinToString().contains("PRIVATE_NOTE"))
    }

    @Test fun onlyUneditedConfirmedNonDuplicateDraftsAreOriginalSaveEvidence() {
        val draft = Json.encodeToString(CaptureReviewDraft(l1Category = L1Category.FOOD, l2Category = "外卖"))
        val confirmed = CaptureReviewEntity("fixture", CaptureReviewSourceKind.SCREENSHOT, 1,
            CaptureReviewState.IMPORTED_CONFIRMED, CaptureReviewIssueCode.CATEGORY_CONFLICT, "已确认录入",
            draft, "[]", 7, 10, 20)
        val lines = categoryRecoveryEvidenceLines(emptyList(), emptyList(), reviews = listOf(confirmed,
            confirmed.copy(taskKey = "edited", state = CaptureReviewState.IMPORTED_EDITED),
            confirmed.copy(taskKey = "duplicate", reasonMessage = "已关联重复流水"))).toList()
        val header = org.json.JSONObject(lines.first()); assertEquals(1, header.getInt("confirmedDraftRows"))
        val proof = org.json.JSONObject(lines.last()); assertEquals("外卖", proof.getString("l2")); assertEquals(7L, proof.getLong("expenseId"))
    }

    @Test fun otherAppsCannotReadIncidentEvidence() {
        CategoryRecoveryReadPolicy.requireAllowed(2000, 11000)
        CategoryRecoveryReadPolicy.requireAllowed(11000, 11000)
        assertTrue(runCatching { CategoryRecoveryReadPolicy.requireAllowed(11001, 11000) }.exceptionOrNull() is SecurityException)
    }

    @Test fun identityPreservesCategoryOnlyChangesAndDetectsChangesToActualRecords() {
        val original = row(); val identity = original.categoryRecoveryIdentity()
        assertEquals(identity, original.copy(l2Category = "烟酒茶").categoryRecoveryIdentity())
        for (changed in listOf(original.copy(amount = 20.0), original.copy(timestamp = 1001),
            original.copy(rawText = "changed"), original.copy(accountName = "changed"),
            original.copy(userCorrected = true))) assertNotEquals(identity, changed.categoryRecoveryIdentity())
    }

    @Test fun outputContainsNoBusinessTextOrAmountsAndDoesNotRewriteCategories() {
        val lines = categoryRecoveryEvidenceLines(listOf(row()), emptyList()).toList()
        val output = lines.joinToString("\n")
        assertFalse(output.contains("PRIVATE_MERCHANT")); assertFalse(output.contains("PRIVATE_NOTE")); assertFalse(output.contains("12.34"))
        val evidence = org.json.JSONObject(lines.last())
        assertEquals(7L, evidence.getLong("id")); assertEquals("零食水果", evidence.getString("l2"))
        assertEquals(950L, evidence.getLong("updatedAt"))
    }
}
