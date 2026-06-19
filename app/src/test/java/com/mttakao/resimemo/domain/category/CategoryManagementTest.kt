package com.mttakao.resimemo.domain.category

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryManagementTest {

    private val categories = listOf(
        CategoryEntity(id = 1, name = "食費", parentId = null, sortOrder = 0, isActive = true),
        CategoryEntity(id = 2, name = "食材", parentId = 1, sortOrder = 0, isActive = true),
        CategoryEntity(id = 3, name = "野菜", parentId = 2, sortOrder = 0, isActive = true),
        CategoryEntity(id = 4, name = "日用品", parentId = null, sortOrder = 1, isActive = true),
        CategoryEntity(id = 5, name = "その他", parentId = 1, sortOrder = 1, isActive = true),
        CategoryEntity(id = 6, name = "その他", parentId = 4, sortOrder = 0, isActive = true),
        CategoryEntity(id = 7, name = "調整", parentId = null, sortOrder = 2, isActive = true),
        CategoryEntity(id = 8, name = "値引・割引", parentId = 7, sortOrder = 0, isActive = true),
        CategoryEntity(id = 9, name = "値引・割引", parentId = 8, sortOrder = 0, isActive = true)
    )

    @Test
    fun buildDisplayItems_majorShowsNameOnly() {
        val items = CategoryManagement.buildDisplayItems(categories, CategoryManagementLevel.MAJOR)

        assertTrue(items.any { it.fullPath == "食費" && it.level == CategoryManagementLevel.MAJOR })
        assertTrue(items.any { it.fullPath == "調整" })
        assertFalse(items.any { it.fullPath.contains(">") })
    }

    @Test
    fun buildDisplayItems_middleShowsFullPathForSelectedMajor() {
        val items = CategoryManagement.buildDisplayItems(
            categories,
            CategoryManagementLevel.MIDDLE,
            filterMajorId = 1L
        )

        assertTrue(items.any { it.fullPath == "食費 > 食材" })
        assertTrue(items.any { it.fullPath == "食費 > その他" })
        assertFalse(items.any { it.fullPath.startsWith("日用品") })
        assertFalse(items.any { it.fullPath.startsWith("調整") })
    }

    @Test
    fun buildDisplayItems_minorShowsFullPathForSelectedMiddle() {
        val items = CategoryManagement.buildDisplayItems(
            categories,
            CategoryManagementLevel.MINOR,
            filterMiddleId = 2L
        )

        assertTrue(items.any { it.fullPath == "食費 > 食材 > 野菜" })
        assertFalse(items.any { it.fullPath.startsWith("調整") })
    }

    @Test
    fun buildDisplayItems_middleRequiresMajorFilter() {
        val items = CategoryManagement.buildDisplayItems(categories, CategoryManagementLevel.MIDDLE)

        assertTrue(items.isEmpty())
    }

    @Test
    fun majorCategories_returnsRootOnly() {
        val majors = CategoryManagement.majorCategories(categories)

        assertEquals(listOf("食費", "日用品", "調整"), majors.map { it.name })
    }

    @Test
    fun middleCategories_filtersBySelectedMajor() {
        val middle = CategoryManagement.middleCategories(categories, majorId = 1)

        assertEquals(listOf("食材", "その他"), middle.map { it.name })
    }

    @Test
    fun validateParentForLevel_requiresParentsForMiddleAndMinor() {
        assertTrue(CategoryManagement.validateParentForLevel(CategoryManagementLevel.MAJOR, null, null))
        assertFalse(CategoryManagement.validateParentForLevel(CategoryManagementLevel.MIDDLE, null, null))
        assertTrue(CategoryManagement.validateParentForLevel(CategoryManagementLevel.MIDDLE, 1L, null))
        assertFalse(CategoryManagement.validateParentForLevel(CategoryManagementLevel.MINOR, 1L, null))
        assertTrue(CategoryManagement.validateParentForLevel(CategoryManagementLevel.MINOR, 1L, 2L))
    }

    @Test
    fun pathLabel_distinguishesSameNameUnderDifferentParents() {
        val index = CategoryIndex(categories)

        assertEquals("食費 > その他", index.pathLabel(5))
        assertEquals("日用品 > その他", index.pathLabel(6))
    }

    @Test
    fun pathLabel_returnsUnsetLabelForNull() {
        val index = CategoryIndex(categories)

        assertEquals("カテゴリ未設定", index.pathLabel(null))
    }

    @Test
    fun buildDisplayItems_includesIncomeFullPaths() {
        val withIncome = categories + listOf(
            CategoryEntity(id = 100, name = "収入", parentId = null, sortOrder = 4, isActive = true),
            CategoryEntity(id = 1001, name = "給与", parentId = 100, sortOrder = 0, isActive = true),
            CategoryEntity(id = 1002, name = "給与", parentId = 1001, sortOrder = 0, isActive = true)
        )
        val middleItems = CategoryManagement.buildDisplayItems(
            withIncome,
            CategoryManagementLevel.MIDDLE,
            filterMajorId = 100L
        )
        val minorItems = CategoryManagement.buildDisplayItems(
            withIncome,
            CategoryManagementLevel.MINOR,
            filterMiddleId = 1001L
        )

        assertTrue(middleItems.any { it.fullPath == "収入 > 給与" })
        assertTrue(minorItems.any { it.fullPath == "収入 > 給与 > 給与" })
    }

    @Test
    fun expensePicker_excludesIncomeCategories() {
        val withIncome = categories + listOf(
            CategoryEntity(id = 100, name = "収入", parentId = null, sortOrder = 4, isActive = true),
            CategoryEntity(id = 1001, name = "給与", parentId = 100, sortOrder = 0, isActive = true),
            CategoryEntity(id = 1002, name = "給与", parentId = 1001, sortOrder = 0, isActive = true)
        )
        val index = CategoryIndex(withIncome)
        val expensePaths = index.categoriesForExpensePicker(withIncome)
            .map { index.pathLabel(it.id) }

        assertTrue(expensePaths.none { it.startsWith("収入 >") })
        assertTrue(expensePaths.contains("食費 > 食材 > 野菜"))
    }
}
