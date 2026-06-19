package com.mttakao.resimemo.data.preferences

import androidx.test.core.app.ApplicationProvider
import com.mttakao.resimemo.domain.ai.AiParseMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class AppPreferencesAiTest {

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
    fun aiParseDefaultsAreOffAndEmpty() {
        assertEquals(AiParseMode.OFF, preferences.getAiParseMode())
        assertFalse(preferences.isAiParseEnabled())
        assertEquals("", preferences.getAiParseEndpoint())
        assertEquals(AppPreferences.DEFAULT_AI_PARSE_TIMEOUT_SECONDS, preferences.getAiParseTimeoutSeconds())
    }

    @Test
    fun aiParseModeCanBeChanged() {
        preferences.setAiParseMode(AiParseMode.WHEN_NEEDED)
        assertEquals(AiParseMode.WHEN_NEEDED, preferences.getAiParseMode())
        assertTrue(preferences.isAiParseEnabled())

        preferences.setAiParseMode(AiParseMode.ALWAYS)
        assertEquals(AiParseMode.ALWAYS, preferences.getAiParseMode())

        preferences.setAiParseMode(AiParseMode.OFF)
        assertEquals(AiParseMode.OFF, preferences.getAiParseMode())
        assertFalse(preferences.isAiParseEnabled())
    }

    @Test
    fun legacyBooleanMigratesToAlways() {
        preferences.setAiParseEnabled(true)
        assertEquals(AiParseMode.ALWAYS, preferences.getAiParseMode())
    }

    @Test
    fun aiParseEndpointIsTrimmed() {
        preferences.setAiParseEndpoint("  https://example.com/parse  ")
        assertEquals("https://example.com/parse", preferences.getAiParseEndpoint())
    }

    @Test
    fun aiParseTokenIsTrimmed() {
        preferences.setAiParseToken("  relay-secret  ")
        assertEquals("relay-secret", preferences.getAiParseToken())
    }

    @Test
    fun aiParseTimeoutIsClamped() {
        preferences.setAiParseTimeoutSeconds(1)
        assertEquals(AppPreferences.MIN_AI_PARSE_TIMEOUT_SECONDS, preferences.getAiParseTimeoutSeconds())
        preferences.setAiParseTimeoutSeconds(999)
        assertEquals(AppPreferences.MAX_AI_PARSE_TIMEOUT_SECONDS, preferences.getAiParseTimeoutSeconds())
    }
}
