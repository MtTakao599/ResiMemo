package com.mttakao.resimemo.domain.export

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.ReceiptItemExportRow
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.category.DiscountCategoryRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class CategoryDrillDownCalculatorTest {

    private val discountCategoryId = 42L
    private val categories = sampleCategories()
    private val juneStart = monthStart(2026, Calendar.JUNE)

    @Test
    fun largeLevel_aggregatesMajorCategories() {
        val items = listOf(
            item("タマネギ", 980, categoryId = 103),
            item("豚肉", 1520, categoryId = 102),
            item("カフェラテ", 1560, categoryId = 202),
            item("洗剤", 327, categoryId = 302)
        )

        val view = CategoryDrillDownCalculator.buildView(
            items = items,
            categories = categories,
            selection = CategoryDrillDownSelection()
        )

        assertEquals(CategoryDrillDownLevel.LARGE, view.level)
        assertEquals("カテゴリ別支出", view.breadcrumb)
        assertEquals(2500, view.slices.first { it.name == "食費" }.amount)
        assertEquals(1560, view.slices.first { it.name == "外食" }.amount)
        assertEquals(327, view.slices.first { it.name == "日用品" }.amount)
        assertTrue(view.slices.all { it.amount > 0 })
    }

    @Test
    fun middleLevel_groupsUnderSelectedLargeCategory() {
        val items = listOf(
            item("タマネギ", 980, categoryId = 103),
            item("豚肉", 1520, categoryId = 102),
            item("カフェラテ", 1560, categoryId = 202)
        )

        val view = CategoryDrillDownCalculator.buildView(
            items = items,
            categories = categories,
            selection = CategoryDrillDownSelection(selectedLargeCategory = "食費")
        )

        assertEquals(CategoryDrillDownLevel.MIDDLE, view.level)
        assertEquals("カテゴリ別支出 > 食費", view.breadcrumb)
        assertEquals(1, view.slices.size)
        assertEquals("食材", view.slices.first().name)
        assertEquals(2500, view.slices.first().amount)
    }

    @Test
    fun smallLevel_groupsUnderSelectedMiddleCategory() {
        val items = listOf(
            item("タマネギ", 980, categoryId = 103),
            item("豚肉", 1520, categoryId = 102)
        )

        val view = CategoryDrillDownCalculator.buildView(
            items = items,
            categories = categories,
            selection = CategoryDrillDownSelection(
                selectedLargeCategory = "食費",
                selectedMiddleCategory = "食材"
            )
        )

        assertEquals(CategoryDrillDownLevel.SMALL, view.level)
        assertEquals("カテゴリ別支出 > 食費 > 食材", view.breadcrumb)
        assertEquals(980, view.slices.first { it.name == "野菜" }.amount)
        assertEquals(1520, view.slices.first { it.name == "肉" }.amount)
    }

    @Test
    fun productLevel_groupsByItemName() {
        val items = listOf(
            item("豚ひき肉", 532, categoryId = 102),
            item("ロースショウガヤキ用", 615, categoryId = 102),
            item("若鶏ささみ", 566, categoryId = 102)
        )

        val view = CategoryDrillDownCalculator.buildView(
            items = items,
            categories = categories,
            selection = CategoryDrillDownSelection(
                selectedLargeCategory = "食費",
                selectedMiddleCategory = "食材",
                selectedSmallCategory = "肉"
            )
        )

        assertEquals(CategoryDrillDownLevel.PRODUCT, view.level)
        assertTrue(view.slices.isEmpty())
        assertEquals(3, view.products.size)
        assertEquals("ロースショウガヤキ用", view.products.first().productName)
        assertEquals(615, view.products.first().amount)
        assertEquals(532, view.products.last().amount)
    }

    @Test
    fun negativeDiscount_excludedFromPie_andShownInAdjustments() {
        val items = listOf(
            item("キュキュット", 327, categoryId = 303),
            item("部門割引", -207, categoryId = discountCategoryId)
        )

        val view = CategoryDrillDownCalculator.buildView(
            items = items,
            categories = categories,
            selection = CategoryDrillDownSelection()
        )

        assertFalse(view.slices.any { it.name == "調整" })
        assertTrue(view.slices.all { it.amount > 0 })
        assertEquals(1, view.adjustments.size)
        assertEquals("値引・割引", view.adjustments.first().name)
        assertEquals(-207, view.adjustments.first().amount)
    }

    @Test
    fun uncategorized_shownAsUnclassified() {
        val items = listOf(item("謎の商品", 800, categoryId = null))

        val view = CategoryDrillDownCalculator.buildView(
            items = items,
            categories = categories,
            selection = CategoryDrillDownSelection()
        )

        assertEquals(
            CategoryIndex.UNCategorizedMajor,
            view.slices.first().name
        )
        assertEquals(800, view.slices.first().amount)
    }

    @Test
    fun emptyData_doesNotCrash() {
        val view = CategoryDrillDownCalculator.buildView(
            items = emptyList(),
            categories = categories,
            selection = CategoryDrillDownSelection()
        )

        assertTrue(view.slices.isEmpty())
        assertTrue(view.adjustments.isEmpty())
        assertTrue(view.products.isEmpty())
    }

    @Test
    fun goBack_stepsThroughHierarchy() {
        val selection = CategoryDrillDownSelection(
            selectedLargeCategory = "食費",
            selectedMiddleCategory = "食材",
            selectedSmallCategory = "肉"
        )

        val backToSmall = CategoryDrillDownCalculator.goBack(selection)
        assertEquals("食費", backToSmall.selectedLargeCategory)
        assertEquals("食材", backToSmall.selectedMiddleCategory)
        assertEquals(null, backToSmall.selectedSmallCategory)

        val backToMiddle = CategoryDrillDownCalculator.goBack(backToSmall)
        assertEquals("食費", backToMiddle.selectedLargeCategory)
        assertEquals(null, backToMiddle.selectedMiddleCategory)

        val backToLarge = CategoryDrillDownCalculator.goBack(backToMiddle)
        assertEquals(null, backToLarge.selectedLargeCategory)
    }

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
        CategoryEntity(id = discountCategoryId, name = DiscountCategoryRules.MINOR, parentId = 41, sortOrder = 0, isActive = true)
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
