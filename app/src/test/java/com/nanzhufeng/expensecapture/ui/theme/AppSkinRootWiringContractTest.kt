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
        assertTrue(themeSource.contains("fontSize: AppFontSize"))
        assertTrue(themeSource.contains("LocalDensity provides appDensity"))
        assertTrue(themeSource.contains("val LocalAppIconScale = staticCompositionLocalOf"))
        assertTrue(themeSource.contains("LocalAppIconScale provides appIconScale(fontSize)"))
    }

    @Test
    fun applicationOwnsExactlyOneDedicatedSkinPreferenceStore() {
        assertTrue(applicationSource.contains("lateinit var appSkinPreferenceStore: AppSkinPreferenceStore"))
        assertEquals(1, applicationSource.occurrencesOf("AppSkinPreferenceStore(applicationContext)"))
        assertFalse(applicationSource.contains("appSkinPreferenceStore = SharedPreferencesAppSettingsSnapshotStore"))
        assertTrue(applicationSource.contains("lateinit var appFontSizePreferenceStore: AppFontSizePreferenceStore"))
        assertEquals(1, applicationSource.occurrencesOf("AppFontSizePreferenceStore(applicationContext)"))
    }

    @Test
    fun activityPreviewsInMemoryAndOnlyPersistsTheCommittedSkin() {
        assertEquals(1, activitySource.occurrencesOf("app.appSkinPreferenceStore.read()"))
        assertTrue(activitySource.contains("var selectedSkin by remember"))
        assertTrue(Regex("""ExpenseCaptureTheme\(\s*skin = selectedSkin,\s*fontSize = selectedFontSize,[\s\S]*?\) \{\s*AppSurfaceBackground""").containsMatchIn(activitySource))
        assertTrue(activitySource.contains("selectedSkin = selectedSkin"))

        val previewStart = activitySource.indexOf("onSkinPreview = { skin ->")
        val previewEnd = activitySource.indexOf("},", previewStart)
        val previewUpdate = activitySource.indexOf("selectedSkin = skin", previewStart)
        assertTrue("预览回调必须存在", previewStart >= 0)
        assertTrue("预览只更新内存主题", previewUpdate in previewStart until previewEnd)
        assertFalse(
            "预览不得写入长期偏好",
            activitySource.substring(previewStart, previewEnd).contains("appSkinPreferenceStore.write")
        )

        val callbackStart = activitySource.indexOf("onSkinCommitted = { skin ->")
        val write = activitySource.indexOf("app.appSkinPreferenceStore.write(skin)", callbackStart)
        val update = activitySource.indexOf("selectedSkin = skin", write)
        assertTrue("提交回调必须存在", callbackStart >= 0)
        assertTrue("必须先持久化皮肤", write > callbackStart)
        assertTrue("持久化后才更新根状态", update > write)
    }

    @Test
    fun settingsAcceptsSkinStateWithoutOwningPersistence() {
        assertTrue(settingsSource.contains("selectedSkin: AppSkin"))
        assertTrue(settingsSource.contains("onSkinPreview: (AppSkin) -> Unit"))
        assertTrue(settingsSource.contains("onSkinCommitted: (AppSkin) -> Unit"))
        assertTrue(settingsSource.contains("selectedFontSize: AppFontSize"))
        assertTrue(settingsSource.contains("onFontSizeCommitted: (AppFontSize) -> Unit"))
        assertFalse(settingsSource.contains("AppSkinPreferenceStore("))
        assertFalse(settingsSource.contains("AppFontSizePreferenceStore("))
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
