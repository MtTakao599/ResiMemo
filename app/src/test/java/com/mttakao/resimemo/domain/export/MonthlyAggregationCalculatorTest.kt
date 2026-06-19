package com.mttakao.resimemo.domain.export

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.ReceiptExportRow
import com.mttakao.resimemo.data.db.entity.ReceiptItemExportRow
import com.mttakao.resimemo.domain.category.DiscountCategoryRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class MonthlyAggregationCalculatorTest {

    private val discountCategoryId = 42L
    private val categories = sampleCategories()
    private val juneStart = monthStart(2026, Calendar.JUNE)

    @Test
    fun dashboard_withNegativeDiscountLine() {
        val receipts = listOf(receipt(1, total = 800))
        val items = listOf(
            item("商品A", 1000, categoryId = 103),
            item("値引", -200, categoryId = discountCategoryId)
        )

        val result = MonthlyAggregationCalculator.compute(receipts, items, categories, juneStart)

        assertEquals(800, result.dashboard.actualSpending)
        assertEquals(-200, result.dashboard.discountTotal)
        assertEquals(1, result.dashboard.receiptCount)
    }

    @Test
    fun cocokara_departmentDiscount() {
        val receipts = listOf(receipt(1, total = 2185, store = "ココカラファイン 上北沢店"))
        val items = listOf(
            item("キュキュットつめかえ用", 327, categoryId = 303),
            item("ハイドロシェービング", 667, categoryId = 303),
            item("mk ボディ用", 393, categoryId = 303),
            item("メリットシャンプー詰替", 744, categoryId = 303),
            item("ピアニィ まゆ用", 261, categoryId = 103),
            item("部門割引", -207, categoryId = discountCategoryId)
        )

        val result = MonthlyAggregationCalculator.compute(receipts, items, categories, juneStart)

        assertEquals(2185, result.dashboard.actualSpending)
        assertEquals(-207, result.dashboard.discountTotal)
        assertEquals(2185, items.sumOf { it.amount })
        assertFalse(result.categoryTree.any { it.name == "調整" })
        assertTrue(result.pieChartAdjustments.any { it.categoryName == "調整" && it.amount < 0 })
    }

    @Test
    fun categoryTree_threeLevelHierarchy() {
        val receipts = listOf(receipt(1, total = 3567))
        val items = listOf(
            item("タマネギ", 980, categoryId = 103),
            item("豚肉", 1520, categoryId = 102),
            item("カフェラテ", 1560, categoryId = 202),
            item("居酒屋コース", 1560, categoryId = 201),
            item("洗剤", 327, categoryId = 302)
        )

        val result = MonthlyAggregationCalculator.compute(receipts, items, categories, juneStart)
        val foodMajor = result.categoryTree.first { it.name == "食費" }
        val vegetableMiddle = foodMajor.children.first { it.name == "食材" }
        val vegetableMinor = vegetableMiddle.children.first { it.name == "野菜" }
        assertEquals(980, vegetableMinor.amount)
        assertEquals(2500, vegetableMiddle.amount)
        assertEquals(2500, foodMajor.amount)

        val diningMajor = result.categoryTree.first { it.name == "外食" }
        val cafeMinor = diningMajor.children
            .first { it.name == "外食" }
            .children
            .first { it.name == "カフェ" }
        assertEquals(1560, cafeMinor.amount)

        val dailyMajor = result.categoryTree.first { it.name == "日用品" }
        val detergentMinor = dailyMajor.children
            .first { it.name == "消耗品" }
            .children
            .first { it.name == "洗剤" }
        assertEquals(327, detergentMinor.amount)
    }

    @Test
    fun storeRanking_sumsSameStoreReceipts() {
        val receipts = listOf(
            receipt(1, total = 1000, store = "サミット 上北沢店"),
            receipt(2, total = 500, store = "サミット 上北沢店"),
            receipt(3, total = 300, store = "ローソン")
        )

        val result = MonthlyAggregationCalculator.compute(receipts, emptyList(), categories, juneStart)

        assertEquals("サミット 上北沢店", result.storeRanking.first().storeName)
        assertEquals(1500, result.storeRanking.first().totalAmount)
        assertEquals(2, result.storeRanking.first().receiptCount)
    }

    @Test
    fun pieChartData_excludesNegativeSlices() {
        val receipts = listOf(receipt(1, total = 2185))
        val items = listOf(
            item("商品", 2392, categoryId = 103),
            item("部門割引", -207, categoryId = discountCategoryId)
        )

        val result = MonthlyAggregationCalculator.compute(receipts, items, categories, juneStart)

        assertTrue(result.pieChartSlices.all { it.amount > 0 })
        assertTrue(result.pieChartAdjustments.any { it.categoryName == "調整" && it.amount < 0 })
        assertFalse(result.pieChartSlices.any { it.amount < 0 })
    }

    @Test
    fun actualSpending_usesReceiptTotal_notTax() {
        val receipts = listOf(
            receipt(1, total = 4500, tax = 409)
        )
        val items = listOf(item("チケット", 4500, categoryId = 202))

        val result = MonthlyAggregationCalculator.compute(receipts, items, categories, juneStart)

        assertEquals(4500, result.dashboard.actualSpending)
        assertEquals(4500, result.receiptTotal)
    }

    @Test
    fun topProducts_excludesDiscountLines() {
        val items = listOf(
            item("キュキュットつめかえ用", 327),
            item("キュキュットつめかえ用", 327),
            item("値引 キュキュットつめかえ用", -40, categoryId = discountCategoryId)
        )

        val products = ProductAggregation.topProducts(items)

        assertEquals(1, products.size)
        assertEquals("キュキュットつめかえ用", products.first().productName)
        assertEquals(2, products.first().purchaseCount)
        assertEquals(327, products.first().averageAmount)
    }

    @Test
    fun storeRanking_blankStoreName_becomesUnknown() {
        val receipts = listOf(receipt(1, total = 100, store = ""))
        val ranking = MonthlyAggregationCalculator.storeRanking(receipts)
        assertEquals(MonthlyAggregationCalculator.UNKNOWN_STORE_NAME, ranking.first().storeName)
    }

    private fun receipt(
        id: Long,
        total: Int,
        store: String = "店舗",
        tax: Int? = null
    ) = ReceiptExportRow(
        id = id,
        storeName = store,
        purchasedAt = juneStart,
        createdAt = juneStart,
        totalAmount = total,
        taxAmount = tax,
        itemCount = 1
    )

    private fun item(
        name: String,
        amount: Int,
        categoryId: Long? = null
    ) = ReceiptItemExportRow(
        purchasedAt = juneStart,
        createdAt = juneStart,
        storeName = "店舗",
        itemName = name,
        amount = amount,
        categoryId = categoryId
    )

    private fun sampleCategories(): List<CategoryEntity> = listOf(
        CategoryEntity(id = 1, name = "食費", parentId = null, sortOrder = 0, isActive = true),
        CategoryEntity(id = 2, name = "食材", parentId = 1, sortOrder = 0, isActive = true),
        CategoryEntity(id = 102, name = "肉", parentId = 2, sortOrder = 0, isActive = true),
        CategoryEntity(id = 103, name = "野菜", parentId = 2, sortOrder = 1, isActive = true),
        CategoryEntity(id = 10, name = "外食", parentId = null, sortOrder = 1, isActive = true),
        CategoryEntity(id = 20, name = "外食", parentId = 10, sortOrder = 0, isActive = true),
        CategoryEntity(id = 201, name = "居酒屋", parentId = 20, sortOrder = 0, isActive = true),
        CategoryEntity(id = 202, name = "カフェ", parentId = 20, sortOrder = 1, isActive = true),
        CategoryEntity(id = 30, name = "日用品", parentId = null, sortOrder = 2, isActive = true),
        CategoryEntity(id = 31, name = "消耗品", parentId = 30, sortOrder = 0, isActive = true),
        CategoryEntity(id = 302, name = "洗剤", parentId = 31, sortOrder = 0, isActive = true),
        CategoryEntity(id = 303, name = "その他日用品", parentId = 31, sortOrder = 1, isActive = true),
        CategoryEntity(id = 40, name = "調整", parentId = null, sortOrder = 3, isActive = true),
        CategoryEntity(id = 41, name = "値引・割引", parentId = 40, sortOrder = 0, isActive = true),
        CategoryEntity(id = discountCategoryId, name = "値引・割引", parentId = 41, sortOrder = 0, isActive = true)
    )

    private fun monthStart(year: Int, month: Int): Long =
        Calendar.getInstance(Locale.JAPAN).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
