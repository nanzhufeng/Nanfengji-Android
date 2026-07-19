package com.nanzhufeng.expensecapture.data.evidence

import java.io.File
import kotlin.io.path.createTempDirectory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EvidenceGenerationStoreTest {
    private val relativePath = "originals/${"a".repeat(64)}.png"

    @Test
    fun `without pointer legacy originals remain the active generation`() {
        val root = createTempDirectory("evidence-legacy").toFile()
        val legacy = root.resolve(relativePath).apply { parentFile!!.mkdirs(); writeText("legacy") }
        val store = EvidenceGenerationStore(root)

        assertEquals(legacy, store.resolve(relativePath))
        assertEquals(null, store.activeGeneration())
    }

    @Test
    fun `switching generation changes resolver without moving legacy files`() {
        val root = createTempDirectory("evidence-generation").toFile()
        val legacy = root.resolve(relativePath).apply { parentFile!!.mkdirs(); writeText("legacy") }
        val store = EvidenceGenerationStore(root)
        val restored = store.generationDirectory("restore-1").resolve(relativePath).apply {
            parentFile!!.mkdirs(); writeText("restored")
        }

        assertTrue(store.activate("restore-1"))

        assertEquals(restored, store.resolve(relativePath))
        assertTrue(legacy.isFile)
        assertTrue(store.activate(null))
        assertEquals(legacy, store.resolve(relativePath))
    }

    @Test
    fun `failed pointer commit keeps the prior active generation`() {
        val pointer = object : EvidenceGenerationPointerStore {
            var value: String? = "old"
            override fun read(): String? = value
            override fun replace(generationId: String?): Boolean = false
        }
        val store = EvidenceGenerationStore(createTempDirectory("evidence-pointer").toFile(), pointer)

        assertFalse(store.activate("new"))

        assertEquals("old", store.activeGeneration())
    }
}
