package com.nanzhufeng.expensecapture.data.export

import android.content.Intent
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import java.io.File

/** Real resolver/SAF calls backed by an isolated local provider, never a user's files. */
class ExportTestDocumentsProvider : DocumentsProvider() {
    private val files = linkedMapOf<String, Pair<String, String>>()
    private var nextId = 0
    private val root get() = File(context!!.cacheDir, "export-provider").apply { mkdirs() }
    override fun onCreate() = true
    override fun queryRoots(projection: Array<out String>?): Cursor = MatrixCursor(arrayOf("root_id", "document_id", "title", "flags")).apply {
        addRow(arrayOf("exports", "exports", "测试导出目录", 0))
    }
    override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor =
        documentCursor(projection).apply { addDocument(this, documentId) }
    override fun queryChildDocuments(parentDocumentId: String, projection: Array<out String>?, sortOrder: String?): Cursor =
        documentCursor(projection).apply { files.keys.forEach { addDocument(this, it) } }
    private fun documentCursor(projection: Array<out String>?) = MatrixCursor(projection ?: arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE, DocumentsContract.Document.COLUMN_FLAGS))
    private fun addDocument(cursor: MatrixCursor, id: String) {
        val pair = files[id]
        cursor.addRow(cursor.columnNames.map { column -> when (column) {
            DocumentsContract.Document.COLUMN_DOCUMENT_ID -> id
            DocumentsContract.Document.COLUMN_DISPLAY_NAME -> pair?.first ?: "测试导出目录"
            DocumentsContract.Document.COLUMN_MIME_TYPE -> pair?.second ?: DocumentsContract.Document.MIME_TYPE_DIR
            DocumentsContract.Document.COLUMN_FLAGS -> if (pair == null) DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE else DocumentsContract.Document.FLAG_SUPPORTS_WRITE or DocumentsContract.Document.FLAG_SUPPORTS_DELETE
            else -> null
        } }.toTypedArray())
    }
    override fun createDocument(parentDocumentId: String, mimeType: String, displayName: String): String {
        check(parentDocumentId == "exports")
        check(files.values.none { it.first == displayName }) { "Existing document must not be overwritten" }
        val id = "file-${++nextId}"
        files[id] = displayName to mimeType
        File(root, id).createNewFile()
        return id
    }
    override fun openDocument(documentId: String, mode: String, signal: CancellationSignal?): ParcelFileDescriptor =
        ParcelFileDescriptor.open(File(root, documentId), ParcelFileDescriptor.parseMode(mode))
    override fun deleteDocument(documentId: String) {
        check(files.remove(documentId) != null)
        check(File(root, documentId).delete())
    }
    override fun isChildDocument(parentDocumentId: String, documentId: String) = parentDocumentId == "exports" && documentId in files
    fun names(): List<String> = files.values.map { it.first }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class AndroidExportDirectoryAccessTest {
    private fun provider(): ExportTestDocumentsProvider {
        val context = RuntimeEnvironment.getApplication()
        val provider = ExportTestDocumentsProvider()
        provider.attachInfo(context, ProviderInfo().apply {
            authority = "export.test.documents"
            exported = true
            grantUriPermissions = true
            readPermission = "android.permission.MANAGE_DOCUMENTS"
            writePermission = "android.permission.MANAGE_DOCUMENTS"
        })
        ShadowContentResolver.registerProviderInternal("export.test.documents", provider)
        return provider
    }
    private val tree get() = DocumentsContract.buildTreeDocumentUri("export.test.documents", "exports")

    @Test fun directoryGrantSurvivesRecreationAndEveryFormatWritesReadableBytes() {
        val provider = provider()
        val context = RuntimeEnvironment.getApplication()
        RememberedExportDirectory(context).remember(tree.toString())
        val recreated = RememberedExportDirectory(context)
        val formats = listOf("text/csv" to "账本.csv", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" to "账本.xlsx",
            "image/png" to "账本.png", "application/zip" to "分页图片.zip", "application/zip" to "完整备份.zip")
        formats.forEach { (mime, name) ->
            val ready = recreated.create(mime, name) as ExportDestination.Ready
            val bytes = "fixture:$name".toByteArray()
            context.contentResolver.openOutputStream(Uri.parse(ready.document))!!.use { it.write(bytes) }
            assertArrayEquals(bytes, context.contentResolver.openInputStream(Uri.parse(ready.document))!!.use { it.readBytes() })
        }
        assertEquals(formats.map { it.second }, provider.names())
    }

    @Test fun sameNameCreatesAnotherDocumentAndKeepsOriginalBytes() {
        val provider = provider()
        val context = RuntimeEnvironment.getApplication()
        val directory = RememberedExportDirectory(context)
        directory.remember(tree.toString())
        val first = directory.create("application/zip", "完整备份.zip") as ExportDestination.Ready
        context.contentResolver.openOutputStream(Uri.parse(first.document))!!.use { it.write(byteArrayOf(1, 2, 3)) }
        val second = directory.create("application/zip", "完整备份.zip") as ExportDestination.Ready
        assertNotEquals(first.document, second.document)
        assertEquals(listOf("完整备份.zip", "完整备份 (2).zip"), provider.names())
        assertArrayEquals(byteArrayOf(1, 2, 3), context.contentResolver.openInputStream(Uri.parse(first.document))!!.use { it.readBytes() })
        directory.discard(second.document)
        assertEquals(listOf("完整备份.zip"), provider.names())
    }

    @Test fun fileOnlyPermissionCannotBecomeDirectoryPermission() {
        provider()
        val context = RuntimeEnvironment.getApplication()
        val document = DocumentsContract.buildDocumentUri("export.test.documents", "individual-file")
        context.contentResolver.takePersistableUriPermission(document, Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        assertTrue(AndroidExportDirectoryAccess(context).writableTrees().isEmpty())
        assertEquals(ExportDestination.ChooseDirectory(null), RememberedExportDirectory(context).create("text/csv", "账本.csv"))
    }

    @Test fun revokedRealGrantRequestsDirectoryAgainAndDoesNotCreateFile() {
        val provider = provider()
        val context = RuntimeEnvironment.getApplication()
        val directory = RememberedExportDirectory(context)
        directory.remember(tree.toString())
        context.contentResolver.releasePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        assertEquals(ExportDestination.ChooseDirectory(tree.toString()), directory.create("application/zip", "完整备份.zip"))
        assertTrue(provider.names().isEmpty())
    }
}
