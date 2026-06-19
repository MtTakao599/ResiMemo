package com.mttakao.resimemo.ui.screens.receipt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AiAssistUiLabelsTest {

    @Test
    fun labels_avoidJsonWordInUserFacingText() {
        assertEquals("AIでレシート登録", AiAssistUiLabels.SCREEN_TITLE)
        assertEquals("AI相談文をコピー", AiAssistUiLabels.COPY_PROMPT)
        assertEquals("AI結果を貼り付け:", AiAssistUiLabels.PASTE_LABEL)
        assertEquals("取り込む", AiAssistUiLabels.IMPORT_BUTTON)
        assertEquals("AI結果ファイルを選択", AiAssistUiLabels.SELECT_FILE)
        listOf(
            AiAssistUiLabels.DESC_INTRO,
            AiAssistUiLabels.PASTE_PLACEHOLDER,
            AiAssistUiLabels.COPY_PROMPT,
            AiAssistUiLabels.IMPORT_BUTTON
        ).forEach { label ->
            assertFalse("JSON should not appear in: $label", label.contains("JSON", ignoreCase = true))
        }
    }
}
