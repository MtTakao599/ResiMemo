package com.mttakao.resimemo.util

import com.mttakao.resimemo.domain.ocr.OcrLineItemConfidence

data class OcrImageCandidate(
    val id: String,
    val label: String,
    val path: String,
    val priority: Int,
    val note: String? = null
) {
    companion object {
        const val ID_ORIGINAL = OcrImagePreprocessor.VARIANT_ORIGINAL
        const val ID_CONTRAST = OcrImagePreprocessor.VARIANT_CONTRAST
        const val ID_GRAYSCALE_CONTRAST = OcrImagePreprocessor.VARIANT_GRAYSCALE_CONTRAST
        const val ID_RESIZED = OcrImagePreprocessor.VARIANT_RESIZED
        const val ID_CROPPED_RECEIPT = OcrImagePreprocessor.VARIANT_CROPPED_RECEIPT

        /** @deprecated Use [ID_ORIGINAL] */
        const val ID_GUIDE_ORIGINAL = ID_ORIGINAL

        /** @deprecated Use [ID_CONTRAST] */
        const val ID_WHITE_LIGHT = ID_CONTRAST

        /** @deprecated Use [ID_GRAYSCALE_CONTRAST] */
        const val ID_WHITE_ENHANCED = ID_GRAYSCALE_CONTRAST

        val ALL_VARIANT_IDS: List<String> = OcrImagePreprocessor.allVariantNames

        fun priorityFor(id: String): Int = when (id) {
            ID_ORIGINAL -> 0
            ID_CONTRAST -> 1
            ID_GRAYSCALE_CONTRAST -> 2
            ID_RESIZED -> 3
            ID_CROPPED_RECEIPT -> 4
            else -> 99
        }
    }
}

data class OcrCandidateExtractionSummary(
    val storeName: String,
    val dateDisplay: String?,
    val totalAmount: Int?,
    val taxAmount: Int?,
    val itemCount: Int,
    val totalCheckOk: Boolean,
    val confidence: OcrLineItemConfidence?
)

data class OcrCandidateEvaluation(
    val candidate: OcrImageCandidate,
    val score: Int,
    val positives: List<String> = emptyList(),
    val penalties: List<String> = emptyList(),
    val adopted: Boolean = false,
    val rejectReason: String? = null,
    val ocrCharCount: Int = 0,
    val extractionSummary: OcrCandidateExtractionSummary? = null
)
