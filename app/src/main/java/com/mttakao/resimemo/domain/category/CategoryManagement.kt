package com.mttakao.resimemo.domain.category

import com.mttakao.resimemo.data.db.entity.CategoryEntity

enum class CategoryManagementLevel(val label: String, val addButtonLabel: String) {
    MAJOR(label = "大項目", addButtonLabel = "大項目を追加"),
    MIDDLE(label = "中項目", addButtonLabel = "中項目を追加"),
    MINOR(label = "小項目", addButtonLabel = "小項目を追加")
}

data class CategoryDisplayItem(
    val category: CategoryEntity,
    val fullPath: String,
    val level: CategoryManagementLevel
)

sealed class AddCategoryResult {
    data object Success : AddCategoryResult()
    data object EmptyName : AddCategoryResult()
    data object Duplicate : AddCategoryResult()
    data object MissingParent : AddCategoryResult()
}

object CategoryManagement {

    fun levelOf(category: CategoryEntity, categories: List<CategoryEntity>): CategoryManagementLevel {
        val depth = depthOf(category, categories.associateBy { it.id })
        return when (depth) {
            0 -> CategoryManagementLevel.MAJOR
            1 -> CategoryManagementLevel.MIDDLE
            else -> CategoryManagementLevel.MINOR
        }
    }

    fun depthOf(category: CategoryEntity, byId: Map<Long, CategoryEntity>): Int {
        var depth = 0
        var current: CategoryEntity? = category
        while (current?.parentId != null) {
            depth += 1
            current = current.parentId?.let { byId[it] }
        }
        return depth
    }

    fun buildDisplayItems(
        categories: List<CategoryEntity>,
        level: CategoryManagementLevel,
        filterMajorId: Long? = null,
        filterMiddleId: Long? = null
    ): List<CategoryDisplayItem> {
        val index = CategoryIndex(categories)
        val filtered = when (level) {
            CategoryManagementLevel.MAJOR ->
                categories.filter { levelOf(it, categories) == CategoryManagementLevel.MAJOR }
            CategoryManagementLevel.MIDDLE -> {
                if (filterMajorId == null) {
                    emptyList()
                } else {
                    categories.filter {
                        levelOf(it, categories) == CategoryManagementLevel.MIDDLE &&
                            it.parentId == filterMajorId
                    }
                }
            }
            CategoryManagementLevel.MINOR -> {
                if (filterMiddleId == null) {
                    emptyList()
                } else {
                    categories.filter {
                        levelOf(it, categories) == CategoryManagementLevel.MINOR &&
                            it.parentId == filterMiddleId
                    }
                }
            }
        }
        val sorted = when (level) {
            CategoryManagementLevel.MAJOR -> CategoryDisplayOrder.sortMajors(filtered)
            else -> CategoryDisplayOrder.sortChildren(filtered)
        }
        return sorted.map { category ->
            CategoryDisplayItem(
                category = category,
                fullPath = index.pathLabel(category.id),
                level = level
            )
        }
    }

    fun majorCategories(categories: List<CategoryEntity>): List<CategoryEntity> =
        CategoryDisplayOrder.sortMajors(categories.filter { it.parentId == null })

    fun middleCategories(categories: List<CategoryEntity>, majorId: Long?): List<CategoryEntity> {
        if (majorId == null) return emptyList()
        return CategoryDisplayOrder.sortChildren(categories.filter { it.parentId == majorId })
    }

    fun validateParentForLevel(
        level: CategoryManagementLevel,
        majorId: Long?,
        middleId: Long?
    ): Boolean = when (level) {
        CategoryManagementLevel.MAJOR -> true
        CategoryManagementLevel.MIDDLE -> majorId != null
        CategoryManagementLevel.MINOR -> majorId != null && middleId != null
    }

    fun parentIdForLevel(
        level: CategoryManagementLevel,
        majorId: Long?,
        middleId: Long?
    ): Long? = when (level) {
        CategoryManagementLevel.MAJOR -> null
        CategoryManagementLevel.MIDDLE -> majorId
        CategoryManagementLevel.MINOR -> middleId
    }
}
