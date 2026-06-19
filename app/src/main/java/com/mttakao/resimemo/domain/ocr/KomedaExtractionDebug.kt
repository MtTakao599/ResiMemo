package com.mttakao.resimemo.domain.ocr

internal data class KomedaExtractionDebug(
    val profileDetected: Boolean = false,
    val storeNameSource: String? = null,
    val excludedLines: List<String> = emptyList(),
    val appliedTicketDiscounts: List<String> = emptyList(),
    val rejectedProductLines: List<String> = emptyList(),
    val acceptedProductLines: List<String> = emptyList(),
    val taxSource: String? = null,
    val totalSource: String? = null,
    val excludedTaxCandidates: List<String> = emptyList(),
    val excludedPaymentLines: List<String> = emptyList()
)

internal data class KomedaAmountPickDebug(
    val total: Int?,
    val tax: Int?,
    val totalSource: String? = null,
    val taxSource: String? = null,
    val excludedTaxCandidates: List<String> = emptyList()
)

internal data class KomedaResolvedSummary(
    val subtotal: Int?,
    val tax: Int?,
    val total: Int?,
    val totalPickDebug: KomedaAmountPickDebug?
)

internal data class KomedaExtractionResult(
    val items: List<OcrLineItem>,
    val adoptedReason: String,
    val subtotalMatched: Boolean,
    val debug: KomedaExtractionDebug = KomedaExtractionDebug()
)
