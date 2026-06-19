package com.mttakao.resimemo.data.db

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import com.mttakao.resimemo.BuildConfig
import kotlinx.coroutines.CoroutineScope

object ResiMemoDatabaseFactory {

  private const val DATABASE_NAME = "resimemo.db"

  /**
   * debug のみ destructive migration を許可します。
   * release では DB version 不一致時にクラッシュし、サイレント消去を防ぎます。
   */
  fun usesDestructiveMigration(): Boolean = BuildConfig.DEBUG

  fun databaseFilePath(context: Context): String =
    context.applicationContext.getDatabasePath(DATABASE_NAME).absolutePath

  fun create(
    context: Context,
    applicationScope: CoroutineScope
  ): ResiMemoDatabase {
    val appContext = context.applicationContext
  lateinit var database: ResiMemoDatabase
    val builder = Room.databaseBuilder(
      appContext,
      ResiMemoDatabase::class.java,
      DATABASE_NAME
    )
    applyMigrationPolicy(builder)
    database = builder
      .addCallback(
        DatabaseCallback(applicationScope) {
          database.categoryDao()
        }
      )
      .build()
    return database
  }

  fun applyMigrationPolicy(builder: RoomDatabase.Builder<out RoomDatabase>) {
    if (ResiMemoDatabaseMigrations.ALL.isNotEmpty()) {
      builder.addMigrations(*ResiMemoDatabaseMigrations.ALL)
    }
    if (usesDestructiveMigration()) {
      builder.fallbackToDestructiveMigration()
    }
  }
}
