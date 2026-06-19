package com.mttakao.resimemo.data.repository

import com.mttakao.resimemo.data.db.dao.IncomeDao
import com.mttakao.resimemo.data.db.dao.RecurringOccurrenceDao
import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.util.DateUtils
import kotlinx.coroutines.flow.Flow

class IncomeRepository(
    private val incomeDao: IncomeDao,
    private val recurringOccurrenceDao: RecurringOccurrenceDao? = null
) {
    fun observeInRange(start: Long, end: Long): Flow<List<IncomeEntity>> =
        incomeDao.observeInRange(start, end)

    fun observeTotalInRange(start: Long, end: Long): Flow<Int> =
        incomeDao.observeTotalInRange(start, end)

    suspend fun getInRange(start: Long, end: Long): List<IncomeEntity> =
        incomeDao.getInRange(start, end)

    suspend fun getIncomeById(id: Long): IncomeEntity? = incomeDao.getById(id)

    suspend fun saveIncome(
        title: String,
        amount: Int,
        receivedAt: Long,
        categoryId: Long?,
        memo: String
    ): Long {
        val now = System.currentTimeMillis()
        val normalizedTitle = title.trim().ifEmpty { DEFAULT_TITLE }
        return incomeDao.insert(
            IncomeEntity(
                title = normalizedTitle,
                amount = amount,
                receivedAt = DateUtils.startOfDay(receivedAt),
                categoryId = categoryId,
                memo = memo.trim(),
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateIncome(
        id: Long,
        title: String,
        amount: Int,
        receivedAt: Long,
        categoryId: Long?,
        memo: String
    ): Boolean {
        val existing = incomeDao.getById(id) ?: return false
        incomeDao.update(
            existing.copy(
                title = title.trim().ifEmpty { DEFAULT_TITLE },
                amount = amount,
                receivedAt = DateUtils.startOfDay(receivedAt),
                categoryId = categoryId,
                memo = memo.trim(),
                updatedAt = System.currentTimeMillis()
            )
        )
        return true
    }

    suspend fun deleteIncome(id: Long): Boolean {
        if (incomeDao.getById(id) == null) return false
        recurringOccurrenceDao?.deleteByGeneratedIncomeId(id)
        incomeDao.deleteById(id)
        return true
    }

    companion object {
        const val DEFAULT_TITLE = "収入"
    }
}
