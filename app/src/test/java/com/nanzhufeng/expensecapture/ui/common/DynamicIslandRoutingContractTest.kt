package com.nanzhufeng.expensecapture.ui.common

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class DynamicIslandRoutingContractTest {
    @Test fun `app transient feedback no longer uses system toast`() {
        val activity = File("src/main/java/com/nanzhufeng/expensecapture/MainActivity.kt").readText()
        assertFalse("App feedback must route to the top island", activity.contains("Toast.makeText("))
        assertTrue(activity.contains("showIslandMessage("))
    }
}
