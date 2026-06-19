package com.mttakao.resimemo.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mttakao.resimemo.data.db.entity.RecurringOccurrenceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecurringOccurrenceDao {

    @Query("SELECT * FROM recurring_occurrences WHERE targetYearMonth = :yearMonth")
    fun observeForMonth(yearMonth: String): Flow<List<RecurringOccurrenceEntity>>

    @Query("SELECT * FROM recurring_occurrences WHERE targetYearMonth = :yearMonth")
    suspend fun getForMonth(yearMonth: String): List<RecurringOccurrenceEntity>

    @Query(
        "SELECT EXISTS(SELECT 1 FROM recurring_occurrences WHERE templateId = :templateId AND targetYearMonth = :yearMonth)"
    )
    suspend fun exists(templateId: Long, yearMonth: String): Boolean

    @Query("SELECT * FROM recurring_occurrences ORDER BY id ASC")
    suspend fun getAllSync(): List<RecurringOccurrenceEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: RecurringOccurrenceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<RecurringOccurrenceEntity>)

    @Query("DELETE FROM recurring_occurrences")
    suspend fun deleteAll()

    @Query("DELETE FROM recurring_occurrences WHERE generatedIncomeId = :incomeId")
    suspend fun deleteByGeneratedIncomeId(incomeId: Long)
}
