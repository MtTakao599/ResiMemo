package com.mttakao.resimemo.data.repository

import com.mttakao.resimemo.data.db.dao.ProductNameCorrectionDao
import com.mttakao.resimemo.data.db.entity.ProductNameCorrectionEntity

/**
 * ユーザー修正辞書。自動補正の適用は将来対応。
 */
class ProductNameCorrectionRepository(
    private val dao: ProductNameCorrectionDao
) {
    suspend fun findCorrection(storeName: String, rawName: String): ProductNameCorrectionEntity? =
        dao.findByStoreAndRawName(storeName.trim(), rawName.trim())

    suspend fun recordCorrection(
        storeName: String,
        rawName: String,
        correctedName: String,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val store = storeName.trim()
        val raw = rawName.trim()
        val corrected = correctedName.trim()
        if (store.isBlank() || raw.isBlank() || corrected.isBlank() || raw == corrected) return

        val existing = dao.findByStoreAndRawName(store, raw)
        dao.upsert(
            ProductNameCorrectionEntity(
                id = existing?.id ?: 0,
                storeName = store,
                rawName = raw,
                correctedName = corrected,
                lastUsedAt = nowMillis,
                count = (existing?.count ?: 0) + 1
            )
        )
    }
}
