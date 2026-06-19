package com.mttakao.resimemo.data.preferences

import androidx.test.core.app.ApplicationProvider
import com.mttakao.resimemo.domain.backup.ResiMemoBackupSettings
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class AppPreferencesMonthStartDayTest {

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
    fun defaultMonthStartDay_isOne() {
        assertEquals(ResiMemoBackupSettings.DEFAULT_MONTH_START_DAY, preferences.getMonthStartDay())
    }

    @Test
    fun setMonthStartDay_persistsValidValue() {
        preferences.setMonthStartDay(25)
        assertEquals(25, preferences.getMonthStartDay())
    }

    @Test
    fun getMonthStartDay_fallsBackToOneForInvalidStoredValue() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        context.getSharedPreferences("resimemo_prefs", android.content.Context.MODE_PRIVATE)
            .edit()
            .putInt("month_start_day", 31)
            .apply()
        val prefs = AppPreferences(context)
        assertEquals(1, prefs.getMonthStartDay())
    }
}
