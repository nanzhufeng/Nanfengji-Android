package com.nanzhufeng.expensecapture.data.export

import android.content.Context
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class RememberedExportDirectoryTest {
    private val preferences get() = RuntimeEnvironment.getApplication().getSharedPreferences("export-test", Context.MODE_PRIVATE)
    private val tree = "content://files/tree/chosen"

    @Test fun selectedDirectoryIsReusedForEveryFormatAfterRecreation() {
        val access = FakeAccess()
        RememberedExportDirectory(preferences, access).remember(tree)
        val recreated = RememberedExportDirectory(preferences, access)
        listOf("text/csv" to "账本.csv", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" to "账本.xlsx",
            "image/png" to "账本.png", "application/zip" to "流水图片.zip", "application/zip" to "完整备份.zip").forEach { (mime, name) ->
            val result = recreated.create(mime, name)
            assertEquals(ExportDestination.Ready("$tree/$name"), result)
        }
    }

    @Test fun noDirectoryRequestsOneSelection() {
        assertEquals(ExportDestination.ChooseDirectory(null), RememberedExportDirectory(preferences, FakeAccess()).create("text/csv", "账本.csv"))
    }

    @Test fun singleExistingDirectoryGrantIsReusedWithoutSelection() {
        val access = FakeAccess().apply { grants.add(tree) }
        assertEquals(ExportDestination.Ready("$tree/账本.csv"), RememberedExportDirectory(preferences, access).create("text/csv", "账本.csv"))
        assertEquals(tree, preferences.getString("tree_uri", null))
    }

    @Test fun multipleGrantsDoNotGuessUsersPreferredDirectory() {
        val access = FakeAccess().apply { grants.addAll(listOf(tree, "content://files/tree/other")) }
        assertEquals(ExportDestination.ChooseDirectory(null), RememberedExportDirectory(preferences, access).create("text/csv", "账本.csv"))
    }

    @Test fun revokedPreferredDirectoryDoesNotSilentlySwitchToAnotherGrant() {
        val access = FakeAccess()
        val directory = RememberedExportDirectory(preferences, access)
        directory.remember(tree)
        access.grants.clear()
        access.grants.add("content://files/tree/other")
        assertEquals(ExportDestination.ChooseDirectory(tree), directory.create("text/csv", "账本.csv"))
        assertEquals(tree, preferences.getString("tree_uri", null))
    }

    @Test fun unwritableDirectoryRequestsReauthorizationAtOriginalLocation() {
        val access = FakeAccess()
        val directory = RememberedExportDirectory(preferences, access)
        directory.remember(tree)
        access.failure = java.io.IOException("directory moved")
        assertEquals(ExportDestination.ChooseDirectory(tree), directory.create("text/csv", "账本.csv"))
        access.failure = SecurityException("grant revoked")
        assertEquals(ExportDestination.ChooseDirectory(tree), directory.create("application/zip", "完整备份.zip"))
    }

    @Test fun failedNewGrantLeavesPreviousChoiceIntact() {
        val access = FakeAccess()
        val directory = RememberedExportDirectory(preferences, access)
        directory.remember(tree)
        access.persistFailure = true
        try {
            directory.remember("content://files/tree/other")
            fail("permission failure must be reported")
        } catch (_: SecurityException) { }
        assertEquals(tree, preferences.getString("tree_uri", null))
    }

    private class FakeAccess : ExportDirectoryAccess {
        val grants = mutableListOf<String>()
        var failure: Exception? = null
        var persistFailure = false
        override fun writableTrees(): List<String> = grants.toList()
        override fun persist(tree: String) {
            if (persistFailure) throw SecurityException("cannot retain grant")
            if (tree !in grants) grants.add(tree)
        }
        override fun create(tree: String, mimeType: String, fileName: String): String {
            failure?.let { throw it }
            return "$tree/$fileName"
        }
    }
}
