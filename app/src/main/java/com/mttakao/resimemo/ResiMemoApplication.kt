package com.mttakao.resimemo

import android.app.Application
import com.mttakao.resimemo.data.db.ResiMemoDatabase
import com.mttakao.resimemo.data.preferences.AppLockPreferences
import com.mttakao.resimemo.data.preferences.AppPreferences
import com.mttakao.resimemo.data.repository.AppLockRepository
import com.mttakao.resimemo.data.repository.BackupRepository
import com.mttakao.resimemo.data.repository.IncomeRepository
import com.mttakao.resimemo.data.repository.CategoryRepository
import com.mttakao.resimemo.data.repository.ProductNameCorrectionRepository
import com.mttakao.resimemo.data.repository.ProductRepository
import com.mttakao.resimemo.data.repository.ReceiptRepository
import com.mttakao.resimemo.data.repository.RecurringEntryRepository
import com.mttakao.resimemo.data.repository.SearchRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ResiMemoApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database by lazy { ResiMemoDatabase.getInstance(this) }

    val preferences by lazy { AppPreferences(this) }

    val appLockPreferences by lazy { AppLockPreferences(this) }

    val appLockRepository by lazy { AppLockRepository(appLockPreferences) }

    val receiptRepository by lazy {
        ReceiptRepository(
            receiptDao = database.receiptDao(),
            storeDao = database.storeDao(),
            productDao = database.productDao()
        )
    }

    val incomeRepository by lazy {
        IncomeRepository(
            incomeDao = database.incomeDao(),
            recurringOccurrenceDao = database.recurringOccurrenceDao()
        )
    }

    val categoryRepository by lazy {
        CategoryRepository(database.categoryDao(), receiptRepository)
    }

    val productRepository by lazy {
        ProductRepository(database.productDao())
    }

    val productNameCorrectionRepository by lazy {
        ProductNameCorrectionRepository(database.productNameCorrectionDao())
    }

    val backupRepository by lazy {
        BackupRepository(
            backupDao = database.backupDao(),
            categoryDao = database.categoryDao(),
            preferences = preferences,
            filesDir = filesDir
        )
    }

    val recurringEntryRepository by lazy {
        RecurringEntryRepository(
            templateDao = database.recurringTemplateDao(),
            occurrenceDao = database.recurringOccurrenceDao(),
            receiptRepository = receiptRepository,
            incomeRepository = incomeRepository
        )
    }

    val searchRepository by lazy {
        SearchRepository(searchDao = database.searchDao())
    }

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            categoryRepository.ensureInitialCategories()
            categoryRepository.backfillMissingItemCategories()
        }
    }
}
