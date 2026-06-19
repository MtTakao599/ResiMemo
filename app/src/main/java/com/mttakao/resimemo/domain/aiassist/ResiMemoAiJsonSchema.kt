package com.mttakao.resimemo.domain.aiassist

data class ResiMemoAiImportItem(
    val name: String,
    val amount: Int?,
    val categoryLarge: String? = null,
    val categoryMiddle: String? = null,
    val categorySmall: String? = null,
    val note: String? = null
) {
    fun categoryPathLabel(): String? {
        val parts = listOfNotNull(
            categoryLarge?.takeIf { it.isNotBlank() },
            categoryMiddle?.takeIf { it.isNotBlank() },
            categorySmall?.takeIf { it.isNotBlank() }
        )
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" > ")
    }
}

data class ResiMemoAiImportPayment(
    val method: String,
    val amount: Int?
)

data class ResiMemoAiImportDocument(
    val schemaVersion: Int,
    val storeName: String?,
    val purchasedAt: String?,
    val subtotal: Int?,
    val tax: Int?,
    val total: Int?,
    val taxIncluded: Boolean? = null,
    val items: List<ResiMemoAiImportItem>,
    val payments: List<ResiMemoAiImportPayment> = emptyList(),
    val warnings: List<String> = emptyList(),
    val confidence: String? = null
)
