package com.mttakao.resimemo.domain.aiassist

import com.mttakao.resimemo.domain.ocr.OcrExtractedData

object AiAssistPromptBuilder {

    fun build(
        categoryPaths: List<String>,
        localOcrHint: OcrExtractedData? = null
    ): String = buildString {
        appendLine("このレシート画像を読んでください。")
        appendLine("店名、購入日時、明細、税額、合計を抽出してください。")
        appendLine("レシメモ用JSONだけを返してください。JSON以外の説明文は不要です。")
        appendLine()
        appendLine("不明な値は null にしてください。")
        appendLine("購入日はレシートに印字されている日付だけを使用してください。読めない場合は null にしてください。")
        appendLine("現在日付や推測の日付は使わないでください。")
        appendLine("未来の日付を作らないでください。")
        appendLine()
        appendLine("金額は整数で返してください。")
        appendLine("税額は内税（taxIncluded=true）なら合計に加算しないでください。")
        appendLine("明細合計と合計が一致するように、値引・チケット・ポイント支払いを整理してください。")
        appendLine("推測が必要な場合は warnings に入れてください。")
        appendLine()
        if (categoryPaths.isNotEmpty()) {
            appendLine("【利用可能なカテゴリ（大 > 中 > 小）】")
            categoryPaths.forEach { path ->
                appendLine("- $path")
            }
            appendLine("明細の categoryLarge / categoryMiddle / categorySmall には、上記から選んでください。")
            appendLine()
        }
        localOcrHint?.let { hint ->
            appendLine("【参考: レシメモのローカルOCR結果（誤りがある場合があります）】")
            if (hint.storeName.isNotBlank()) appendLine("店舗: ${hint.storeName}")
            hint.dateDisplayText?.let { appendLine("日付: $it") }
            hint.totalAmount?.let { appendLine("合計: $it") }
            hint.taxAmount?.let { appendLine("税額: $it") }
            if (hint.lineItems.isNotEmpty()) {
                appendLine("明細:")
                hint.lineItems.forEach { item ->
                    appendLine("- ${item.name}: ${item.amount ?: "null"}")
                }
            }
            appendLine()
        }
        appendLine("出力JSON形式:")
        appendLine(exampleJson())
    }

    internal fun exampleJson(): String = """
        {
          "storeName": "店舗名",
          "purchasedAt": "yyyy-MM-dd HH:mm",
          "items": [
            {
              "name": "商品名",
              "amount": 1000,
              "categoryLarge": "食費",
              "categoryMiddle": "外食",
              "categorySmall": "カフェ"
            }
          ],
          "tax": {
            "amount": 100,
            "taxIncluded": true
          },
          "total": 1000,
          "payments": [
            {
              "method": "クレジット",
              "amount": 1000
            }
          ],
          "warnings": []
        }
    """.trimIndent()
}
