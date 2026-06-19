package com.mttakao.resimemo.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mttakao.resimemo.data.db.entity.RecurringTemplateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecurringTemplateDao {

    @Query("SELECT * FROM recurring_templates ORDER BY title ASC, id ASC")
    fun observeAll(): Flow<List<RecurringTemplateEntity>>

    @Query("SELECT * FROM recurring_templates WHERE isActive = 1 ORDER BY title ASC, id ASC")
    fun observeActive(): Flow<List<RecurringTemplateEntity>>

    @Query("SELECT * FROM recurring_templates WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): RecurringTemplateEntity?

    @Query("SELECT * FROM recurring_templates ORDER BY id ASC")
    suspend fun getAllSync(): List<RecurringTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: RecurringTemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<RecurringTemplateEntity>)

    @Update
    suspend fun update(entity: RecurringTemplateEntity)
}
