package com.mttakao.resimemo.domain.receipt

import com.mttakao.resimemo.data.db.ResiMemoDatabase
import com.mttakao.resimemo.data.repository.CategoryRepository
import com.mttakao.resimemo.data.repository.ReceiptRepository
import com.mttakao.resimemo.data.repository.SearchRepository
import com.mttakao.resimemo.domain.ai.AiReceiptItem
import com.mttakao.resimemo.domain.ai.AiReceiptParseResponse
import com.mttakao.resimemo.domain.ai.AiReceiptParseValidator
import com.mttakao.resimemo.domain.aiassist.AiJsonImportResult
import com.mttakao.resimemo.domain.aiassist.ResiMemoAiJsonImporter
import com.mttakao.resimemo.domain.aiassist.ResiMemoAiJsonValidator
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.category.CategoryClassifier
import com.mttakao.resimemo.domain.category.DiscountCategoryRules
import com.mttakao.resimemo.domain.export.MonthlyAggregationCalculator
import com.mttakao.resimemo.domain.ocr.KomedaLineItemExtractor
import com.mttakao.resimemo.domain.aiassist.ResiMemoAiJsonParser
import com.mttakao.resimemo.domain.ocr.StoreHeuristics
import com.mttakao.resimemo.domain.search.SearchQuery
import com.mttakao.resimemo.domain.search.SearchTarget
import com.mttakao.resimemo.ui.screens.receipt.EditableLineItem
import com.mttakao.resimemo.ui.screens.receipt.ReceiptEditViewModel
import com.mttakao.resimemo.util.DateUtils
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ZeroTotalReceiptTest {

    private lateinit var receiptRepository: ReceiptRepository
    private lateinit var categoryRepository: CategoryRepository
    private lateinit var searchRepository: SearchRepository
    private lateinit var categoryIndex: CategoryIndex

    @Before
    fun setUp() = runBlocking {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, ResiMemoDatabase::class.java)
            .allowMainThreadQueries()
            .fallbackToDestructiveMigration()
            .build()
        receiptRepository = ReceiptRepository(db.receiptDao(), db.storeDao(), db.productDao())
        categoryRepository = CategoryRepository(db.categoryDao(), receiptRepository)
        searchRepository = SearchRepository(db.searchDao())
        categoryRepository.ensureInitialCategories()
        categoryIndex = CategoryIndex(categoryRepository.getAllActiveCategories())
    }

    @Test
    fun saveReceipt_totalAmountZero_persists() = runBlocking {
        val purchasedAt = dayMillis(2026, Calendar.JUNE, 17)
        val id = receiptRepository.saveReceiptWithItems(
            storeName = "コメダ珈琲店 調布仙川店",
            purchasedAt = purchasedAt,
            totalAmount = 0,
            taxAmount = 0,
            note = "",
            imagePath = null,
            items = listOf(
                com.mttakao.resimemo.data.db.entity.ReceiptItemEntity(
                    receiptId = 0,
                    nameRaw = "アイスミルクコーヒー",
                    amount = 620,
                    categoryId = null
                ),
                com.mttakao.resimemo.data.db.entity.ReceiptItemEntity(
                    receiptId = 0,
                    nameRaw = "9枚チケット値引",
                    amount = -620,
                    categoryId = DiscountCategoryRules.resolveCategoryId(
                        categoryIndex,
                        "9枚チケット値引",
                        -620
                    )
                ),
                com.mttakao.resimemo.data.db.entity.ReceiptItemEntity(
                    receiptId = 0,
                    nameRaw = "ローブ 玉子【4】",
                    amount = 0,
                    categoryId = null
                )
            )
        )

        val saved = receiptRepository.getReceiptWithItems(id)!!
        assertEquals(0, saved.receipt.totalAmount)
        assertEquals(0, saved.receipt.taxAmount)
        assertEquals(3, saved.items.size)
        assertTrue(saved.items.any { it.amount == 0 })
    }

    @Test
    fun totalCheck_zeroReceipt_isOk() {
        val result = ReceiptTotalChecker.evaluate(
            itemSum = 0,
            itemCount = 3,
            taxAmount = 0,
            totalAmount = 0,
            taxIncluded = true
        )
        assertTrue(result.isOk)
        assertEquals(ReceiptTotalCheckPattern.INTERNAL_TAX_OK, result.pattern)
    }

    @Test
    fun subtotalCheck_zeroItemsAndTotal_withoutOcrSubtotal_isOk() {
        val items = listOf(
            ReceiptSubtotalLineItem("アイスミルクコーヒー", 620),
            ReceiptSubtotalLineItem("9枚チケット値引", -620),
            ReceiptSubtotalLineItem("ローブ 玉子【4】", 0)
        )
        val result = ReceiptSubtotalChecker.evaluate(
            lineItems = items,
            ocrSubtotal = null,
            receiptTotal = 0
        )
        assertTrue(result.isTotalReconciled)
        assertTrue(result.isOkDisplay)
    }

    @Test
    fun computeSubtotalCheck_zeroTotalWithoutOcrSubtotal_isOkDisplay() {
        val items = listOf(
            EditableLineItem(name = "アイスミルクコーヒー", amountText = "620", quantityText = "1", categoryId = null),
            EditableLineItem(name = "9枚チケット値引", amountText = "-620", quantityText = "1", categoryId = null),
            EditableLineItem(name = "ローブ 玉子【4】", amountText = "0", quantityText = "1", categoryId = null)
        )
        val check = ReceiptEditViewModel.computeSubtotalCheck(items, ocrSubtotal = null, receiptTotal = 0)
        assertTrue(check.isOkDisplay)
        assertEquals(0, check.itemsTotal)
    }

    @Test
    fun aiParseValidator_acceptsZeroTotalWithMatchingItems() {
        val validator = AiReceiptParseValidator()
        val response = AiReceiptParseResponse(
            storeName = "コメダ珈琲店 調布仙川店",
            purchasedAt = "2026-06-17",
            subtotalAmount = null,
            taxAmount = 0,
            totalAmount = 0,
            paymentAmount = null,
            items = listOf(
                AiReceiptItem(name = "アイスミルクコーヒー", amount = 620),
                AiReceiptItem(name = "9枚チケット値引", amount = -620),
                AiReceiptItem(name = "ローブ 玉子【4】", amount = 0)
            ),
            confidence = "HIGH",
            warnings = emptyList()
        )
        assertTrue(validator.validate(response).isAdoptable)
    }

    @Test
    fun aiJsonImport_zeroTotal_isImportable() {
        val json = """
            {
              "schemaVersion": 1,
              "storeName": "コメダ珈琲店 調布仙川店",
              "purchasedAt": "2026-06-17 08:43",
              "items": [
                {"name": "アイスミルクコーヒー", "amount": 620, "categoryLarge": "外食", "categoryMiddle": "外食", "categorySmall": "カフェ"},
                {"name": "9枚チケット値引", "amount": -620, "categoryLarge": "調整", "categoryMiddle": "値引・割引", "categorySmall": "チケット利用"},
                {"name": "ローブ 玉子【4】", "amount": 0, "categoryLarge": "外食", "categoryMiddle": "外食", "categorySmall": "カフェ"}
              ],
              "tax": {"amount": 0, "taxIncluded": true},
              "total": 0,
              "warnings": []
            }
        """.trimIndent()
        val result = ResiMemoAiJsonImporter.import(json, emptyList())
        assertTrue(result is AiJsonImportResult.Success)
        val data = (result as AiJsonImportResult.Success).data
        assertEquals(0, data.totalAmount)
        val report = ResiMemoAiJsonValidator.validate(
            ResiMemoAiJsonParser.parseDocument(json)
        )
        assertTrue(report.isImportable)
    }

    @Test
    fun ticketDiscount_classifiedAsTicketCategory() {
        val ticketId = requireNotNull(
            DiscountCategoryRules.resolveCategoryId(categoryIndex, "9枚チケット値引", -620)
        )
        val genericId = requireNotNull(DiscountCategoryRules.categoryId(categoryIndex))
        assertTrue(ticketId != genericId)
        assertEquals(
            ticketId,
            CategoryClassifier.classify("9枚チケット値引", "コメダ", categoryIndex, amount = -620)
        )
        assertEquals(
            "調整 > 値引・割引 > チケット利用",
            categoryIndex.pathLabel(ticketId)
        )
    }

    @Test
    fun monthlyAggregation_zeroReceipt_doesNotIncreaseExpense() = runBlocking {
        val purchasedAt = dayMillis(2026, Calendar.JUNE, 17)
        receiptRepository.saveReceiptWithItems(
            storeName = "コメダ珈琲店 調布仙川店",
            purchasedAt = purchasedAt,
            totalAmount = 0,
            taxAmount = 0,
            note = "",
            imagePath = null,
            items = listOf(
                com.mttakao.resimemo.data.db.entity.ReceiptItemEntity(
                    receiptId = 0,
                    nameRaw = "アイスミルクコーヒー",
                    amount = 0,
                    categoryId = null
                )
            )
        )
        val monthStart = DateUtils.startOfMonth(purchasedAt)
        val receipts = receiptRepository.getReceiptExportRows(monthStart, DateUtils.endOfMonth(purchasedAt))
        val result = MonthlyAggregationCalculator.compute(
            receipts = receipts,
            items = emptyList(),
            categories = categoryRepository.getAllActiveCategories(),
            rangeStartMillis = monthStart,
            incomes = emptyList()
        )
        assertEquals(0, result.dashboard.actualSpending)
    }

    @Test
    fun search_findsZeroAmountItem() = runBlocking {
        val purchasedAt = dayMillis(2026, Calendar.JUNE, 17)
        receiptRepository.saveReceiptWithItems(
            storeName = "コメダ珈琲店 調布仙川店",
            purchasedAt = purchasedAt,
            totalAmount = 0,
            taxAmount = 0,
            note = "",
            imagePath = null,
            items = listOf(
                com.mttakao.resimemo.data.db.entity.ReceiptItemEntity(
                    receiptId = 0,
                    nameRaw = "ローブ 玉子【4】",
                    amount = 0,
                    categoryId = null
                )
            )
        )
        val results = searchRepository.search(
            query = SearchQuery(keyword = "ローブ", target = SearchTarget.EXPENSE),
            categories = categoryRepository.getAllActiveCategories(),
            monthStartDay = 1
        )
        assertTrue(results.any { it.title.contains("ローブ") })
    }

    @Test
    fun komedaOcr_zeroTotalReceipt_extractsTotalZero() {
        val text = """
            コメダ珈琲店 調布仙川店
            2026/06/17 08:43
            アイスミルクコーヒー        ¥620
            9枚チケット値引             -¥620
            ローブ 玉子【4】              ¥0
            小計 2点                      ¥0
            合計                          ¥0
            内消費税等                    ¥0
        """.trimIndent()
        val lines = text.lines()
        assertEquals(0, com.mttakao.resimemo.domain.ocr.ReceiptAmountClassifier.pickKomedaTotal(lines))

        val extraction = KomedaLineItemExtractor.extract(
            lines = lines,
            subtotal = 0,
            tax = 0,
            total = 0,
            storeProfile = StoreHeuristics.komeda,
            rawText = text
        )
        assertEquals(0, extraction.items.sumOf { it.amount ?: 0 })
        assertTrue(extraction.subtotalMatched)
    }

    private fun dayMillis(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance(Locale.JAPAN).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
