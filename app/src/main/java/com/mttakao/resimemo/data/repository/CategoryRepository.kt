package com.mttakao.resimemo.data.repository

import com.mttakao.resimemo.data.db.dao.CategoryDao
import com.mttakao.resimemo.data.db.CategorySeeder
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.domain.category.AddCategoryResult
import com.mttakao.resimemo.domain.category.CategoryManagement
import com.mttakao.resimemo.domain.category.CategoryManagementLevel
import kotlinx.coroutines.flow.Flow

class CategoryRepository(
    private val categoryDao: CategoryDao,
    private val receiptRepository: ReceiptRepository
) {
    fun observeActiveCategories(): Flow<List<CategoryEntity>> =
        categoryDao.observeActiveCategories()

    fun observeAllCategories(): Flow<List<CategoryEntity>> =
        categoryDao.observeAllCategories()

    suspend fun ensureInitialCategories() {
        CategorySeeder.ensureSeeded(categoryDao)
        dedupeExactSiblingDuplicates()
    }

    suspend fun getAllActiveCategories(): List<CategoryEntity> =
        categoryDao.getAllActiveSync()

    suspend fun getAllCategories(): List<CategoryEntity> =
        categoryDao.getAllSync()

    suspend fun backfillMissingItemCategories(): Int {
        val categories = getAllActiveCategories()
        return receiptRepository.backfillMissingCategories(categories)
    }

    suspend fun addCategory(
        name: String,
        level: CategoryManagementLevel,
        majorId: Long?,
        middleId: Long?
    ): AddCategoryResult {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return AddCategoryResult.EmptyName
        if (!CategoryManagement.validateParentForLevel(level, majorId, middleId)) {
            return AddCategoryResult.MissingParent
        }
        val parentId = CategoryManagement.parentIdForLevel(level, majorId, middleId)
        if (categoryDao.findByNameAndParent(trimmed, parentId) != null) {
            return AddCategoryResult.Duplicate
        }
        val siblings = categoryDao.getAllSync().filter { it.parentId == parentId }
        val sortOrder = siblings.maxOfOrNull { it.sortOrder }?.plus(1) ?: 0
        categoryDao.insert(
            CategoryEntity(
                name = trimmed,
                parentId = parentId,
                sortOrder = sortOrder,
                isActive = true
            )
        )
        return AddCategoryResult.Success
    }

    /** @deprecated 大項目専用の旧API。新規コードは [addCategory] を使用 */
    suspend fun addCategory(name: String, sortOrder: Int) {
        categoryDao.insert(
            CategoryEntity(
                name = name.trim(),
                parentId = null,
                sortOrder = sortOrder,
                isActive = true
            )
        )
    }

    suspend fun renameCategory(categoryId: Long, newName: String): AddCategoryResult {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return AddCategoryResult.EmptyName
        val category = categoryDao.getById(categoryId) ?: return AddCategoryResult.EmptyName
        val existing = categoryDao.findByNameAndParent(trimmed, category.parentId)
        if (existing != null && existing.id != categoryId) {
            return AddCategoryResult.Duplicate
        }
        categoryDao.update(category.copy(name = trimmed))
        return AddCategoryResult.Success
    }

    suspend fun updateCategory(category: CategoryEntity) {
        categoryDao.update(category)
    }

    suspend fun toggleActive(category: CategoryEntity, active: Boolean) {
        categoryDao.update(category.copy(isActive = active))
    }

    internal suspend fun dedupeExactSiblingDuplicates() {
        val all = categoryDao.getAllSync()
        all.groupBy { it.parentId to it.name }
            .filter { it.value.size > 1 }
            .forEach { (_, duplicates) ->
                val keep = duplicates.minBy { it.id }
                duplicates.filter { it.id != keep.id }.forEach { duplicate ->
                    receiptRepository.reassignItemsCategory(duplicate.id, keep.id)
                    categoryDao.deleteById(duplicate.id)
                }
            }
    }
}
