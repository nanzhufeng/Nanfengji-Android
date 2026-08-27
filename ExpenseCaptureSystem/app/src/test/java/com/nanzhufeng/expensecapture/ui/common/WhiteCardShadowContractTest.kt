package com.nanzhufeng.expensecapture.ui.common

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class WhiteCardShadowContractTest {
    @Test
    fun majorWhiteCardOwnersUseOneSharedNaturalShadow() {
        val shared = File("src/main/java/com/nanzhufeng/expensecapture/ui/common/SuishoujiStyle.kt").readText()
        val files = listOf(
            "src/main/java/com/nanzhufeng/expensecapture/ui/common/GroupedActionCard.kt",
            "src/main/java/com/nanzhufeng/expensecapture/ui/settings/SettingsActionGroup.kt",
            "src/main/java/com/nanzhufeng/expensecapture/ui/home/HomeScreen.kt",
            "src/main/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarCard.kt",
            "src/main/java/com/nanzhufeng/expensecapture/ui/capture/ExpenseCard.kt",
            "src/main/java/com/nanzhufeng/expensecapture/ui/capture/NonExpenseSection.kt",
            "src/main/java/com/nanzhufeng/expensecapture/ui/capture/review/CaptureReviewScreen.kt"
        )

        assertTrue(shared.contains("fun Modifier.whiteCardShadow("))
        assertTrue(shared.contains("elevation = 9.dp"))
        files.forEach { file ->
            assertTrue("$file 必须复用统一白卡阴影", File(file).readText().contains(".whiteCardShadow("))
        }
        val review = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/capture/review/CaptureReviewScreen.kt"
        ).readText()
        assertTrue("待核对页必须避开 Android 状态栏", review.contains(".statusBarsPadding()"))
    }
}
