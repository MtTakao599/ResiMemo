package com.mttakao.resimemo.domain.aiassist

import com.mttakao.resimemo.domain.category.DiscountCategoryRules
import com.mttakao.resimemo.domain.receipt.ReceiptTaxIncludedResolver
import com.mttakao.resimemo.util.DateUtils

object ResiMemoAiJsonValidator {

    private const val MAX_REASONABLE_AMOUNT = 9_999_999
    private const val TOTAL_MISMATCH_TOLERANCE = 5

    const val FUTURE_DATE_WARNING =
        "購入日が未来の日付になっています。レシートの日付を確認してください。"

    fun validate(
        document: ResiMemoAiImportDocument,
        knownCategoryPaths: List<String> = emptyList()
    ): AiJsonValidationReport {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        warnings.addAll(document.warnings)

        if (document.schemaVersion != 1) {
            errors.add("schemaVersion は 1 である必要があります（現在: ${document.schemaVersion}）")
        }
        if (document.storeName.isNullOrBlank()) {
            warnings.add("店舗名が空です。確認画面で入力してください。")
        }
        if (document.purchasedAt.isNullOrBlank()) {
            warnings.add("購入日時が空です。確認画面で入力してください。")
        } else {
            val (parsedMillis, _) = ResiMemoAiJsonImporter.parsePurchasedAt(document.purchasedAt)
            when {
                parsedMillis == null ->
                    warnings.add("購入日時の形式を解釈できませんでした。確認画面で入力してください。")
                DateUtils.startOfDay(parsedMillis) > DateUtils.startOfToday() ->
                    warnings.add(FUTURE_DATE_WARNING)
            }
        }
        if (document.total == null) {
            errors.add("合計金額（total）が見つかりません。")
        } else if (document.total < 0) {
            warnings.add("合計金額がマイナスです。確認画面で修正してください。")
        }
        if (document.items.isEmpty()) {
            errors.add("明細（items）が空です。")
        }

        document.items.forEach { item ->
            if (item.amount == null) {
                warnings.add("明細「${item.name}」の金額が null です。")
            } else {
                if (item.amount < 0) {
                    if (!DiscountCategoryRules.matchesDiscountLine(item.name, item.amount)) {
                        warnings.add("明細「${item.name}」がマイナス金額です（${item.amount}）。")
                    }
                }
                if (kotlin.math.abs(item.amount) > MAX_REASONABLE_AMOUNT) {
                    warnings.add("明細「${item.name}」の金額が異常に大きいです（${item.amount}）。")
                }
            }
            val path = item.categoryPathLabel()
            if (path != null && knownCategoryPaths.isNotEmpty() && path !in knownCategoryPaths) {
                warnings.add("明細「${item.name}」のカテゴリ「$path」は既存カテゴリと一致しません。未分類または自動分類されます。")
            }
        }

        document.tax?.let { tax ->
            document.total?.let { total ->
                if (tax > total) {
                    warnings.add("税額（$tax）が合計（$total）より大きいです。")
                }
            }
            if (tax > MAX_REASONABLE_AMOUNT) {
                warnings.add("税額が異常に大きいです（$tax）。")
            }
        }

        document.payments.forEach { payment ->
            document.total?.let { total ->
                payment.amount?.let { paymentAmount ->
                    if (paymentAmount != total) {
                        warnings.add("支払い金額（$paymentAmount）と合計（$total）が一致しません。")
                    }
                }
            }
            warnings.add("支払い情報: ${payment.method} ${payment.amount ?: "金額不明"}（明細ではありません）")
        }

        val itemSum = document.items.mapNotNull { it.amount }.sum()
        val total = document.total
        if (total != null && document.items.isNotEmpty()) {
            val tax = document.tax ?: 0
            val matched = ReceiptTaxIncludedResolver.totalsMatch(
                itemSum = itemSum,
                taxAmount = document.tax,
                totalAmount = total,
                taxIncluded = document.taxIncluded,
                tolerance = TOTAL_MISMATCH_TOLERANCE
            )
            if (!matched) {
                val resolved = ReceiptTaxIncludedResolver.resolve(
                    explicit = document.taxIncluded,
                    itemSum = itemSum,
                    taxAmount = document.tax,
                    totalAmount = total
                )
                val expected = if (resolved == false) {
                    "明細合計 $itemSum + 税 $tax と合計 $total"
                } else {
                    "明細合計 $itemSum と合計 $total"
                }
                warnings.add("$expected が一致しません。")
            }
        }

        val isImportable = errors.isEmpty()
        return AiJsonValidationReport(
            errors = errors,
            warnings = warnings.distinct(),
            isImportable = isImportable
        )
    }
}
