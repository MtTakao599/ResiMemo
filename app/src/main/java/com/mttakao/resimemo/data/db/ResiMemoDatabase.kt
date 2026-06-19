package com.mttakao.resimemo.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.mttakao.resimemo.data.db.dao.BackupDao
import com.mttakao.resimemo.data.db.dao.IncomeDao
import com.mttakao.resimemo.data.db.dao.CategoryDao
import com.mttakao.resimemo.data.db.dao.ProductDao
import com.mttakao.resimemo.data.db.dao.ProductNameCorrectionDao
import com.mttakao.resimemo.data.db.dao.ReceiptDao
import com.mttakao.resimemo.data.db.dao.RecurringOccurrenceDao
import com.mttakao.resimemo.data.db.dao.RecurringTemplateDao
import com.mttakao.resimemo.data.db.dao.SearchDao
import com.mttakao.resimemo.data.db.dao.StoreDao
import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.ProductEntity
import com.mttakao.resimemo.data.db.entity.ProductNameCorrectionEntity
import com.mttakao.resimemo.data.db.entity.ReceiptEntity
import com.mttakao.resimemo.data.db.entity.ReceiptItemEntity
import com.mttakao.resimemo.data.db.entity.RecurringOccurrenceEntity
import com.mttakao.resimemo.data.db.entity.RecurringTemplateEntity
import com.mttakao.resimemo.data.db.entity.StoreEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

@Database(
    entities = [
        ReceiptEntity::class,
        ReceiptItemEntity::class,
        CategoryEntity::class,
        ProductEntity::class,
        StoreEntity::class,
        ProductNameCorrectionEntity::class,
        IncomeEntity::class,
        RecurringTemplateEntity::class,
        RecurringOccurrenceEntity::class
    ],
    version = ResiMemoDatabaseMigrations.DATABASE_VERSION,
    exportSchema = false
)
abstract class ResiMemoDatabase : RoomDatabase() {
    abstract fun receiptDao(): ReceiptDao
    abstract fun incomeDao(): IncomeDao
    abstract fun categoryDao(): CategoryDao
    abstract fun productDao(): ProductDao
    abstract fun storeDao(): StoreDao
    abstract fun productNameCorrectionDao(): ProductNameCorrectionDao
    abstract fun backupDao(): BackupDao
    abstract fun recurringTemplateDao(): RecurringTemplateDao
    abstract fun recurringOccurrenceDao(): RecurringOccurrenceDao
    abstract fun searchDao(): SearchDao

    companion object {
        @Volatile
        private var INSTANCE: ResiMemoDatabase? = null

        private val applicationScope = CoroutineScope(SupervisorJob())

        fun getInstance(context: android.content.Context): ResiMemoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ResiMemoDatabaseFactory.create(
                    context = context,
                    applicationScope = applicationScope
                ).also { INSTANCE = it }
            }
        }
    }
}
