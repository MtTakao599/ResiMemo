package com.mttakao.resimemo.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "incomes")
data class IncomeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val amount: Int,
    val receivedAt: Long,
    val categoryId: Long? = null,
    val memo: String = "",
    val createdAt: Long,
    val updatedAt: Long
)
