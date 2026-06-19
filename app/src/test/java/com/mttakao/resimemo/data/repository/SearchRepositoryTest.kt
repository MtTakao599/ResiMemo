package com.mttakao.resimemo.data.repository

import com.mttakao.resimemo.data.db.ResiMemoDatabase
import com.mttakao.resimemo.data.db.entity.ReceiptItemEntity
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.search.SearchPeriodPreset
import com.mttakao.resimemo.domain.search.SearchQuery
import com.mttakao.resimemo.domain.search.SearchResultType
import com.mttakao.resimemo.domain.search.SearchTarget
import com.mttakao.resimemo.ui.screens.search.SearchUiState
import com.mttakao.resimemo.util.DateUtils
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
class SearchRepositoryTest {

    private lateinit var db: ResiMemoDatabase
    private lateinit var searchRepository: SearchRepository
    private lateinit var receiptRepository: ReceiptRepository
    private lateinit var incomeRepository: IncomeRepository
    private lateinit var categoryRepository: CategoryRepository

    private var kitchenCategoryId: Long = 0L
    private var salaryCategoryId: Long = 0L
    private var receiptIdJune15: Long = 0L
    private var receiptIdJune26: Long = 0L

    private val nowMillis = dayMillis(2026, Calendar.JUNE, 26)
    private val june15 = dayMillis(2026, Calendar.JUNE, 15)
    private val june26 = dayMillis(2026, Calendar.JUNE, 26)

    @Before
    fun setUp() {
        runBlocking {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        db = androidx.room.Room.inMemoryDatabaseBuilder(context, ResiMemoDatabase::class.java)
            .allowMainThreadQueries()
            .fallbackToDestructiveMigration()
            .build()
        receiptRepository = ReceiptRepository(
            receiptDao = db.receiptDao(),
            storeDao = db.storeDao(),
            productDao = db.productDao()
        )
        categoryRepository = CategoryRepository(db.categoryDao(), receiptRepository)
        incomeRepository = IncomeRepository(db.incomeDao())
        searchRepository = SearchRepository(db.searchDao())

        categoryRepository.ensureInitialCategories()
        val categories = categoryRepository.getAllActiveCategories()
        val index = CategoryIndex(categories)
        kitchenCategoryId = index.resolveCategoryIdFromPath("日用品 > 家庭用品 > キッチン用品")
            ?: index.resolveCategoryIdFromPath("日用品 > 消耗品 > キッチン用品")
            ?: error("kitchen category missing")
        salaryCategoryId = index.resolveCategoryIdFromPath("収入 > 給与 > 給与")!!

        receiptIdJune15 = receiptRepository.saveReceiptWithItems(
            storeName = "ココカラファイン 上北沢店",
            purchasedAt = june15,
            totalAmount = 367,
            note = "ドラッグストア",
            imagePath = null,
            items = listOf(
                ReceiptItemEntity(
                    receiptId = 0,
                    categoryId = kitchenCategoryId,
                    nameRaw = "キュキュットつめかえ用",
                    amount = 367,
                    note = "台所洗剤"
                )
            )
        )
        receiptIdJune26 = receiptRepository.saveReceiptWithItems(
            storeName = "サミット",
            purchasedAt = june26,
            totalAmount = 2204,
            note = "",
            imagePath = null,
            items = listOf(
                ReceiptItemEntity(
                    receiptId = 0,
                    categoryId = kitchenCategoryId,
                    nameRaw = "牛乳",
                    amount = 2204
                )
            )
        )
        incomeRepository.saveIncome(
            title = "給与",
            amount = 200_000,
            receivedAt = june26,
            categoryId = salaryCategoryId,
            memo = "6月給与"
        )
        }
    }

    @Test
    fun search_byStoreName_findsExpenseItem() = runBlocking {
        val results = search(keyword = "ココカラ")
        assertTrue(results.any { it.type == SearchResultType.EXPENSE_ITEM && it.subtitle.contains("ココカラ") })
    }

    @Test
    fun search_byProductName_findsExpenseItem() = runBlocking {
        val results = search(keyword = "キュキュット")
        assertEquals(1, results.count { it.title == "キュキュットつめかえ用" })
    }

    @Test
    fun search_byIncomeTitle_findsIncome() = runBlocking {
        val results = search(keyword = "給与")
        assertTrue(results.any { it.type == SearchResultType.INCOME && it.title == "給与" })
    }

    @Test
    fun search_byMemo_findsExpenseAndIncome() = runBlocking {
        val expenseMemo = search(keyword = "ドラッグストア")
        assertTrue(expenseMemo.any { it.type == SearchResultType.EXPENSE_ITEM })

        val incomeMemo = search(keyword = "6月給与")
        assertTrue(incomeMemo.any { it.type == SearchResultType.INCOME })
    }

    @Test
    fun search_byCategoryName_findsMatchingItems() = runBlocking {
        val results = search(keyword = "キッチン用品")
        assertTrue(results.isNotEmpty())
        assertTrue(results.all { it.categoryPath.contains("キッチン用品") })
    }

    @Test
    fun search_expenseOnly_excludesIncome() = runBlocking {
        val results = search(keyword = "給与", target = SearchTarget.EXPENSE)
        assertTrue(results.none { it.type == SearchResultType.INCOME })
    }

    @Test
    fun search_incomeOnly_excludesExpense() = runBlocking {
        val results = search(keyword = "キュキュット", target = SearchTarget.INCOME)
        assertTrue(results.none { it.type == SearchResultType.EXPENSE_ITEM })
    }

    @Test
    fun search_allTarget_includesBothTypes() = runBlocking {
        val results = search(keyword = "", target = SearchTarget.ALL)
        assertTrue(results.any { it.type == SearchResultType.EXPENSE_ITEM })
        assertTrue(results.any { it.type == SearchResultType.INCOME })
    }

    @Test
    fun search_thisMonth_respectsMonthStartDay() = runBlocking {
        val results = search(
            keyword = "",
            target = SearchTarget.ALL,
            periodPreset = SearchPeriodPreset.THIS_MONTH,
            monthStartDay = 25
        )
        assertTrue(results.any { it.dateMillis == june26 })
        assertFalse(results.any { it.title == "キュキュットつめかえ用" })
    }

    @Test
    fun search_lastMonth_respectsMonthStartDay() = runBlocking {
        val results = search(
            keyword = "",
            target = SearchTarget.EXPENSE,
            periodPreset = SearchPeriodPreset.LAST_MONTH,
            monthStartDay = 25
        )
        assertTrue(results.any { it.title == "キュキュットつめかえ用" })
        assertFalse(results.any { it.title == "牛乳" })
    }

    @Test
    fun search_results_sortedByDateDescending() = runBlocking {
        val results = search(keyword = "")
        val dates = results.map { it.dateMillis }
        assertEquals(dates, dates.sortedDescending())
    }

    @Test
    fun search_expenseResult_includesReceiptIdForNavigation() = runBlocking {
        val results = search(keyword = "キュキュット")
        val item = results.single { it.type == SearchResultType.EXPENSE_ITEM }
        assertEquals(receiptIdJune15, item.receiptId)
        assertNotNull(item.receiptId)
    }

    @Test
    fun search_emptyKeyword_doesNotCrash() = runBlocking {
        val results = search(keyword = "")
        assertTrue(results.isNotEmpty())
    }

    @Test
    fun search_noMatches_returnsEmptyList() = runBlocking {
        val results = search(keyword = "存在しないキーワードXYZ")
        assertTrue(results.isEmpty())
    }

    @Test
    fun searchUiState_showNoResults_whenSearchedWithNoMatches() {
        val state = SearchUiState(
            keyword = "存在しない",
            hasSearched = true,
            results = emptyList()
        )
        assertTrue(state.showNoResults)
    }

    @Test
    fun search_byAmountDigits_findsMatchingExpense() = runBlocking {
        val results = search(keyword = "2204")
        assertTrue(results.any { it.amount == 2204 })
    }

    private suspend fun search(
        keyword: String,
        target: SearchTarget = SearchTarget.ALL,
        periodPreset: SearchPeriodPreset = SearchPeriodPreset.ALL,
        monthStartDay: Int = 1
    ) = searchRepository.search(
        query = SearchQuery(
            keyword = keyword,
            target = target,
            periodPreset = periodPreset
        ),
        categories = categoryRepository.getAllActiveCategories(),
        monthStartDay = monthStartDay,
        nowMillis = nowMillis
    )

    private fun dayMillis(year: Int, month: Int, day: Int): Long =
        DateUtils.startOfDay(
            Calendar.getInstance(Locale.JAPAN).apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        )
}
