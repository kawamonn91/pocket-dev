package com.ttech.pocketdev

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

class ServerSettingsTest {
    private class InMemoryPrefs : SharedPreferences {
        val map = mutableMapOf<String, Any?>()
        override fun getAll(): MutableMap<String, *> = map
        override fun getString(key: String?, defValue: String?): String? = map[key] as? String ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
        override fun getInt(key: String?, defValue: Int): Int = map[key] as? Int ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = map[key] as? Long ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = map[key] as? Float ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = map[key] as? Boolean ?: defValue
        override fun contains(key: String?): Boolean = map.containsKey(key)
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val ops = mutableListOf<() -> Unit>()
            override fun putString(key: String?, value: String?) = apply { ops += { if (key != null) map[key] = value } }
            override fun putStringSet(key: String?, values: MutableSet<String>?) = this
            override fun putInt(key: String?, value: Int) = apply { ops += { if (key != null) map[key] = value } }
            override fun putLong(key: String?, value: Long) = apply { ops += { if (key != null) map[key] = value } }
            override fun putFloat(key: String?, value: Float) = apply { ops += { if (key != null) map[key] = value } }
            override fun putBoolean(key: String?, value: Boolean) = apply { ops += { if (key != null) map[key] = value } }
            override fun remove(key: String?) = apply { ops += { if (key != null) map.remove(key) } }
            override fun clear() = apply { ops += { map.clear() } }
            override fun commit(): Boolean { apply(); return true }
            override fun apply() { ops.forEach { it() }; ops.clear() }
        }
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    }

    @Test
    fun backsUpCorruptTargetsListInsteadOfOverwriting() {
        val prefs = InMemoryPrefs()
        prefs.map["targets_list_json"] = "{corrupt json"
        val settings = ServerSettings(prefs)

        assertEquals(emptyList<ConnectionTarget>(), settings.loadAll())
        assertEquals("{corrupt json", prefs.getString("targets_list_corrupt", null))

        settings.save(ConnectionTarget("http://127.0.0.1:8080", "tok"))
        assertEquals("{corrupt json", prefs.getString("targets_list_corrupt", null))
        assertEquals(1, settings.loadAll().size)
    }
}
