package com.mttakao.resimemo.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * ユーザーが OCR 確認画面で行った商品名修正を記録する辞書。
 * OCR デバッグ用の補正辞書とは別管理。
 */
@Entity(
    tableName = "product_name_corrections",
    indices = [
        Index(value = ["storeName", "rawName"], unique = true)
    ]
)
data class ProductNameCorrectionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val storeName: String,
    val rawName: String,
    val correctedName: String,
    val categoryId: Long? = null,
    val lastUsedAt: Long,
    val count: Int = 1
)
