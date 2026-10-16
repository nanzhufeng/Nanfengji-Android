package com.nanzhufeng.expensecapture

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import com.nanzhufeng.expensecapture.data.export.ExportDirectoryAccess
import com.nanzhufeng.expensecapture.data.export.RememberedExportDirectory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class RememberedExportFilePickerTest {
    private class Access : ExportDirectoryAccess {
        val grants = mutableListOf<String>()
        override fun writableTrees() = grants.toList()
        override fun persist(tree: String) { grants.add(tree) }
        override fun create(tree: String, mimeType: String, fileName: String) = "$tree/document/$fileName"
    }

    @Test fun rememberedDirectoryBypassesSystemPickerForAllFiveExportEntrances() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val lifecycle = Robolectric.buildActivity(ComponentActivity::class.java).create()
        val activity = lifecycle.get()
        try {
            val access = Access()
            val preferences = RuntimeEnvironment.getApplication().getSharedPreferences("picker-test", Context.MODE_PRIVATE)
            val directory = RememberedExportDirectory(preferences, access)
            directory.remember("content://files/tree/preferred")
            val results = mutableListOf<Uri?>()
            val failures = mutableListOf<String>()
            val picker = RememberedExportFilePicker(activity, {}, failures::add, directory, dispatcher)
            lifecycle.start().resume()
            val formats = listOf("text/csv" to "账本.csv", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" to "账本.xlsx",
                "image/png" to "账本.png", "application/zip" to "分页图片.zip", "application/zip" to "完整备份.zip")
            formats.forEach { (mime, name) -> picker.launcher(mime, results::add).launch(name) }
            assertEquals(5, results.size)
            assertTrue(results.all { it.toString().startsWith("content://files/tree/preferred/") })
            assertTrue(failures.isEmpty())
            assertNull("remembered directory must never start a file chooser", shadowOf(activity).nextStartedActivityForResult)
        } finally {
            lifecycle.pause().stop().destroy()
            Dispatchers.resetMain()
        }
    }

    @Test fun unconfiguredExportNeverOpensDirectoryChooserAndPointsToSettings() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val lifecycle = Robolectric.buildActivity(ComponentActivity::class.java).create()
        val activity = lifecycle.get()
        try {
            val access = Access()
            val preferences = RuntimeEnvironment.getApplication().getSharedPreferences("picker-test", Context.MODE_PRIVATE)
            val results = mutableListOf<Uri?>()
            val failures = mutableListOf<String>()
            val directory = RememberedExportDirectory(preferences, access)
            val picker = RememberedExportFilePicker(activity, {}, failures::add, directory, dispatcher)
            lifecycle.start().resume()
            val export = picker.launcher("text/csv", results::add)
            export.launch("账本.csv")
            assertEquals(listOf<Uri?>(null), results)
            assertNull(preferences.getString("tree_uri", null))
            assertNull(shadowOf(activity).nextStartedActivityForResult)
            assertTrue(failures.single().contains("设置的“导出保存位置”"))
            directory.remember("content://files/tree/preferred")
            access.grants.clear()
            export.launch("账本.csv")
            assertEquals(listOf<Uri?>(null, null), results)
            assertNull(shadowOf(activity).nextStartedActivityForResult)
            assertEquals("content://files/tree/preferred", directory.selectedTree())
        } finally {
            lifecycle.pause().stop().destroy()
            Dispatchers.resetMain()
        }
    }
}
