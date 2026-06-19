package com.mttakao.resimemo.data.preferences

import androidx.test.core.app.ApplicationProvider
import com.mttakao.resimemo.domain.settings.AppThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class AppPreferencesThemeModeTest {

    private lateinit var preferences: AppPreferences

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        context.getSharedPreferences("resimemo_prefs", android.content.Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
        preferences = AppPreferences(context)
    }

    @Test
    fun defaultThemeMode_isLight() {
        assertEquals(AppThemeMode.LIGHT, preferences.getThemeMode())
    }

    @Test
    fun setThemeMode_light_persists() {
        preferences.setThemeMode(AppThemeMode.LIGHT)
        assertEquals(AppThemeMode.LIGHT, preferences.getThemeMode())
    }

    @Test
    fun setThemeMode_dark_persists() {
        preferences.setThemeMode(AppThemeMode.DARK)
        assertEquals(AppThemeMode.DARK, preferences.getThemeMode())
    }

    @Test
    fun setThemeMode_system_persists() {
        preferences.setThemeMode(AppThemeMode.DARK)
        preferences.setThemeMode(AppThemeMode.SYSTEM)
        assertEquals(AppThemeMode.SYSTEM, preferences.getThemeMode())
    }

    @Test
    fun getThemeMode_fallsBackToLightForInvalidStoredValue() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        context.getSharedPreferences("resimemo_prefs", android.content.Context.MODE_PRIVATE)
            .edit()
            .putString("theme_mode", "invalid")
            .apply()
        val prefs = AppPreferences(context)
        assertEquals(AppThemeMode.LIGHT, prefs.getThemeMode())
    }

    @Test
    fun themeMode_isEmittedViaStateFlow() = runBlocking {
        preferences.setThemeMode(AppThemeMode.LIGHT)
        assertEquals(AppThemeMode.LIGHT, preferences.themeMode.first())
    }
}
