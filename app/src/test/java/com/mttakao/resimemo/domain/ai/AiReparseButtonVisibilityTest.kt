package com.mttakao.resimemo.domain.ai

import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiReparseButtonVisibilityTest {

    private val endpoint = "https://example.com/parseReceipt"
    private val token = "relay-token"

    @After
    fun tearDown() {
        AiParseFeature.settingsEnabledOverride = null
    }

    @Test
    fun releaseEquivalent_settingsDisabled_buttonHidden() {
        AiParseFeature.settingsEnabledOverride = false
        assertFalse(
            AiReparseButtonVisibility.shouldShow(
                mode = AiParseMode.ALWAYS,
                endpointUrl = endpoint,
                authToken = token
            )
        )
    }

    @Test
    fun debug_aiModeOff_buttonHidden() {
        AiParseFeature.settingsEnabledOverride = true
        assertFalse(
            AiReparseButtonVisibility.shouldShow(
                mode = AiParseMode.OFF,
                endpointUrl = endpoint,
                authToken = token
            )
        )
    }

    @Test
    fun debug_endpointUnset_buttonHidden() {
        AiParseFeature.settingsEnabledOverride = true
        assertFalse(
            AiReparseButtonVisibility.shouldShow(
                mode = AiParseMode.WHEN_NEEDED,
                endpointUrl = "",
                authToken = token
            )
        )
    }

    @Test
    fun debug_tokenUnset_buttonHidden() {
        AiParseFeature.settingsEnabledOverride = true
        assertFalse(
            AiReparseButtonVisibility.shouldShow(
                mode = AiParseMode.WHEN_NEEDED,
                endpointUrl = endpoint,
                authToken = ""
            )
        )
    }

    @Test
    fun debug_whenNeededFullyConfigured_buttonShown() {
        AiParseFeature.settingsEnabledOverride = true
        assertTrue(
            AiReparseButtonVisibility.shouldShow(
                mode = AiParseMode.WHEN_NEEDED,
                endpointUrl = endpoint,
                authToken = token
            )
        )
    }

    @Test
    fun debug_alwaysFullyConfigured_buttonShown() {
        AiParseFeature.settingsEnabledOverride = true
        assertTrue(
            AiReparseButtonVisibility.shouldShow(
                mode = AiParseMode.ALWAYS,
                endpointUrl = endpoint,
                authToken = token
            )
        )
    }

    @Test
    fun runtimeConfig_helper_matchesManualCheck() {
        AiParseFeature.settingsEnabledOverride = true
        val config = AiParseRuntimeConfig(
            mode = AiParseMode.ALWAYS,
            endpointUrl = endpoint,
            authToken = token,
            timeoutSeconds = 15,
            appVersion = "0.5.0"
        )
        assertTrue(AiReparseButtonVisibility.shouldShow(config))
    }
}
