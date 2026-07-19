package com.nanzhufeng.expensecapture.ui

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FoldableStateContractTest {
    @Test
    fun mainActivityHandlesFoldDisplayConfigurationWithoutRecreation() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val activity = Regex(
            """<activity[\s\S]*?android:name="\.MainActivity"[\s\S]*?</activity>"""
        ).find(manifest)?.value.orEmpty()

        listOf("orientation", "screenSize", "smallestScreenSize", "screenLayout", "density")
            .forEach { flag -> assertTrue("missing $flag", activity.contains(flag)) }
    }

    @Test
    fun mainShellUsesOneNavigationViewModelAndDoesNotPersistSensitiveState() {
        val source = File("src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt").readText()
        val navigation = File(
            "src/main/java/com/nanzhufeng/expensecapture/viewmodel/AppNavigationViewModel.kt"
        ).readText()

        assertTrue(source.contains("val navigationViewModel: AppNavigationViewModel = viewModel()"))
        assertTrue(source.contains("navigationViewModel.state.collectAsState()"))
        assertTrue(navigation.contains("SavedStateHandle"))
        listOf("selectedTab", "ledgerDateFilter", "categoryManagerOpen", "subscriptionManagerOpen")
            .forEach { state -> assertFalse(source.contains("var $state by")) }
        assertFalse(source.contains("var backupPassword by rememberSaveable"))
    }

    @Test
    fun calendarNavigatorConnectsItsTitleToTheMaterialDatePicker() {
        val source = File("src/main/java/com/nanzhufeng/expensecapture/ui/home/SpendingCalendarCard.kt").readText()

        listOf("DatePickerDialog(", "onTitleClick", "state.selectDate(", "toDatePickerUtcMillis()")
            .forEach { expected -> assertTrue("missing $expected", source.contains(expected)) }
    }
}
