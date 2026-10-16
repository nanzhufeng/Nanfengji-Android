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
class ExportDirectorySettingsTest {
    private class Access : ExportDirectoryAccess {
        val grants = mutableListOf<String>()
        val createdIn = mutableListOf<String>()
        var reject = false
        override fun writableTrees() = grants.toList()
        override fun persist(tree: String) { if (reject) throw SecurityException(); grants.add(tree) }
        override fun description(tree: String) = tree.substringAfterLast('/')
        override fun create(tree: String, mimeType: String, fileName: String): String {
            createdIn += tree
            return "$tree/document/$fileName"
        }
    }

    @Test fun changingSettingCreatesNoFileAndAllFollowingFormatsUseNewDirectory() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val lifecycle = Robolectric.buildActivity(ComponentActivity::class.java).create()
        val activity = lifecycle.get()
        try {
            val access = Access()
            val preferences = RuntimeEnvironment.getApplication().getSharedPreferences("setting-test", Context.MODE_PRIVATE)
            val directory = RememberedExportDirectory(preferences, access)
            directory.remember("content://files/tree/old")
            val messages = mutableListOf<String>()
            val settings = ExportDirectorySettings(activity, messages::add, directory, dispatcher)
            val picker = RememberedExportFilePicker(activity, {}, messages::add, directory, dispatcher)
            lifecycle.start().resume()
            settings.refresh()
            assertEquals("old", settings.directoryLabel.value)
            settings.choose()
            val launch = shadowOf(activity).nextStartedActivityForResult
            assertEquals(Intent.ACTION_OPEN_DOCUMENT_TREE, launch.intent.action)
            activity.activityResultRegistry.dispatchResult(launch.requestCode, Activity.RESULT_OK,
                Intent().setData(Uri.parse("content://files/tree/new")))
            assertEquals("new", settings.directoryLabel.value)
            assertTrue(access.createdIn.isEmpty())
            listOf("csv", "xlsx", "png", "images.zip", "backup.zip").forEach { extension ->
                picker.launcher("application/octet-stream") { assertNotNull(it) }.launch("ledger.$extension")
            }
            assertEquals(List(5) { "content://files/tree/new" }, access.createdIn)
            assertNull(shadowOf(activity).nextStartedActivityForResult)
            settings.choose()
            val canceled = shadowOf(activity).nextStartedActivityForResult
            activity.activityResultRegistry.dispatchResult(canceled.requestCode, Activity.RESULT_CANCELED, null)
            assertEquals("content://files/tree/new", directory.selectedTree())
        } finally { lifecycle.pause().stop().destroy(); Dispatchers.resetMain() }
    }

    @Test fun failedSettingChangeKeepsPreviousDirectoryAndReportsFailure() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        val lifecycle = Robolectric.buildActivity(ComponentActivity::class.java).create()
        val activity = lifecycle.get()
        try {
            val access = Access()
            val preferences = RuntimeEnvironment.getApplication().getSharedPreferences("setting-failure", Context.MODE_PRIVATE)
            val directory = RememberedExportDirectory(preferences, access)
            directory.remember("content://files/tree/old")
            val messages = mutableListOf<String>()
            val settings = ExportDirectorySettings(activity, messages::add, directory, dispatcher)
            lifecycle.start().resume()
            settings.refresh(); settings.choose()
            val launch = shadowOf(activity).nextStartedActivityForResult
            access.reject = true
            activity.activityResultRegistry.dispatchResult(launch.requestCode, Activity.RESULT_OK,
                Intent().setData(Uri.parse("content://files/tree/new")))
            assertEquals("content://files/tree/old", directory.selectedTree())
            assertEquals("old", settings.directoryLabel.value)
            assertTrue(messages.single().contains("无法保存目录授权"))
            assertTrue(access.createdIn.isEmpty())
        } finally { lifecycle.pause().stop().destroy(); Dispatchers.resetMain() }
    }
}
