package com.mttakao.resimemo.ui.screens.settings

import com.mttakao.resimemo.domain.ai.AiParseFeature
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SettingsScreen の AI セクションは [enableAiParseSettings]（= [AiParseFeature.isSettingsEnabled]）で制御される。
 */
class SettingsAiParseSectionVisibilityTest {

    @After
    fun tearDown() {
        AiParseFeature.settingsEnabledOverride = null
    }

    @Test
    fun releaseEquivalent_hidesAiParseSection() {
        AiParseFeature.settingsEnabledOverride = false
        assertFalse(AiParseFeature.isSettingsEnabled)
    }

    @Test
    fun debugEquivalent_canShowAiParseSection() {
        AiParseFeature.settingsEnabledOverride = true
        assertTrue(AiParseFeature.isSettingsEnabled)
    }
}
