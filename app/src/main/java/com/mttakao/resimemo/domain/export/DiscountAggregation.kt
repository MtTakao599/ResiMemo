package com.mttakao.resimemo.domain.export

import com.mttakao.resimemo.data.db.entity.ReceiptItemExportRow
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.category.DiscountCategoryRules

object DiscountAggregation {

    fun isDiscountItem(
        item: ReceiptItemExportRow,
        index: CategoryIndex
    ): Boolean {
        if (item.amount >= 0) return false
        val discountCategoryId = DiscountCategoryRules.categoryId(index)
        if (discountCategoryId != null && item.categoryId == discountCategoryId) {
            return true
        }
        return DiscountCategoryRules.isDiscountLineName(item.itemName)
    }

    fun discountTotal(
        items: List<ReceiptItemExportRow>,
        index: CategoryIndex
    ): Int = items
        .filter { isDiscountItem(it, index) }
        .sumOf { it.amount }

    fun isProductRankingItem(item: ReceiptItemExportRow): Boolean =
        item.amount > 0 && !DiscountCategoryRules.isDiscountLineName(item.itemName)
}
