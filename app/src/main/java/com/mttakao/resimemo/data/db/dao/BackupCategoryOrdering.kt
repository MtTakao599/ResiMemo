package com.mttakao.resimemo.data.db.dao

import com.mttakao.resimemo.data.db.entity.CategoryEntity

internal fun sortCategoriesForInsert(categories: List<CategoryEntity>): List<CategoryEntity> {
    val byId = categories.associateBy { it.id }
    return categories.sortedWith(
        compareBy<CategoryEntity> { category ->
            var depth = 0
            var current: CategoryEntity? = category
            while (current?.parentId != null) {
                depth += 1
                current = current.parentId?.let { byId[it] }
            }
            depth
        }.thenBy { it.sortOrder }.thenBy { it.id }
    )
}
