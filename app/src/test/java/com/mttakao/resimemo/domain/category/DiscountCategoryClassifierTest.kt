package com.mttakao.resimemo.domain.category

import com.mttakao.resimemo.data.db.CategorySeeder
import com.mttakao.resimemo.data.db.ResiMemoDatabase
import com.mttakao.resimemo.data.repository.CategoryRepository
import com.mttakao.resimemo.data.repository.ReceiptRepository
import com.mttakao.resimemo.domain.aiassist.AiJsonImportResult
import com.mttakao.resimemo.domain.aiassist.ResiMemoAiJsonImporter
import com.mttakao.resimemo.ui.screens.receipt.ReceiptEditViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class DiscountCategoryClassifierTest {

    private lateinit var index: CategoryIndex
    private var discountCategoryId: Long = 0L

    @Before
    fun setUp() = runBlocking {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, ResiMemoDatabase::class.java)
            .allowMainThreadQueries()
            .fallbackToDestructiveMigration()
            .build()
        val categoryRepository = CategoryRepository(
            categoryDao = db.categoryDao(),
            receiptRepository = ReceiptRepository(db.receiptDao(), db.storeDao(), db.productDao())
        )
        categoryRepository.ensureInitialCategories()
        val categories = categoryRepository.getAllActiveCategories()
        index = CategoryIndex(categories)
        discountCategoryId = requireNotNull(DiscountCategoryRules.categoryId(index))
    }

    @Test
    fun classify_departmentDiscount_negativeAmount() {
        assertEquals(
            discountCategoryId,
            CategoryClassifier.classify("部門割引", "ココカラファイン", index, amount = -207)
        )
    }

    @Test
    fun classify_itemDiscount_negativeAmount() {
        assertEquals(
            discountCategoryId,
            CategoryClassifier.classify("値引 キュキュットつめかえ用", "店", index, amount = -40)
        )
    }

    @Test
    fun classify_couponDiscount_negativeAmount() {
        assertEquals(
            discountCategoryId,
            CategoryClassifier.classify("クーポン割引", "店", index, amount = -25)
        )
    }

    @Test
    fun classify_ticketDiscount_usesTicketCategory() {
        val ticketId = requireNotNull(
            DiscountCategoryRules.resolveCategoryId(index, "9枚チケット値引", -620)
        )
        assertEquals(
            ticketId,
            CategoryClassifier.classify("9枚チケット値引", "コメダ", index, amount = -620)
        )
        assertEquals("調整 > 値引・割引 > チケット利用", index.pathLabel(ticketId))
    }

    @Test
    fun classify_positiveDiscountTargetProduct_notDiscountCategory() {
        assertNotEquals(
            discountCategoryId,
            CategoryClassifier.classify("割引対象商品", "店", index, amount = 500)
        )
    }

    @Test
    fun resolveCategoryId_prefersDiscountOverAiCategoryPath() {
        val id = ReceiptEditViewModel.resolveCategoryId(
            aiCategoryPath = "食費 > 食材 > 野菜",
            productName = "部門割引",
            storeName = "ココカラファイン",
            index = index,
            amount = -207
        )
        assertEquals(discountCategoryId, id)
        assertEquals("調整 > 値引・割引 > 値引・割引", index.pathLabel(id))
    }

    @Test
    fun aiJsonImport_negativeDiscountLine_autoAssignsDiscountCategory() = runBlocking {
        val json = """
            {
              "schemaVersion": 1,
              "storeName": "ココカラファイン 上北沢店",
              "purchasedAt": "2026-06-15 12:00",
              "subtotal": 2392,
              "total": 2185,
              "taxIncluded": true,
              "items": [
                {"name": "キュキュットつめかえ用", "amount": 327},
                {"name": "ハイドロシェービング", "amount": 667},
                {"name": "mk ボディ用", "amount": 393},
                {"name": "メリットシャンプー詰替", "amount": 744},
                {"name": "ピアニィ まゆ用", "amount": 261},
                {"name": "部門割引", "amount": -207}
              ]
            }
        """.trimIndent()

        val result = ResiMemoAiJsonImporter.import(json, emptyList()) as AiJsonImportResult.Success
        val discountLine = result.data.lineItems.last()
        val categoryId = ReceiptEditViewModel.resolveCategoryId(
            aiCategoryPath = discountLine.aiCategoryPath,
            productName = discountLine.name,
            storeName = result.data.storeName,
            index = index,
            amount = discountLine.amount
        )

        assertEquals(discountCategoryId, categoryId)
        assertNotNull(categoryId)
        assertEquals("値引・割引", index.pickerDisplayLabel(categoryId!!))
    }

    @Test
    fun pickerDisplayLabel_showsShortDiscountLabel() {
        assertEquals("値引・割引", index.pickerDisplayLabel(discountCategoryId))
    }
}
