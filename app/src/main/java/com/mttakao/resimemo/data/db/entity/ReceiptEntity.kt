package com.mttakao.resimemo.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "receipts")
data class ReceiptEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val storeId: Long? = null,
    val storeName: String,
    val purchasedAt: Long?,
    val totalAmount: Int,
    val taxAmount: Int? = null,
    val imagePath: String? = null,
    val note: String = "",
    val createdAt: Long,
    val updatedAt: Long
)
