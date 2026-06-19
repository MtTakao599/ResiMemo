package com.mttakao.resimemo.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.db.entity.ReceiptEntity
import com.mttakao.resimemo.data.db.entity.ReceiptItemEntity
import com.mttakao.resimemo.data.db.entity.RecurringOccurrenceEntity
import com.mttakao.resimemo.data.db.entity.RecurringTemplateEntity

@Dao
interface BackupDao {

    @Query("SELECT * FROM receipts ORDER BY id ASC")
    suspend fun getAllReceiptsSync(): List<ReceiptEntity>

    @Query("SELECT * FROM receipt_items ORDER BY id ASC")
    suspend fun getAllReceiptItemsSync(): List<ReceiptItemEntity>

    @Query("SELECT * FROM incomes ORDER BY id ASC")
    suspend fun getAllIncomesSync(): List<IncomeEntity>

    @Query("SELECT * FROM recurring_templates ORDER BY id ASC")
    suspend fun getAllRecurringTemplatesSync(): List<RecurringTemplateEntity>

    @Query("SELECT * FROM recurring_occurrences ORDER BY id ASC")
    suspend fun getAllRecurringOccurrencesSync(): List<RecurringOccurrenceEntity>

    @Query("DELETE FROM receipt_items")
    suspend fun deleteAllReceiptItems()

    @Query("DELETE FROM receipts")
    suspend fun deleteAllReceipts()

    @Query("DELETE FROM incomes")
    suspend fun deleteAllIncomes()

    @Query("DELETE FROM product_name_corrections")
    suspend fun deleteAllProductNameCorrections()

    @Query("DELETE FROM products")
    suspend fun deleteAllProducts()

    @Query("DELETE FROM stores")
    suspend fun deleteAllStores()

    @Query("DELETE FROM categories")
    suspend fun deleteAllCategories()

    @Query("DELETE FROM recurring_occurrences")
    suspend fun deleteAllRecurringOccurrences()

    @Query("DELETE FROM recurring_templates")
    suspend fun deleteAllRecurringTemplates()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReceipts(receipts: List<ReceiptEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReceiptItems(items: List<ReceiptItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIncomes(incomes: List<IncomeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurringTemplates(templates: List<RecurringTemplateEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurringOccurrences(occurrences: List<RecurringOccurrenceEntity>)

    @Transaction
    suspend fun clearHouseholdData() {
        deleteAllRecurringOccurrences()
        deleteAllRecurringTemplates()
        deleteAllReceiptItems()
        deleteAllReceipts()
        deleteAllIncomes()
        deleteAllProductNameCorrections()
        deleteAllProducts()
        deleteAllStores()
        deleteAllCategories()
    }

    @Transaction
    suspend fun restoreHouseholdData(
        categories: List<CategoryEntity>,
        receipts: List<ReceiptEntity>,
        receiptItems: List<ReceiptItemEntity>,
        incomes: List<IncomeEntity>,
        recurringTemplates: List<RecurringTemplateEntity> = emptyList(),
        recurringOccurrences: List<RecurringOccurrenceEntity> = emptyList()
    ) {
        clearHouseholdData()
        if (categories.isNotEmpty()) {
            insertCategories(sortCategoriesForInsert(categories))
        }
        if (receipts.isNotEmpty()) {
            insertReceipts(receipts)
        }
        if (receiptItems.isNotEmpty()) {
            insertReceiptItems(receiptItems)
        }
        if (incomes.isNotEmpty()) {
            insertIncomes(incomes)
        }
        if (recurringTemplates.isNotEmpty()) {
            insertRecurringTemplates(recurringTemplates)
        }
        if (recurringOccurrences.isNotEmpty()) {
            insertRecurringOccurrences(recurringOccurrences)
        }
    }
}
