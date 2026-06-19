package com.mttakao.resimemo.domain.ocr

internal data class MatsumotoExtractionDebug(
    val detectedProductLines: List<String> = emptyList(),
    val bareAmountAdoptions: List<String> = emptyList(),
    val excludedTotalCandidates: List<String> = emptyList(),
    val amountCorrections: List<String> = emptyList(),
    val appliedDiscounts: List<String> = emptyList(),
    val recoveredItems: List<String> = emptyList(),
    val totalSource: String? = null,
    val taxSource: String? = null,
    val subtotalSource: String? = null
)

internal data class MatsumotoTotalPickDebug(
    val total: Int?,
    val tax: Int?,
    val candidates: List<Int> = emptyList(),
    val excludedCandidates: List<String> = emptyList(),
    val totalSource: String? = null,
    val taxSource: String? = null
)
