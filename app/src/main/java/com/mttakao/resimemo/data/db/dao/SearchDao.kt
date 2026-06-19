package com.mttakao.resimemo.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.db.entity.SearchExpenseItemRow

@Dao
interface SearchDao {

    @Query(
        """
        SELECT ri.id AS itemId,
               r.id AS receiptId,
               COALESCE(r.purchasedAt, r.createdAt) AS dateMillis,
               ri.nameRaw AS itemName,
               r.storeName AS storeName,
               ri.amount AS amount,
               ri.categoryId AS categoryId,
               ri.note AS itemNote,
               r.note AS receiptNote
        FROM receipt_items ri
        INNER JOIN receipts r ON r.id = ri.receiptId
        WHERE COALESCE(r.purchasedAt, r.createdAt) >= :start
          AND COALESCE(r.purchasedAt, r.createdAt) < :end
          AND (
            r.storeName LIKE :pattern ESCAPE '\'
            OR r.note LIKE :pattern ESCAPE '\'
            OR ri.nameRaw LIKE :pattern ESCAPE '\'
            OR IFNULL(ri.note, '') LIKE :pattern ESCAPE '\'
            OR CAST(ri.amount AS TEXT) LIKE :pattern ESCAPE '\'
            OR CAST(r.totalAmount AS TEXT) LIKE :pattern ESCAPE '\'
          )
        ORDER BY dateMillis DESC, ri.id DESC
        LIMIT :limit
        """
    )
    suspend fun searchExpenseItems(
        start: Long,
        end: Long,
        pattern: String,
        limit: Int
    ): List<SearchExpenseItemRow>

    @Query(
        """
        SELECT ri.id AS itemId,
               r.id AS receiptId,
               COALESCE(r.purchasedAt, r.createdAt) AS dateMillis,
               ri.nameRaw AS itemName,
               r.storeName AS storeName,
               ri.amount AS amount,
               ri.categoryId AS categoryId,
               ri.note AS itemNote,
               r.note AS receiptNote
        FROM receipt_items ri
        INNER JOIN receipts r ON r.id = ri.receiptId
        WHERE COALESCE(r.purchasedAt, r.createdAt) >= :start
          AND COALESCE(r.purchasedAt, r.createdAt) < :end
        ORDER BY dateMillis DESC, ri.id DESC
        LIMIT :limit
        """
    )
    suspend fun listExpenseItemsInRange(
        start: Long,
        end: Long,
        limit: Int
    ): List<SearchExpenseItemRow>

    @Query(
        """
        SELECT ri.id AS itemId,
               r.id AS receiptId,
               COALESCE(r.purchasedAt, r.createdAt) AS dateMillis,
               ri.nameRaw AS itemName,
               r.storeName AS storeName,
               ri.amount AS amount,
               ri.categoryId AS categoryId,
               ri.note AS itemNote,
               r.note AS receiptNote
        FROM receipt_items ri
        INNER JOIN receipts r ON r.id = ri.receiptId
        ORDER BY dateMillis DESC, ri.id DESC
        LIMIT :limit
        """
    )
    suspend fun listRecentExpenseItems(limit: Int): List<SearchExpenseItemRow>

    @Query(
        """
        SELECT * FROM incomes
        WHERE receivedAt >= :start AND receivedAt < :end
          AND (
            title LIKE :pattern ESCAPE '\'
            OR IFNULL(memo, '') LIKE :pattern ESCAPE '\'
            OR CAST(amount AS TEXT) LIKE :pattern ESCAPE '\'
          )
        ORDER BY receivedAt DESC, id DESC
        LIMIT :limit
        """
    )
    suspend fun searchIncomes(
        start: Long,
        end: Long,
        pattern: String,
        limit: Int
    ): List<IncomeEntity>

    @Query(
        """
        SELECT * FROM incomes
        WHERE receivedAt >= :start AND receivedAt < :end
        ORDER BY receivedAt DESC, id DESC
        LIMIT :limit
        """
    )
    suspend fun listIncomesInRange(
        start: Long,
        end: Long,
        limit: Int
    ): List<IncomeEntity>

    @Query(
        """
        SELECT * FROM incomes
        ORDER BY receivedAt DESC, id DESC
        LIMIT :limit
        """
    )
    suspend fun listRecentIncomes(limit: Int): List<IncomeEntity>
}
