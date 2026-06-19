package com.mttakao.resimemo.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recurring_templates")
data class RecurringTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val title: String,
    val amount: Int,
    val categoryId: Long?,
    val dayOfMonth: Int,
    val memo: String = "",
    val isActive: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long
)
