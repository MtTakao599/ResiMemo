package com.mttakao.resimemo.domain.ocr

object ReceiptItemTaxType {
    const val REDUCED = "軽減税率"
    const val EXTERNAL = "外税"
    const val INTERNAL = "内税"

    fun fromCodeSuffix(suffix: String?): String? = when (suffix) {
        "軽" -> REDUCED
        "外" -> EXTERNAL
        "内" -> INTERNAL
        else -> null
    }
}
