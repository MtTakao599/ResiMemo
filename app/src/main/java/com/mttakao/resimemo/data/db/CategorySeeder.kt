package com.mttakao.resimemo.data.db

import com.mttakao.resimemo.data.db.dao.CategoryDao
import com.mttakao.resimemo.data.db.entity.CategoryEntity

object CategorySeeder {

    /**
     * 初回は [InitialCategories.tree] を挿入。
     * 既存 DB では不足している標準カテゴリのみ name + parentId でマージ（既存 ID は保持）。
     */
    suspend fun ensureSeeded(categoryDao: CategoryDao) {
        if (categoryDao.count() == 0) {
            insertTree(categoryDao, InitialCategories.tree, parentId = null)
            return
        }
        mergeTree(categoryDao, InitialCategories.tree, parentId = null)
    }

    internal suspend fun insertTree(
        categoryDao: CategoryDao,
        seeds: List<CategorySeed>,
        parentId: Long?
    ) {
        seeds.forEachIndexed { index, seed ->
            val id = categoryDao.insert(
                CategoryEntity(
                    name = seed.name,
                    parentId = parentId,
                    sortOrder = index,
                    isActive = true
                )
            )
            if (seed.children.isNotEmpty()) {
                insertTree(categoryDao, seed.children, id)
            }
        }
    }

    private suspend fun mergeTree(
        categoryDao: CategoryDao,
        seeds: List<CategorySeed>,
        parentId: Long?
    ) {
        seeds.forEachIndexed { index, seed ->
            val existingId = categoryDao.findByNameAndParent(seed.name, parentId)?.id
            val id = existingId ?: categoryDao.insert(
                CategoryEntity(
                    name = seed.name,
                    parentId = parentId,
                    sortOrder = index,
                    isActive = true
                )
            )
            if (seed.children.isNotEmpty()) {
                mergeTree(categoryDao, seed.children, id)
            }
        }
    }
}
