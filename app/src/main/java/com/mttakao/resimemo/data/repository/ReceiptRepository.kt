package com.mttakao.resimemo.data.repository

import com.mttakao.resimemo.data.db.dao.ProductDao
import com.mttakao.resimemo.data.db.dao.ReceiptDao
import com.mttakao.resimemo.data.db.dao.StoreDao
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.CategorySummaryRow
import com.mttakao.resimemo.data.db.entity.DailySummaryRow
import com.mttakao.resimemo.data.db.entity.ProductEntity
import com.mttakao.resimemo.data.db.entity.ReceiptEntity
import com.mttakao.resimemo.data.db.entity.ReceiptExportRow
import com.mttakao.resimemo.data.db.entity.ReceiptItemBackfillRow
import com.mttakao.resimemo.data.db.entity.ReceiptItemExportRow
import com.mttakao.resimemo.data.db.entity.ReceiptListRowEntity
import com.mttakao.resimemo.data.db.entity.ReceiptItemEntity
import com.mttakao.resimemo.data.db.entity.ReceiptWithItems
import com.mttakao.resimemo.data.db.entity.StoreEntity
import com.mttakao.resimemo.data.db.entity.StoreSummaryRow
import com.mttakao.resimemo.domain.category.CategoryBackfill
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.util.TextNormalizer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class ReceiptRepository(
    private val receiptDao: ReceiptDao,
    private val storeDao: StoreDao,
    private val productDao: ProductDao
) {
    fun observeRecentReceipts(limit: Int = 5): Flow<List<ReceiptEntity>> =
        receiptDao.observeRecentReceipts(limit)

    fun observeReceiptsInRange(start: Long, end: Long): Flow<List<ReceiptEntity>> =
        receiptDao.observeReceiptsInRange(start, end)

    fun observeReceiptListInRange(start: Long, end: Long): Flow<List<ReceiptListRowEntity>> =
        receiptDao.observeReceiptListInRange(start, end)

    fun observeReceiptExportRows(start: Long, end: Long): Flow<List<ReceiptExportRow>> =
        receiptDao.observeReceiptExportRows(start, end)

    fun observeItemExportRows(start: Long, end: Long): Flow<List<ReceiptItemExportRow>> =
        receiptDao.observeItemExportRows(start, end)

    fun observeTotalInRange(start: Long, end: Long): Flow<Int> =
        receiptDao.observeTotalInRange(start, end)

    fun observeDailySummary(start: Long, end: Long): Flow<List<DailySummaryRow>> =
        receiptDao.observeDailySummary(start, end)

    fun observeCategorySummary(start: Long, end: Long): Flow<List<CategorySummaryRow>> =
        receiptDao.observeCategorySummary(start, end)

    suspend fun getCategorySummary(start: Long, end: Long): List<CategorySummaryRow> =
        observeCategorySummary(start, end).first()

    fun observeStoreSummary(start: Long, end: Long): Flow<List<StoreSummaryRow>> =
        receiptDao.observeStoreSummary(start, end)

    suspend fun saveManualEntry(
        storeName: String,
        purchasedAt: Long,
        totalAmount: Int,
        categoryId: Long?,
        note: String
    ): Long {
        val now = System.currentTimeMillis()
        val storeId = resolveStoreId(storeName, now)
        val receipt = ReceiptEntity(
            storeId = storeId,
            storeName = storeName.ifBlank { "未設定" },
            purchasedAt = purchasedAt,
            totalAmount = totalAmount,
            note = note,
            createdAt = now,
            updatedAt = now
        )
        val item = ReceiptItemEntity(
            receiptId = 0,
            categoryId = categoryId,
            nameRaw = storeName.ifBlank { "手入力" },
            amount = totalAmount,
            note = note
        )
        return receiptDao.insertReceiptWithItems(receipt, listOf(item))
    }

    suspend fun saveReceiptWithItems(
        storeName: String,
        purchasedAt: Long,
        totalAmount: Int,
        taxAmount: Int? = null,
        note: String,
        imagePath: String?,
        items: List<ReceiptItemEntity>
    ): Long {
        val now = System.currentTimeMillis()
        val storeId = resolveStoreId(storeName, now)
        val receipt = ReceiptEntity(
            storeId = storeId,
            storeName = storeName.ifBlank { "未設定" },
            purchasedAt = purchasedAt,
            totalAmount = totalAmount,
            taxAmount = taxAmount,
            imagePath = imagePath,
            note = note,
            createdAt = now,
            updatedAt = now
        )
        val enrichedItems = items.map { item ->
            val productId = item.productId ?: resolveProductId(item.nameRaw, item.categoryId, now)
            item.copy(productId = productId)
        }
        return receiptDao.insertReceiptWithItems(receipt, enrichedItems)
    }

    suspend fun getReceiptWithItems(id: Long): ReceiptWithItems? =
        receiptDao.getReceiptWithItems(id)

    suspend fun updateReceiptWithItems(
        receiptId: Long,
        storeName: String,
        purchasedAt: Long,
        totalAmount: Int,
        taxAmount: Int? = null,
        note: String,
        items: List<ReceiptItemEntity>
    ): Long {
        val existing = receiptDao.getReceiptWithItems(receiptId)
            ?: throw IllegalArgumentException("Receipt not found: $receiptId")
        val now = System.currentTimeMillis()
        val storeId = resolveStoreId(storeName, now)
        val updatedReceipt = existing.receipt.copy(
            storeId = storeId,
            storeName = storeName.ifBlank { "未設定" },
            purchasedAt = purchasedAt,
            totalAmount = totalAmount,
            taxAmount = taxAmount,
            note = note,
            updatedAt = now
        )
        val enrichedItems = items.map { item ->
            val productId = item.productId ?: resolveProductId(item.nameRaw, item.categoryId, now)
            item.copy(receiptId = receiptId, productId = productId)
        }
        receiptDao.updateReceiptWithItems(updatedReceipt, enrichedItems)
        return receiptId
    }

    suspend fun deleteReceipt(receiptId: Long) {
        receiptDao.deleteReceiptWithItems(receiptId)
    }

    suspend fun getReceiptExportRows(start: Long, end: Long): List<ReceiptExportRow> =
        receiptDao.getReceiptExportRows(start, end)

    suspend fun getItemExportRows(start: Long, end: Long): List<ReceiptItemExportRow> =
        receiptDao.getItemExportRows(start, end)

    suspend fun backfillMissingCategories(categories: List<CategoryEntity>): Int =
        backfillRows(receiptDao.getItemsMissingCategory(), categories)

    suspend fun reassignItemsCategory(oldCategoryId: Long, newCategoryId: Long) {
        receiptDao.reassignItemsCategory(oldCategoryId, newCategoryId)
    }

    suspend fun countItemsUsingCategory(categoryId: Long): Int =
        receiptDao.countItemsUsingCategory(categoryId)

    suspend fun backfillMissingCategoriesForReceipt(
        receiptId: Long,
        categories: List<CategoryEntity>
    ): Int = backfillRows(receiptDao.getItemsMissingCategoryForReceipt(receiptId), categories)

    private suspend fun backfillRows(
        rows: List<ReceiptItemBackfillRow>,
        categories: List<CategoryEntity>
    ): Int {
        if (rows.isEmpty()) return 0
        val index = CategoryIndex(categories)
        var updated = 0
        for (row in rows) {
            val categoryId = CategoryBackfill.inferCategoryId(
                itemName = row.itemName,
                storeName = row.storeName,
                index = index,
                amount = row.amount
            ) ?: continue
            updated += receiptDao.updateItemCategoryIfNull(row.itemId, categoryId)
        }
        return updated
    }

    private suspend fun resolveStoreId(storeName: String, now: Long): Long? {
        if (storeName.isBlank()) return null
        val normalized = TextNormalizer.normalize(storeName)
        val existing = storeDao.findByNormalizedName(normalized)
        if (existing != null) return existing.id
        return storeDao.insert(
            StoreEntity(
                name = storeName.trim(),
                normalizedName = normalized,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    private suspend fun resolveProductId(name: String, categoryId: Long?, now: Long): Long? {
        if (name.isBlank()) return null
        val normalized = TextNormalizer.normalize(name)
        val existing = productDao.findByNormalizedName(normalized)
        if (existing != null) return existing.id
        return productDao.insert(
            ProductEntity(
                displayName = name.trim(),
                normalizedName = normalized,
                defaultCategoryId = categoryId,
                createdAt = now,
                updatedAt = now
            )
        )
    }
}
