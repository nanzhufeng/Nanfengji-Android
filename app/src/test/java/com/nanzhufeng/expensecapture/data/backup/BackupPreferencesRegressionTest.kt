package com.nanzhufeng.expensecapture.data.backup

import android.content.SharedPreferences
import com.nanzhufeng.expensecapture.data.screenshot.SharedPreferencesScreenshotCapturePreferences
import com.nanzhufeng.expensecapture.data.subscription.SharedPreferencesSubscriptionEditorDraftStore
import com.nanzhufeng.expensecapture.data.subscription.SubscriptionEditorDraft
import com.nanzhufeng.expensecapture.domain.model.L1Category
import com.nanzhufeng.expensecapture.domain.subscription.SubscriptionCadence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupPreferencesRegressionTest {
    @Test
    fun `restore writes desired but resets actual watermark and seen ids`() {
        val preferences = MemoryPreferences(
            mutableMapOf("enabled" to true, "watermark" to 88L, "seen_ids" to setOf("4"))
        )
        val store = SharedPreferencesScreenshotCapturePreferences(preferences)
        assertTrue(store.desiredEnabled()) // 旧安装没有 desired key 时回退 actual。

        assertTrue(store.replaceDesiredEnabled(true))

        assertTrue(store.desiredEnabled())
        assertFalse(store.settings.value.enabled)
        assertEquals(0L, store.settings.value.watermarkMillis)
        assertTrue(store.seenIds().isEmpty())
    }

    @Test
    fun `failed desired restore does not pretend in memory actual was changed`() {
        val preferences = MemoryPreferences(mutableMapOf("enabled" to true), commitSucceeds = false)
        val store = SharedPreferencesScreenshotCapturePreferences(preferences)

        assertFalse(store.replaceDesiredEnabled(false))

        assertTrue(store.settings.value.enabled)
    }

    @Test
    fun `cloud callback only follows a committed portable setting change`() {
        var successfulSignals = 0
        val successful = SharedPreferencesScreenshotCapturePreferences(MemoryPreferences()) {
            successfulSignals++
        }
        assertTrue(successful.replaceDesiredEnabled(true))
        assertEquals(1, successfulSignals)

        var failedSignals = 0
        val failed = SharedPreferencesScreenshotCapturePreferences(
            MemoryPreferences(commitSucceeds = false)
        ) { failedSignals++ }
        assertFalse(failed.replaceDesiredEnabled(true))
        assertEquals(0, failedSignals)
    }

    @Test
    fun `failed screenshot setting writes do not advance in memory state`() {
        val store = SharedPreferencesScreenshotCapturePreferences(
            MemoryPreferences(mutableMapOf("enabled" to false), commitSucceeds = false)
        )

        store.enable(123L)
        store.setAutoDeleteEnabled(false)
        store.markSeen(9L)

        assertFalse(store.settings.value.enabled)
        assertTrue(store.settings.value.autoDeleteEnabled)
        assertTrue(store.seenIds().isEmpty())
    }

    @Test
    fun `draft replace is one complete set and enumerates only present groups`() {
        val preferences = MemoryPreferences()
        val store = SharedPreferencesSubscriptionEditorDraftStore(preferences)
        store.save(99, draft("stale"))

        assertTrue(store.replaceAll(mapOf("new" to draft("new"), "plan-7" to draft("seven"))))

        assertEquals(setOf("new", "plan-7"), store.listAll().keys)
        assertEquals("new", store.listAll().getValue("new").merchant)
        assertEquals("seven", store.listAll().getValue("plan-7").merchant)
    }

    @Test
    fun `portable draft changes emit one coalescible cloud signal per store action`() {
        var signals = 0
        val store = SharedPreferencesSubscriptionEditorDraftStore(MemoryPreferences()) { signals++ }

        store.save(7, draft("seven"))
        assertEquals(1, signals)
        assertTrue(store.replaceAll(mapOf("new" to draft("new"))))
        assertEquals(2, signals)
        store.clear(0)
        assertEquals(3, signals)
    }

    private fun draft(merchant: String) = SubscriptionEditorDraft(
        merchant, "1", L1Category.MEMBERSHIP, "CNY", "其他会员", "",
        SubscriptionCadence.MONTHLY, "", "1", 1
    )
}

private class MemoryPreferences(
    private val values: MutableMap<String, Any?> = mutableMapOf(),
    private val commitSucceeds: Boolean = true
) : SharedPreferences {
    override fun getAll(): MutableMap<String, *> = values.toMutableMap()
    override fun getString(key: String, defValue: String?): String? = values[key] as? String ?: defValue
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? =
        ((values[key] as? Set<String>) ?: defValues)?.toMutableSet()
    override fun getInt(key: String, defValue: Int) = values[key] as? Int ?: defValue
    override fun getLong(key: String, defValue: Long) = values[key] as? Long ?: defValue
    override fun getFloat(key: String, defValue: Float) = values[key] as? Float ?: defValue
    override fun getBoolean(key: String, defValue: Boolean) = values[key] as? Boolean ?: defValue
    override fun contains(key: String) = values.containsKey(key)
    override fun edit(): SharedPreferences.Editor = Editor(values, commitSucceeds)
    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

    private class Editor(
        private val target: MutableMap<String, Any?>,
        private val succeeds: Boolean
    ) : SharedPreferences.Editor {
        private val updates = mutableMapOf<String, Any?>()
        private val removals = mutableSetOf<String>()
        private var clear = false
        override fun putString(key: String, value: String?) = apply { updates[key] = value }
        override fun putStringSet(key: String, values: MutableSet<String>?) = apply { updates[key] = values?.toSet() }
        override fun putInt(key: String, value: Int) = apply { updates[key] = value }
        override fun putLong(key: String, value: Long) = apply { updates[key] = value }
        override fun putFloat(key: String, value: Float) = apply { updates[key] = value }
        override fun putBoolean(key: String, value: Boolean) = apply { updates[key] = value }
        override fun remove(key: String) = apply { removals += key }
        override fun clear() = apply { clear = true }
        override fun commit(): Boolean {
            if (!succeeds) return false
            applyChanges()
            return true
        }
        override fun apply() = applyChanges()
        private fun applyChanges() {
            if (clear) target.clear()
            removals.forEach(target::remove)
            target.putAll(updates)
        }
    }
}
