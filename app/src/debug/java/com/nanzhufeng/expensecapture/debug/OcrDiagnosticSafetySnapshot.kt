package com.nanzhufeng.expensecapture.debug

import com.nanzhufeng.expensecapture.data.db.AppDatabase
import kotlin.math.roundToLong

/** Read-only ledger counters used to prove diagnostic replay did not mutate user data. */
data class OcrDiagnosticSafetySnapshot(
    val expenseCount: Int,
    val includedSpendingCents: Long,
    val screenshotEvidenceCount: Int,
    val latestScreenshotEvidenceId: Long?
) {
    fun diff(other: OcrDiagnosticSafetySnapshot): List<String> = buildList {
        if (expenseCount != other.expenseCount) add("expenseCount")
        if (includedSpendingCents != other.includedSpendingCents) add("includedSpendingCents")
        if (screenshotEvidenceCount != other.screenshotEvidenceCount) add("screenshotEvidenceCount")
        if (latestScreenshotEvidenceId != other.latestScreenshotEvidenceId) add("latestScreenshotEvidenceId")
    }

    companion object {
        suspend fun read(database: AppDatabase): OcrDiagnosticSafetySnapshot {
            val expenses = database.expenseDao().listAll()
            val evidence = database.screenshotEvidenceDao().listAll()
            return OcrDiagnosticSafetySnapshot(
                expenseCount = expenses.size,
                includedSpendingCents = expenses
                    .asSequence()
                    .filter { it.includedInSpending }
                    .sumOf { (it.amount * 100).roundToLong() },
                screenshotEvidenceCount = evidence.size,
                latestScreenshotEvidenceId = evidence
                    .maxWithOrNull(compareBy({ it.capturedAt }, { it.id }))
                    ?.id
            )
        }
    }
}
