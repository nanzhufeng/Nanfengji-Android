package com.nanzhufeng.expensecapture.data.evidence

import com.nanzhufeng.expensecapture.data.db.EvidenceAssetDao
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetEntity
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetSource
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetStatus
import com.nanzhufeng.expensecapture.data.db.EvidenceAssetStatusCount
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PrivateEvidenceStoreTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val dimensions = ImageDimensions(width = 1080, height = 2400)
    private val probe = ImageBoundsProbe { dimensions }

    @Test
    fun `multiple missing originals have null hashes without conflicting`() = runTest {
        val dao = FakeEvidenceAssetDao()
        val store = PrivateEvidenceStore(temporaryFolder.newFolder("missing"), dao, now = { 300L })

        val first = store.recordMissing("missing-1", EvidenceAssetSource.AUTO_SCREENSHOT, 100L, "URI 为空")
        val second = store.recordMissing("missing-2", EvidenceAssetSource.AUTO_SCREENSHOT, 200L, "URI 已失效")

        assertNull(first.sha256)
        assertNull(second.sha256)
        assertEquals(2, dao.listAll().size)
        assertEquals(EvidenceAssetStatus.ORIGINAL_MISSING, first.status)
        assertEquals(EvidenceAssetStatus.ORIGINAL_MISSING, second.status)
    }

    @Test
    fun `same bytes reuse one private original`() = runTest {
        val root = temporaryFolder.newFolder("evidence")
        val dao = FakeEvidenceAssetDao()
        val store = PrivateEvidenceStore(root, dao, now = { 100L }, imageBoundsProbe = probe)
        val bytes = "one".encodeToByteArray()

        val first = store.importOriginal(input(bytes, EvidenceAssetSource.MANUAL_IMPORT))
        val second = store.importOriginal(input(bytes, EvidenceAssetSource.AUTO_SCREENSHOT))

        assertTrue(first is EvidenceImportResult.Stored)
        assertTrue(second is EvidenceImportResult.Stored)
        first as EvidenceImportResult.Stored
        second as EvidenceImportResult.Stored
        assertFalse(first.reused)
        assertTrue(second.reused)
        assertEquals(first.asset.assetId, second.asset.assetId)
        assertEquals(sha256(bytes), first.asset.sha256)
        assertEquals("originals/${sha256(bytes)}.png", first.asset.relativePath)
        assertEquals(1, root.resolve("originals").listFiles().orEmpty().size)
    }

    @Test
    fun `input failure leaves no partial or final file`() = runTest {
        val root = temporaryFolder.newFolder("evidence")
        val store = PrivateEvidenceStore(
            root,
            FakeEvidenceAssetDao(),
            imageBoundsProbe = probe
        )
        val brokenInput = object : InputStream() {
            private var emitted = false

            override fun read(): Int = throw UnsupportedOperationException()

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (!emitted) {
                    emitted = true
                    buffer[offset] = 1
                    return 1
                }
                throw IOException("source disconnected")
            }
        }

        val result = store.importOriginal(
            EvidenceInput(
                open = { brokenInput },
                mimeType = "image/png",
                source = EvidenceAssetSource.MANUAL_IMPORT,
                capturedAt = 1L
            )
        )

        assertTrue(result is EvidenceImportResult.Failed)
        assertTrue((result as EvidenceImportResult.Failed).reason.contains("读取输入失败"))
        assertTrue(root.resolve("originals").listFiles().orEmpty().isEmpty())
    }

    @Test
    fun `invalid image bounds leave no partial or final file`() = runTest {
        val root = temporaryFolder.newFolder("evidence")
        val store = PrivateEvidenceStore(
            root,
            FakeEvidenceAssetDao(),
            imageBoundsProbe = ImageBoundsProbe { null }
        )

        val result = store.importOriginal(input("not-an-image".encodeToByteArray()))

        assertTrue(result is EvidenceImportResult.Failed)
        assertTrue((result as EvidenceImportResult.Failed).reason.contains("图片校验失败"))
        assertTrue(root.resolve("originals").listFiles().orEmpty().isEmpty())
    }

    @Test
    fun `stored private original can be reopened`() = runTest {
        val root = temporaryFolder.newFolder("evidence")
        val store = PrivateEvidenceStore(
            root,
            FakeEvidenceAssetDao(),
            imageBoundsProbe = probe
        )
        val bytes = ByteArray(70_000) { (it % 251).toByte() }

        val result = store.importOriginal(input(bytes)) as EvidenceImportResult.Stored

        assertEquals(bytes.size.toLong(), result.asset.byteSize)
        assertEquals(dimensions.width, result.asset.width)
        assertEquals(dimensions.height, result.asset.height)
        store.open(result.asset).use { assertArrayEquals(bytes, it.readBytes()) }
    }

    @Test
    fun `ordinary screenshot discard removes only unreferenced private original`() = runTest {
        val root = temporaryFolder.newFolder("discard-unreferenced")
        val dao = FakeEvidenceAssetDao()
        val store = PrivateEvidenceStore(root, dao, imageBoundsProbe = probe)
        val stored = store.importOriginal(input("ordinary".encodeToByteArray())) as EvidenceImportResult.Stored

        val discarded = store.discardIfUnreferenced(stored.asset.assetId)

        assertTrue(discarded)
        assertNull(dao.findById(stored.asset.assetId))
        assertFalse(root.resolve(stored.asset.relativePath).exists())
    }

    @Test
    fun `ordinary screenshot discard preserves referenced private original`() = runTest {
        val root = temporaryFolder.newFolder("discard-referenced")
        val dao = FakeEvidenceAssetDao()
        val store = PrivateEvidenceStore(root, dao, imageBoundsProbe = probe)
        val stored = store.importOriginal(input("referenced".encodeToByteArray())) as EvidenceImportResult.Stored
        dao.referencedAssetIds += stored.asset.assetId

        val discarded = store.discardIfUnreferenced(stored.asset.assetId)

        assertFalse(discarded)
        assertEquals(stored.asset, dao.findById(stored.asset.assetId))
        assertTrue(root.resolve(stored.asset.relativePath).isFile)
    }

    @Test
    fun `database write failure keeps retryable original and retry adopts it`() = runTest {
        val root = temporaryFolder.newFolder("evidence")
        val dao = FakeEvidenceAssetDao().apply { insertFailure = IllegalStateException("room unavailable") }
        val store = PrivateEvidenceStore(root, dao, imageBoundsProbe = probe)

        val result = store.importOriginal(input("one".encodeToByteArray()))

        assertTrue(result is EvidenceImportResult.Failed)
        assertTrue((result as EvidenceImportResult.Failed).reason.contains("数据库写入失败"))
        assertEquals(1, root.resolve("originals").listFiles().orEmpty().size)

        dao.insertFailure = null
        val retried = store.importOriginal(input("one".encodeToByteArray()))

        assertTrue(retried is EvidenceImportResult.Stored)
        assertEquals(1, root.resolve("originals").listFiles().orEmpty().size)
    }

    @Test
    fun `confirmed clear deletes original and marks asset user cleared`() = runTest {
        val root = temporaryFolder.newFolder("evidence")
        val dao = FakeEvidenceAssetDao()
        val store = PrivateEvidenceStore(root, dao, now = { 900L }, imageBoundsProbe = probe)
        val stored = store.importOriginal(input("one".encodeToByteArray())) as EvidenceImportResult.Stored

        val cleared = store.clearConfirmed(stored.asset.assetId)

        assertEquals(EvidenceAssetStatus.USER_CLEARED, cleared.status)
        assertEquals(900L, cleared.updatedAt)
        assertFalse(root.resolve(stored.asset.relativePath).exists())
        assertEquals(cleared, dao.findById(cleared.assetId))
    }

    @Test
    fun `insert that commits then throws never deletes committed original`() = runTest {
        val root = temporaryFolder.newFolder("commit-then-throw")
        val dao = FakeEvidenceAssetDao().apply {
            insertAfterCommitFailure = IllegalStateException("connection lost after commit")
        }
        val store = PrivateEvidenceStore(root, dao, imageBoundsProbe = probe)

        val result = store.importOriginal(input("one".encodeToByteArray()))

        assertTrue(result is EvidenceImportResult.Stored)
        val stored = result as EvidenceImportResult.Stored
        assertTrue(root.resolve(stored.asset.relativePath).isFile)
        assertEquals(stored.asset, dao.findByHash(requireNotNull(stored.asset.sha256)))
    }

    @Test
    fun `runtime failure while opening input returns failed and removes partial`() = runTest {
        val root = temporaryFolder.newFolder("runtime-open-failure")
        val store = PrivateEvidenceStore(root, FakeEvidenceAssetDao(), imageBoundsProbe = probe)

        val result = store.importOriginal(
            EvidenceInput(
                open = { error("provider returned no stream") },
                mimeType = "image/png",
                source = EvidenceAssetSource.MANUAL_IMPORT,
                capturedAt = 1L
            )
        )

        assertTrue(result is EvidenceImportResult.Failed)
        assertTrue((result as EvidenceImportResult.Failed).reason.contains("provider returned no stream"))
        assertTrue(root.resolve("originals").listFiles().orEmpty().isEmpty())
    }

    @Test
    fun `clear update failure restores available original`() = runTest {
        val root = temporaryFolder.newFolder("clear-update-failure")
        val dao = FakeEvidenceAssetDao()
        val store = PrivateEvidenceStore(root, dao, imageBoundsProbe = probe)
        val stored = store.importOriginal(input("one".encodeToByteArray())) as EvidenceImportResult.Stored
        dao.updateFailure = IllegalStateException("room update failed")

        val failure = runCatching { store.clearConfirmed(stored.asset.assetId) }.exceptionOrNull()

        assertTrue(failure is IOException)
        assertEquals(EvidenceAssetStatus.AVAILABLE, dao.findById(stored.asset.assetId)?.status)
        assertTrue(root.resolve(stored.asset.relativePath).isFile)
    }

    @Test
    fun `stored is not returned when private original cannot be reopened`() = runTest {
        val root = temporaryFolder.newFolder("reopen-failure")
        val dao = FakeEvidenceAssetDao().apply {
            afterInsert = { asset -> root.resolve(asset.relativePath).delete() }
        }
        val store = PrivateEvidenceStore(root, dao, imageBoundsProbe = probe)

        val result = store.importOriginal(input("one".encodeToByteArray()))

        assertTrue(result is EvidenceImportResult.Failed)
        assertTrue((result as EvidenceImportResult.Failed).reason.contains("重新打开"))
    }

    @Test
    fun `mime normalization is locale independent`() = runTest {
        val root = temporaryFolder.newFolder("locale-root")
        val previous = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("tr-TR"))
        try {
            val store = PrivateEvidenceStore(root, FakeEvidenceAssetDao(), imageBoundsProbe = probe)
            val result = store.importOriginal(
                EvidenceInput(
                    open = { ByteArrayInputStream("one".encodeToByteArray()) },
                    mimeType = "IMAGE/PNG",
                    source = EvidenceAssetSource.MANUAL_IMPORT,
                    capturedAt = 1L
                )
            )

            assertTrue(result is EvidenceImportResult.Stored)
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun `invalid stored path returns specific validation diagnosis`() = runTest {
        val root = temporaryFolder.newFolder("invalid-stored-path")
        val bytes = "one".encodeToByteArray()
        val hash = sha256(bytes)
        val dao = FakeEvidenceAssetDao()
        dao.seed(
            EvidenceAssetEntity(
                assetId = hash,
                sha256 = hash,
                relativePath = "../outside.png",
                mimeType = "image/png",
                extension = "png",
                byteSize = bytes.size.toLong(),
                width = 1,
                height = 1,
                source = EvidenceAssetSource.MANUAL_IMPORT,
                status = EvidenceAssetStatus.AVAILABLE,
                createdAt = 1L,
                updatedAt = 1L
            )
        )
        val store = PrivateEvidenceStore(root, dao, imageBoundsProbe = probe)

        val result = store.importOriginal(input(bytes))

        assertTrue(result is EvidenceImportResult.Failed)
        assertTrue((result as EvidenceImportResult.Failed).reason.contains("非法证据相对路径"))
    }

    @Test
    fun `same hash import waits for landed file index and converges to reuse`() = runTest {
        val root = temporaryFolder.newFolder("concurrent-same-hash")
        val dao = FakeEvidenceAssetDao().apply { blockFirstInsert = true }
        val firstStore = PrivateEvidenceStore(root, dao, imageBoundsProbe = probe)
        val secondStore = PrivateEvidenceStore(root, dao, imageBoundsProbe = probe)
        val bytes = "same-concurrent-image".encodeToByteArray()

        val first = async { firstStore.importOriginal(input(bytes)) }
        dao.firstInsertStarted.await()
        val second = async { secondStore.importOriginal(input(bytes)) }
        dao.releaseFirstInsert.complete(Unit)

        val firstResult = first.await()
        val secondResult = second.await()
        assertTrue(firstResult is EvidenceImportResult.Stored)
        assertTrue(secondResult is EvidenceImportResult.Stored)
        firstResult as EvidenceImportResult.Stored
        secondResult as EvidenceImportResult.Stored
        assertEquals(firstResult.asset.assetId, secondResult.asset.assetId)
        assertTrue(firstResult.reused.xor(secondResult.reused))
        assertEquals(1, root.resolve("originals").listFiles().orEmpty().size)
    }

    @Test
    fun `landed hash file without index is adopted on retry`() = runTest {
        val root = temporaryFolder.newFolder("landed-before-index")
        val bytes = "landed-image".encodeToByteArray()
        val hash = sha256(bytes)
        val originals = root.resolve("originals").apply { mkdirs() }
        originals.resolve("$hash.png").writeBytes(bytes)
        val fileOperations = TestEvidenceFileOperations().apply {
            rejectMoveWhenTargetExists = true
        }
        val dao = FakeEvidenceAssetDao()
        val store = PrivateEvidenceStore(
            root,
            dao,
            imageBoundsProbe = probe,
            fileOperations = fileOperations
        )

        val result = store.importOriginal(input(bytes))

        assertTrue(result is EvidenceImportResult.Stored)
        result as EvidenceImportResult.Stored
        assertFalse(result.reused)
        assertEquals(result.asset, dao.findByHash(hash))
        assertArrayEquals(bytes, root.resolve(result.asset.relativePath).readBytes())
    }

    @Test
    fun `partial cleanup failure is included with exact path`() = runTest {
        val root = temporaryFolder.newFolder("partial-cleanup-failure")
        val fileOperations = TestEvidenceFileOperations().apply {
            failDelete = { it.name.endsWith(".partial") }
        }
        val store = PrivateEvidenceStore(
            root,
            FakeEvidenceAssetDao(),
            imageBoundsProbe = probe,
            fileOperations = fileOperations
        )

        val result = store.importOriginal(
            EvidenceInput(
                open = { error("provider failed") },
                mimeType = "image/png",
                source = EvidenceAssetSource.MANUAL_IMPORT,
                capturedAt = 1L
            )
        )

        assertTrue(result is EvidenceImportResult.Failed)
        val reason = (result as EvidenceImportResult.Failed).reason
        val partial = root.resolve("originals").listFiles().orEmpty().single()
        assertTrue(reason.contains("临时文件清理失败"))
        assertTrue(reason.contains(partial.absolutePath))
    }

    @Test
    fun `clear staging move failure preserves available asset and original`() = runTest {
        val root = temporaryFolder.newFolder("clear-move-failure")
        val dao = FakeEvidenceAssetDao()
        val fileOperations = TestEvidenceFileOperations()
        val store = PrivateEvidenceStore(
            root,
            dao,
            imageBoundsProbe = probe,
            fileOperations = fileOperations
        )
        val stored = store.importOriginal(input("one".encodeToByteArray())) as EvidenceImportResult.Stored
        fileOperations.failMove = { _, target -> target.name.endsWith(".clearing.partial") }

        val failure = runCatching { store.clearConfirmed(stored.asset.assetId) }.exceptionOrNull()

        assertTrue(failure is IOException)
        assertTrue(failure?.message.orEmpty().contains(stored.asset.relativePath))
        assertEquals(EvidenceAssetStatus.AVAILABLE, dao.findById(stored.asset.assetId)?.status)
        assertTrue(root.resolve(stored.asset.relativePath).isFile)
    }

    @Test
    fun `insert ignore without visible index keeps hash file for retry`() = runTest {
        val root = temporaryFolder.newFolder("insert-ignore-retry")
        val dao = FakeEvidenceAssetDao().apply { ignoreInsertWithoutCommit = true }
        val store = PrivateEvidenceStore(root, dao, imageBoundsProbe = probe)

        val first = store.importOriginal(input("one".encodeToByteArray()))

        assertTrue(first is EvidenceImportResult.Failed)
        assertTrue((first as EvidenceImportResult.Failed).reason.contains("索引尚不可见"))
        assertEquals(1, root.resolve("originals").listFiles().orEmpty().size)

        dao.ignoreInsertWithoutCommit = false
        val retried = store.importOriginal(input("one".encodeToByteArray()))
        assertTrue(retried is EvidenceImportResult.Stored)
        assertEquals(1, root.resolve("originals").listFiles().orEmpty().size)
    }

    @Test
    fun `clear staged delete failure restores available original before database state changes`() = runTest {
        val root = temporaryFolder.newFolder("clear-delete-failure")
        val dao = FakeEvidenceAssetDao()
        val fileOperations = TestEvidenceFileOperations()
        val store = PrivateEvidenceStore(
            root,
            dao,
            imageBoundsProbe = probe,
            fileOperations = fileOperations
        )
        val stored = store.importOriginal(input("one".encodeToByteArray())) as EvidenceImportResult.Stored
        fileOperations.failDelete = { it.name.endsWith(".clearing.partial") }

        val failure = runCatching { store.clearConfirmed(stored.asset.assetId) }.exceptionOrNull()

        assertTrue(failure is IOException)
        assertTrue(failure?.message.orEmpty().contains("暂存原图删除失败"))
        assertEquals(EvidenceAssetStatus.AVAILABLE, dao.findById(stored.asset.assetId)?.status)
        assertTrue(root.resolve(stored.asset.relativePath).isFile)
    }

    @Test
    fun `clear reports database and active-original restore failures while retaining available state`() = runTest {
        val root = temporaryFolder.newFolder("clear-double-failure")
        val dao = FakeEvidenceAssetDao()
        val fileOperations = TestEvidenceFileOperations()
        val store = PrivateEvidenceStore(
            root,
            dao,
            imageBoundsProbe = probe,
            fileOperations = fileOperations
        )
        val stored = store.importOriginal(input("one".encodeToByteArray())) as EvidenceImportResult.Stored
        dao.updateFailure = IllegalStateException("room update failed")
        fileOperations.failMove = { source, target ->
            source.name.endsWith(".recovery.partial") && target.name.endsWith(".png")
        }

        val failure = runCatching { store.clearConfirmed(stored.asset.assetId) }.exceptionOrNull()

        assertTrue(failure is IOException)
        assertTrue(failure?.message.orEmpty().contains("数据库状态更新失败，且原图恢复失败"))
        assertEquals(EvidenceAssetStatus.AVAILABLE, dao.findById(stored.asset.assetId)?.status)
        assertFalse(root.resolve(stored.asset.relativePath).exists())
    }

    @Test
    fun `recovery cleanup failure still clears asset and reports retryable residual`() = runTest {
        val root = temporaryFolder.newFolder("recovery-residual")
        val dao = FakeEvidenceAssetDao()
        val fileOperations = TestEvidenceFileOperations().apply {
            failDelete = { it.name.endsWith(".recovery.partial") }
        }
        val store = PrivateEvidenceStore(root, dao, imageBoundsProbe = probe, fileOperations = fileOperations)
        val stored = store.importOriginal(input("one".encodeToByteArray())) as EvidenceImportResult.Stored

        val outcome = store.clearConfirmedWithOutcome(stored.asset.assetId)
        val residual = store.residualCleanupSummary()

        assertEquals(EvidenceAssetStatus.USER_CLEARED, outcome.asset.status)
        assertEquals(EvidenceAssetStatus.USER_CLEARED, dao.findById(stored.asset.assetId)?.status)
        assertTrue(outcome.cleanupWarning.contains("残留清理待重试"))
        assertTrue(outcome.residualCleanupPendingBytes > 0L)
        assertEquals(1L, residual.count)
        assertEquals(outcome.residualCleanupPendingBytes, residual.bytes)
        assertFalse(root.resolve(stored.asset.relativePath).exists())
    }

    @Test
    fun `retrying residual cleanup removes active generation residue without changing cleared asset`() = runTest {
        val root = temporaryFolder.newFolder("retry-recovery-residual")
        val dao = FakeEvidenceAssetDao()
        val fileOperations = TestEvidenceFileOperations().apply {
            failDelete = { it.name.endsWith(".recovery.partial") }
        }
        val store = PrivateEvidenceStore(root, dao, imageBoundsProbe = probe, fileOperations = fileOperations)
        val stored = store.importOriginal(input("one".encodeToByteArray())) as EvidenceImportResult.Stored

        store.clearConfirmedWithOutcome(stored.asset.assetId)
        fileOperations.failDelete = { false }
        val remaining = store.retryResidualCleanup()

        assertEquals(0L, remaining.count)
        assertEquals(0L, remaining.bytes)
        assertEquals(EvidenceAssetStatus.USER_CLEARED, dao.findById(stored.asset.assetId)?.status)
    }

    @Test
    fun `clearing active hardlink preserves rollback generation original`() = runTest {
        val root = temporaryFolder.newFolder("active-hardlink-clear")
        val hash = "a".repeat(64)
        val relativePath = "originals/$hash.png"
        val rollback = root.resolve("generations/rollback").resolve(relativePath).apply {
            parentFile!!.mkdirs()
            writeBytes("rollback-original".encodeToByteArray())
        }
        val active = root.resolve("generations/active").resolve(relativePath).apply { parentFile!!.mkdirs() }
        Files.createLink(active.toPath(), rollback.toPath())
        root.resolve("active-generation").writeText("active")
        val asset = EvidenceAssetEntity(
            assetId = hash,
            sha256 = hash,
            relativePath = relativePath,
            mimeType = "image/png",
            extension = "png",
            byteSize = rollback.length(),
            width = 1,
            height = 1,
            source = EvidenceAssetSource.BACKUP_RESTORE,
            status = EvidenceAssetStatus.AVAILABLE,
            createdAt = 1L,
            updatedAt = 1L
        )
        val dao = FakeEvidenceAssetDao().apply { seed(asset) }
        val store = PrivateEvidenceStore(root, dao, imageBoundsProbe = probe)

        assertEquals(rollback.length(), store.activeOriginalByteSize(asset))
        store.clearConfirmed(asset.assetId)

        assertFalse(active.exists())
        assertTrue(rollback.isFile)
        assertArrayEquals("rollback-original".encodeToByteArray(), rollback.readBytes())
        assertEquals(EvidenceAssetStatus.USER_CLEARED, dao.findById(asset.assetId)?.status)
    }

    private fun input(
        bytes: ByteArray,
        source: EvidenceAssetSource = EvidenceAssetSource.MANUAL_IMPORT
    ) = EvidenceInput(
        open = { ByteArrayInputStream(bytes) },
        mimeType = "image/png",
        source = source,
        capturedAt = 1L
    )

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes)
        .joinToString("") { "%02x".format(it) }
}

private class FakeEvidenceAssetDao : EvidenceAssetDao {
    private val assets = linkedMapOf<String, EvidenceAssetEntity>()
    val referencedAssetIds = mutableSetOf<String>()
    var insertFailure: Exception? = null
    var insertAfterCommitFailure: RuntimeException? = null
    var updateFailure: RuntimeException? = null
    var afterInsert: ((EvidenceAssetEntity) -> Unit)? = null
    var blockFirstInsert: Boolean = false
    var ignoreInsertWithoutCommit: Boolean = false
    val firstInsertStarted = CompletableDeferred<Unit>()
    val releaseFirstInsert = CompletableDeferred<Unit>()
    private var insertCalls = 0

    fun seed(asset: EvidenceAssetEntity) {
        assets[asset.assetId] = asset
    }

    override suspend fun findByHash(sha256: String): EvidenceAssetEntity? =
        assets.values.firstOrNull { it.sha256 == sha256 }

    override suspend fun findById(assetId: String): EvidenceAssetEntity? = assets[assetId]

    override suspend fun listAll(): List<EvidenceAssetEntity> = assets.values.toList()

    override suspend fun statusCounts(): List<EvidenceAssetStatusCount> = EvidenceAssetStatus.entries.map { status ->
        EvidenceAssetStatusCount(status, assets.values.count { it.status == status }.toLong())
    }

    override suspend fun listClearableAvailableAssets(): List<EvidenceAssetEntity> = emptyList()

    override suspend fun listClearableAvailableAssetsByIds(assetIds: List<String>): List<EvidenceAssetEntity> = emptyList()

    override suspend fun insertIgnore(asset: EvidenceAssetEntity): Long {
        insertCalls += 1
        if (blockFirstInsert && insertCalls == 1) {
            firstInsertStarted.complete(Unit)
            releaseFirstInsert.await()
        }
        insertFailure?.let { throw it }
        if (ignoreInsertWithoutCommit) return -1L
        if (asset.sha256 != null && assets.values.any { it.sha256 == asset.sha256 }) return -1L
        assets[asset.assetId] = asset
        afterInsert?.invoke(asset)
        insertAfterCommitFailure?.let { throw it }
        return 1L
    }

    override suspend fun update(asset: EvidenceAssetEntity) {
        updateFailure?.let { throw it }
        check(assets.containsKey(asset.assetId))
        assets[asset.assetId] = asset
    }

    override suspend fun deleteIfUnreferenced(assetId: String): Int {
        if (assetId in referencedAssetIds) return 0
        return if (assets.remove(assetId) != null) 1 else 0
    }

    override suspend fun deleteAll(): Int {
        val count = assets.size
        assets.clear()
        return count
    }
}

private class TestEvidenceFileOperations : EvidenceFileOperations {
    var rejectMoveWhenTargetExists: Boolean = false
    var failDelete: (File) -> Boolean = { false }
    var failMove: (File, File) -> Boolean = { _, _ -> false }

    override fun createDirectories(directory: File) {
        Files.createDirectories(directory.toPath())
    }

    override fun createTempFile(directory: File): File =
        Files.createTempFile(directory.toPath(), ".import-", ".partial").toFile()

    override fun openInput(file: File): InputStream = file.inputStream()

    override fun openOutput(file: File): OutputStream = file.outputStream()

    override fun atomicMove(source: File, target: File) {
        if (failMove(source, target)) throw IOException("injected move failure: ${target.absolutePath}")
        if (rejectMoveWhenTargetExists && target.exists()) {
            throw FileAlreadyExistsException(target.absolutePath)
        }
        Files.move(source.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
    }

    override fun isRegularFile(file: File): Boolean = file.isFile

    override fun deleteIfExists(file: File): Boolean {
        if (failDelete(file)) throw IOException("injected delete failure: ${file.absolutePath}")
        return Files.deleteIfExists(file.toPath())
    }
}
