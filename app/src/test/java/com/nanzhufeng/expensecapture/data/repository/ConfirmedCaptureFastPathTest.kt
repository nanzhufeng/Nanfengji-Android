package com.nanzhufeng.expensecapture.data.repository

import android.app.Application
import androidx.room.Room
import androidx.room.withTransaction
import com.nanzhufeng.expensecapture.data.db.AppDatabase
import com.nanzhufeng.expensecapture.data.evidence.DetachedEvidenceLinks
import com.nanzhufeng.expensecapture.data.exchangerate.ExpenseRateSnapshotPreparer
import com.nanzhufeng.expensecapture.data.review.RoomCaptureReviewRepository
import com.nanzhufeng.expensecapture.domain.capture.review.*
import com.nanzhufeng.expensecapture.domain.model.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ConfirmedCaptureFastPathTest {
    @Test fun manualConfirmationCommitsLocalFieldsWithoutAutomaticLearningAndRemainsIdempotent() = runTest {
        val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            val mutations = RoomLedgerMutationService(db.expenseDao(), db.merchantLearningDao(), db.subscriptionDao(),
                object : LedgerTransactionRunner { override suspend fun <T> run(block: suspend () -> T): T = db.withTransaction { block() } },
                { DetachedEvidenceLinks(0, 0) }, ExpenseRateSnapshotPreparer { row, _ -> row },
                personalMemoryEnabled = { error("manual confirmation must not scan automatic learning") })
            val repo = RoomCaptureReviewRepository(db.captureReviewDao())
            repo.createPending(CaptureReviewCase("manual:1", CaptureReviewSourceKind.MANUAL_IMAGE, 1L,
                CaptureReviewState.PENDING, CaptureReviewIssueCode.MISSING_MERCHANT, "旧商户缺失",
                CaptureReviewDraft(amount = 31.0, timestamp = 1000, l1Category = L1Category.FOOD,
                    l2Category = "烟酒茶", ledgerNote = "纯净水 4.5L四瓶", userRemark = "纯净水 4.5L四瓶"),
                issues = emptyList(), createdAt = 1, updatedAt = 1))
            val coordinator = CaptureReviewCoordinator(repo, mutations)
            val result = coordinator.confirm("manual:1")
            assertTrue(result is CaptureReviewActionResult.Imported)
            val saved = db.expenseDao().findById((result as CaptureReviewActionResult.Imported).expenseId)!!
            assertEquals("烟酒茶", saved.l2Category)
            assertEquals("", saved.merchant)
            assertTrue(saved.userCorrected)
            assertEquals(result, coordinator.confirm("manual:1"))
            assertEquals(1, db.expenseDao().countAll())
        } finally { db.close() }
    }
}
