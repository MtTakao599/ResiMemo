package com.mttakao.resimemo.data.db.entity

data class ReceiptExportRow(
    val id: Long,
    val storeName: String,
    val purchasedAt: Long?,
    val createdAt: Long,
    val totalAmount: Int,
    val taxAmount: Int?,
    val itemCount: Int
)

data class ReceiptItemExportRow(
    val purchasedAt: Long?,
    val createdAt: Long,
    val storeName: String,
    val itemName: String,
    val amount: Int,
    val categoryId: Long? = null,
    val receiptId: Long = 0L,
    val itemId: Long = 0L,
    val itemNote: String = "",
    val receiptNote: String = ""
)
