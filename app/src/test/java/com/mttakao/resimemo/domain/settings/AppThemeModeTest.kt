package com.mttakao.resimemo.domain.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppThemeModeTest {

    @Test
    fun fromStorage_unknownValue_fallsBackToLight() {
        assertEquals(AppThemeMode.LIGHT, AppThemeMode.fromStorage("unknown"))
        assertEquals(AppThemeMode.LIGHT, AppThemeMode.fromStorage(null))
    }

    @Test
    fun resolveDarkTheme_respectsMode() {
        assertFalse(AppThemeMode.LIGHT.resolveDarkTheme(systemInDarkTheme = true))
        assertTrue(AppThemeMode.DARK.resolveDarkTheme(systemInDarkTheme = false))
        assertTrue(AppThemeMode.SYSTEM.resolveDarkTheme(systemInDarkTheme = true))
        assertFalse(AppThemeMode.SYSTEM.resolveDarkTheme(systemInDarkTheme = false))
    }
}
