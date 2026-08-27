package com.nanzhufeng.expensecapture.ui.common

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupedActionCardContractTest {
    private val componentFile = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/common/GroupedActionCard.kt"
    )

    @Test
    fun sharedGroupedActionComponentOwnsTheReusableBoundary() {
        assertTrue("必须建立共享同类动作卡片组件", componentFile.exists())
        val source = componentFile.readText()
        assertTrue(source.contains("data class GroupedActionItem("))
        assertTrue(source.contains("fun GroupedActionCard("))
        assertTrue(source.contains("fun GroupedActionCell("))
        assertTrue(source.contains("Role.Button"))
        assertTrue(source.contains("IntrinsicSize.Min"))
        assertTrue(source.contains("heightIn(min = 124.dp)"))
        assertTrue(source.contains("groupedActionColumnCount("))
        assertTrue(source.contains("LocalAppSkinTokens.current"))
        assertTrue(source.contains("colors.calendarSurface"))
        assertTrue(source.contains("colors.divider"))
    }
}
