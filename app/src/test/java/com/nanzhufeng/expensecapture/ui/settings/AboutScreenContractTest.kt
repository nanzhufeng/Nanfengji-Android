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
        assertTrue(source.contains("BuildConfig.NANFENG_BUILD_TIMESTAMP"))
        assertTrue(source.contains("nanzhufeng/Nanfengji-Android"))
        assertTrue(source.contains("nanfengjiAboutInfo(context)"))
    }

    @Test
    fun aboutShowsTheBuildGitCommitAndWhetherSourceWasDirty() {
        assertEquals("构建基准 Commit：abcdef123456", nanfengjiGitCommitLabel("abcdef1234567890", false))
        assertEquals(
            "构建基准 Commit：abcdef123456（含未提交修改）",
            nanfengjiGitCommitLabel("abcdef1234567890", true)
        )
        assertTrue(source.contains("BuildConfig.NANFENG_BUILD_GIT_COMMIT"))
        assertTrue(source.contains("BuildConfig.NANFENG_BUILD_GIT_DIRTY"))
        assertTrue(source.contains("开发时间：\${aboutInfo.buildTimestamp}"))
    }

    @Test
    fun aboutKeepsTheReferenceCardStructureAndRealRepositoryLink() {
        assertTrue(source.contains("Card("))
        assertTrue(source.contains("HorizontalDivider("))
        assertTrue(source.contains("打开南枫记 GitHub 仓库"))
        assertTrue(source.contains("SelectionContainer {"))
        assertTrue(source.contains("combinedClickable("))
        assertTrue(source.contains("onLongClick = { clipboard.setText(AnnotatedString(NanfengjiGitHubUrl)) }"))
        assertTrue(source.contains("val githubStart = linkText.indexOf(\"GitHub\")"))
        assertTrue(source.contains("textDecoration = TextDecoration.Underline"))
        assertTrue(source.contains("color = SuishoujiColors.NanfengAiActionOrange"))
        assertTrue(source.contains("style = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary)"))
        assertTrue(source.contains("uriHandler.openUri(NanfengjiGitHubUrl)"))

        val developerPosition = source.indexOf("body = \"开发者：席瑞")
        val githubPosition = source.indexOf("linkText = \"源码与更新：GitHub")
        val copyrightPosition = source.indexOf("footerText = \"版权所有 © 2026 席瑞\"")
        assertTrue(developerPosition in 0 until githubPosition)
        assertTrue(githubPosition in 0 until copyrightPosition)
    }
}
