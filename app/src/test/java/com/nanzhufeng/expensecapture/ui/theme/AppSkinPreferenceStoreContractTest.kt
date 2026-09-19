package com.nanzhufeng.expensecapture.ui.theme

import android.content.SharedPreferences
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSkinPreferenceStoreContractTest {
    @Test
    fun missingOrUnknownStoredValueUsesTheApprovedDefault() {
        val preferences = SkinMemoryPreferences()
        val store = AppSkinPreferenceStore(preferences)

        assertEquals(AppSkin.CHARCOAL_RELIEF, store.read())

        preferences.edit().putString("selected_skin", "removed_skin").apply()
        assertEquals(AppSkin.CHARCOAL_RELIEF, store.read())
    }

    @Test
    fun writePersistsTheStableIdAndReadRestoresTheSkin() {
        val preferences = SkinMemoryPreferences()
        val store = AppSkinPreferenceStore(preferences)

        AppSkin.entries.forEach { skin ->
            store.write(skin)
            assertEquals(skin.id, preferences.getString("selected_skin", null))
            assertEquals(skin, AppSkinPreferenceStore(preferences).read())
        }
    }

    @Test
    fun storeUsesDedicatedPreferencesAndNeverJoinsBackupSettings() {
        val source = File(
            "src/main/java/com/nanzhufeng/expensecapture/ui/theme/AppSkinPreferenceStore.kt"
        ).readText()

        assertTrue(source.contains("private const val PREFERENCE_NAME = \"app_skin_preferences\""))
        assertTrue(source.contains("private const val KEY_SELECTED_SKIN = \"selected_skin\""))
        assertTrue(source.contains("AppSkin.fromStoredId("))
        assertFalse(source.contains("SharedPreferencesAppSettingsSnapshotStore"))
    }
}

private class SkinMemoryPreferences(
    private val values: MutableMap<String, Any?> = mutableMapOf()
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
    override fun edit(): SharedPreferences.Editor = Editor(values)
    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) = Unit

    private class Editor(
        private val target: MutableMap<String, Any?>
    ) : SharedPreferences.Editor {
        private val updates = mutableMapOf<String, Any?>()
        private val removals = mutableSetOf<String>()
        private var clearRequested = false

        override fun putString(key: String, value: String?) = apply { updates[key] = value }
        override fun putStringSet(key: String, values: MutableSet<String>?) =
            apply { updates[key] = values?.toSet() }
        override fun putInt(key: String, value: Int) = apply { updates[key] = value }
        override fun putLong(key: String, value: Long) = apply { updates[key] = value }
        override fun putFloat(key: String, value: Float) = apply { updates[key] = value }
        override fun putBoolean(key: String, value: Boolean) = apply { updates[key] = value }
        override fun remove(key: String) = apply { removals += key }
        override fun clear() = apply { clearRequested = true }
        override fun commit(): Boolean {
            applyChanges()
            return true
        }
        override fun apply() = applyChanges()

        private fun applyChanges() {
            if (clearRequested) target.clear()
            removals.forEach(target::remove)
            target.putAll(updates)
        }
    }
}
