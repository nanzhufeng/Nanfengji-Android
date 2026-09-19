package com.nanzhufeng.expensecapture.ui.settings

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AboutScreenContractTest {
    private val source = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/settings/AboutScreen.kt"
    ).readText()

    @Test
    fun aboutUsesActualVersionAndCurrentProjectInformation() {
        assertEquals("Android 版 1.0.14", nanfengjiVersionLabel("1.0.14"))
        assertTrue(source.contains("本地账本、自动截图收录与消费管理。"))
        assertTrue(source.contains("NanfengjiDevelopmentDate = \"2026-09-15 23:18\""))
        assertTrue(source.contains("nanzhufeng/Nanfengji-Android"))
        assertTrue(source.contains("nanfengjiAboutInfo(context)"))
    }

    @Test
    fun aboutKeepsTheReferenceCardStructureAndRealRepositoryLink() {
        assertTrue(source.contains("Card("))
        assertTrue(source.contains("HorizontalDivider("))
        assertTrue(source.contains("打开南枫记 GitHub 仓库"))
        assertTrue(source.contains("ClickableText("))
        assertTrue(source.contains("addStringAnnotation("))
        assertTrue(source.contains("annotation = NanfengjiGitHubUrl"))
        assertTrue(source.contains("val githubStart = linkText.indexOf(\"GitHub\")"))
        assertTrue(source.contains("textDecoration = TextDecoration.Underline"))
        assertTrue(source.contains("uriHandler.openUri(it.item)"))
    }
}
