package com.mttakao.resimemo.data.db.entity

data class ReceiptItemBackfillRow(
    val itemId: Long,
    val itemName: String,
    val storeName: String,
    val amount: Int
)
