package com.mttakao.resimemo.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.mttakao.resimemo.data.db.entity.CategorySummaryRow
import com.mttakao.resimemo.data.db.entity.DailySummaryRow
import com.mttakao.resimemo.data.db.entity.ReceiptEntity
import com.mttakao.resimemo.data.db.entity.ReceiptItemEntity
import com.mttakao.resimemo.data.db.entity.ReceiptExportRow
import com.mttakao.resimemo.data.db.entity.ReceiptItemBackfillRow
import com.mttakao.resimemo.data.db.entity.ReceiptItemExportRow
import com.mttakao.resimemo.data.db.entity.ReceiptListRowEntity
import com.mttakao.resimemo.data.db.entity.ReceiptWithItems
import com.mttakao.resimemo.data.db.entity.StoreSummaryRow
import kotlinx.coroutines.flow.Flow

@Dao
interface ReceiptDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReceipt(receipt: ReceiptEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<ReceiptItemEntity>)

    @Update
    suspend fun updateReceipt(receipt: ReceiptEntity)

    @Query("DELETE FROM receipt_items WHERE receiptId = :receiptId")
    suspend fun deleteItemsForReceipt(receiptId: Long)

    @Query("DELETE FROM receipts WHERE id = :receiptId")
    suspend fun deleteReceipt(receiptId: Long)

    @Transaction
    suspend fun deleteReceiptWithItems(receiptId: Long) {
        deleteItemsForReceipt(receiptId)
        deleteReceipt(receiptId)
    }

    @Transaction
    suspend fun updateReceiptWithItems(receipt: ReceiptEntity, items: List<ReceiptItemEntity>) {
        updateReceipt(receipt)
        deleteItemsForReceipt(receipt.id)
        if (items.isNotEmpty()) {
            insertItems(items.map { it.copy(receiptId = receipt.id) })
        }
    }

    @Transaction
    suspend fun insertReceiptWithItems(receipt: ReceiptEntity, items: List<ReceiptItemEntity>): Long {
        val receiptId = insertReceipt(receipt)
        if (items.isNotEmpty()) {
            insertItems(items.map { it.copy(receiptId = receiptId) })
        }
        return receiptId
    }

    @Transaction
    @Query(
        """
        SELECT * FROM receipts
        ORDER BY COALESCE(purchasedAt, createdAt) DESC, id DESC
        """
    )
    fun observeAllReceipts(): Flow<List<ReceiptEntity>>

    @Transaction
    @Query(
        """
        SELECT * FROM receipts
        ORDER BY COALESCE(purchasedAt, createdAt) DESC, id DESC
        LIMIT :limit
        """
    )
    fun observeRecentReceipts(limit: Int): Flow<List<ReceiptEntity>>

    @Transaction
    @Query(
        """
        SELECT * FROM receipts
        WHERE COALESCE(purchasedAt, createdAt) >= :start
          AND COALESCE(purchasedAt, createdAt) < :end
        ORDER BY COALESCE(purchasedAt, createdAt) DESC, id DESC
        """
    )
    fun observeReceiptsInRange(start: Long, end: Long): Flow<List<ReceiptEntity>>

    @Query(
        """
        SELECT r.id AS id,
               r.storeName AS storeName,
               r.purchasedAt AS purchasedAt,
               r.createdAt AS createdAt,
               r.totalAmount AS totalAmount,
               r.note AS note,
               (
                   SELECT c.name FROM receipt_items ri
                   LEFT JOIN categories c ON c.id = ri.categoryId
                   WHERE ri.receiptId = r.id
                   ORDER BY ri.id ASC LIMIT 1
               ) AS categoryName,
               (SELECT COUNT(*) FROM receipt_items WHERE receiptId = r.id) AS itemCount
        FROM receipts r
        WHERE COALESCE(r.purchasedAt, r.createdAt) >= :start
          AND COALESCE(r.purchasedAt, r.createdAt) < :end
        ORDER BY COALESCE(r.purchasedAt, r.createdAt) DESC, r.id DESC
        """
    )
    fun observeReceiptListInRange(start: Long, end: Long): Flow<List<ReceiptListRowEntity>>

    @Transaction
    @Query("SELECT * FROM receipts WHERE id = :id")
    suspend fun getReceiptWithItems(id: Long): ReceiptWithItems?

    @Query(
        """
        SELECT COALESCE(SUM(totalAmount), 0) FROM receipts
        WHERE COALESCE(purchasedAt, createdAt) >= :start
          AND COALESCE(purchasedAt, createdAt) < :end
        """
    )
    fun observeTotalInRange(start: Long, end: Long): Flow<Int>

    @Query(
        """
        SELECT (COALESCE(purchasedAt, createdAt) / 86400000) * 86400000 AS dayStart,
               SUM(totalAmount) AS totalAmount,
               COUNT(*) AS receiptCount
        FROM receipts
        WHERE COALESCE(purchasedAt, createdAt) >= :start
          AND COALESCE(purchasedAt, createdAt) < :end
        GROUP BY dayStart
        ORDER BY dayStart DESC
        """
    )
    fun observeDailySummary(start: Long, end: Long): Flow<List<DailySummaryRow>>

    @Query(
        """
        SELECT ri.categoryId AS categoryId,
               COALESCE(c.name, '未分類') AS categoryName,
               SUM(ri.amount) AS totalAmount
        FROM receipt_items ri
        INNER JOIN receipts r ON r.id = ri.receiptId
        LEFT JOIN categories c ON c.id = ri.categoryId
        WHERE COALESCE(r.purchasedAt, r.createdAt) >= :start
          AND COALESCE(r.purchasedAt, r.createdAt) < :end
        GROUP BY ri.categoryId, c.name
        ORDER BY totalAmount DESC
        """
    )
    fun observeCategorySummary(start: Long, end: Long): Flow<List<CategorySummaryRow>>

    @Query(
        """
        SELECT r.storeName AS storeName,
               SUM(r.totalAmount) AS totalAmount,
               COUNT(*) AS receiptCount
        FROM receipts r
        WHERE COALESCE(r.purchasedAt, r.createdAt) >= :start
          AND COALESCE(r.purchasedAt, r.createdAt) < :end
        GROUP BY r.storeName
        ORDER BY totalAmount DESC
        """
    )
    fun observeStoreSummary(start: Long, end: Long): Flow<List<StoreSummaryRow>>

    @Query("SELECT * FROM receipt_items WHERE receiptId = :receiptId")
    suspend fun getItemsForReceipt(receiptId: Long): List<ReceiptItemEntity>

    @Query(
        """
        SELECT r.id AS id,
               r.storeName AS storeName,
               r.purchasedAt AS purchasedAt,
               r.createdAt AS createdAt,
               r.totalAmount AS totalAmount,
               r.taxAmount AS taxAmount,
               (SELECT COUNT(*) FROM receipt_items WHERE receiptId = r.id) AS itemCount
        FROM receipts r
        WHERE COALESCE(r.purchasedAt, r.createdAt) >= :start
          AND COALESCE(r.purchasedAt, r.createdAt) < :end
        ORDER BY COALESCE(r.purchasedAt, r.createdAt) ASC, r.id ASC
        """
    )
    suspend fun getReceiptExportRows(start: Long, end: Long): List<ReceiptExportRow>

    @Query(
        """
        SELECT r.purchasedAt AS purchasedAt,
               r.createdAt AS createdAt,
               r.storeName AS storeName,
               ri.nameRaw AS itemName,
               ri.amount AS amount,
               ri.categoryId AS categoryId,
               r.id AS receiptId,
               ri.id AS itemId,
               IFNULL(ri.note, '') AS itemNote,
               IFNULL(r.note, '') AS receiptNote
        FROM receipt_items ri
        INNER JOIN receipts r ON r.id = ri.receiptId
        WHERE COALESCE(r.purchasedAt, r.createdAt) >= :start
          AND COALESCE(r.purchasedAt, r.createdAt) < :end
        ORDER BY COALESCE(r.purchasedAt, r.createdAt) ASC, r.id ASC, ri.id ASC
        """
    )
    suspend fun getItemExportRows(start: Long, end: Long): List<ReceiptItemExportRow>

    @Query(
        """
        SELECT r.purchasedAt AS purchasedAt,
               r.createdAt AS createdAt,
               r.storeName AS storeName,
               ri.nameRaw AS itemName,
               ri.amount AS amount,
               ri.categoryId AS categoryId,
               r.id AS receiptId,
               ri.id AS itemId,
               IFNULL(ri.note, '') AS itemNote,
               IFNULL(r.note, '') AS receiptNote
        FROM receipt_items ri
        INNER JOIN receipts r ON r.id = ri.receiptId
        WHERE COALESCE(r.purchasedAt, r.createdAt) >= :start
          AND COALESCE(r.purchasedAt, r.createdAt) < :end
        ORDER BY COALESCE(r.purchasedAt, r.createdAt) ASC, r.id ASC, ri.id ASC
        """
    )
    fun observeItemExportRows(start: Long, end: Long): Flow<List<ReceiptItemExportRow>>

    @Query(
        """
        SELECT r.id AS id,
               r.storeName AS storeName,
               r.purchasedAt AS purchasedAt,
               r.createdAt AS createdAt,
               r.totalAmount AS totalAmount,
               r.taxAmount AS taxAmount,
               (SELECT COUNT(*) FROM receipt_items WHERE receiptId = r.id) AS itemCount
        FROM receipts r
        WHERE COALESCE(r.purchasedAt, r.createdAt) >= :start
          AND COALESCE(r.purchasedAt, r.createdAt) < :end
        ORDER BY COALESCE(r.purchasedAt, r.createdAt) ASC, r.id ASC
        """
    )
    fun observeReceiptExportRows(start: Long, end: Long): Flow<List<ReceiptExportRow>>

    @Query(
        """
        SELECT ri.id AS itemId,
               ri.nameRaw AS itemName,
               r.storeName AS storeName,
               ri.amount AS amount
        FROM receipt_items ri
        INNER JOIN receipts r ON r.id = ri.receiptId
        WHERE ri.categoryId IS NULL
        """
    )
    suspend fun getItemsMissingCategory(): List<ReceiptItemBackfillRow>

    @Query(
        """
        SELECT ri.id AS itemId,
               ri.nameRaw AS itemName,
               r.storeName AS storeName,
               ri.amount AS amount
        FROM receipt_items ri
        INNER JOIN receipts r ON r.id = ri.receiptId
        WHERE ri.receiptId = :receiptId AND ri.categoryId IS NULL
        """
    )
    suspend fun getItemsMissingCategoryForReceipt(receiptId: Long): List<ReceiptItemBackfillRow>

    @Query(
        """
        UPDATE receipt_items
        SET categoryId = :categoryId
        WHERE id = :itemId AND categoryId IS NULL
        """
    )
    suspend fun updateItemCategoryIfNull(itemId: Long, categoryId: Long): Int

    @Query("SELECT COUNT(*) FROM receipt_items WHERE categoryId = :categoryId")
    suspend fun countItemsUsingCategory(categoryId: Long): Int

    @Query(
        """
        UPDATE receipt_items
        SET categoryId = :newCategoryId
        WHERE categoryId = :oldCategoryId
        """
    )
    suspend fun reassignItemsCategory(oldCategoryId: Long, newCategoryId: Long)
}
