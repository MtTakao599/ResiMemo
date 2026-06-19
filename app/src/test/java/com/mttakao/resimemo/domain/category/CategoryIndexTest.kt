package com.mttakao.resimemo.domain.category

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryIndexTest {

    @Test
    fun pathLabel_nullCategoryId_returnsUnsetLabel() {
        val index = CategoryIndex(emptyList())

        assertEquals("カテゴリ未設定", index.pathLabel(null))
    }

    @Test
    fun pathLabel_unknownCategoryId_returnsUnsetLabel() {
        val index = CategoryIndex(
            listOf(
                CategoryEntity(id = 1, name = "食費", parentId = null, sortOrder = 0, isActive = true)
            )
        )

        assertEquals("カテゴリ未設定", index.pathLabel(999))
    }

    @Test
    fun pathLabel_resolvesHierarchy() {
        val categories = listOf(
            CategoryEntity(id = 1, name = "食費", parentId = null, sortOrder = 0, isActive = true),
            CategoryEntity(id = 2, name = "食材", parentId = 1, sortOrder = 0, isActive = true),
            CategoryEntity(id = 3, name = "豆腐・大豆製品", parentId = 2, sortOrder = 0, isActive = true)
        )
        val index = CategoryIndex(categories)

        assertEquals("食費 > 食材 > 豆腐・大豆製品", index.pathLabel(3))
    }

    @Test
    fun fullPathPickerOptions_usesFullPathLabels() {
        val index = CategoryIndex(sampleThreeMajorCategories())
        val labels = index.fullPathPickerOptions().map { it.displayLabel }

        assertTrue(labels.contains("食費 > 食材 > 野菜"))
        assertTrue(labels.contains("日用品 > 消耗品 > 洗剤"))
        assertTrue(labels.none { it == "食材 > 野菜" })
    }

    @Test
    fun groupedPickerOptions_usesFullPathLabels() {
        val index = CategoryIndex(sampleThreeMajorCategories())
        val foodGroup = index.groupedPickerOptions().first { it.majorName == "食費" }

        assertEquals(
            listOf(
                "食費 > 食材 > 肉",
                "食費 > 食材 > 魚",
                "食費 > 食材 > 野菜"
            ),
            foodGroup.options.map { it.displayLabel }
        )
    }

    @Test
    fun fullPathPickerOptions_preservesCategoryIdsForSelection() {
        val index = CategoryIndex(sampleThreeMajorCategories())
        val options = index.fullPathPickerOptions()

        assertEquals(8, options.size)
        assertTrue(options.any { it.categoryId == 103L && it.displayLabel == "食費 > 食材 > 野菜" })
    }

    private fun sampleThreeMajorCategories(): List<CategoryEntity> = listOf(
        CategoryEntity(id = 1, name = "食費", parentId = null, sortOrder = 0, isActive = true),
        CategoryEntity(id = 2, name = "食材", parentId = 1, sortOrder = 0, isActive = true),
        CategoryEntity(id = 101, name = "肉", parentId = 2, sortOrder = 0, isActive = true),
        CategoryEntity(id = 102, name = "魚", parentId = 2, sortOrder = 1, isActive = true),
        CategoryEntity(id = 103, name = "野菜", parentId = 2, sortOrder = 2, isActive = true),
        CategoryEntity(id = 10, name = "外食", parentId = null, sortOrder = 1, isActive = true),
        CategoryEntity(id = 20, name = "外食", parentId = 10, sortOrder = 0, isActive = true),
        CategoryEntity(id = 201, name = "レストラン", parentId = 20, sortOrder = 0, isActive = true),
        CategoryEntity(id = 202, name = "居酒屋", parentId = 20, sortOrder = 1, isActive = true),
        CategoryEntity(id = 30, name = "日用品", parentId = null, sortOrder = 2, isActive = true),
        CategoryEntity(id = 40, name = "消耗品", parentId = 30, sortOrder = 0, isActive = true),
        CategoryEntity(id = 301, name = "紙類", parentId = 40, sortOrder = 0, isActive = true),
        CategoryEntity(id = 302, name = "洗剤", parentId = 40, sortOrder = 1, isActive = true),
        CategoryEntity(id = 303, name = "衛生用品", parentId = 40, sortOrder = 2, isActive = true)
    )
}
