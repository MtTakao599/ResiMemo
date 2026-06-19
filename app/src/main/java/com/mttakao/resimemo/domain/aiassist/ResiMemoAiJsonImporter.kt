package com.mttakao.resimemo.domain.aiassist

import com.mttakao.resimemo.domain.category.DiscountCategoryRules
import com.mttakao.resimemo.domain.ocr.OcrExtractedData
import com.mttakao.resimemo.domain.ocr.OcrExtractionDebug
import com.mttakao.resimemo.domain.ocr.OcrLineItem
import com.mttakao.resimemo.domain.receipt.ReceiptTaxIncludedResolver
import com.mttakao.resimemo.util.DateUtils
import java.text.SimpleDateFormat
import java.util.Locale

object ResiMemoAiJsonImporter {

    const val MISSING_TOTAL_MESSAGE =
        "合計金額が見つかりませんでした。レシートの合計欄が読めているか確認してください。"

    fun import(
        rawText: String,
        knownCategoryPaths: List<String> = emptyList(),
        showDebugDetail: Boolean = false
    ): AiJsonImportResult {
        val jsonText = ResiMemoAiJsonParser.extractJsonText(rawText)
            ?: return AiJsonImportResult.Failure(
                message = ResiMemoAiJsonParser.JSON_EXTRACT_ERROR,
                debugDetail = if (showDebugDetail) "JSON部分を抽出できませんでした。" else null
            )

        val document = runCatching { ResiMemoAiJsonParser.parseDocument(jsonText) }
            .getOrElse {
                return AiJsonImportResult.Failure(
                    message = ResiMemoAiJsonParser.JSON_PARSE_ERROR,
                    debugDetail = if (showDebugDetail) {
                        "${ResiMemoAiJsonParser.JSON_PARSE_DEBUG_PREFIX} ${it.message ?: "不明"}"
                    } else {
                        null
                    },
                    validation = AiJsonValidationReport(
                        errors = listOf("JSONの形式が不正です: ${it.message ?: "不明"}")
                    )
                )
            }

        val validation = ResiMemoAiJsonValidator.validate(document, knownCategoryPaths)
        if (!validation.isImportable) {
            val userMessage = when {
                validation.errors.any { it.contains("合計金額") } -> MISSING_TOTAL_MESSAGE
                validation.errors.any { it.contains("明細") } ->
                    "明細が見つかりませんでした。AI結果に商品明細が含まれているか確認してください。"
                else -> ResiMemoAiJsonParser.JSON_PARSE_ERROR
            }
            return AiJsonImportResult.Failure(
                message = userMessage,
                debugDetail = if (showDebugDetail) validation.errors.joinToString("\n") else null,
                validation = validation
            )
        }

        val (parsedPurchasedAt, dateDisplayText) = parsePurchasedAt(document.purchasedAt)
        val purchasedAt = normalizePurchasedAt(parsedPurchasedAt)
        val normalizedDateDisplay = if (purchasedAt == null) {
            if (parsedPurchasedAt != null) null else dateDisplayText
        } else {
            dateDisplayText
        }

        val lineItems = document.items.map { item ->
            OcrLineItem(
                name = item.name,
                amount = item.amount,
                rawLine = item.note ?: "AI補助取り込み",
                aiCategoryPath = resolveCategoryPath(item, knownCategoryPaths)
            )
        }
        val itemSum = lineItems.mapNotNull { it.amount }.sum()
        val resolvedTaxIncluded = ReceiptTaxIncludedResolver.resolve(
            explicit = document.taxIncluded,
            itemSum = itemSum,
            taxAmount = document.tax,
            totalAmount = document.total
        )

        val mergedWarnings = (document.warnings + validation.warnings).distinct()
        val data = OcrExtractedData(
            rawText = rawText,
            storeName = document.storeName.orEmpty(),
            purchasedAt = purchasedAt,
            dateDisplayText = normalizedDateDisplay,
            totalAmount = document.total,
            subtotalAmount = document.subtotal,
            taxAmount = document.tax,
            taxIncluded = resolvedTaxIncluded,
            lineItems = lineItems,
            debug = OcrExtractionDebug(
                adoptedReason = "AI補助取り込み",
                lineItemSource = "ai_assist_json",
                aiParseWarnings = mergedWarnings,
                aiParseConfidence = document.confidence,
                itemsDisplayMessage = "AI結果から取り込みました。保存前に内容を確認してください。"
            )
        )
        return AiJsonImportResult.Success(
            data = data,
            document = document,
            validation = validation,
            extractedJson = jsonText
        )
    }

    internal fun normalizePurchasedAt(parsedMillis: Long?): Long? {
        if (parsedMillis == null) return null
        return if (DateUtils.startOfDay(parsedMillis) > DateUtils.startOfToday()) {
            null
        } else {
            parsedMillis
        }
    }

    internal fun resolveCategoryPath(
        item: ResiMemoAiImportItem,
        knownCategoryPaths: List<String>
    ): String? {
        if (item.amount != null && item.amount < 0 &&
            DiscountCategoryRules.matchesDiscountLine(item.name, item.amount)
        ) {
            val discountPath = listOf(
                DiscountCategoryRules.MAJOR,
                DiscountCategoryRules.MIDDLE,
                DiscountCategoryRules.MINOR
            ).joinToString(" > ")
            if (knownCategoryPaths.isEmpty() || discountPath in knownCategoryPaths) {
                return discountPath
            }
        }
        val built = item.categoryPathLabel() ?: return null
        if (built in knownCategoryPaths) return built
        knownCategoryPaths.firstOrNull { path ->
            path.equals(built, ignoreCase = true) ||
                path.endsWith(" > $built") ||
                built.endsWith(path.substringAfterLast(" > "))
        }?.let { return it }
        return null
    }

    internal fun parsePurchasedAt(text: String?): Pair<Long?, String?> {
        if (text.isNullOrBlank()) return null to null
        val locale = Locale.JAPAN
        val patterns = listOf(
            SimpleDateFormat("yyyy-MM-dd HH:mm", locale),
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", locale),
            SimpleDateFormat("yyyy/MM/dd HH:mm", locale),
            SimpleDateFormat("yyyy-MM-dd", locale),
            SimpleDateFormat("yyyy/MM/dd", locale)
        )
        for (pattern in patterns) {
            val parsed = runCatching { pattern.parse(text.trim()) }.getOrNull() ?: continue
            val millis = parsed.time
            val display = DateUtils.formatInputDate(DateUtils.startOfDay(millis))
            return millis to display
        }
        return null to text.trim()
    }
}
