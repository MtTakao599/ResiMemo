package com.mttakao.resimemo.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mttakao.resimemo.data.db.entity.IncomeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface IncomeDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(income: IncomeEntity): Long

    @Update
    suspend fun update(income: IncomeEntity)

    @Query("SELECT * FROM incomes WHERE id = :id")
    suspend fun getById(id: Long): IncomeEntity?

    @Query("DELETE FROM incomes WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query(
        """
        SELECT * FROM incomes
        WHERE receivedAt >= :start AND receivedAt < :end
        ORDER BY receivedAt DESC, id DESC
        """
    )
    fun observeInRange(start: Long, end: Long): Flow<List<IncomeEntity>>

    @Query(
        """
        SELECT * FROM incomes
        WHERE receivedAt >= :start AND receivedAt < :end
        ORDER BY receivedAt DESC, id DESC
        """
    )
    suspend fun getInRange(start: Long, end: Long): List<IncomeEntity>

    @Query(
        """
        SELECT COALESCE(SUM(amount), 0) FROM incomes
        WHERE receivedAt >= :start AND receivedAt < :end
        """
    )
    suspend fun sumInRange(start: Long, end: Long): Int

    @Query(
        """
        SELECT COALESCE(SUM(amount), 0) FROM incomes
        WHERE receivedAt >= :start AND receivedAt < :end
        """
    )
    fun observeTotalInRange(start: Long, end: Long): Flow<Int>
}
