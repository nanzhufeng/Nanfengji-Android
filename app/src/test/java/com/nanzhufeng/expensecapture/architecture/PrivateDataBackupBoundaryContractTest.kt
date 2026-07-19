package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivateDataBackupBoundaryContractTest {
    @Test
    fun `system backup cannot silently export ledger or screenshot originals`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val legacyRules = File("src/main/res/xml/backup_rules.xml").readText()
        val modernRules = File("src/main/res/xml/data_extraction_rules.xml").readText()

        assertTrue(manifest.contains("android:allowBackup=\"false\""))
        assertTrue(manifest.contains("android:fullBackupContent=\"@xml/backup_rules\""))
        assertTrue(manifest.contains("android:dataExtractionRules=\"@xml/data_extraction_rules\""))
        listOf("root", "file", "database", "sharedpref", "external").forEach { domain ->
            assertTrue(legacyRules.contains("domain=\"$domain\""))
            assertTrue(modernRules.contains("domain=\"$domain\""))
        }
    }
}
