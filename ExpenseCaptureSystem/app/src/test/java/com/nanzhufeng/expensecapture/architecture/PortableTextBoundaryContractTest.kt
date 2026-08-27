package com.nanzhufeng.expensecapture.architecture

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PortableTextBoundaryContractTest {
    private val root = File("src/main/java/com/nanzhufeng/expensecapture")

    @Test
    fun portableProtocolsUseOptionalTextContractInsteadOfDisplayPolicy() {
        val protocolFiles = listOf(
            "data/importexport/PortableLedgerFormat.kt",
            "data/importexport/CsvImporter.kt",
            "data/importexport/XlsxImporter.kt",
            "data/importexport/PortableSubscriptionArchive.kt"
        ).map(root::resolve)

        protocolFiles.forEach { file ->
            assertTrue("missing optional text contract: ${file.name}", file.readText().contains("OptionalTextFieldContract"))
            assertFalse("display policy leaked into protocol: ${file.name}", file.readText().contains("LedgerRemarkPolicy"))
        }
    }

    @Test
    fun fullBackupKeepsNativeNullableRemarkWithoutDisplayFallback() {
        val model = root.resolve("data/backup/FullBackupModels.kt").readText()
        val mapper = root.resolve("data/backup/FullBackupEntityMapper.kt").readText()

        assertTrue(model.contains("val createdAt: Long, val updatedAt: Long, val userRemark: String? = null"))
        assertTrue(mapper.contains("userRemark = entity.userRemark"))
        assertFalse(mapper.contains("LedgerRemarkPolicy"))
    }
}
