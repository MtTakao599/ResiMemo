package com.mttakao.resimemo.domain.aiassist

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiAssistPromptBuilderTest {

    @Test
    fun build_includesCoreInstructions() {
        val prompt = AiAssistPromptBuilder.build(
            categoryPaths = listOf("食費 > 外食 > カフェ"),
            localOcrHint = null
        )
        assertTrue(prompt.contains("レシメモ用JSONだけを返してください"))
        assertTrue(prompt.contains("購入日はレシートに印字されている日付だけを使用してください"))
        assertTrue(prompt.contains("未来の日付を作らないでください"))
        assertTrue(prompt.contains("taxIncluded"))
        assertTrue(prompt.contains("warnings"))
        assertTrue(prompt.contains("食費 > 外食 > カフェ"))
    }

    @Test
    fun build_doesNotRequireSchemaVersionInExample() {
        val prompt = AiAssistPromptBuilder.build(emptyList(), null)
        assertTrue(prompt.contains("\"total\""))
        assertTrue(prompt.contains("\"items\""))
        assertFalse(prompt.contains("RESIMEMO_JSON_START"))
    }
}
