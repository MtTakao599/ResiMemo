package com.mttakao.resimemo.ui.screens.receipt

/**
 * LazyColumn / LazyRow 用の明細 key 生成。
 * 同名・同額・同カテゴリの重複行でも key が衝突しないようにする。
 */
object LineItemLazyKeys {
    fun forOcrPreview(index: Int): String = "ocr_preview_$index"

    fun forEditableItem(item: EditableLineItem, index: Int): String =
        item.itemId?.let { forSavedItem(it) } ?: item.tempId.ifBlank { "idx_$index" }

    fun forSavedItem(itemId: Long): String = "item_$itemId"

    fun areUnique(keys: List<String>): Boolean = keys.size == keys.toSet().size
}
