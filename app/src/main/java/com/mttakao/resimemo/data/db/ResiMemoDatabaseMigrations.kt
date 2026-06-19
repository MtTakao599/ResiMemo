package com.mttakao.resimemo.data.db

import androidx.room.migration.Migration

/**
 * Room schema 変更時は version を上げ、ここに [Migration] を追加してください。
 * release ビルドでは destructive migration を使わず、必ずマイグレーションを登録します。
 */
object ResiMemoDatabaseMigrations {
    const val DATABASE_VERSION = 7

    val ALL: Array<Migration> = arrayOf(
        // 将来の schema 変更時に Migration(旧, 新) { ... } を追加
    )
}
