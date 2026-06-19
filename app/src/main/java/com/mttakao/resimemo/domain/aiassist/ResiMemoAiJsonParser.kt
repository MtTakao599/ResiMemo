package com.mttakao.resimemo.domain.aiassist

import org.json.JSONArray
import org.json.JSONObject

object ResiMemoAiJsonParser {

    const val JSON_EXTRACT_ERROR =
        "AI結果を読み取れませんでした。AIが返した内容をそのまま貼り付けてください。"

    const val JSON_PARSE_ERROR =
        "AI結果を読み取れませんでした。AIが返した内容をそのまま貼り付けてください。"

    const val JSON_PARSE_DEBUG_PREFIX = "JSON形式が正しくありません。"

    private val markerStart = Regex("""RESIMEMO_JSON_START""", RegexOption.IGNORE_CASE)
    private val markerEnd = Regex("""RESIMEMO_JSON_END""", RegexOption.IGNORE_CASE)
    private val fencedJsonBlock = Regex("""```(?:json)?\s*([\s\S]*?)```""", RegexOption.IGNORE_CASE)

    fun extractJsonText(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        markerStart.find(trimmed)?.let { startMatch ->
            val afterStart = trimmed.substring(startMatch.range.last + 1).trimStart()
            val endMatch = markerEnd.find(afterStart)
            val body = if (endMatch != null) {
                afterStart.substring(0, endMatch.range.first).trim()
            } else {
                afterStart.trim()
            }
            if (body.startsWith("{")) return body
        }

        fencedJsonBlock.find(trimmed)?.groupValues?.getOrNull(1)
            ?.trim()
            ?.takeIf { it.startsWith("{") }
            ?.let { return it }

        if (trimmed.startsWith("{") && trimmed.endsWith("}")) return trimmed

        val firstBrace = trimmed.indexOf('{')
        val lastBrace = trimmed.lastIndexOf('}')
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            return trimmed.substring(firstBrace, lastBrace + 1)
        }
        return null
    }

    fun parseDocument(jsonText: String): ResiMemoAiImportDocument {
        val json = JSONObject(jsonText)
        val itemsArray = json.optJSONArray("items") ?: JSONArray()
        val items = buildList {
            for (i in 0 until itemsArray.length()) {
                val itemJson = itemsArray.optJSONObject(i) ?: continue
                val name = itemJson.optString("name", "").trim()
                if (name.isEmpty()) continue
                add(
                    ResiMemoAiImportItem(
                        name = name,
                        amount = parseNullableInt(itemJson, "amount"),
                        categoryLarge = itemJson.optString("categoryLarge").takeIf { it.isNotBlank() },
                        categoryMiddle = itemJson.optString("categoryMiddle").takeIf { it.isNotBlank() },
                        categorySmall = itemJson.optString("categorySmall").takeIf { it.isNotBlank() },
                        note = itemJson.optString("note").takeIf { it.isNotBlank() }
                    )
                )
            }
        }
        val paymentsArray = json.optJSONArray("payments") ?: JSONArray()
        val payments = buildList {
            for (i in 0 until paymentsArray.length()) {
                val paymentJson = paymentsArray.optJSONObject(i) ?: continue
                val method = paymentJson.optString("method", "").trim()
                if (method.isEmpty()) continue
                add(
                    ResiMemoAiImportPayment(
                        method = method,
                        amount = parseNullableInt(paymentJson, "amount")
                    )
                )
            }
        }
        val warningsArray = json.optJSONArray("warnings") ?: JSONArray()
        val warnings = buildList {
            for (i in 0 until warningsArray.length()) {
                warningsArray.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
            }
        }
        val taxObject = json.optJSONObject("tax")
        val taxAmount = if (taxObject != null) {
            parseNullableInt(taxObject, "amount")
        } else {
            parseNullableInt(json, "tax")
        }
        val taxIncluded = if (taxObject != null) {
            parseNullableBoolean(taxObject, "taxIncluded")
                ?: parseNullableBoolean(json, "taxIncluded")
        } else {
            parseNullableBoolean(json, "taxIncluded")
        }
        val schemaVersion = if (json.has("schemaVersion")) {
            json.optInt("schemaVersion", -1)
        } else {
            1
        }
        return ResiMemoAiImportDocument(
            schemaVersion = schemaVersion,
            storeName = json.optString("storeName").takeIf { it.isNotBlank() },
            purchasedAt = json.optString("purchasedAt").takeIf { it.isNotBlank() },
            subtotal = parseNullableInt(json, "subtotal"),
            tax = taxAmount,
            total = parseNullableInt(json, "total"),
            taxIncluded = taxIncluded,
            items = items,
            payments = payments,
            warnings = warnings,
            confidence = json.optString("confidence").takeIf { it.isNotBlank() }
        )
    }

    private fun parseNullableInt(json: JSONObject, key: String): Int? {
        if (!json.has(key) || json.isNull(key)) return null
        return when (val raw = json.get(key)) {
            is Number -> raw.toInt()
            is String -> raw.trim().replace(",", "").toIntOrNull()
            else -> null
        }
    }

    private fun parseNullableBoolean(json: JSONObject, key: String): Boolean? {
        if (!json.has(key) || json.isNull(key)) return null
        return json.optBoolean(key)
    }
}
