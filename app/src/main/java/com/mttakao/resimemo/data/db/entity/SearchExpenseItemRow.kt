package com.mttakao.resimemo.data.db.entity

import androidx.room.ColumnInfo

data class SearchExpenseItemRow(
    @ColumnInfo(name = "itemId") val itemId: Long,
    @ColumnInfo(name = "receiptId") val receiptId: Long,
    @ColumnInfo(name = "dateMillis") val dateMillis: Long,
    @ColumnInfo(name = "itemName") val itemName: String,
    @ColumnInfo(name = "storeName") val storeName: String,
    @ColumnInfo(name = "amount") val amount: Int,
    @ColumnInfo(name = "categoryId") val categoryId: Long?,
    @ColumnInfo(name = "itemNote") val itemNote: String?,
    @ColumnInfo(name = "receiptNote") val receiptNote: String?
)
