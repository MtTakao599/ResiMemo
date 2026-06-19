package com.mttakao.resimemo.ui.screens.receipt

/**
 * 編集画面の変更検知用スナップショット。
 * 店舗名・購入日・明細（商品名・金額・件数）のみ比較する。
 */
object ReceiptEditDraft {
    data class LineSnapshot(
        val name: String,
        val amountText: String
    )

    data class Snapshot(
        val storeName: String,
        val dateText: String,
        val lineItems: List<LineSnapshot>
    )

    fun snapshotFrom(state: ReceiptEditUiState): Snapshot =
        Snapshot(
            storeName = state.storeName.trim(),
            dateText = state.dateText.trim(),
            lineItems = state.lineItems.map { line ->
                LineSnapshot(
                    name = line.name.trim(),
                    amountText = line.amountText.trim()
                )
            }
        )

    fun hasUnsavedChanges(initial: Snapshot?, current: ReceiptEditUiState): Boolean {
        if (initial == null) return false
        return initial != snapshotFrom(current)
    }
}
