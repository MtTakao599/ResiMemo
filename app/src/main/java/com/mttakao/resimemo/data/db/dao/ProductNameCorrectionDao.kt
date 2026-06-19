package com.mttakao.resimemo.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mttakao.resimemo.data.db.entity.ProductNameCorrectionEntity

@Dao
interface ProductNameCorrectionDao {
    @Query(
        """
        SELECT * FROM product_name_corrections
        WHERE storeName = :storeName AND rawName = :rawName
        LIMIT 1
        """
    )
    suspend fun findByStoreAndRawName(storeName: String, rawName: String): ProductNameCorrectionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ProductNameCorrectionEntity)

    @Query(
        """
        SELECT * FROM product_name_corrections
        WHERE storeName = :storeName
        ORDER BY count DESC, lastUsedAt DESC
        """
    )
    suspend fun listByStore(storeName: String): List<ProductNameCorrectionEntity>
}
