package com.nanzhufeng.expensecapture.data.export

import android.content.SharedPreferences
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import java.io.IOException

internal interface ExportDirectoryAccess {
    fun writableTrees(): List<String>
    fun persist(tree: String)
    fun create(tree: String, mimeType: String, fileName: String): String
    fun discard(document: String) = Unit
    fun description(tree: String): String = "已设置"
}

internal sealed interface ExportDestination {
    data class Ready(val document: String) : ExportDestination
    data class ChooseDirectory(val initialTree: String?) : ExportDestination
}

/** One device-local destination for every export format. Never stores a backup password. */
internal class RememberedExportDirectory(
    private val preferences: SharedPreferences,
    private val access: ExportDirectoryAccess
) {
    constructor(context: Context) : this(
        context.getSharedPreferences("export_destination", Context.MODE_PRIVATE),
        AndroidExportDirectoryAccess(context.applicationContext)
    )

    fun remember(tree: String) {
        access.persist(tree)
        check(preferences.edit().putString("tree_uri", tree).commit()) { "无法保存导出目录，请重试" }
    }

    fun selectedTree(): String? = preferences.getString("tree_uri", null) ?: access.writableTrees().singleOrNull()

    fun description(): String {
        val tree = selectedTree() ?: return "未设置，请点击选择保存位置"
        val label = runCatching { access.description(tree) }.getOrDefault("已设置")
        return if (tree in access.writableTrees()) label else "$label（需重新授权）"
    }

    fun create(mimeType: String, fileName: String): ExportDestination {
        val saved = preferences.getString("tree_uri", null)
        val grants = access.writableTrees()
        // Adopt only an unambiguous existing directory grant. Never infer a parent from a file grant.
        val tree = saved ?: grants.singleOrNull()?.also {
            check(preferences.edit().putString("tree_uri", it).commit()) { "无法保存导出目录，请重试" }
        } ?: return ExportDestination.ChooseDirectory(null)
        if (tree !in grants) return ExportDestination.ChooseDirectory(tree)
        return try {
            ExportDestination.Ready(access.create(tree, mimeType, fileName))
        } catch (_: SecurityException) {
            ExportDestination.ChooseDirectory(tree)
        } catch (_: IOException) {
            ExportDestination.ChooseDirectory(tree)
        }
    }

    fun discard(document: String) = access.discard(document)
}

/** SAF adapter: creates a new document and never opens an existing export for overwrite. */
internal class AndroidExportDirectoryAccess(context: Context) : ExportDirectoryAccess {
    private val resolver = context.contentResolver

    override fun writableTrees(): List<String> = resolver.persistedUriPermissions
        .filter { it.isWritePermission && DocumentsContract.isTreeUri(it.uri) }
        .map { it.uri.toString() }.distinct()

    override fun persist(tree: String) {
        val uri = Uri.parse(tree)
        require(DocumentsContract.isTreeUri(uri)) { "请选择保存目录" }
        resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        check(tree in writableTrees()) { "无法保留目录写入授权，请重新选择" }
    }

    override fun description(tree: String): String {
        val uri = Uri.parse(tree)
        val id = DocumentsContract.getTreeDocumentId(uri)
        if (uri.authority == "com.android.externalstorage.documents" && id.startsWith("primary:")) {
            val path = id.removePrefix("primary:").split('/').filter(String::isNotBlank)
            return (listOf("内部存储") + path).joinToString(" / ")
        }
        val document = DocumentsContract.buildDocumentUriUsingTree(uri, id)
        return resolver.query(document, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            ?.takeIf(String::isNotBlank) ?: "已设置"
    }

    override fun create(tree: String, mimeType: String, fileName: String): String {
        val uri = Uri.parse(tree)
        val id = DocumentsContract.getTreeDocumentId(uri)
        val parent = DocumentsContract.buildDocumentUriUsingTree(uri, id)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(uri, id)
        val names = mutableSetOf<String>()
        resolver.query(children, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), android.os.Bundle.EMPTY, null)
            ?.use { cursor -> while (cursor.moveToNext()) names.add(cursor.getString(0)) }
            ?: throw IOException("无法读取保存目录")
        val extension = fileName.lastIndexOf('.').takeIf { it > 0 } ?: fileName.length
        var name = fileName
        var suffix = 2
        while (name in names) {
            name = fileName.substring(0, extension) + " ($suffix)" + fileName.substring(extension)
            suffix++
        }
        return DocumentsContract.createDocument(resolver, parent, mimeType, name)?.toString()
            ?: throw IOException("无法在保存目录创建文件")
    }

    override fun discard(document: String) {
        check(DocumentsContract.deleteDocument(resolver, Uri.parse(document))) { "未完成导出文件清理失败" }
    }
}
