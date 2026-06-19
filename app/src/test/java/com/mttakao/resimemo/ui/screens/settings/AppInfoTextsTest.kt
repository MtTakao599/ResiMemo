package com.mttakao.resimemo.ui.screens.settings

import org.junit.Assert.assertFalse
import org.junit.Test

class AppInfoTextsTest {

    @Test
    fun releaseFacingTexts_doNotMentionAiOrDeveloperTerms() {
        val forbidden = listOf(
            "AI", "Gemini", "endpoint", "token", "β", "開発者", "デバッグ",
            "高精度", "完全自動", "完全に正確"
        )
        val allText = buildString {
            append(AppInfoTexts.ABOUT)
            AppInfoTexts.PRIVACY_BULLETS.forEach { append(it) }
            append(AppInfoTexts.BACKUP_NOTE)
        }
        forbidden.forEach { term ->
            assertFalse(
                "release向け文言に '$term' が含まれています: $allText",
                allText.contains(term, ignoreCase = true)
            )
        }
    }
}
