package com.mttakao.resimemo.domain.category

import com.mttakao.resimemo.domain.ocr.StoreHeuristics

object CategoryBackfill {

    fun inferCategoryId(
        itemName: String,
        storeName: String,
        index: CategoryIndex,
        amount: Int? = null
    ): Long? = CategoryClassifier.classify(itemName, storeName, index, amount)
}
