package com.mttakao.resimemo.domain.export

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.ReceiptItemExportRow
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.category.DiscountCategoryRules

enum class CategoryDrillDownLevel {
    LARGE,
    MIDDLE,
    SMALL,
    PRODUCT
}

data class CategoryDrillDownSelection(
    val selectedLargeCategory: String? = null,
    val selectedMiddleCategory: String? = null,
    val selectedSmallCategory: String? = null
)

data class CategoryDrillDownRow(
    val name: String,
    val amount: Int,
    val drillable: Boolean = true
)

data class ProductDrillDownRow(
    val productName: String,
    val amount: Int
)

data class CategoryDrillDownView(
    val breadcrumb: String,
    val level: CategoryDrillDownLevel,
    val slices: List<CategoryDrillDownRow>,
    val adjustments: List<CategoryDrillDownRow>,
    val products: List<ProductDrillDownRow> = emptyList()
)

object CategoryDrillDownCalculator {

    fun buildView(
        items: List<ReceiptItemExportRow>,
        categories: List<CategoryEntity>,
        selection: CategoryDrillDownSelection
    ): CategoryDrillDownView {
        val index = CategoryIndex(categories)
        val level = resolveLevel(selection)
        val breadcrumb = buildBreadcrumb(selection)
        val scopedItems = items
            .filter { matchesSelection(it, index, selection) }
            .filter { !index.isIncomeCategory(it.categoryId) }
        val regularItems = scopedItems.filter { !isAdjustmentItem(it, index) }

        return when (level) {
            CategoryDrillDownLevel.LARGE -> {
                val grouped = regularItems.groupBy { index.majorCategoryName(it.categoryId) }
                    .mapValues { (_, rows) -> rows.sumOf { it.amount } }
                    .filterValues { it > 0 }
                CategoryDrillDownView(
                    breadcrumb = breadcrumb,
                    level = level,
                    slices = sortLargeRows(grouped, categories),
                    adjustments = buildAdjustments(items, index)
                )
            }
            CategoryDrillDownLevel.MIDDLE -> {
                val grouped = regularItems.groupBy { index.middleCategoryName(it.categoryId) }
                    .mapValues { (_, rows) -> rows.sumOf { it.amount } }
                    .filterValues { it > 0 }
                CategoryDrillDownView(
                    breadcrumb = breadcrumb,
                    level = level,
                    slices = sortRowsByAmount(grouped),
                    adjustments = emptyList()
                )
            }
            CategoryDrillDownLevel.SMALL -> {
                val grouped = regularItems.groupBy { index.smallCategoryName(it.categoryId) }
                    .mapValues { (_, rows) -> rows.sumOf { it.amount } }
                    .filterValues { it > 0 }
                CategoryDrillDownView(
                    breadcrumb = breadcrumb,
                    level = level,
                    slices = sortRowsByAmount(grouped),
                    adjustments = emptyList()
                )
            }
            CategoryDrillDownLevel.PRODUCT -> {
                val products = regularItems
                    .filter { DiscountAggregation.isProductRankingItem(it) }
                    .groupBy { it.itemName.trim() }
                    .map { (name, rows) ->
                        ProductDrillDownRow(
                            productName = name,
                            amount = rows.sumOf { it.amount }
                        )
                    }
                    .filter { it.amount > 0 }
                    .sortedByDescending { it.amount }
                CategoryDrillDownView(
                    breadcrumb = breadcrumb,
                    level = level,
                    slices = emptyList(),
                    adjustments = emptyList(),
                    products = products
                )
            }
        }
    }

    fun resolveLevel(selection: CategoryDrillDownSelection): CategoryDrillDownLevel = when {
        selection.selectedSmallCategory != null -> CategoryDrillDownLevel.PRODUCT
        selection.selectedMiddleCategory != null -> CategoryDrillDownLevel.SMALL
        selection.selectedLargeCategory != null -> CategoryDrillDownLevel.MIDDLE
        else -> CategoryDrillDownLevel.LARGE
    }

    fun buildBreadcrumb(selection: CategoryDrillDownSelection): String {
        val parts = buildList {
            add("カテゴリ別支出")
            selection.selectedLargeCategory?.let { add(it) }
            selection.selectedMiddleCategory?.let { add(it) }
            selection.selectedSmallCategory?.let { add(it) }
        }
        return parts.joinToString(" > ")
    }

    fun backButtonLabel(selection: CategoryDrillDownSelection): String? = when {
        selection.selectedSmallCategory != null ->
            "← ${selection.selectedMiddleCategory}に戻る"
        selection.selectedMiddleCategory != null ->
            "← ${selection.selectedLargeCategory}に戻る"
        selection.selectedLargeCategory != null -> "← 大項目に戻る"
        else -> null
    }

    fun goBack(selection: CategoryDrillDownSelection): CategoryDrillDownSelection = when {
        selection.selectedSmallCategory != null ->
            selection.copy(selectedSmallCategory = null)
        selection.selectedMiddleCategory != null ->
            selection.copy(selectedMiddleCategory = null)
        selection.selectedLargeCategory != null ->
            selection.copy(selectedLargeCategory = null, selectedMiddleCategory = null, selectedSmallCategory = null)
        else -> selection
    }

    fun drillInto(
        selection: CategoryDrillDownSelection,
        rowName: String,
        currentLevel: CategoryDrillDownLevel
    ): CategoryDrillDownSelection = when (currentLevel) {
        CategoryDrillDownLevel.LARGE -> selection.copy(
            selectedLargeCategory = rowName,
            selectedMiddleCategory = null,
            selectedSmallCategory = null
        )
        CategoryDrillDownLevel.MIDDLE -> selection.copy(
            selectedMiddleCategory = rowName,
            selectedSmallCategory = null
        )
        CategoryDrillDownLevel.SMALL -> selection.copy(selectedSmallCategory = rowName)
        CategoryDrillDownLevel.PRODUCT -> selection
    }

    internal fun isAdjustmentItem(item: ReceiptItemExportRow, index: CategoryIndex): Boolean =
        DiscountAggregation.isDiscountItem(item, index) ||
            index.majorCategoryName(item.categoryId) == DiscountCategoryRules.MAJOR

    private fun buildAdjustments(
        items: List<ReceiptItemExportRow>,
        index: CategoryIndex
    ): List<CategoryDrillDownRow> =
        items
            .filter { !index.isIncomeCategory(it.categoryId) }
            .filter { isAdjustmentItem(it, index) }
            .groupBy { adjustmentLabel(it, index) }
            .map { (name, rows) ->
                CategoryDrillDownRow(
                    name = name,
                    amount = rows.sumOf { it.amount },
                    drillable = false
                )
            }
            .filter { it.amount != 0 }
            .sortedBy { it.name }

    private fun adjustmentLabel(item: ReceiptItemExportRow, index: CategoryIndex): String {
        if (index.majorCategoryName(item.categoryId) == DiscountCategoryRules.MAJOR) {
            return index.smallCategoryName(item.categoryId)
        }
        return DiscountCategoryRules.MIDDLE
    }

    private fun matchesSelection(
        item: ReceiptItemExportRow,
        index: CategoryIndex,
        selection: CategoryDrillDownSelection
    ): Boolean {
        selection.selectedLargeCategory?.let { large ->
            if (index.majorCategoryName(item.categoryId) != large) return false
        }
        selection.selectedMiddleCategory?.let { middle ->
            if (index.middleCategoryName(item.categoryId) != middle) return false
        }
        selection.selectedSmallCategory?.let { small ->
            if (index.smallCategoryName(item.categoryId) != small) return false
        }
        return true
    }

    private fun sortLargeRows(
        grouped: Map<String, Int>,
        categories: List<CategoryEntity>
    ): List<CategoryDrillDownRow> {
        val orderedNames = MonthlyAggregation.sortMajorCategoryNames(grouped.keys, categories)
        return orderedNames.map { name ->
            CategoryDrillDownRow(name = name, amount = grouped.getValue(name))
        }
    }

    private fun sortRowsByAmount(grouped: Map<String, Int>): List<CategoryDrillDownRow> =
        grouped.entries
            .sortedByDescending { it.value }
            .map { (name, amount) -> CategoryDrillDownRow(name = name, amount = amount) }
}
