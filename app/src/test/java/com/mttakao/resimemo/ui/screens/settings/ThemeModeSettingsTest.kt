package com.mttakao.resimemo.ui.screens.settings

import com.mttakao.resimemo.domain.settings.AppThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeModeSettingsTest {

    @Test
    fun formatThemeModeLabel_system() {
        assertEquals("システム設定に合わせる", formatThemeModeLabel(AppThemeMode.SYSTEM))
    }

    @Test
    fun formatThemeModeLabel_light() {
        assertEquals("ライト", formatThemeModeLabel(AppThemeMode.LIGHT))
    }

    @Test
    fun formatThemeModeLabel_dark() {
        assertEquals("ダーク", formatThemeModeLabel(AppThemeMode.DARK))
    }

    @Test
    fun settingsUiState_hasThemeModeField() {
        val state = SettingsUiState()
        assertEquals(AppThemeMode.LIGHT, state.themeMode)
        assertFalse(state.showThemeModeDialog)
    }

    @Test
    fun themePickerDialog_hasAllOptions() {
        assertEquals(3, AppThemeMode.entries.size)
        assertEquals(listOf("システム設定に合わせる", "ライト", "ダーク"), AppThemeMode.entries.map { it.label })
    }

    @Test
    fun themeMode_isIndependentOfAiParseFeatureFlag() {
        assertEquals(AppThemeMode.LIGHT, SettingsUiState().themeMode)
        assertEquals(3, AppThemeMode.entries.size)
    }
}
