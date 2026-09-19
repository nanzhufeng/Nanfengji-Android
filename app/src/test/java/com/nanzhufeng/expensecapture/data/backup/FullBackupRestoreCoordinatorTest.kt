package com.nanzhufeng.expensecapture.data.backup

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FullBackupRestoreCoordinatorTest {
    @Test
    fun `restoring old capture preference never requests retired media permissions`() = runTest {
        val fixture = RestoreFixture(target = emptySnapshot())
        val snapshot = snapshotWithOneExpense().copy(settings = AppSettingsSnapshot(true, emptySet()))
        val staged = fixture.stage(snapshot)
        val result = fixture.coordinator.restore(staged, RestoreMode.REPLACE) as RestoreResult.Success
        assertTrue(result.permissionsToRegrant.isEmpty())
    }

    @Test
    fun `empty target replace still creates rollback boundary before changing settings or files`() = runTest {
        val fixture = RestoreFixture(target = emptySnapshot())
        val staged = fixture.stage(snapshotWithOneExpense())

        val result = fixture.coordinator.restore(staged, RestoreMode.REPLACE)

        assertTrue(result is RestoreResult.Success)
        assertEquals(listOf(RestorePhase.STAGED, RestorePhase.SNAPSHOT_READY, RestorePhase.FILES_READY, RestorePhase.DB_COMMITTED,
            RestorePhase.SETTINGS_COMMITTED, RestorePhase.COMPLETE_PENDING_RESUME, RestorePhase.COMPLETE), fixture.phases)
        assertTrue(fixture.rollbackCreated)
        assertEquals("archive-expense", fixture.current.expenses.single().id)
    }

    @Test
    fun `non empty target creates verified rollback before replacement`() = runTest {
        val fixture = RestoreFixture(target = snapshotWithOneExpense("device-expense"))
        val staged = fixture.stage(snapshotWithOneExpense())

        val result = fixture.coordinator.restore(staged, RestoreMode.REPLACE)

        assertTrue(result is RestoreResult.Success)
        assertTrue(fixture.rollbackCreated)
        assertEquals(RestorePhase.SNAPSHOT_READY, fixture.phases[1])
    }

    @Test
    fun `settings commit failure rolls back database settings and active evidence generation`() = runTest {
        val before = snapshotWithOneExpense("device-expense")
        val fixture = RestoreFixture(target = before, failSettingsCommit = true)
        val staged = fixture.stage(snapshotWithOneExpense())

        val result = fixture.coordinator.restore(staged, RestoreMode.REPLACE)

        assertTrue(result is RestoreResult.RolledBack)
        assertEquals(before, fixture.current)
        assertEquals("device", fixture.activeGeneration)
        assertTrue(fixture.phases.contains(RestorePhase.ROLLING_BACK))
    }

    @Test
    fun `post commit verification failure rolls back database settings and active evidence generation`() = runTest {
        val before = snapshotWithOneExpense("device-expense")
        val fixture = RestoreFixture(target = before, failVerification = true)

        val result = fixture.coordinator.restore(fixture.stage(snapshotWithOneExpense()), RestoreMode.REPLACE)

        assertTrue(result is RestoreResult.RolledBack)
        assertEquals(before, fixture.current)
        assertEquals("device", fixture.activeGeneration)
        assertEquals(1, fixture.rollbackCalls)
    }

    @Test
    fun `merge does not treat equal amount with different stable evidence as duplicate`() = runTest {
        val device = snapshotWithOneExpense("device-expense", importEvidence = "device-proof")
        val archive = snapshotWithOneExpense("archive-expense", importEvidence = "archive-proof")
        val fixture = RestoreFixture(target = device)

        val result = fixture.coordinator.restore(fixture.stage(archive), RestoreMode.MERGE)

        assertTrue(result is RestoreResult.Success)
        assertEquals(setOf("device-expense", "archive-expense"), fixture.current.expenses.map { it.id }.toSet())
    }

    @Test
    fun `unfinished journal is rolled back before normal work can resume`() = runTest {
        val before = snapshotWithOneExpense("device-expense")
        val fixture = RestoreFixture(target = snapshotWithOneExpense("half-restored"))
        fixture.journal.write(RestoreJournal(RestorePhase.DB_COMMITTED, "rollback-1", "device"))
        fixture.rollbackSnapshot = before

        val recovered = fixture.coordinator.recoverIfNeeded()

        assertTrue(recovered)
        assertEquals(before, fixture.current)
        assertEquals(null, fixture.journal.read())
    }

    @Test
    fun `staged only journal is discarded because no user state has changed yet`() = runTest {
        val fixture = RestoreFixture(target = snapshotWithOneExpense("device-expense"))
        fixture.journal.write(RestoreJournal(RestorePhase.STAGED, null, "device"))

        val recovered = fixture.coordinator.recoverIfNeeded()

        assertTrue(recovered)
        assertEquals(0, fixture.rollbackCalls)
        assertEquals(null, fixture.journal.read())
    }

    @Test
    fun `insufficient worst case space rejects before creating rollback snapshot`() = runTest {
        val fixture = RestoreFixture(target = snapshotWithOneExpense("device-expense"), requiredBytes = 10)
        val coordinator = fixture.coordinatorWithAvailableBytes(9)

        val result = coordinator.restore(fixture.stage(snapshotWithOneExpense()), RestoreMode.MERGE)

        assertTrue(result is RestoreResult.Rejected)
        assertFalse(fixture.rollbackCreated)
    }

    @Test
    fun `runtime writes are paused before rollback snapshot and resumed after success`() = runTest {
        val fixture = RestoreFixture(target = snapshotWithOneExpense("device"))

        fixture.coordinator.restore(fixture.stage(snapshotWithOneExpense()), RestoreMode.REPLACE)

        assertTrue(fixture.events.indexOf("pause") < fixture.events.indexOf("snapshot"))
        assertEquals("resume", fixture.events.last())
    }

    @Test
    fun `pause failure clears staged journal without creating rollback or changing the target`() = runTest {
        val before = snapshotWithOneExpense("device")
        val fixture = RestoreFixture(target = before)
        val failingRuntime = object : RestoreRuntimeController {
            override suspend fun pauseWrites(): LedgerMutationLease = error("取消订阅任务失败")
        }

        val result = fixture.coordinatorWithRuntime(failingRuntime)
            .restore(fixture.stage(snapshotWithOneExpense()), RestoreMode.REPLACE)

        assertTrue(result is RestoreResult.RolledBack)
        assertFalse(fixture.rollbackCreated)
        assertEquals(0, fixture.rollbackCalls)
        assertEquals(before, fixture.current)
        assertEquals(null, fixture.journal.read())
    }

    @Test
    fun `resume failure keeps committed restore successful and retries only runtime on next launch`() = runTest {
        val fixture = RestoreFixture(target = snapshotWithOneExpense("device"))
        var resumeFails = true
        val runtime = object : RestoreRuntimeController {
            override suspend fun pauseWrites(): LedgerMutationLease = object : LedgerMutationLease {
                override suspend fun close() {
                    if (resumeFails) error("订阅调度重启失败")
                }
            }
        }
        val coordinator = fixture.coordinatorWithRuntime(runtime)
        val staged = fixture.stage(snapshotWithOneExpense())

        val result = coordinator.restore(staged, RestoreMode.REPLACE)

        assertTrue(result is RestoreResult.Success)
        assertEquals("archive-expense", fixture.current.expenses.single().id)
        assertEquals(0, fixture.rollbackCalls)
        assertEquals(RestorePhase.COMPLETE_PENDING_RESUME, fixture.journal.read()?.phase)
        assertTrue(fixture.journal.read()?.runtimeResumeError?.contains("订阅调度重启失败") == true)
        assertFalse(coordinator.recoverIfNeeded())
        assertEquals(RestorePhase.COMPLETE_PENDING_RESUME, fixture.journal.read()?.phase)
        assertEquals(0, fixture.rollbackCalls)

        resumeFails = false

        assertTrue(coordinator.recoverIfNeeded())
        assertEquals(null, fixture.journal.read())
        assertEquals(0, fixture.rollbackCalls)
    }

    @Test
    fun `rollback resume failure keeps rolled back result and retries only runtime on next launch`() = runTest {
        val before = snapshotWithOneExpense("device")
        val fixture = RestoreFixture(target = before, failSettingsCommit = true)
        var resumeFails = true
        val runtime = object : RestoreRuntimeController {
            override suspend fun pauseWrites(): LedgerMutationLease = object : LedgerMutationLease {
                override suspend fun close() {
                    if (resumeFails) error("截图调度重启失败")
                }
            }
        }
        val coordinator = fixture.coordinatorWithRuntime(runtime)

        val result = coordinator.restore(fixture.stage(snapshotWithOneExpense()), RestoreMode.REPLACE)

        assertTrue(result is RestoreResult.RolledBack)
        assertTrue((result as RestoreResult.RolledBack).runtimeWarning?.contains("截图调度重启失败") == true)
        assertEquals(before, fixture.current)
        assertEquals(1, fixture.rollbackCalls)
        assertEquals(RestorePhase.ROLLBACK_PENDING_RESUME, fixture.journal.read()?.phase)

        assertFalse(coordinator.recoverIfNeeded())
        assertEquals(1, fixture.rollbackCalls)
        resumeFails = false
        assertTrue(coordinator.recoverIfNeeded())
        assertEquals(null, fixture.journal.read())
        assertEquals(1, fixture.rollbackCalls)
    }

    private fun emptySnapshot() = FullBackupSnapshot(
        appVersion = "test", createdAt = 1, settings = AppSettingsSnapshot(false, emptySet())
    )

    private fun snapshotWithOneExpense(
        id: String = "archive-expense",
        importEvidence: String = "archive-proof"
    ) = emptySnapshot().copy(
        expenses = listOf(
            BackupExpense(id, 18.0, 0.0, "", null, "商户", "商户", "", "FOOD", "", "CN",
                "CNY", "", importEvidence, 100, "MANUAL", 1.0, false, "EXPENSE", true, "", 1, 1)
        )
    )
}

private class RestoreFixture(
    target: FullBackupSnapshot,
    private val failSettingsCommit: Boolean = false,
    private val failVerification: Boolean = false,
    private val requiredBytes: Long = 0L
) {
    var current = target
    var rollbackSnapshot: FullBackupSnapshot? = null
    var rollbackCreated = false
    var rollbackCalls = 0
    val events = mutableListOf<String>()
    var activeGeneration = "device"
    val phases = mutableListOf<RestorePhase>()
    val journal = InMemoryRestoreJournalStore(phases)
    val coordinator = coordinatorWithAvailableBytes(Long.MAX_VALUE)

    fun coordinatorWithAvailableBytes(bytes: Long) = FullBackupRestoreCoordinator(
        store = object : FullBackupRestoreStore {
            override suspend fun captureCurrent(): FullBackupSnapshot = current
            override suspend fun createRollbackSnapshot(): RestoreRollbackSnapshot {
                events += "snapshot"
                rollbackCreated = true
                rollbackSnapshot = current
                return RestoreRollbackSnapshot("rollback-1", "device")
            }
            override suspend fun verifyRollbackSnapshot(snapshot: RestoreRollbackSnapshot) = rollbackSnapshot != null
            override suspend fun prepareEvidenceGeneration(staged: StagedFullBackup, mode: RestoreMode): RestoreEvidenceGeneration =
                RestoreEvidenceGeneration("generation-1")
            override suspend fun requiredRestoreBytes(staged: StagedFullBackup, mode: RestoreMode): Long = requiredBytes
            override suspend fun replace(snapshot: FullBackupSnapshot, generation: RestoreEvidenceGeneration) {
                current = snapshot
                activeGeneration = generation.id
            }
            override suspend fun merge(snapshot: FullBackupSnapshot, generation: RestoreEvidenceGeneration): RestoreConflictReport {
                current = current.copy(expenses = current.expenses + snapshot.expenses.filter { candidate ->
                    current.expenses.none { it.importEvidence.isNotBlank() && it.importEvidence == candidate.importEvidence }
                })
                activeGeneration = generation.id
                return RestoreConflictReport()
            }
            override suspend fun commitSettings(snapshot: FullBackupSnapshot): Boolean = !failSettingsCommit
            override suspend fun verifyRestored(snapshot: FullBackupSnapshot, mode: RestoreMode, generation: RestoreEvidenceGeneration): RestoreVerification =
                if (failVerification) RestoreVerification.Failed(listOf("验证计数不一致")) else RestoreVerification.Passed
            override suspend fun rollback(snapshot: RestoreRollbackSnapshot?, preparedGeneration: RestoreEvidenceGeneration?) {
                rollbackCalls++
                current = requireNotNull(rollbackSnapshot)
                activeGeneration = "device"
            }
            override suspend fun isEmpty(snapshot: FullBackupSnapshot): Boolean = snapshot.expenses.isEmpty()
            override suspend fun resumeSchedulers() = Unit
            override suspend fun pauseSchedulers() = Unit
        },
        journalStore = journal,
        availableBytes = { bytes },
        runtimeController = object : RestoreRuntimeController {
        override suspend fun pauseWrites(): LedgerMutationLease {
            events += "pause"
            return object : LedgerMutationLease { override suspend fun close() { events += "resume" } }
        }
    })

    fun coordinatorWithRuntime(runtimeController: RestoreRuntimeController) = FullBackupRestoreCoordinator(
        store = object : FullBackupRestoreStore {
            override suspend fun captureCurrent(): FullBackupSnapshot = current
            override suspend fun createRollbackSnapshot(): RestoreRollbackSnapshot {
                events += "snapshot"
                rollbackCreated = true
                rollbackSnapshot = current
                return RestoreRollbackSnapshot("rollback-1", "device")
            }
            override suspend fun verifyRollbackSnapshot(snapshot: RestoreRollbackSnapshot) = rollbackSnapshot != null
            override suspend fun prepareEvidenceGeneration(staged: StagedFullBackup, mode: RestoreMode) = RestoreEvidenceGeneration("generation-1")
            override suspend fun requiredRestoreBytes(staged: StagedFullBackup, mode: RestoreMode): Long = requiredBytes
            override suspend fun replace(snapshot: FullBackupSnapshot, generation: RestoreEvidenceGeneration) {
                current = snapshot
                activeGeneration = generation.id
            }
            override suspend fun merge(snapshot: FullBackupSnapshot, generation: RestoreEvidenceGeneration) = RestoreConflictReport()
            override suspend fun commitSettings(snapshot: FullBackupSnapshot): Boolean = !failSettingsCommit
            override suspend fun verifyRestored(snapshot: FullBackupSnapshot, mode: RestoreMode, generation: RestoreEvidenceGeneration): RestoreVerification =
                if (failVerification) RestoreVerification.Failed(listOf("验证计数不一致")) else RestoreVerification.Passed
            override suspend fun rollback(snapshot: RestoreRollbackSnapshot?, preparedGeneration: RestoreEvidenceGeneration?) {
                rollbackCalls++
                current = requireNotNull(rollbackSnapshot)
                activeGeneration = "device"
            }
            override suspend fun isEmpty(snapshot: FullBackupSnapshot): Boolean = snapshot.expenses.isEmpty()
            override suspend fun resumeSchedulers() = Unit
            override suspend fun pauseSchedulers() = Unit
        },
        journalStore = journal,
        availableBytes = { Long.MAX_VALUE },
        runtimeController = runtimeController
    )

    fun stage(snapshot: FullBackupSnapshot): StagedFullBackup {
        val directory = createTempDirectory("restore-stage").toFile()
        return StagedFullBackup(snapshot, directory) { target -> target.deleteRecursively() }
    }
}

private class InMemoryRestoreJournalStore(private val phases: MutableList<RestorePhase>) : RestoreJournalStore {
    private var value: RestoreJournal? = null
    override fun read(): RestoreJournal? = value
    override fun write(journal: RestoreJournal): Boolean {
        phases += journal.phase
        value = journal
        return true
    }
    override fun clear(): Boolean {
        value = null
        return true
    }
}
