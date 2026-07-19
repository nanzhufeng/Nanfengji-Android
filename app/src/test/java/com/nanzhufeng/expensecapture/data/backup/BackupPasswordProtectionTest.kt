package com.nanzhufeng.expensecapture.data.backup

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import kotlinx.coroutines.test.runTest
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupPasswordProtectionTest {
    @Test
    fun `encrypted backup opens only with the original password`() = runTest {
        val password = "南枫记-2026".toCharArray()
        val originalPassword = password.copyOf()
        val bytes = FullBackupArchive.writeToBytes(minimalSnapshot(), password)

        assertTrue(
            FullBackupArchive.inspect(ByteArrayInputStream(bytes), password = null) is
                FullBackupInspection.PasswordRequired
        )
        val rejected = FullBackupArchive.inspect(ByteArrayInputStream(bytes), "错误".toCharArray())
        assertEquals(
            BackupPasswordProtection.INVALID_PASSWORD_OR_ARCHIVE_REASON,
            (rejected as FullBackupInspection.Rejected).reason
        )
        val ready = FullBackupArchive.inspect(ByteArrayInputStream(bytes), password)
        assertTrue(ready is FullBackupInspection.Ready)
        ready as FullBackupInspection.Ready
        assertTrue(ready.preview.encrypted)
        ready.staged.close()
        assertArrayEquals(originalPassword, password)
    }

    @Test
    fun `empty password is rejected instead of creating a plain archive`() = runTest {
        val output = ByteArrayOutputStream()

        val write = FullBackupArchive.write(minimalSnapshot(), output, charArrayOf())
        val inspect = FullBackupArchive.inspect(ByteArrayInputStream(byteArrayOf()), charArrayOf())

        assertEquals(BackupPasswordProtection.EMPTY_PASSWORD_REASON, (write as FullBackupWriteResult.Rejected).reason)
        assertEquals(BackupPasswordProtection.EMPTY_PASSWORD_REASON, (inspect as FullBackupInspection.Rejected).reason)
        assertEquals(0, output.size())
    }

    @Test
    fun `every entry uses AES 256 and sensitive plaintext is absent from zip bytes`() = runTest {
        val password = charArrayOf('s', 'e', 'c', 'r', 'e', 't', '-', '4', '2')
        val ocr = "敏感 OCR 明文 订单 9988"
        val bytes = FullBackupArchive.writeToBytes(snapshotWithEvidence(ocr), password)
        val archive = File.createTempFile("password-headers-", ".zip")
        try {
            archive.writeBytes(bytes)
            ZipFile(archive).use { zip ->
                val headers = zip.fileHeaders
                assertTrue(headers.isNotEmpty())
                assertTrue(headers.any { it.fileName == "manifest.json" })
                assertTrue(headers.any { it.fileName.startsWith("evidence/originals/") })
                assertTrue(headers.any { it.fileName == "diagnostics/missing-assets.jsonl" })
                headers.forEach { header ->
                    assertTrue(header.isEncrypted)
                    assertEquals(EncryptionMethod.AES, header.encryptionMethod)
                    assertEquals(AesKeyStrength.KEY_STRENGTH_256, header.aesExtraDataRecord?.aesKeyStrength)
                }
            }
        } finally {
            archive.delete()
        }
        assertFalse(bytes.containsSequence(ocr.toByteArray(Charsets.UTF_8)))
        assertFalse(bytes.containsSequence(password.map(Char::code).map(Int::toByte).toByteArray()))
    }

    @Test
    fun `tampered encrypted content has one stable rejection reason`() = runTest {
        val password = "tamper-secret".toCharArray()
        val bytes = FullBackupArchive.writeToBytes(minimalSnapshot(), password)

        val result = FullBackupArchive.inspect(ByteArrayInputStream(tamperFirstEntry(bytes)), password)

        assertEquals(
            BackupPasswordProtection.INVALID_PASSWORD_OR_ARCHIVE_REASON,
            (result as FullBackupInspection.Rejected).reason
        )
    }

    @Test
    fun `truncated encrypted central directory has stable errors before encryption detection`() = runTest {
        val correctPassword = "central-secret".toCharArray()
        val bytes = FullBackupArchive.writeToBytes(minimalSnapshot(), correctPassword)
        val truncated = bytes.copyOf(bytes.size - 22)

        listOf(correctPassword, "wrong-central-secret".toCharArray()).forEach { password ->
            val result = FullBackupArchive.inspect(ByteArrayInputStream(truncated), password)
            assertEquals(
                BackupPasswordProtection.INVALID_PASSWORD_OR_ARCHIVE_REASON,
                (result as FullBackupInspection.Rejected).reason
            )
        }
        val withoutPassword = FullBackupArchive.inspect(ByteArrayInputStream(truncated), password = null)
        assertEquals(
            "备份文件已损坏或格式不受支持",
            (withoutPassword as FullBackupInspection.Rejected).reason
        )
    }

    @Test
    fun `damaged encrypted file header has the same error for correct and wrong passwords`() = runTest {
        val correctPassword = "header-secret".toCharArray()
        val bytes = FullBackupArchive.writeToBytes(minimalSnapshot(), correctPassword)
        val damaged = damageFirstCentralDirectoryHeader(bytes)

        listOf(correctPassword, "wrong-header-secret".toCharArray()).forEach { password ->
            val result = FullBackupArchive.inspect(ByteArrayInputStream(damaged), password)
            assertEquals(
                BackupPasswordProtection.INVALID_PASSWORD_OR_ARCHIVE_REASON,
                (result as FullBackupInspection.Rejected).reason
            )
        }
    }

    @Test
    fun `extra password still reads an unencrypted v1 archive`() = runTest {
        val bytes = FullBackupArchive.writeToBytes(minimalSnapshot(), password = null)

        val result = FullBackupArchive.inspect(ByteArrayInputStream(bytes), "unused-secret".toCharArray())

        assertFalse((result as FullBackupInspection.Ready).preview.encrypted)
        result.staged.close()
    }

    @Test
    fun `password required and wrong password leave no staged business content`() = runTest {
        val bytes = FullBackupArchive.writeToBytes(minimalSnapshot(), "stage-secret".toCharArray())
        val before = stagedDirectories()

        val required = FullBackupArchive.inspect(ByteArrayInputStream(bytes), password = null)
        val rejected = FullBackupArchive.inspect(ByteArrayInputStream(bytes), "wrong-secret".toCharArray())

        assertTrue(required is FullBackupInspection.PasswordRequired)
        assertEquals(
            BackupPasswordProtection.INVALID_PASSWORD_OR_ARCHIVE_REASON,
            (rejected as FullBackupInspection.Rejected).reason
        )
        assertFalse(rejected.reason.contains("wrong-secret"))
        assertEquals(before, stagedDirectories())
    }

    @Test
    fun `input temporary zip is cleaned for password required and successful inspection`() = runTest {
        val password = "cleanup-secret".toCharArray()
        val bytes = FullBackupArchive.writeToBytes(minimalSnapshot(), password)

        val passwordRequiredOps = RecordingTempOperations()
        val required = FullBackupArchive.inspect(
            ByteArrayInputStream(bytes),
            password = null,
            limits = ArchiveSafetyLimits(),
            tempOperations = passwordRequiredOps
        )
        assertTrue(required is FullBackupInspection.PasswordRequired)
        assertEquals(passwordRequiredOps.createdZips, passwordRequiredOps.deletedZips)
        assertTrue(passwordRequiredOps.createdStages.isEmpty())
        passwordRequiredOps.assertNoPhysicalResiduals()

        val successOps = RecordingTempOperations()
        val ready = FullBackupArchive.inspect(
            ByteArrayInputStream(bytes),
            password,
            ArchiveSafetyLimits(),
            successOps
        ) as FullBackupInspection.Ready
        assertEquals(successOps.createdZips, successOps.deletedZips)
        assertEquals(1, successOps.createdStages.size)
        ready.staged.close()
        assertEquals(successOps.createdStages, successOps.deletedStages)
        successOps.assertNoPhysicalResiduals()
    }

    @Test
    fun `input copy failure cleans temporary zip and returns stable rejection`() = runTest {
        val operations = RecordingTempOperations()
        val brokenInput = object : ByteArrayInputStream(byteArrayOf(1, 2, 3)) {
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
                throw IOException("synthetic copy failure")
        }

        val result = FullBackupArchive.inspect(
            brokenInput,
            password = null,
            limits = ArchiveSafetyLimits(),
            tempOperations = operations
        )

        assertEquals(
            BackupPasswordProtection.DAMAGED_OR_UNSUPPORTED_REASON,
            (result as FullBackupInspection.Rejected).reason
        )
        assertEquals(operations.createdZips, operations.deletedZips)
        assertTrue(operations.createdStages.isEmpty())
        operations.assertNoPhysicalResiduals()
    }

    @Test
    fun `write post validation failure cleans temporary zip`() = runTest {
        val operations = RecordingTempOperations(failStageCreation = true)

        val result = FullBackupArchive.write(
            minimalSnapshot(),
            ByteArrayOutputStream(),
            password = null,
            tempOperations = operations
        )

        assertTrue(result is FullBackupWriteResult.Rejected)
        assertEquals(operations.createdZips, operations.deletedZips)
        operations.assertNoPhysicalResiduals()
    }

    @Test
    fun `output copy failure cleans write temporary zip`() = runTest {
        val operations = RecordingTempOperations()
        val brokenOutput = object : java.io.OutputStream() {
            override fun write(value: Int) = throw IOException("synthetic output failure")
            override fun write(buffer: ByteArray, offset: Int, length: Int) =
                throw IOException("synthetic output failure")
        }

        val result = FullBackupArchive.write(
            minimalSnapshot(),
            brokenOutput,
            password = null,
            tempOperations = operations
        )

        assertTrue(result is FullBackupWriteResult.Rejected)
        assertEquals(operations.createdZips, operations.deletedZips)
        operations.assertNoPhysicalResiduals()
    }

    @Test
    fun `write cleanup failure preserves successful backup semantics with a warning`() = runTest {
        val operations = RecordingTempOperations(reportZipDeleteFailure = true)
        val output = ByteArrayOutputStream()

        val result = FullBackupArchive.write(
            minimalSnapshot(),
            output,
            password = null,
            tempOperations = operations
        ) as FullBackupWriteResult.Success

        assertTrue(output.size() > 0)
        assertEquals(BackupPasswordProtection.TEMP_CLEANUP_WARNING, result.cleanupWarning)
        assertEquals(operations.createdZips, operations.deletedZips)
        operations.assertNoPhysicalResiduals()
    }

    @Test
    fun `input temp cleanup failure closes ready stage and returns stable rejection`() = runTest {
        val bytes = FullBackupArchive.writeToBytes(minimalSnapshot())
        val operations = RecordingTempOperations(reportZipDeleteFailure = true)

        val result = FullBackupArchive.inspect(
            ByteArrayInputStream(bytes),
            password = null,
            limits = ArchiveSafetyLimits(),
            tempOperations = operations
        )

        assertEquals(
            BackupPasswordProtection.TEMP_CLEANUP_FAILURE_REASON,
            (result as FullBackupInspection.Rejected).reason
        )
        assertEquals(operations.createdStages, operations.deletedStages)
        operations.assertNoPhysicalResiduals()
    }

    @Test
    fun `stage cleanup failure is observable without leaking its path`() = runTest {
        val bytes = FullBackupArchive.writeToBytes(minimalSnapshot())
        val operations = RecordingTempOperations(reportStageDeleteFailure = true)
        val ready = FullBackupArchive.inspect(
            ByteArrayInputStream(bytes),
            password = null,
            limits = ArchiveSafetyLimits(),
            tempOperations = operations
        ) as FullBackupInspection.Ready

        val failure = runCatching { ready.staged.close() }.exceptionOrNull()

        assertTrue(failure is IOException)
        assertEquals(BackupPasswordProtection.TEMP_CLEANUP_FAILURE_REASON, failure?.message)
        assertFalse(failure?.message.orEmpty().contains(ready.staged.directory.absolutePath))
        operations.assertNoPhysicalResiduals()
    }

    @Test
    fun `password helper clears internal copy but preserves caller array`() {
        val caller = "copy-lifecycle-secret".toCharArray()
        val original = caller.copyOf()
        var capturedInternal: CharArray? = null

        BackupPasswordProtection.usePasswordCopy(caller) { internal ->
            capturedInternal = requireNotNull(internal)
            assertNotSame(caller, internal)
            assertArrayEquals(original, internal)
        }

        assertTrue(requireNotNull(capturedInternal).all { it == '\u0000' })
        assertArrayEquals(original, caller)
    }

    private fun minimalSnapshot() = FullBackupSnapshot(
        appVersion = "1.0-test",
        createdAt = 1_234L,
        settings = AppSettingsSnapshot(
            screenshotCaptureDesiredEnabled = true,
            guidedPlatformIds = setOf("wechat")
        )
    )

    private fun snapshotWithEvidence(ocr: String): FullBackupSnapshot {
        val original = "not-a-real-image-but-valid-backup-bytes".toByteArray(Charsets.UTF_8)
        val sha = java.security.MessageDigest.getInstance("SHA-256")
            .digest(original)
            .joinToString("") { "%02x".format(it) }
        return minimalSnapshot().copy(
            expenses = listOf(
                BackupExpense(
                    "expense-1", 9.88, 0.0, "", null, "商户", "商户", ocr,
                    "SHOPPING", "", "CN", "CNY", "", "image", 100L, "IMAGE",
                    0.9, false, "EXPENSE", true, "dedup-1", 100L, 101L
                )
            ),
            screenshotEvidence = listOf(
                BackupScreenshotEvidence(
                    "screenshot-1", 100L, 101L, ocr, 9.88, "商户",
                    "expense-1", "IMPORTED", "", "asset-available", "AUTO_SCREENSHOT"
                )
            ),
            assets = listOf(
                BackupEvidenceAsset(
                    "asset-available", sha, "image/png", "png", original.size.toLong(), 1, 1,
                    "AUTO_SCREENSHOT", "AVAILABLE", "", 100L, 101L
                ),
                BackupEvidenceAsset(
                    "asset-missing", null, "image/png", "png", 0L, 0, 0,
                    "AUTO_SCREENSHOT", "ORIGINAL_MISSING", "来源文件不存在", 100L, 101L
                )
            ),
            missingAssets = listOf(
                MissingAssetDiagnostic("asset-missing", "ORIGINAL_MISSING", "来源文件不存在")
            ),
            originalBytes = mapOf("asset-available" to original)
        )
    }

    private fun tamperFirstEntry(bytes: ByteArray): ByteArray {
        val tampered = bytes.copyOf()
        require(tampered.size > 30 && tampered.readIntLe(0) == 0x04034b50)
        val fileNameLength = tampered.readShortLe(26)
        val extraLength = tampered.readShortLe(28)
        val encryptedDataOffset = 30 + fileNameLength + extraLength
        val authenticationByte = encryptedDataOffset + 18
        require(authenticationByte < tampered.size)
        tampered[authenticationByte] = (tampered[authenticationByte].toInt() xor 0x01).toByte()
        return tampered
    }

    private fun damageFirstCentralDirectoryHeader(bytes: ByteArray): ByteArray {
        val damaged = bytes.copyOf()
        val signature = byteArrayOf(0x50, 0x4b, 0x01, 0x02)
        val offset = damaged.indices.firstOrNull { start ->
            start + signature.size <= damaged.size &&
                signature.indices.all { index -> damaged[start + index] == signature[index] }
        } ?: error("测试 ZIP 缺少中央目录 header")
        damaged[offset] = 0x00
        return damaged
    }

    private fun ByteArray.readShortLe(offset: Int): Int =
        (this[offset].toInt() and 0xff) or ((this[offset + 1].toInt() and 0xff) shl 8)

    private fun ByteArray.readIntLe(offset: Int): Int =
        readShortLe(offset) or (readShortLe(offset + 2) shl 16)

    private fun ByteArray.containsSequence(sequence: ByteArray): Boolean =
        sequence.isNotEmpty() && indices.any { start ->
            start + sequence.size <= size && sequence.indices.all { offset -> this[start + offset] == sequence[offset] }
        }

    private fun stagedDirectories(): Set<String> =
        File(requireNotNull(System.getProperty("java.io.tmpdir"))).listFiles().orEmpty()
            .filter { it.isDirectory && it.name.startsWith("nanfeng-full-backup-stage-") }
            .mapTo(mutableSetOf()) { it.absolutePath }

    private class RecordingTempOperations(
        private val reportZipDeleteFailure: Boolean = false,
        private val failStageCreation: Boolean = false,
        private val reportStageDeleteFailure: Boolean = false
    ) : BackupTempOperations {
        val createdZips = mutableListOf<File>()
        val deletedZips = mutableListOf<File>()
        val createdStages = mutableListOf<File>()
        val deletedStages = mutableListOf<File>()

        override fun createTempZip(prefix: String): File =
            File.createTempFile(prefix, ".zip").also(createdZips::add)

        override fun createStageDirectory(): File {
            if (failStageCreation) throw IOException("synthetic stage creation failure")
            return kotlin.io.path.createTempDirectory("task6-stage-test-").toFile().also(createdStages::add)
        }

        override fun deleteTempZip(file: File): Boolean {
            deletedZips += file
            val physicallyDeleted = !file.exists() || file.delete()
            return physicallyDeleted && !reportZipDeleteFailure
        }

        override fun deleteStageDirectory(directory: File): Boolean {
            deletedStages += directory
            val physicallyDeleted = !directory.exists() || directory.deleteRecursively()
            return physicallyDeleted && !reportStageDeleteFailure
        }

        fun assertNoPhysicalResiduals() {
            assertTrue(createdZips.none(File::exists))
            assertTrue(createdStages.none(File::exists))
        }
    }
}
