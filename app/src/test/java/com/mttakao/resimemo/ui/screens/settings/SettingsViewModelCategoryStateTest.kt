package com.mttakao.resimemo.ui.screens.settings

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.domain.category.CategoryManagementLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsViewModelCategoryStateTest {

    private val categories = listOf(
        CategoryEntity(id = 1, name = "食費", parentId = null, sortOrder = 0, isActive = true),
        CategoryEntity(id = 2, name = "食材", parentId = 1, sortOrder = 0, isActive = true),
        CategoryEntity(id = 3, name = "野菜", parentId = 2, sortOrder = 0, isActive = true)
    )

    @Test
    fun rebuildCategoryState_middleOptionsUseFullPath() {
        val state = SettingsViewModel.rebuildCategoryState(
            SettingsUiState(selectedMajorId = 1L, categoryTab = CategoryManagementLevel.MINOR),
            categories
        )

        assertEquals("食費 > 食材", state.middleOptions.single().label)
    }

    @Test
    fun rebuildCategoryState_filtersItemsByTab() {
        val majorState = SettingsViewModel.rebuildCategoryState(
            SettingsUiState(categoryTab = CategoryManagementLevel.MAJOR),
            categories
        )
        val minorState = SettingsViewModel.rebuildCategoryState(
            SettingsUiState(categoryTab = CategoryManagementLevel.MINOR),
            categories
        )

        assertTrue(majorState.filteredCategoryItems.all { it.level == CategoryManagementLevel.MAJOR })
        assertEquals("食費 > 食材 > 野菜", minorState.filteredCategoryItems.single().fullPath)
    }
}
