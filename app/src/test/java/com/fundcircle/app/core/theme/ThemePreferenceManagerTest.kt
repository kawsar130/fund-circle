package com.fundcircle.app.core.theme

import android.content.SharedPreferences
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ThemePreferenceManagerTest {

    /** Records what the system was told, as SystemAppNightMode would pass to UiModeManager. */
    private class RecordingNightMode : AppNightMode {
        val applied = mutableListOf<AppearanceMode>()
        override fun apply(mode: AppearanceMode) { applied += mode }
    }

    private val nightMode = RecordingNightMode()

    private fun createFakePrefs(initial: Map<String, Any?> = emptyMap()): SharedPreferences {
        val storage = initial.toMutableMap()
        return object : SharedPreferences {
            private val editor = object : SharedPreferences.Editor {
                private val pending = mutableMapOf<String, Any?>()
                private var clearRequested = false

                override fun putString(key: String?, value: String?): SharedPreferences.Editor = this
                override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = this
                override fun putInt(key: String?, value: Int): SharedPreferences.Editor = this
                override fun putLong(key: String?, value: Long): SharedPreferences.Editor = this
                override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = this
                override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor {
                    if (key != null) pending[key] = value
                    return this
                }

                override fun remove(key: String?): SharedPreferences.Editor {
                    if (key != null) pending[key] = null
                    return this
                }

                override fun clear(): SharedPreferences.Editor {
                    clearRequested = true
                    return this
                }

                override fun commit(): Boolean {
                    apply()
                    return true
                }

                override fun apply() {
                    if (clearRequested) {
                        storage.clear()
                        clearRequested = false
                    }
                    pending.forEach { (k, v) ->
                        if (v == null) storage.remove(k) else storage[k] = v
                    }
                    pending.clear()
                }
            }

            override fun getAll(): MutableMap<String, *> = storage
            override fun getString(key: String?, defValue: String?): String? = defValue
            override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
            override fun getInt(key: String?, defValue: Int): Int = defValue
            override fun getLong(key: String?, defValue: Long): Long = defValue
            override fun getFloat(key: String?, defValue: Float): Float = defValue
            override fun getBoolean(key: String?, defValue: Boolean): Boolean =
                storage[key] as? Boolean ?: defValue

            override fun contains(key: String?): Boolean = storage.containsKey(key)
            override fun edit(): SharedPreferences.Editor = editor
            override fun registerOnSharedPreferenceChangeListener(
                listener: SharedPreferences.OnSharedPreferenceChangeListener?
            ) = Unit

            override fun unregisterOnSharedPreferenceChangeListener(
                listener: SharedPreferences.OnSharedPreferenceChangeListener?
            ) = Unit
        }
    }

    @Test
    fun `appearance is SYSTEM when nothing was saved`() {
        assertThat(ThemePreferenceManager(createFakePrefs(), nightMode).appearance.value).isEqualTo(AppearanceMode.SYSTEM)
    }

    @Test
    fun `setAppearance persists LIGHT and DARK across instances`() {
        val prefs = createFakePrefs()

        ThemePreferenceManager(prefs, nightMode).setAppearance(AppearanceMode.DARK)
        assertThat(ThemePreferenceManager(prefs, nightMode).appearance.value).isEqualTo(AppearanceMode.DARK)

        ThemePreferenceManager(prefs, nightMode).setAppearance(AppearanceMode.LIGHT)
        assertThat(ThemePreferenceManager(prefs, nightMode).appearance.value).isEqualTo(AppearanceMode.LIGHT)
    }

    @Test
    fun `setAppearance emits the new mode at once`() {
        val manager = ThemePreferenceManager(createFakePrefs(), nightMode)
        manager.setAppearance(AppearanceMode.DARK)
        assertThat(manager.appearance.value).isEqualTo(AppearanceMode.DARK)
    }

    @Test
    fun `setAppearance SYSTEM removes the saved choice`() {
        val prefs = createFakePrefs()
        val manager = ThemePreferenceManager(prefs, nightMode)

        manager.setAppearance(AppearanceMode.DARK)
        manager.setAppearance(AppearanceMode.SYSTEM)

        assertThat(prefs.contains(ThemePreferenceManager.KEY_DARK_THEME_OVERRIDE)).isFalse()
        assertThat(manager.appearance.value).isEqualTo(AppearanceMode.SYSTEM)
        assertThat(ThemePreferenceManager(prefs, nightMode).appearance.value).isEqualTo(AppearanceMode.SYSTEM)
    }

    @Test
    fun `a choice saved by the old switch is read back`() {
        val dark = createFakePrefs(mapOf(ThemePreferenceManager.KEY_DARK_THEME_OVERRIDE to true))
        val light = createFakePrefs(mapOf(ThemePreferenceManager.KEY_DARK_THEME_OVERRIDE to false))

        assertThat(ThemePreferenceManager(dark, nightMode).appearance.value).isEqualTo(AppearanceMode.DARK)
        assertThat(ThemePreferenceManager(light, nightMode).appearance.value).isEqualTo(AppearanceMode.LIGHT)
    }

    @Test
    fun `isDark resolves each mode`() {
        assertThat(AppearanceMode.SYSTEM.isDark(systemIsDark = true)).isTrue()
        assertThat(AppearanceMode.SYSTEM.isDark(systemIsDark = false)).isFalse()
        assertThat(AppearanceMode.LIGHT.isDark(systemIsDark = true)).isFalse()
        assertThat(AppearanceMode.DARK.isDark(systemIsDark = false)).isTrue()
    }

    @Test
    fun `choosing a mode tells the system, so the splash and window follow it`() {
        ThemePreferenceManager(createFakePrefs(), nightMode).setAppearance(AppearanceMode.DARK)

        assertThat(nightMode.applied).containsExactly(AppearanceMode.DARK)
    }

    @Test
    fun `applySaved tells the system the stored choice`() {
        val prefs = createFakePrefs(mapOf(ThemePreferenceManager.KEY_DARK_THEME_OVERRIDE to false))

        ThemePreferenceManager(prefs, nightMode).applySaved()

        assertThat(nightMode.applied).containsExactly(AppearanceMode.LIGHT)
    }
}
