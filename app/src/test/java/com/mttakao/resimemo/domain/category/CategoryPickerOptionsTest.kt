package com.mttakao.resimemo.domain.category

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryPickerOptionsTest {

    @Test
    fun fullPathPickerOptions_usesFullPathLabels() {
        val index = CategoryIndex(sampleCategories())
        val labels = index.fullPathPickerOptions().map { it.displayLabel }

        assertTrue(labels.contains("食費 > 食材 > 野菜"))
        assertTrue(labels.contains("日用品 > 消耗品 > 洗剤"))
        assertTrue(labels.contains("調整 > 値引・割引 > 値引・割引"))
        assertFalse(labels.any { it == "食材 > 野菜" })
    }

    @Test
    fun expensePicker_excludesIncomeFullPaths() {
        val all = sampleCategories() + incomeCategories()
        val index = CategoryIndex(all)
        val expenseIndex = CategoryIndex(index.categoriesForExpensePicker(all))
        val labels = expenseIndex.fullPathPickerOptions().map { it.displayLabel }

        assertTrue(labels.none { it.startsWith("収入 >") })
        assertTrue(labels.contains("食費 > 食材 > 野菜"))
    }

    @Test
    fun incomePicker_includesOnlyIncomeFullPaths() {
        val all = sampleCategories() + incomeCategories()
        val index = CategoryIndex(all)
        val incomeIndex = CategoryIndex(index.categoriesForIncomePicker(all))
        val labels = incomeIndex.fullPathPickerOptions().map { it.displayLabel }

        assertEquals(
            listOf(
                "収入 > 給与 > 給与",
                "収入 > 副収入 > 開発支援"
            ),
            labels
        )
    }

    @Test
    fun sameNameDifferentParent_areDistinctPaths() {
        val categories = listOf(
            CategoryEntity(id = 1, name = "食費", parentId = null, sortOrder = 0, isActive = true),
            CategoryEntity(id = 2, name = "食材", parentId = 1, sortOrder = 0, isActive = true),
            CategoryEntity(id = 3, name = "その他", parentId = 2, sortOrder = 0, isActive = true),
            CategoryEntity(id = 10, name = "日用品", parentId = null, sortOrder = 1, isActive = true),
            CategoryEntity(id = 11, name = "消耗品", parentId = 10, sortOrder = 0, isActive = true),
            CategoryEntity(id = 12, name = "その他", parentId = 11, sortOrder = 0, isActive = true)
        )
        val index = CategoryIndex(categories)
        val labels = index.fullPathPickerOptions().map { it.displayLabel }

        assertTrue(labels.contains("食費 > 食材 > その他"))
        assertTrue(labels.contains("日用品 > 消耗品 > その他"))
    }

    private fun sampleCategories(): List<CategoryEntity> = listOf(
        CategoryEntity(id = 1, name = "食費", parentId = null, sortOrder = 0, isActive = true),
        CategoryEntity(id = 2, name = "食材", parentId = 1, sortOrder = 0, isActive = true),
        CategoryEntity(id = 3, name = "野菜", parentId = 2, sortOrder = 0, isActive = true),
        CategoryEntity(id = 10, name = "日用品", parentId = null, sortOrder = 1, isActive = true),
        CategoryEntity(id = 11, name = "消耗品", parentId = 10, sortOrder = 0, isActive = true),
        CategoryEntity(id = 12, name = "洗剤", parentId = 11, sortOrder = 0, isActive = true),
        CategoryEntity(id = 20, name = "調整", parentId = null, sortOrder = 2, isActive = true),
        CategoryEntity(id = 21, name = "値引・割引", parentId = 20, sortOrder = 0, isActive = true),
        CategoryEntity(id = 22, name = "値引・割引", parentId = 21, sortOrder = 0, isActive = true)
    )

    private fun incomeCategories(): List<CategoryEntity> = listOf(
        CategoryEntity(id = 100, name = "収入", parentId = null, sortOrder = 0, isActive = true),
        CategoryEntity(id = 101, name = "給与", parentId = 100, sortOrder = 0, isActive = true),
        CategoryEntity(id = 102, name = "給与", parentId = 101, sortOrder = 0, isActive = true),
        CategoryEntity(id = 103, name = "副収入", parentId = 100, sortOrder = 1, isActive = true),
        CategoryEntity(id = 104, name = "開発支援", parentId = 103, sortOrder = 0, isActive = true)
    )
}
