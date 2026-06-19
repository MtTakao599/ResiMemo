package com.mttakao.resimemo.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val displayName: String,
    val normalizedName: String,
    val defaultCategoryId: Long? = null,
    val unitName: String? = null,
    val note: String = "",
    val createdAt: Long,
    val updatedAt: Long
)
