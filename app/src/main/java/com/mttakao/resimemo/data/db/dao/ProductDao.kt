package com.mttakao.resimemo.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mttakao.resimemo.data.db.entity.ProductEntity
import com.mttakao.resimemo.data.db.entity.ProductPriceSummaryRow
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(product: ProductEntity): Long

    @Update
    suspend fun update(product: ProductEntity)

    @Query("SELECT * FROM products WHERE normalizedName = :normalizedName LIMIT 1")
    suspend fun findByNormalizedName(normalizedName: String): ProductEntity?

    @Query(
        """
        SELECT p.id AS productId,
               COALESCE(p.displayName, ri.nameRaw) AS productName,
               MIN(ri.amount) AS minPrice,
               MAX(ri.amount) AS maxPrice,
               AVG(ri.amount) AS avgPrice,
               (
                   SELECT ri2.amount FROM receipt_items ri2
                   INNER JOIN receipts r2 ON r2.id = ri2.receiptId
                   WHERE (ri2.productId = p.id OR (ri2.productId IS NULL AND ri2.nameRaw = p.displayName))
                   ORDER BY r2.purchasedAt DESC LIMIT 1
               ) AS lastPrice,
               (
                   SELECT r3.purchasedAt FROM receipt_items ri3
                   INNER JOIN receipts r3 ON r3.id = ri3.receiptId
                   WHERE (ri3.productId = p.id OR (ri3.productId IS NULL AND ri3.nameRaw = p.displayName))
                   ORDER BY r3.purchasedAt DESC LIMIT 1
               ) AS lastPurchasedAt
        FROM products p
        LEFT JOIN receipt_items ri ON ri.productId = p.id
        GROUP BY p.id, p.displayName
        ORDER BY p.displayName ASC
        """
    )
    fun observeProductPriceSummaries(): Flow<List<ProductPriceSummaryRow>>

    @Query(
        """
        SELECT NULL AS productId,
               ri.nameRaw AS productName,
               MIN(ri.amount) AS minPrice,
               MAX(ri.amount) AS maxPrice,
               AVG(ri.amount) AS avgPrice,
               (
                   SELECT ri2.amount FROM receipt_items ri2
                   INNER JOIN receipts r2 ON r2.id = ri2.receiptId
                   WHERE ri2.productId IS NULL AND ri2.nameRaw = ri.nameRaw
                   ORDER BY r2.purchasedAt DESC LIMIT 1
               ) AS lastPrice,
               (
                   SELECT r3.purchasedAt FROM receipt_items ri3
                   INNER JOIN receipts r3 ON r3.id = ri3.receiptId
                   WHERE ri3.productId IS NULL AND ri3.nameRaw = ri.nameRaw
                   ORDER BY r3.purchasedAt DESC LIMIT 1
               ) AS lastPurchasedAt
        FROM receipt_items ri
        WHERE ri.productId IS NULL AND ri.nameRaw != ''
        GROUP BY ri.nameRaw
        ORDER BY productName ASC
        """
    )
    fun observeUnlinkedProductSummaries(): Flow<List<ProductPriceSummaryRow>>
}
