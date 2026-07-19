package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerMutationBoundaryContractTest {
    private val sourceRoot = File("src/main/java/com/nanzhufeng/expensecapture")

    @Test
    fun expenseDaoWritesExistOnlyInRegisteredMutationAndPreservationPaths() {
        val allowed = setOf(
            "data/repository/RoomLedgerMutationService.kt",
            "data/backup/RoomFullBackupRestoreStore.kt",
            "ExpenseCaptureApplication.kt"
        )
        val writeCall = Regex(
            "expenseDao(?:\\(\\))?\\.(insert|delete|deleteAll|deleteUncorrectedBySourceAndPeriod|updateRawTextIfUncorrected)"
        )

        val offenders = productionKotlinFiles()
            .filter { writeCall.containsMatchIn(it.readText()) }
            .map { it.relativePath() }
            .filterNot(allowed::contains)

        assertTrue("unregistered ExpenseDao writes: $offenders", offenders.isEmpty())
    }

    @Test
    fun normalCallersCannotUseRemovedRepositoryWriteMethods() {
        val forbidden = Regex(
            "repository\\.(saveExpense|saveExpenseIfNew|updateExpense|duplicateExpense|markRefund|applyRefundEvent|" +
                "deleteExpense|saveParsed|replaceParsed|correctCategory)"
        )
        val offenders = productionKotlinFiles()
            .filter { forbidden.containsMatchIn(it.readText()) }
            .map { it.relativePath() }

        assertTrue("legacy repository writes: $offenders", offenders.isEmpty())
    }

    @Test
    fun expenseEntityConstructionExistsOnlyAtRoomAndPreservationBoundaries() {
        val allowed = setOf(
            "data/db/ExpenseEntity.kt",
            "data/repository/RoomLedgerMutationService.kt",
            "data/backup/RoomFullBackupRestoreStore.kt",
            "data/backup/FullBackupEntityMapper.kt",
            "data/importexport/PortableSubscriptionArchive.kt"
        )
        val constructor = Regex("\\bExpenseEntity\\s*\\(")

        val offenders = productionKotlinFiles()
            .filter { constructor.containsMatchIn(it.readText()) }
            .map { it.relativePath() }
            .filterNot(allowed::contains)

        assertTrue("unregistered ExpenseEntity construction: $offenders", offenders.isEmpty())
    }

    private fun productionKotlinFiles(): List<File> {
        check(sourceRoot.isDirectory) { "production source root not found: ${sourceRoot.absolutePath}" }
        return sourceRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .toList()
    }

    private fun File.relativePath(): String = relativeTo(sourceRoot).invariantSeparatorsPath
}
