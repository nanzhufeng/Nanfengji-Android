package com.nanzhufeng.expensecapture.ui.settings

import androidx.compose.foundation.layout.statusBarsPadding

import com.nanzhufeng.expensecapture.ui.common.SecondaryPageHeader
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nanzhufeng.expensecapture.BuildConfig
import com.nanzhufeng.expensecapture.ui.common.SuishoujiColors
import com.nanzhufeng.expensecapture.ui.common.readingMaxWidthFor
import com.nanzhufeng.expensecapture.ui.common.whiteCardShadow
import com.nanzhufeng.expensecapture.ui.theme.LocalAppSkinTokens

internal const val AboutTypographyScale = 0.85f

internal const val NanfengjiGitHubUrl = "https://github.com/nanzhufeng/Nanfengji-Android"

internal data class NanfengjiAboutInfo(
    val versionName: String,
    val versionCode: Long,
    val gitCommit: String,
    val gitDirty: Boolean,
    val buildTimestamp: String
)

@Suppress("DEPRECATION")
internal fun nanfengjiAboutInfo(context: Context): NanfengjiAboutInfo {
    val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
    return NanfengjiAboutInfo(
        versionName = packageInfo.versionName ?: "未知版本",
        versionCode = packageInfo.longVersionCode,
        gitCommit = BuildConfig.NANFENG_BUILD_GIT_COMMIT,
        gitDirty = BuildConfig.NANFENG_BUILD_GIT_DIRTY,
        buildTimestamp = BuildConfig.NANFENG_BUILD_TIMESTAMP
    )
}

internal fun nanfengjiVersionLabel(versionName: String): String = "Android 版 $versionName"

internal fun nanfengjiGitCommitLabel(gitCommit: String, gitDirty: Boolean): String {
    val shortCommit = gitCommit.takeIf { it.matches(Regex("[0-9a-fA-F]{7,}")) }
        ?.take(12)
        ?: "未知"
    return "构建基准 Commit：$shortCommit" + if (gitDirty) "（含未提交修改）" else ""
}

@Composable
internal fun AboutScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val colors = LocalAppSkinTokens.current
    val aboutInfo = remember(context) { nanfengjiAboutInfo(context) }
    val cardShape = RoundedCornerShape(22.dp)

    BoxWithConstraints(modifier = modifier.fillMaxSize().statusBarsPadding()) {
        val readingMaxWidth = readingMaxWidthFor(maxWidth)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .then(readingMaxWidth?.let { Modifier.widthIn(max = it) } ?: Modifier)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(bottom = SettingsBottomContentInset),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    SecondaryPageHeader(title = "关于", onBack = onBack,
                        titleStyle = MaterialTheme.typography.titleLarge.copy(
                            fontSize = MaterialTheme.typography.titleLarge.fontSize * AboutTypographyScale,
                            lineHeight = MaterialTheme.typography.titleLarge.lineHeight * AboutTypographyScale))
                }
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .whiteCardShadow(cardShape),
                        shape = cardShape,
                        colors = CardDefaults.cardColors(containerColor = colors.calendarSurface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column {
                            AboutSection(
                                title = "南枫记",
                                body = "本地账本、自动截图收录与消费管理。"
                            )
                            HorizontalDivider(color = colors.divider.copy(alpha = 0.72f))
                            AboutSection(
                                title = "版本信息",
                                body = "${nanfengjiVersionLabel(aboutInfo.versionName)}\n" +
                                    nanfengjiGitCommitLabel(aboutInfo.gitCommit, aboutInfo.gitDirty) + "\n" +
                                    "开发时间：${aboutInfo.buildTimestamp}"
                            )
                            HorizontalDivider(color = colors.divider.copy(alpha = 0.72f))
                            AboutSection(
                                title = "功能审阅",
                                body = "二级分类支出排行 · 建议保留\n入口：图表 → 条形图 → 二级分类",
                                note = "与一级分类共用现有菜单，可直接比较子类支出并核对账单。"
                            )
                            HorizontalDivider(color = colors.divider.copy(alpha = 0.72f))
                            AboutSection(
                                title = "开发者信息",
                                body = "开发者：席瑞\n联系邮箱：nanzhufeng.studio@gmail.com",
                                bodyColor = colors.textPrimary,
                                linkText = "源码与更新：GitHub · nanzhufeng/Nanfengji-Android",
                                footerText = "版权所有 © 2026 席瑞"
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun AboutSection(
    title: String,
    body: String,
    bodyColor: Color? = null,
    linkText: String? = null,
    footerText: String? = null,
    note: String? = null
) {
    val colors = LocalAppSkinTokens.current
    val uriHandler = LocalUriHandler.current
    val bodyStyle = MaterialTheme.typography.bodyLarge.copy(
        fontSize = MaterialTheme.typography.bodyLarge.fontSize * AboutTypographyScale,
        lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * AboutTypographyScale,
        color = colors.textPrimary
    )
    val textMeasurer = rememberTextMeasurer()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = MaterialTheme.typography.titleLarge.fontSize * AboutTypographyScale,
                lineHeight = MaterialTheme.typography.titleLarge.lineHeight * AboutTypographyScale),
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary
        )
        SelectionContainer {
            Text(
                text = body,
                style = bodyStyle,
                color = bodyColor ?: colors.textSecondary
            )
        }
        if (note != null) {
            Text(note, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
        if (linkText != null) {
            val clipboard = LocalClipboardManager.current
            val githubStart = linkText.indexOf("GitHub")
            val annotatedLink = buildAnnotatedString {
                append(linkText)
                addStyle(
                    SpanStyle(
                        color = SuishoujiColors.NanfengAiActionOrange,
                        fontWeight = FontWeight.Medium,
                        textDecoration = TextDecoration.Underline
                    ),
                    start = githubStart,
                    end = linkText.length
                )
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val measuredWidth = textMeasurer.measure(
                    text = annotatedLink, style = bodyStyle, maxLines = 1, softWrap = false
                ).size.width.coerceAtLeast(1)
                val fit = minOf(1f, constraints.maxWidth.toFloat() / measuredWidth * 0.99f)
                val fittedFontSize = (bodyStyle.fontSize.value * fit).sp
            Text(
                text = annotatedLink,
                modifier = Modifier
                    .padding(top = 3.dp)
                    .semantics { contentDescription = "打开南枫记 GitHub 仓库；长按复制链接" }
                    .combinedClickable(
                        onClick = { uriHandler.openUri(NanfengjiGitHubUrl) },
                        onLongClick = { clipboard.setText(AnnotatedString(NanfengjiGitHubUrl)) }
                    ),
                style = bodyStyle.copy(fontSize = fittedFontSize),
                maxLines = 1,
                softWrap = false
            )
            }
        }
        if (footerText != null) {
            SelectionContainer {
                Text(
                    text = footerText,
                    style = bodyStyle,
                    color = colors.textPrimary
                )
            }
        }
    }
}
