package com.nanzhufeng.expensecapture.data.backup

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import net.lingala.zip4j.io.outputstream.ZipOutputStream as Zip4jOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupFormatDetectorTest {
    private val detector = BackupFormatDetector()

    @Test
    fun `full v4 is recognized as complete backup`() {
        val result = BackupFormatDetector().inspect(zipOf("manifest.json" to """{"format":"nanfeng-full-backup","version":4}""".toByteArray()))
        assertEquals(BackupFormat.FULL_V4, result.format)
        assertTrue(result.isCompleteBackup)
    }

    @Test
    fun `legacy v2 is importable but explicitly incomplete`() {
        val result = detector.inspect(zipOf("manifest.properties" to legacyManifest("2")))

        assertEquals(BackupFormat.LEGACY_PORTABLE_V2, result.format)
        assertFalse(result.isCompleteBackup)
        assertEquals(LEGACY_WARNING, result.warning)
    }

    @Test
    fun `legacy v3 is importable but explicitly incomplete`() {
        val result = detector.inspect(zipOf("manifest.properties" to legacyManifest("3")))

        assertEquals(BackupFormat.LEGACY_PORTABLE_V3, result.format)
        assertFalse(result.isCompleteBackup)
        assertEquals(LEGACY_WARNING, result.warning)
    }

    @Test
    fun `legacy v4 is importable but explicitly incomplete`() {
        val result = detector.inspect(zipOf("manifest.properties" to legacyManifest("4")))

        assertEquals(BackupFormat.LEGACY_PORTABLE_V4, result.format)
        assertFalse(result.isCompleteBackup)
        assertEquals(LEGACY_WARNING, result.warning)
    }

    @Test
    fun `full v1 is complete based on manifest json`() {
        val result = detector.inspect(
            zipOf("manifest.json" to "{\"format\":\"nanfeng-full-backup\",\"version\":1}".toByteArray())
        )

        assertEquals(BackupFormat.FULL_V1, result.format)
        assertTrue(result.isCompleteBackup)
        assertEquals("", result.warning)
    }

    @Test
    fun `full v2 is complete based on the shared supported version set`() {
        val result = detector.inspect(
            zipOf("manifest.json" to "{\"format\":\"nanfeng-full-backup\",\"version\":2}".toByteArray())
        )

        assertEquals(BackupFormat.FULL_V2, result.format)
        assertTrue(result.isCompleteBackup)
        assertEquals("", result.warning)
    }

    @Test
    fun `full v3 is complete and includes the correction learning capable format`() {
        val result = detector.inspect(
            zipOf("manifest.json" to "{\"format\":\"nanfeng-full-backup\",\"version\":3}".toByteArray())
        )

        assertEquals(BackupFormat.FULL_V3, result.format)
        assertTrue(result.isCompleteBackup)
    }

    @Test
    fun `full v1 manifest larger than legacy detector limit remains recognizable`() {
        val manifest = fullManifestWithPadding(256 * 1024)

        val result = detector.inspect(zipOf("manifest.json" to manifest))

        assertEquals(BackupFormat.FULL_V1, result.format)
        assertTrue(result.isCompleteBackup)
    }

    @Test
    fun `full v1 manifest beyond full backup limit is unsupported`() {
        val manifest = fullManifestWithPadding((BackupArchiveSafety.MAX_FULL_MANIFEST_BYTES + 1).toInt())

        val result = detector.inspect(zipOf("manifest.json" to manifest))

        assertEquals(BackupFormat.UNSUPPORTED, result.format)
    }

    @Test
    fun `encrypted full backup without password remains unverified`() {
        val result = detector.inspect(encryptedFullBackup())

        assertEquals(BackupFormat.ENCRYPTED_UNVERIFIED_ARCHIVE, result.format)
        assertTrue(result.requiresPassword)
        assertTrue(result.warning.contains("需密码验证格式"))
    }

    @Test
    fun `encrypted full backup is confirmed only after its manifest is decrypted`() {
        val result = detector.inspect(encryptedFullBackup(), "secret".toCharArray())

        assertEquals(BackupFormat.PASSWORD_PROTECTED_FULL_BACKUP, result.format)
        assertTrue(result.isCompleteBackup)
    }

    @Test
    fun `encrypted unknown archive is never named a full backup`() {
        val result = detector.inspect(
            encryptedArchive("{\"format\":\"other\",\"version\":1}".toByteArray()),
            "secret".toCharArray()
        )

        assertEquals(BackupFormat.ENCRYPTED_UNVERIFIED_ARCHIVE, result.format)
        assertFalse(result.isCompleteBackup)
    }

    @Test
    fun `encrypted archive with duplicate manifest is not confirmed as full backup`() {
        val result = detector.inspect(encryptedDuplicateManifestArchive(), "secret".toCharArray())

        assertEquals(BackupFormat.ENCRYPTED_UNVERIFIED_ARCHIVE, result.format)
    }

    @Test
    fun `temporary archive cleanup failure returns stable unsupported result`() {
        val operations = FailingDeleteTempOperations()
        val result = BackupFormatDetector(tempOperations = operations).inspect(
            zipOf("manifest.properties" to legacyManifest("3"))
        )

        assertEquals(BackupFormat.UNSUPPORTED, result.format)
        assertEquals(BackupFormatDetector.TEMP_CLEANUP_FAILURE_WARNING, result.warning)
        assertFalse(result.warning.contains(operations.file.absolutePath))
        operations.file.delete()
    }

    @Test
    fun `zip bytes are detected regardless of misleading filename or mime`() {
        val result = detector.inspect(ByteArrayInputStream(zipOf("manifest.properties" to legacyManifest("3"))))

        assertEquals(BackupFormat.LEGACY_PORTABLE_V3, result.format)
    }

    @Test
    fun `missing malformed and truncated manifests are unsupported`() {
        val missing = detector.inspect(zipOf("ledger.csv" to "rows".toByteArray()))
        val malformed = detector.inspect(zipOf("manifest.json" to "not-json".toByteArray()))
        val truncated = detector.inspect(byteArrayOf(0x50, 0x4b, 0x03, 0x04))

        assertEquals(BackupFormat.UNSUPPORTED, missing.format)
        assertEquals(BackupFormat.UNSUPPORTED, malformed.format)
        assertEquals(BackupFormat.UNSUPPORTED, truncated.format)
    }

    @Test
    fun `wrong format or version is unsupported`() {
        val wrongLegacyFormat = detector.inspect(
            zipOf("manifest.properties" to "format=other\nversion=3\n".toByteArray())
        )
        val wrongLegacyVersion = detector.inspect(
            zipOf("manifest.properties" to legacyManifest("5"))
        )
        val wrongFullVersion = detector.inspect(
            zipOf("manifest.json" to "{\"format\":\"nanfeng-full-backup\",\"version\":99}".toByteArray())
        )
        val wrongFullFormat = detector.inspect(
            zipOf("manifest.json" to "{\"format\":\"other\",\"version\":1}".toByteArray())
        )

        assertEquals(BackupFormat.UNSUPPORTED, wrongLegacyFormat.format)
        assertEquals(BackupFormat.UNSUPPORTED, wrongLegacyVersion.format)
        assertEquals(BackupFormat.UNSUPPORTED, wrongFullVersion.format)
        assertEquals(BackupFormat.UNSUPPORTED, wrongFullFormat.format)
    }

    @Test
    fun `unsafe paths and duplicate manifests are unsupported`() {
        val traversal = detector.inspect(
            zipOf(
                "../manifest.properties" to legacyManifest("3"),
                "manifest.properties" to legacyManifest("3")
            )
        )
        val duplicate = detector.inspect(duplicateManifestZip())

        assertEquals(BackupFormat.UNSUPPORTED, traversal.format)
        assertEquals(BackupFormat.UNSUPPORTED, duplicate.format)
    }

    @Test
    fun `absolute backslash and directory entries are unsupported`() {
        val absolute = detector.inspect(zipOf("/manifest.properties" to legacyManifest("3")))
        val backslash = detector.inspect(zipOf("folder\\manifest.properties" to legacyManifest("3")))
        val directory = detector.inspect(zipOfDirectory("folder/"))

        assertEquals(BackupFormat.UNSUPPORTED, absolute.format)
        assertEquals(BackupFormat.UNSUPPORTED, backslash.format)
        assertEquals(BackupFormat.UNSUPPORTED, directory.format)
    }

    @Test
    fun `detector enforces entry single entry and total limits`() {
        val manifest = legacyManifest("3")
        val overEntryCount = BackupFormatDetector(ArchiveSafetyLimits(maxEntries = 1, maxEntryBytes = 1024, maxTotalBytes = 1024))
            .inspect(zipOf("manifest.properties" to manifest, "ledger.csv" to byteArrayOf()))
        val overSingleEntry = BackupFormatDetector(ArchiveSafetyLimits(maxEntries = 10, maxEntryBytes = manifest.size.toLong() - 1, maxTotalBytes = 1024))
            .inspect(zipOf("manifest.properties" to manifest))
        val overTotal = BackupFormatDetector(ArchiveSafetyLimits(maxEntries = 10, maxEntryBytes = 1024, maxTotalBytes = manifest.size.toLong() - 1))
            .inspect(zipOf("manifest.properties" to manifest))

        assertEquals(BackupFormat.UNSUPPORTED, overEntryCount.format)
        assertEquals(BackupFormat.UNSUPPORTED, overSingleEntry.format)
        assertEquals(BackupFormat.UNSUPPORTED, overTotal.format)
    }

    private fun legacyManifest(version: String) =
        "format=nanfeng-portable-ledger\nversion=$version\n".toByteArray()

    private fun fullManifestWithPadding(paddingBytes: Int): ByteArray =
        "{\"format\":\"nanfeng-full-backup\",\"version\":1,\"padding\":\"${"x".repeat(paddingBytes)}\"}"
            .toByteArray()

    private fun encryptedArchive(
        manifest: ByteArray = "{\"format\":\"nanfeng-full-backup\",\"version\":1}".toByteArray()
    ): ByteArray = ByteArrayOutputStream().use { output ->
        Zip4jOutputStream(output, "secret".toCharArray()).use { zip ->
            zip.putNextEntry(BackupPasswordProtection.entryParameters("manifest.json", encrypted = true))
            zip.write(manifest)
            zip.closeEntry()
        }
        output.toByteArray()
    }

    private fun encryptedFullBackup(): ByteArray = runBlocking {
        FullBackupArchive.writeToBytes(
            FullBackupSnapshot(
                appVersion = "0.1.0",
                createdAt = 1L,
                settings = AppSettingsSnapshot(false, emptySet())
            ),
            "secret".toCharArray()
        )
    }

    private fun encryptedDuplicateManifestArchive(): ByteArray = ByteArrayOutputStream().use { output ->
        Zip4jOutputStream(output, "secret".toCharArray()).use { zip ->
            listOf("manifest.json", "manifest.jsox").forEach { name ->
                zip.putNextEntry(BackupPasswordProtection.entryParameters(name, encrypted = true))
                zip.write("{\"format\":\"nanfeng-full-backup\",\"version\":1}".toByteArray())
                zip.closeEntry()
            }
        }
        val bytes = output.toByteArray()
        val from = "manifest.jsox".toByteArray()
        val to = "manifest.json".toByteArray()
        for (index in 0..bytes.size - from.size) {
            if (from.indices.all { bytes[index + it] == from[it] }) to.copyInto(bytes, index)
        }
        bytes
    }

    private fun zipOf(vararg entries: Pair<String, ByteArray>): ByteArray = ByteArrayOutputStream().use { output ->
        ZipOutputStream(output).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content)
                zip.closeEntry()
            }
        }
        output.toByteArray()
    }

    private fun zipOfDirectory(name: String): ByteArray = ByteArrayOutputStream().use { output ->
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry(name))
            zip.closeEntry()
        }
        output.toByteArray()
    }

    private fun duplicateManifestZip(): ByteArray {
        val bytes = zipOf(
            "manifest.properties" to legacyManifest("2"),
            "manifest.propertiex" to legacyManifest("3")
        )
        val from = "manifest.propertiex".toByteArray()
        val to = "manifest.properties".toByteArray()
        for (index in 0..bytes.size - from.size) {
            if (from.indices.all { bytes[index + it] == from[it] }) to.copyInto(bytes, index)
        }
        return bytes
    }

    private companion object {
        const val LEGACY_WARNING = "不包含自定义分类、商户学习、完整配置和原始截图"
    }

    private class FailingDeleteTempOperations : BackupFormatTempOperations {
        val file: File = File.createTempFile("backup-format-detector-test-", ".zip")

        override fun createTempZip(): File = file

        override fun deleteTempZip(file: File): Boolean = false
    }
}
