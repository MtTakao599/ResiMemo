package com.mttakao.resimemo.domain.ocr

data class OcrBoundingBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    fun verticalDistanceTo(other: OcrBoundingBox): Float =
        kotlin.math.abs(centerY - other.centerY)

    companion object {
        fun fromRect(left: Int, top: Int, right: Int, bottom: Int): OcrBoundingBox =
            OcrBoundingBox(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())
    }
}

data class OcrVisionElement(
    val text: String,
    val boundingBox: OcrBoundingBox
)

data class OcrVisionLine(
    val text: String,
    val boundingBox: OcrBoundingBox,
    val blockIndex: Int,
    val lineIndex: Int,
    val elements: List<OcrVisionElement> = emptyList()
)

internal data class CoordinateExtractionResult(
    val items: List<OcrLineItem>,
    val confidence: OcrLineItemConfidence?,
    val subtotalMatched: Boolean?,
    val missingAmountCount: Int,
    val usedCoordinateExtraction: Boolean,
    val adoptable: Boolean = false,
    val rejectedReason: String? = null,
    val notes: List<String> = emptyList(),
    val productUnits: List<String> = emptyList(),
    val amountUnits: List<Int> = emptyList()
)
