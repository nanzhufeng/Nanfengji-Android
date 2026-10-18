package com.nanzhufeng.expensecapture.ui.settings

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsActionGroupContractTest {
    private val source = File(
        "src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsActionGroup.kt"
    ).readText()

    @Test
    fun settingsOwnACompactSingleColumnActionFormat() {
        assertTrue(source.contains("data class SettingsActionItem("))
        assertTrue(source.contains("fun SettingsActionGroup("))
        assertTrue(source.contains("heightIn(min = 66.dp)"))
        assertTrue(source.contains("Role.Button"))
        assertTrue(source.contains("item.supportingText?.takeIf"))
        assertTrue(source.contains("item.valueText?.takeIf"))
        assertTrue(source.contains("val enabled: Boolean = true"))
        assertTrue(source.contains("clickable(enabled = item.enabled"))
        assertTrue("设置动作不应复用统计宫格的双列策略", !source.contains("BoxWithConstraints"))
        assertTrue("设置动作不应为了填满卡片强制显示说明", !source.contains("heightIn(min = 124.dp)"))
    }
}
