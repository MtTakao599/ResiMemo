package com.mttakao.resimemo.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "receipt_items",
    foreignKeys = [
        ForeignKey(
            entity = ReceiptEntity::class,
            parentColumns = ["id"],
            childColumns = ["receiptId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("receiptId"), Index("productId"), Index("categoryId"), Index("storeItemCode")]
)
data class ReceiptItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val receiptId: Long,
    val productId: Long? = null,
    val categoryId: Long? = null,
    val nameRaw: String,
    val amount: Int,
    val quantity: Double? = null,
    val unitPrice: Double? = null,
    val note: String = "",
    val rawLine: String? = null,
    val storeItemCode: String? = null,
    val taxType: String? = null
)
