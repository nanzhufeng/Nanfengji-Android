package com.nanzhufeng.expensecapture.ui.common

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class DynamicIslandSuccessIconContractTest {
    @Test fun captureSuccessKeepsTheMintRingAndPaleTickAsSeparateLayers() {
        val icon = File("src/main/res/drawable/ic_island_check.xml").readText()

        assertTrue(icon.contains("android:strokeColor=\"#FF39F5A5\""))
        assertTrue(icon.contains("android:strokeColor=\"#FFE5FFF1\""))
        assertTrue(icon.contains("android:strokeLineCap=\"round\""))
        assertTrue(icon.contains("android:strokeWidth=\"3.2\""))
    }

    @Test fun successIconIsNotRecolouredByTheSharedStatusTint() {
        val island = File("src/main/java/com/nanzhufeng/expensecapture/feedback/islet/IsletIsland.kt").readText()

        assertTrue(island.contains("IslandKind.SUCCESS -> Color(0xFF39F5A5)"))
        assertTrue(island.contains("else if (notice.kind == IslandKind.SUCCESS) {"))
        assertTrue(island.contains("Image(painter = painterResource(R.drawable.ic_island_check)"))
    }
}
