package com.mttakao.resimemo.domain.category

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryIndexAiPathTest {

    private val categories = listOf(
        CategoryEntity(id = 1, name = "食費", parentId = null, sortOrder = 0, isActive = true),
        CategoryEntity(id = 2, name = "食材", parentId = 1, sortOrder = 0, isActive = true),
        CategoryEntity(id = 3, name = "野菜", parentId = 2, sortOrder = 0, isActive = true),
        CategoryEntity(id = 4, name = "肉", parentId = 2, sortOrder = 1, isActive = true)
    )
    private val index = CategoryIndex(categories)

    @Test
    fun resolveCategoryIdFromPath_matchesFullPath() {
        assertEquals(3L, index.resolveCategoryIdFromPath("食費 > 食材 > 野菜"))
    }

    @Test
    fun resolveCategoryIdFromPath_returnsNullForUnknown() {
        assertNull(index.resolveCategoryIdFromPath("存在しない > パス"))
    }

    @Test
    fun allSelectablePathLabels_includesLeafPaths() {
        val paths = index.allSelectablePathLabels()
        assertTrue(paths.contains("食費 > 食材 > 野菜"))
        assertTrue(paths.contains("食費 > 食材 > 肉"))
    }
}
