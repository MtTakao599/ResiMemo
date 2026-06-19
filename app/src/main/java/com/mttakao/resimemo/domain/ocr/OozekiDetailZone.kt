package com.mttakao.resimemo.domain.ocr

/**
 * オオゼキ向けの互換レイヤ。ゾーン検出本体は [ReceiptZoneDetector] に集約。
 */
internal object OozekiDetailZone {

    val productCodeLinePattern = ReceiptZoneDetector.oozekiProductCodeLinePattern

    fun isProductCodeLine(line: String): Boolean =
        ReceiptZoneDetector.isOozekiProductCodeLine(line)

    fun isDetailEndLine(line: String): Boolean =
        ReceiptZoneDetector.isSummaryStartLine(line)

    fun slice(
        lines: List<String>,
        productStartHint: Int? = null
    ): DetailZone? = ReceiptZoneDetector.detectDetailZone(
        lines = lines,
        profile = StoreHeuristics.oozeki,
        productStartHint = productStartHint
    )

    fun computeProductStartHint(
        lines: List<String>,
        preliminaryEntries: List<Pair<Int, String>>
    ): Int? = ReceiptZoneDetector.computeProductStartHint(
        lines = lines,
        preliminaryEntries = preliminaryEntries,
        profile = StoreHeuristics.oozeki
    )

    fun exclusionReasonOutsideZone(
        line: String,
        index: Int,
        slice: DetailZone?
    ): String? = ReceiptZoneDetector.exclusionReasonOutsideZone(index, slice)
}
