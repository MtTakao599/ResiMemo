package com.mttakao.resimemo.data.db

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.mttakao.resimemo.data.db.CategorySeeder
import com.mttakao.resimemo.data.db.dao.CategoryDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DatabaseCallback(
    private val scope: CoroutineScope,
    private val categoryDaoProvider: () -> CategoryDao
) : RoomDatabase.Callback() {

    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        scope.launch(Dispatchers.IO) {
            CategorySeeder.ensureSeeded(categoryDaoProvider())
        }
    }
}
