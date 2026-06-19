package com.mttakao.resimemo.domain.export

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.ReceiptExportRow
import com.mttakao.resimemo.data.db.entity.ReceiptItemExportRow
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.util.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class MonthlyAggregationTest {

    @Test
    fun monthTotal_sumsReceiptAmounts() {
        val receipts = listOf(
            receipt(id = 1, purchasedAt = june(7), createdAt = june(13), amount = 1000),
            receipt(id = 2, purchasedAt = june(8), createdAt = june(13), amount = 500)
        )

        assertEquals(1500, MonthlyAggregation.monthTotal(receipts))
    }

    @Test
    fun storeTotals_groupsByStoreName() {
        val receipts = listOf(
            receipt(id = 1, storeName = "A", purchasedAt = june(7), createdAt = june(13), amount = 1000),
            receipt(id = 2, storeName = "A", purchasedAt = june(8), createdAt = june(13), amount = 200),
            receipt(id = 3, storeName = "B", purchasedAt = june(8), createdAt = june(13), amount = 300)
        )

        val totals = MonthlyAggregation.storeTotals(receipts)

        assertEquals(2, totals.size)
        assertEquals("A", totals[0].storeName)
        assertEquals(1200, totals[0].totalAmount)
        assertEquals(2, totals[0].receiptCount)
        assertEquals("B", totals[1].storeName)
        assertEquals(300, totals[1].totalAmount)
    }

    @Test
    fun dailyTotals_groupsByPurchaseDay() {
        val receipts = listOf(
            receipt(id = 1, purchasedAt = june(7), createdAt = june(13), amount = 800),
            receipt(id = 2, purchasedAt = june(7), createdAt = june(13), amount = 200),
            receipt(id = 3, purchasedAt = june(8), createdAt = june(13), amount = 100)
        )

        val totals = MonthlyAggregation.dailyTotals(receipts)

        assertEquals(2, totals.size)
        assertEquals(DateUtils.startOfDay(june(8)), totals[0].dayStart)
        assertEquals(100, totals[0].totalAmount)
        assertEquals(DateUtils.startOfDay(june(7)), totals[1].dayStart)
        assertEquals(1000, totals[1].totalAmount)
    }

    @Test
    fun effectiveDate_prefersPurchasedAt() {
        val purchasedAt = june(7)
        val createdAt = june(13)

        assertEquals(purchasedAt, MonthlyAggregation.effectiveDate(purchasedAt, createdAt))
    }

    @Test
    fun effectiveDate_fallsBackToCreatedAtWhenPurchasedAtMissing() {
        val createdAt = june(13)

        assertEquals(createdAt, MonthlyAggregation.effectiveDate(null, createdAt))
    }

    @Test
    fun dailyTotals_usesCreatedAtWhenPurchasedAtMissing() {
        val receipts = listOf(
            receipt(id = 1, purchasedAt = null, createdAt = june(7), amount = 400),
            receipt(id = 2, purchasedAt = june(8), createdAt = june(13), amount = 100)
        )

        val totals = MonthlyAggregation.dailyTotals(receipts)

        assertEquals(2, totals.size)
        assertEquals(DateUtils.startOfDay(june(8)), totals[0].dayStart)
        assertEquals(DateUtils.startOfDay(june(7)), totals[1].dayStart)
    }

    @Test
    fun sortReceipts_ordersByEffectiveDate() {
        val receipts = listOf(
            receipt(id = 2, purchasedAt = june(8), createdAt = june(13), amount = 100),
            receipt(id = 1, purchasedAt = june(7), createdAt = june(13), amount = 200)
        )

        val ascending = MonthlyAggregation.sortReceipts(receipts, ascending = true)
        val descending = MonthlyAggregation.sortReceipts(receipts, ascending = false)

        assertEquals(listOf(1L, 2L), ascending.map { it.id })
        assertEquals(listOf(2L, 1L), descending.map { it.id })
    }

    @Test
    fun monthTotal_returnsZeroForEmptyMonth() {
        assertEquals(0, MonthlyAggregation.monthTotal(emptyList()))
        assertTrue(MonthlyAggregation.storeTotals(emptyList()).isEmpty())
        assertTrue(MonthlyAggregation.dailyTotals(emptyList()).isEmpty())
    }

    @Test
    fun majorCategoryTotals_groupsItemsByMajorCategory() {
        val categories = sampleCategories()
        val items = listOf(
            exportItem(categoryId = 101, amount = 300),
            exportItem(categoryId = 102, amount = 200),
            exportItem(categoryId = 201, amount = 500),
            exportItem(categoryId = null, amount = 100)
        )

        val totals = MonthlyAggregation.majorCategoryTotals(
            items = items,
            categories = categories,
            monthTotal = 1100
        )

        assertEquals(3, totals.size)
        assertEquals("食費", totals[0].categoryName)
        assertEquals(500, totals[0].amount)
        assertEquals(500 * 100f / 1100, totals[0].percentage, 0.01f)
        assertEquals("外食", totals[1].categoryName)
        assertEquals(500, totals[1].amount)
        assertEquals(CategoryIndex.UNCategorizedMajor, totals[2].categoryName)
        assertEquals(100, totals[2].amount)
    }

    @Test
    fun majorCategoryTotals_addsTaxAdjustmentWhenItemSumLessThanMonthTotal() {
        val categories = sampleCategories()
        val items = listOf(
            exportItem(categoryId = 101, amount = 3450)
        )

        val totals = MonthlyAggregation.majorCategoryTotals(
            items = items,
            categories = categories,
            monthTotal = 3725
        )

        assertEquals(2, totals.size)
        assertEquals("食費", totals[0].categoryName)
        assertEquals(3450, totals[0].amount)
        assertEquals(92.6f, totals[0].percentage, 0.1f)
        assertEquals(MonthlyAggregation.TAX_ADJUSTMENT_CATEGORY, totals[1].categoryName)
        assertEquals(275, totals[1].amount)
        assertEquals(7.4f, totals[1].percentage, 0.1f)
    }

    @Test
    fun majorCategoryTotals_omitsTaxAdjustmentWhenDifferenceIsZero() {
        val categories = sampleCategories()
        val items = listOf(
            exportItem(categoryId = 101, amount = 400)
        )

        val totals = MonthlyAggregation.majorCategoryTotals(
            items = items,
            categories = categories,
            monthTotal = 400
        )

        assertEquals(1, totals.size)
        assertTrue(totals.none { it.categoryName == MonthlyAggregation.TAX_ADJUSTMENT_CATEGORY })
    }

    @Test
    fun majorCategoryTotals_omitsTaxAdjustmentWhenItemSumExceedsMonthTotal() {
        val categories = sampleCategories()
        val items = listOf(
            exportItem(categoryId = 101, amount = 500)
        )

        val totals = MonthlyAggregation.majorCategoryTotals(
            items = items,
            categories = categories,
            monthTotal = 400
        )

        assertEquals(1, totals.size)
        assertEquals("食費", totals.single().categoryName)
        assertTrue(totals.none { it.categoryName == MonthlyAggregation.TAX_ADJUSTMENT_CATEGORY })
    }

    @Test
    fun majorCategoryTotals_excludesZeroAmountCategories() {
        val categories = sampleCategories()
        val items = listOf(
            exportItem(categoryId = 101, amount = 400)
        )

        val totals = MonthlyAggregation.majorCategoryTotals(
            items = items,
            categories = categories,
            monthTotal = 400
        )

        assertEquals(1, totals.size)
        assertEquals("食費", totals.single().categoryName)
    }

    @Test
    fun majorCategoryTotals_returnsEmptyWhenMonthTotalIsZero() {
        val totals = MonthlyAggregation.majorCategoryTotals(
            items = listOf(exportItem(categoryId = 101, amount = 100)),
            categories = sampleCategories(),
            monthTotal = 0
        )

        assertTrue(totals.isEmpty())
    }

    @Test
    fun majorCategoryTotals_includesNegativeAdjustCategoryOutsidePieChart() {
        val categories = sampleCategoriesWithAdjust()
        val items = listOf(
            exportItem(categoryId = 101, amount = 2392),
            exportItem(categoryId = 301, amount = -207)
        )

        val totals = MonthlyAggregation.majorCategoryTotals(
            items = items,
            categories = categories,
            monthTotal = 2185
        )

        val adjust = totals.first { it.categoryName == "調整" }
        assertEquals(-207, adjust.amount)
        assertFalse(adjust.includeInPieChart)
        assertEquals(2392, totals.first { it.categoryName == "食費" }.amount)
    }

    private fun sampleCategoriesWithAdjust(): List<CategoryEntity> = sampleCategories() + listOf(
        CategoryEntity(id = 30, name = "調整", parentId = null, sortOrder = 3, isActive = true),
        CategoryEntity(id = 31, name = "値引・割引", parentId = 30, sortOrder = 0, isActive = true),
        CategoryEntity(id = 301, name = "値引・割引", parentId = 31, sortOrder = 0, isActive = true)
    )

    private fun sampleCategories(): List<CategoryEntity> = listOf(
        CategoryEntity(id = 1, name = "食費", parentId = null, sortOrder = 0, isActive = true),
        CategoryEntity(id = 2, name = "食材", parentId = 1, sortOrder = 0, isActive = true),
        CategoryEntity(id = 101, name = "野菜", parentId = 2, sortOrder = 0, isActive = true),
        CategoryEntity(id = 102, name = "肉", parentId = 2, sortOrder = 1, isActive = true),
        CategoryEntity(id = 10, name = "外食", parentId = null, sortOrder = 1, isActive = true),
        CategoryEntity(id = 20, name = "外食", parentId = 10, sortOrder = 0, isActive = true),
        CategoryEntity(id = 201, name = "居酒屋", parentId = 20, sortOrder = 0, isActive = true)
    )

    private fun exportItem(categoryId: Long?, amount: Int) = ReceiptItemExportRow(
        purchasedAt = june(7),
        createdAt = june(7),
        storeName = "店舗",
        itemName = "商品",
        amount = amount,
        categoryId = categoryId
    )

    private fun receipt(
        id: Long,
        storeName: String = "店舗$id",
        purchasedAt: Long?,
        createdAt: Long,
        amount: Int,
        taxAmount: Int? = null,
        itemCount: Int = 1
    ) = ReceiptExportRow(
        id = id,
        storeName = storeName,
        purchasedAt = purchasedAt,
        createdAt = createdAt,
        totalAmount = amount,
        taxAmount = taxAmount,
        itemCount = itemCount
    )

    private fun june(day: Int): Long =
        Calendar.getInstance(Locale.JAPAN).apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.JUNE)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
