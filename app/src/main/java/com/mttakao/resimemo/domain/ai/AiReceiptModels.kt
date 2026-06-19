package com.mttakao.resimemo.domain.ai

import org.json.JSONArray
import org.json.JSONObject

enum class AiConfidenceLevel {
    HIGH,
    MEDIUM,
    LOW;

    companion object {
        fun fromString(value: String?): AiConfidenceLevel =
            entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: LOW
    }
}

data class LocalReceiptCandidate(
    val storeName: String?,
    val purchasedAt: String?,
    val subtotalAmount: Int?,
    val taxAmount: Int?,
    val totalAmount: Int?,
    val items: List<LocalReceiptCandidateItem>
)

data class LocalReceiptCandidateItem(
    val name: String,
    val amount: Int?,
    val quantity: Double? = null
)

data class AiReceiptParseRequest(
    val ocrText: String,
    val localCandidate: LocalReceiptCandidate?,
    val categoryPaths: List<String>,
    val appVersion: String,
    val locale: String = "ja-JP"
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("ocrText", ocrText)
        put("locale", locale)
        put("appVersion", appVersion)
        put("categoryPaths", JSONArray(categoryPaths))
        localCandidate?.let { candidate ->
            put(
                "localCandidate",
                JSONObject().apply {
                    put("storeName", candidate.storeName)
                    put("purchasedAt", candidate.purchasedAt)
                    put("subtotalAmount", candidate.subtotalAmount)
                    put("taxAmount", candidate.taxAmount)
                    put("totalAmount", candidate.totalAmount)
                    put(
                        "items",
                        JSONArray().apply {
                            candidate.items.forEach { item ->
                                put(
                                    JSONObject().apply {
                                        put("name", item.name)
                                        put("amount", item.amount)
                                        item.quantity?.let { put("quantity", it) }
                                    }
                                )
                            }
                        }
                    )
                }
            )
        }
    }
}

data class AiReceiptItem(
    val name: String,
    val amount: Int,
    val quantity: Double? = null,
    val unitPrice: Int? = null,
    val categoryPath: String? = null,
    val confidence: String? = null
)

data class AiReceiptParseResponse(
    val storeName: String?,
    val purchasedAt: String?,
    val subtotalAmount: Int?,
    val taxAmount: Int?,
    val totalAmount: Int?,
    val paymentAmount: Int?,
    val items: List<AiReceiptItem>,
    val confidence: String,
    val warnings: List<String>
) {
    val confidenceLevel: AiConfidenceLevel get() = AiConfidenceLevel.fromString(confidence)

    companion object {
        fun fromJson(json: JSONObject): AiReceiptParseResponse {
            val itemsArray = json.optJSONArray("items") ?: JSONArray()
            val items = buildList {
                for (i in 0 until itemsArray.length()) {
                    val itemJson = itemsArray.optJSONObject(i) ?: continue
                    val name = itemJson.optString("name", "").trim()
                    if (name.isEmpty()) continue
                    val amount = itemJson.optInt("amount", Int.MIN_VALUE)
                    if (amount == Int.MIN_VALUE) continue
                    add(
                        AiReceiptItem(
                            name = name,
                            amount = amount,
                            quantity = itemJson.optDouble("quantity", Double.NaN)
                                .takeIf { !it.isNaN() && it > 0 },
                            unitPrice = itemJson.optInt("unitPrice", -1).takeIf { it > 0 },
                            categoryPath = itemJson.optString("categoryPath").takeIf { it.isNotBlank() },
                            confidence = itemJson.optString("confidence").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
            val warningsArray = json.optJSONArray("warnings") ?: JSONArray()
            val warnings = buildList {
                for (i in 0 until warningsArray.length()) {
                    warningsArray.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                }
            }
            return AiReceiptParseResponse(
                storeName = json.optString("storeName").takeIf { it.isNotBlank() },
                purchasedAt = json.optString("purchasedAt").takeIf { it.isNotBlank() },
                subtotalAmount = json.optInt("subtotalAmount", -1).takeIf { it >= 0 },
                taxAmount = json.optInt("taxAmount", -1).takeIf { it >= 0 },
                totalAmount = json.optInt("totalAmount", -1).takeIf { it >= 0 },
                paymentAmount = json.optInt("paymentAmount", -1).takeIf { it >= 0 },
                items = items,
                confidence = json.optString("confidence", "LOW"),
                warnings = warnings
            )
        }

        fun fromJsonString(raw: String): AiReceiptParseResponse =
            fromJson(JSONObject(raw.trim()))
    }
}

data class AiValidationResult(
    val isAdoptable: Boolean,
    val effectiveConfidence: AiConfidenceLevel,
    val reasons: List<String>
)
