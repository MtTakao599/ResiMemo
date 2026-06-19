package com.mttakao.resimemo.domain.ai

import com.mttakao.resimemo.data.repository.CategoryRepository
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.ocr.OcrExtractedData

data class AiParseRuntimeConfig(
    val mode: AiParseMode,
    val endpointUrl: String,
    val authToken: String,
    val timeoutSeconds: Int,
    val appVersion: String
)

class ReceiptAiParseRunner(
    private val categoryRepository: CategoryRepository,
    private val orchestrator: AiReceiptParseOrchestrator = AiReceiptParseOrchestrator()
) {
    suspend fun enhance(
        localData: OcrExtractedData,
        config: AiParseRuntimeConfig,
        forceRun: Boolean = false,
        onStep: (String) -> Unit = {},
        onLog: (String) -> Unit = {}
    ): OcrExtractedData {
        val categoryPaths = runCatching {
            val categories = categoryRepository.getAllActiveCategories()
            if (categories.isNotEmpty()) CategoryIndex(categories).allSelectablePathLabels() else emptyList()
        }.getOrDefault(emptyList())

        return orchestrator.tryEnhanceWithAi(
            localData = localData,
            categoryPaths = categoryPaths,
            appVersion = config.appVersion,
            aiParseMode = config.mode,
            endpointUrl = config.endpointUrl,
            authToken = config.authToken,
            timeoutSeconds = config.timeoutSeconds,
            forceRun = forceRun,
            onStep = onStep,
            onLog = onLog
        )
    }
}
