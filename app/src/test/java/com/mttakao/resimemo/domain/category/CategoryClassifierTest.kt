package com.mttakao.resimemo.domain.category

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CategoryClassifierTest {

    private val categories = listOf(
        major(1, "食費"),
        middle(2, "食材", 1),
        minor(3, "野菜", 2),
        minor(4, "肉", 2),
        minor(5, "卵・乳製品", 2),
        minor(6, "豆腐・大豆製品", 2),
        major(7, "外食"),
        middle(8, "外食", 7),
        minor(9, "居酒屋", 8),
        minor(10, "その他外食", 8)
    )
    private val index = CategoryIndex(categories)

    @Test
    fun inferFromProductName_detectsMeatKeywords() {
        assertEquals(4L, CategoryClassifier.inferFromProductName("豚ロース", index))
        assertEquals(4L, CategoryClassifier.inferFromProductName("ささみ", index))
    }

    @Test
    fun inferFromProductName_detectsVegetableKeywords() {
        assertEquals(3L, CategoryClassifier.inferFromProductName("タマネギ", index))
        assertEquals(3L, CategoryClassifier.inferFromProductName("にんじん", index))
        assertEquals(3L, CategoryClassifier.inferFromProductName("ブロッコリー", index))
        assertEquals(3L, CategoryClassifier.inferFromProductName("ﾌﾞﾛｯｺﾘｰ", index))
        assertEquals(3L, CategoryClassifier.inferFromProductName("ブロツコリー", index))
        assertEquals(3L, CategoryClassifier.inferFromProductName("フロッコリー", index))
        assertEquals(3L, CategoryClassifier.inferFromProductName("フロツコリー", index))
    }

    @Test
    fun normalizeProductNameForClassification_unifiesHalfWidthKatakanaAndTsu() {
        assertEquals(
            "ブロッコリー",
            CategoryClassifier.normalizeProductNameForClassification("ﾌﾞﾛｯｺﾘｰ")
        )
        assertEquals(
            "ブロッコリー",
            CategoryClassifier.normalizeProductNameForClassification("ブロツコリー")
        )
    }

    @Test
    fun inferFromProductName_detectsDairyAndEggKeywords() {
        assertEquals(5L, CategoryClassifier.inferFromProductName("牛乳", index))
        assertEquals(5L, CategoryClassifier.inferFromProductName("たまご", index))
        assertEquals(5L, CategoryClassifier.inferFromProductName("ヨーグルト", index))
        assertEquals(5L, CategoryClassifier.inferFromProductName("チーズ", index))
        assertEquals(5L, CategoryClassifier.inferFromProductName("バター", index))
    }

    @Test
    fun inferFromProductName_detectsSoyKeywords() {
        assertEquals(6L, CategoryClassifier.inferFromProductName("豆腐", index))
        assertEquals(6L, CategoryClassifier.inferFromProductName("納豆", index))
        assertEquals(6L, CategoryClassifier.inferFromProductName("豆乳", index))
        assertEquals(6L, CategoryClassifier.inferFromProductName("調製豆乳", index))
        assertEquals(6L, CategoryClassifier.inferFromProductName("特濃調製豆乳", index))
    }

    @Test
    fun inferFromProductName_soyMilkIsNotClassifiedAsDairy() {
        assertEquals(6L, CategoryClassifier.inferFromProductName("豆乳", index))
        assertEquals(5L, CategoryClassifier.inferFromProductName("牛乳", index))
    }

    @Test
    fun inferRestaurantCategory_usesIzakayaForMatchingStoreName() {
        assertEquals(9L, CategoryClassifier.inferRestaurantCategory("炭火居酒屋 〇〇", index))
    }

    @Test
    fun inferRestaurantCategory_fallsBackToOtherDiningOut() {
        assertEquals(10L, CategoryClassifier.inferRestaurantCategory("飲食店", index))
    }

    @Test
    fun inferCategoryId_usesRestaurantCategoryForRestaurantReceipt() {
        assertEquals(
            10L,
            CategoryClassifier.inferCategoryId(
                productName = "ビール",
                isRestaurantReceipt = true,
                storeName = "飲食店",
                index = index
            )
        )
    }

    @Test
    fun inferFromProductName_returnsNullWhenNoKeywordMatches() {
        assertNull(CategoryClassifier.inferFromProductName("洗剤", index))
    }

    private fun major(id: Long, name: String) =
        CategoryEntity(id = id, name = name, parentId = null, sortOrder = id.toInt())

    private fun middle(id: Long, name: String, parentId: Long) =
        CategoryEntity(id = id, name = name, parentId = parentId, sortOrder = id.toInt())

    private fun minor(id: Long, name: String, parentId: Long) =
        CategoryEntity(id = id, name = name, parentId = parentId, sortOrder = id.toInt())
}
