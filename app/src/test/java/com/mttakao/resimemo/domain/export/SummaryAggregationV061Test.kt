package com.mttakao.resimemo.domain.export

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.db.entity.ReceiptExportRow
import com.mttakao.resimemo.data.db.entity.ReceiptItemExportRow
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.category.DiscountCategoryRules
import com.mttakao.resimemo.domain.category.IncomeCategoryRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class SummaryAggregationV061Test {

    private val juneStart = monthStart(2026, Calendar.JUNE)
    private val discountCategoryId = 42L
    private val salaryCategoryId = 1003L
    private val categories = sampleCategories()

    @Test
    fun v061_example_incomeExpenseBalanceAndDiscount() {
        val receipts = listOf(
            receipt(1, total = 4768, store = "オオゼキ 八幡山店"),
            receipt(2, total = 4500, store = "コメダ珈琲店 調布仙川店")
        )
        val items = listOf(
            item("商品A", 4975, categoryId = 103),
            item("部門割引", -207, categoryId = discountCategoryId)
        )
        val incomes = listOf(
            income(amount = 200_000, receivedAt = dayMillis(2026, Calendar.JUNE, 25))
        )

        val result = MonthlyAggregationCalculator.compute(
            receipts = receipts,
            items = items,
            categories = categories,
            rangeStartMillis = juneStart,
            incomes = incomes
        )

        assertEquals(200_000, result.dashboard.incomeTotal)
        assertEquals(9268, result.dashboard.actualSpending)
        assertEquals(190_732, result.dashboard.balance)
        assertEquals(-207, result.dashboard.discountTotal)
    }

    @Test
    fun emptyMonth_doesNotCrash() {
        val result = MonthlyAggregationCalculator.compute(
            receipts = emptyList(),
            items = emptyList(),
            categories = categories,
            rangeStartMillis = juneStart,
            incomes = emptyList()
        )

        assertEquals(0, result.dashboard.incomeTotal)
        assertEquals(0, result.dashboard.actualSpending)
        assertEquals(0, result.dashboard.balance)
        assertTrue(result.storeRanking.isEmpty())
        assertTrue(result.categoryTree.isEmpty())
    }

    @Test
    fun incomeCategory_excludedFromCategoryDrillDownAndTree() {
        val items = listOf(
            item("給与", 200_000, categoryId = salaryCategoryId),
            item("にんじん", 178, categoryId = 103)
        )

        val drillDown = CategoryDrillDownCalculator.buildView(
            items = items,
            categories = categories,
            selection = CategoryDrillDownSelection()
        )
        val tree = CategoryAggregation.buildTree(items, categories)

        assertFalse(drillDown.slices.any { it.name == IncomeCategoryRules.MAJOR })
        assertTrue(drillDown.slices.any { it.name == "食費" })
        assertFalse(tree.any { it.name == IncomeCategoryRules.MAJOR })
    }

    @Test
    fun negativeDiscount_notInPieSlices() {
        val items = listOf(
            item("商品", 1000, categoryId = 103),
            item("値引", -207, categoryId = discountCategoryId)
        )

        val drillDown = CategoryDrillDownCalculator.buildView(
            items = items,
            categories = categories,
            selection = CategoryDrillDownSelection()
        )
        val chart = SummaryChartData.splitCategoryChartData(
            MonthlyAggregation.majorCategoryTotals(items, categories, monthTotal = 793)
        )

        assertTrue(drillDown.slices.all { it.amount > 0 })
        assertFalse(chart.slices.any { it.amount < 0 })
        assertTrue(chart.adjustments.any { it.amount < 0 })
    }

    @Test
    fun storeRanking_containsOnlyReceiptStores() {
        val receipts = listOf(
            receipt(1, total = 4768, store = "オオゼキ 八幡山店"),
            receipt(2, total = 4500, store = "コメダ")
        )

        val ranking = MonthlyAggregationCalculator.storeRanking(receipts)

        assertEquals(2, ranking.size)
        assertTrue(ranking.none { it.storeName.contains("給与") })
    }

    @Test
    fun categoryHierarchyTree_aggregatesThreeLevels() {
        val items = listOf(
            item("にんじん", 980, categoryId = 103),
            item("豚肉", 1520, categoryId = 102)
        )

        val tree = CategoryAggregation.buildTree(items, categories)
        val food = tree.first { it.name == "食費" }

        assertEquals(2500, food.amount)
        assertTrue(food.children.any { it.name == "食材" })
        assertEquals(980, food.children.first { it.name == "食材" }.children.first { it.name == "野菜" }.amount)
    }

    private fun receipt(id: Long, total: Int, store: String) = ReceiptExportRow(
        id = id,
        storeName = store,
        purchasedAt = dayMillis(2026, Calendar.JUNE, 15),
        createdAt = dayMillis(2026, Calendar.JUNE, 15),
        totalAmount = total,
        taxAmount = null,
        itemCount = 1
    )

    private fun item(name: String, amount: Int, categoryId: Long?) = ReceiptItemExportRow(
        purchasedAt = juneStart,
        createdAt = juneStart,
        storeName = "店舗",
        itemName = name,
        amount = amount,
        categoryId = categoryId
    )

    private fun income(amount: Int, receivedAt: Long) = IncomeEntity(
        id = 1,
        title = "給与",
        amount = amount,
        receivedAt = receivedAt,
        categoryId = salaryCategoryId,
        memo = "",
        createdAt = receivedAt,
        updatedAt = receivedAt
    )

    private fun sampleCategories(): List<CategoryEntity> = listOf(
        CategoryEntity(id = 100, name = "収入", parentId = null, sortOrder = 0, isActive = true),
        CategoryEntity(id = 101, name = "給与", parentId = 100, sortOrder = 0, isActive = true),
        CategoryEntity(id = salaryCategoryId, name = "給与", parentId = 101, sortOrder = 0, isActive = true),
        CategoryEntity(id = 1, name = "食費", parentId = null, sortOrder = 1, isActive = true),
        CategoryEntity(id = 2, name = "食材", parentId = 1, sortOrder = 0, isActive = true),
        CategoryEntity(id = 102, name = "肉", parentId = 2, sortOrder = 0, isActive = true),
        CategoryEntity(id = 103, name = "野菜", parentId = 2, sortOrder = 1, isActive = true),
        CategoryEntity(id = 40, name = "調整", parentId = null, sortOrder = 3, isActive = true),
        CategoryEntity(id = 41, name = "値引・割引", parentId = 40, sortOrder = 0, isActive = true),
        CategoryEntity(id = discountCategoryId, name = DiscountCategoryRules.MINOR, parentId = 41, sortOrder = 0, isActive = true)
    )

    private fun dayMillis(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance(Locale.JAPAN).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun monthStart(year: Int, month: Int): Long =
        com.mttakao.resimemo.util.DateUtils.startOfMonth(dayMillis(year, month, 1))
}
