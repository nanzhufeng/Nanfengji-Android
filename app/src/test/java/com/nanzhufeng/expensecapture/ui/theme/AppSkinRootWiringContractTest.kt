package com.nanzhufeng.expensecapture.ui.theme

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSkinRootWiringContractTest {
    private val themeSource = source("ui/theme/Theme.kt")
    private val applicationSource = source("ExpenseCaptureApplication.kt")
    private val activitySource = source("MainActivity.kt")
    private val settingsSource = source("ui/settings/SettingsScreen.kt")

    @Test
    fun themePublishesTheSelectedSkinAndTokensToTheWholeComposeTree() {
        assertTrue(themeSource.contains("val LocalAppSkin = staticCompositionLocalOf"))
        assertTrue(themeSource.contains("val LocalAppSkinTokens = staticCompositionLocalOf"))
        assertTrue(themeSource.contains("skin: AppSkin"))
        assertTrue(themeSource.contains("LocalAppSkin provides skin"))
        assertTrue(themeSource.contains("LocalAppSkinTokens provides tokens"))
    }

    @Test
    fun applicationOwnsExactlyOneDedicatedSkinPreferenceStore() {
        assertTrue(applicationSource.contains("lateinit var appSkinPreferenceStore: AppSkinPreferenceStore"))
        assertEquals(1, applicationSource.occurrencesOf("AppSkinPreferenceStore(applicationContext)"))
        assertFalse(applicationSource.contains("appSkinPreferenceStore = SharedPreferencesAppSettingsSnapshotStore"))
    }

    @Test
    fun activityReadsOnceWrapsTheTreeAndPersistsBeforeUpdatingState() {
        assertEquals(1, activitySource.occurrencesOf("app.appSkinPreferenceStore.read()"))
        assertTrue(activitySource.contains("var selectedSkin by remember"))
        assertTrue(activitySource.contains("ExpenseCaptureTheme(skin = selectedSkin)"))
        assertTrue(activitySource.contains("selectedSkin = selectedSkin"))

        val callbackStart = activitySource.indexOf("onSkinSelected = { skin ->")
        val write = activitySource.indexOf("app.appSkinPreferenceStore.write(skin)", callbackStart)
        val update = activitySource.indexOf("selectedSkin = skin", write)
        assertTrue("设置页根回调必须存在", callbackStart >= 0)
        assertTrue("必须先持久化皮肤", write > callbackStart)
        assertTrue("持久化后才更新根状态", update > write)
    }

    @Test
    fun settingsAcceptsSkinStateWithoutOwningPersistence() {
        assertTrue(settingsSource.contains("selectedSkin: AppSkin"))
        assertTrue(settingsSource.contains("onSkinSelected: (AppSkin) -> Unit"))
        assertFalse(settingsSource.contains("AppSkinPreferenceStore("))
        assertFalse(settingsSource.contains("SharedPreferences"))
    }

    @Test
    fun skinStateDoesNotEnterViewModelsRoomOrBackupSnapshots() {
        val forbiddenOwners = sequenceOf(
            File("src/main/java/com/nanzhufeng/expensecapture/viewmodel"),
            File("src/main/java/com/nanzhufeng/expensecapture/data/db"),
            File("src/main/java/com/nanzhufeng/expensecapture/data/backup/AppSettingsSnapshotStore.kt")
        ).flatMap { path ->
            if (path.isDirectory) path.walkTopDown().filter(File::isFile) else sequenceOf(path)
        }.filter { it.extension == "kt" }

        forbiddenOwners.forEach { file ->
            val source = file.readText()
            assertFalse("${file.path} 不得持有 AppSkin", source.contains("AppSkin"))
            assertFalse("${file.path} 不得持有 selected_skin", source.contains("selected_skin"))
        }
    }

    private fun source(relativePath: String): String = File(
        "src/main/java/com/nanzhufeng/expensecapture/$relativePath"
    ).readText()
}

private fun String.occurrencesOf(needle: String): Int =
    windowed(needle.length, step = 1).count { it == needle }
