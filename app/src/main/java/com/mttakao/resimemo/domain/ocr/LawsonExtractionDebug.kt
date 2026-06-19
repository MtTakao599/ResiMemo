package com.mttakao.resimemo.domain.ocr

internal data class LawsonExtractionDebug(
    val profileDetected: Boolean = false,
    val coordinateItemCount: Int = 0,
    val textFallbackProductNames: List<String> = emptyList(),
    val textFallbackAmounts: List<Int> = emptyList(),
    val textFallbackItems: List<OcrLineItem> = emptyList(),
    val totalCandidates: List<Int> = emptyList(),
    val excludedTotalCandidates: List<Int> = emptyList(),
    val totalSource: String? = null,
    val rejectedReason: String? = null,
    val rejectedRegisterLines: List<String> = emptyList(),
    val rejectedLongNumberAmounts: List<Int> = emptyList(),
    val lightTaxAmountCandidates: List<Int> = emptyList(),
    val acceptedProductNames: List<String> = emptyList(),
    val rejectedProductNames: List<String> = emptyList(),
    val rejectedTotalCandidates: List<Int> = emptyList()
)

internal data class LawsonTotalPickDebug(
    val total: Int?,
    val candidates: List<Int>,
    val excludedCandidates: List<Int>,
    val rejectedCandidates: List<Int> = emptyList(),
    val source: String?
)
