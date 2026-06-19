package com.mttakao.resimemo.data.repository

import com.mttakao.resimemo.data.db.dao.RecurringOccurrenceDao
import com.mttakao.resimemo.data.db.dao.RecurringTemplateDao
import com.mttakao.resimemo.data.db.entity.RecurringOccurrenceEntity
import com.mttakao.resimemo.data.db.entity.RecurringTemplateEntity
import com.mttakao.resimemo.domain.recurring.RecurringDateCalculator
import com.mttakao.resimemo.domain.recurring.RecurringEntryDefaults
import com.mttakao.resimemo.domain.recurring.RecurringEntryType
import kotlinx.coroutines.flow.Flow

sealed class RegisterRecurringMonthResult {
    data class Success(val occurrenceId: Long) : RegisterRecurringMonthResult()
    data object TemplateNotFound : RegisterRecurringMonthResult()
    data object TemplateInactive : RegisterRecurringMonthResult()
    data object AlreadyRegistered : RegisterRecurringMonthResult()
    data class InvalidType(val type: String) : RegisterRecurringMonthResult()
}

class RecurringEntryRepository(
    private val templateDao: RecurringTemplateDao,
    private val occurrenceDao: RecurringOccurrenceDao,
    private val receiptRepository: ReceiptRepository,
    private val incomeRepository: IncomeRepository
) {
    fun observeAllTemplates(): Flow<List<RecurringTemplateEntity>> = templateDao.observeAll()

    fun observeActiveTemplates(): Flow<List<RecurringTemplateEntity>> = templateDao.observeActive()

    fun observeOccurrencesForMonth(yearMonth: String): Flow<List<RecurringOccurrenceEntity>> =
        occurrenceDao.observeForMonth(yearMonth)

    suspend fun getTemplateById(id: Long): RecurringTemplateEntity? = templateDao.getById(id)

    suspend fun getAllTemplatesSync(): List<RecurringTemplateEntity> = templateDao.getAllSync()

    suspend fun getAllOccurrencesSync(): List<RecurringOccurrenceEntity> = occurrenceDao.getAllSync()

    suspend fun saveTemplate(
        type: RecurringEntryType,
        title: String,
        amount: Int,
        categoryId: Long?,
        dayOfMonth: Int,
        memo: String,
        isActive: Boolean
    ): Long {
        val now = System.currentTimeMillis()
        return templateDao.insert(
            RecurringTemplateEntity(
                type = type.value,
                title = title.trim(),
                amount = amount,
                categoryId = categoryId,
                dayOfMonth = dayOfMonth,
                memo = memo.trim(),
                isActive = isActive,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateTemplate(
        id: Long,
        title: String,
        amount: Int,
        categoryId: Long?,
        dayOfMonth: Int,
        memo: String,
        isActive: Boolean
    ): Boolean {
        val existing = templateDao.getById(id) ?: return false
        val now = System.currentTimeMillis()
        templateDao.update(
            existing.copy(
                title = title.trim(),
                amount = amount,
                categoryId = categoryId,
                dayOfMonth = dayOfMonth,
                memo = memo.trim(),
                isActive = isActive,
                updatedAt = now
            )
        )
        return true
    }

    suspend fun setTemplateActive(id: Long, isActive: Boolean): Boolean {
        val existing = templateDao.getById(id) ?: return false
        templateDao.update(
            existing.copy(
                isActive = isActive,
                updatedAt = System.currentTimeMillis()
            )
        )
        return true
    }

    suspend fun registerForMonth(templateId: Long, yearMonth: String): RegisterRecurringMonthResult {
        val template = templateDao.getById(templateId) ?: return RegisterRecurringMonthResult.TemplateNotFound
        if (!template.isActive) return RegisterRecurringMonthResult.TemplateInactive
        if (occurrenceDao.exists(templateId, yearMonth)) {
            return RegisterRecurringMonthResult.AlreadyRegistered
        }

        val entryType = RecurringEntryType.fromValue(template.type)
            ?: return RegisterRecurringMonthResult.InvalidType(template.type)

        val date = RecurringDateCalculator.resolveDateForMonth(yearMonth, template.dayOfMonth)
        val generatedNote = RecurringEntryDefaults.buildGeneratedNote(template.memo)
        val now = System.currentTimeMillis()

        return when (entryType) {
            RecurringEntryType.EXPENSE -> {
                val receiptId = receiptRepository.saveManualEntry(
                    storeName = template.title,
                    purchasedAt = date,
                    totalAmount = template.amount,
                    categoryId = template.categoryId,
                    note = generatedNote
                )
                val occurrenceId = occurrenceDao.insert(
                    RecurringOccurrenceEntity(
                        templateId = templateId,
                        targetYearMonth = yearMonth,
                        generatedReceiptId = receiptId,
                        generatedIncomeId = null,
                        createdAt = now
                    )
                )
                RegisterRecurringMonthResult.Success(occurrenceId)
            }
            RecurringEntryType.INCOME -> {
                val incomeId = incomeRepository.saveIncome(
                    title = template.title,
                    amount = template.amount,
                    receivedAt = date,
                    categoryId = template.categoryId,
                    memo = generatedNote
                )
                val occurrenceId = occurrenceDao.insert(
                    RecurringOccurrenceEntity(
                        templateId = templateId,
                        targetYearMonth = yearMonth,
                        generatedReceiptId = null,
                        generatedIncomeId = incomeId,
                        createdAt = now
                    )
                )
                RegisterRecurringMonthResult.Success(occurrenceId)
            }
        }
    }
}
