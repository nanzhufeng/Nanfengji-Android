package com.nanzhufeng.expensecapture.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nanzhufeng.expensecapture.data.screenshot.ScreenshotCaptureDecision
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** 直接验证 Room 生成的清理资格 SQL，不以 repository fake 替代。 */
@RunWith(AndroidJUnit4::class)
class EvidenceAssetDaoInstrumentedTest {
    private lateinit var database: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun clearableQueryAllowsOnlyfullyConfirmedScreenshotAssets() = runBlocking {
        val imported = insertAsset(1)
        val duplicate = insertAsset(2)
        val manualImported = insertAsset(3, EvidenceAssetSource.MANUAL_IMPORT)
        val pending = insertAsset(4)
        val rejected = insertAsset(5)
        val ignored = insertAsset(6)
        insertAsset(7) // 没有截图证据，必须排除。

        insertEvidence(imported.assetId, ScreenshotCaptureDecision.IMPORTED, linkedExpenseId = 10L)
        insertEvidence(duplicate.assetId, ScreenshotCaptureDecision.DUPLICATE, linkedExpenseId = 11L)
        // 手动多流水导入可以已确认但不对应单条流水，不能被 linkedExpenseId=null 误伤。
        insertEvidence(manualImported.assetId, ScreenshotCaptureDecision.IMPORTED, linkedExpenseId = null)
        insertEvidence(pending.assetId, ScreenshotCaptureDecision.IMPORTED, linkedExpenseId = 12L)
        insertEvidence(pending.assetId, ScreenshotCaptureDecision.REJECTED_PENDING, linkedExpenseId = 12L)
        insertEvidence(rejected.assetId, ScreenshotCaptureDecision.REJECTED_FAILURE, linkedExpenseId = 13L)
        insertEvidence(ignored.assetId, ScreenshotCaptureDecision.IGNORED, linkedExpenseId = 14L)

        val clearable = database.evidenceAssetDao().listClearableAvailableAssets()

        assertEquals(
            setOf(imported.assetId, duplicate.assetId, manualImported.assetId),
            clearable.map { it.assetId }.toSet()
        )
    }

    private suspend fun insertAsset(index: Int, source: EvidenceAssetSource = EvidenceAssetSource.AUTO_SCREENSHOT): EvidenceAssetEntity {
        val hash = index.toString(16).padStart(64, '0')
        return EvidenceAssetEntity(
            assetId = "asset-$index",
            sha256 = hash,
            relativePath = "originals/$hash.png",
            mimeType = "image/png",
            extension = "png",
            byteSize = 1L,
            width = 1,
            height = 1,
            source = source,
            status = EvidenceAssetStatus.AVAILABLE,
            createdAt = index.toLong(),
            updatedAt = index.toLong()
        ).also { database.evidenceAssetDao().insertIgnore(it) }
    }

    private suspend fun insertEvidence(
        assetId: String,
        decision: ScreenshotCaptureDecision,
        linkedExpenseId: Long?
    ) {
        database.screenshotEvidenceDao().insert(
            ScreenshotEvidenceEntity(
                mediaStoreId = null,
                contentUri = "content://test/$assetId/${decision.name}/${linkedExpenseId ?: "manual"}",
                capturedAt = 1L,
                observedAt = 1L,
                rawText = "",
                linkedExpenseId = linkedExpenseId,
                decision = decision,
                decisionReason = "test",
                assetId = assetId
            )
        )
    }
}
