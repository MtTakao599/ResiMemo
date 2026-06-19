package com.mttakao.resimemo.data.db.entity

data class DailySummaryRow(
    val dayStart: Long,
    val totalAmount: Int,
    val receiptCount: Int
)

data class ReceiptListRowEntity(
    val id: Long,
    val storeName: String,
    val purchasedAt: Long?,
    val createdAt: Long,
    val totalAmount: Int,
    val note: String,
    val categoryName: String?,
    val itemCount: Int = 0
)
