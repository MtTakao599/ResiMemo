package com.mttakao.resimemo.data.repository

import com.mttakao.resimemo.data.db.ResiMemoDatabase
import com.mttakao.resimemo.domain.backup.BackupParseResult
import com.mttakao.resimemo.domain.calendar.DailyBalanceAggregator
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.export.MonthlyAggregationCalculator
import com.mttakao.resimemo.domain.search.SearchQuery
import com.mttakao.resimemo.domain.search.SearchTarget
import com.mttakao.resimemo.ui.navigation.Routes
import com.mttakao.resimemo.ui.screens.calendar.CalendarViewModel
import com.mttakao.resimemo.ui.screens.daily.DailyEntry
import com.mttakao.resimemo.ui.screens.daily.DailyListViewModel
import com.mttakao.resimemo.ui.screens.income.IncomeEntryViewModel
import com.mttakao.resimemo.util.DateUtils
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
class IncomeRepositoryTest {

    private lateinit var db: ResiMemoDatabase
    private lateinit var incomeRepository: IncomeRepository
    private lateinit var categoryRepository: CategoryRepository
    private lateinit var searchRepository: SearchRepository
    private lateinit var backupRepository: BackupRepository
    private var salaryCategoryId: Long = 0L
    private var otherIncomeCategoryId: Long = 0L

    @Before
    fun setUp() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        db = androidx.room.Room.inMemoryDatabaseBuilder(context, ResiMemoDatabase::class.java)
            .allowMainThreadQueries()
            .fallbackToDestructiveMigration()
            .build()
        val receiptRepository = ReceiptRepository(
            receiptDao = db.receiptDao(),
            storeDao = db.storeDao(),
            productDao = db.productDao()
        )
        categoryRepository = CategoryRepository(db.categoryDao(), receiptRepository)
        incomeRepository = IncomeRepository(db.incomeDao(), db.recurringOccurrenceDao())
        searchRepository = SearchRepository(db.searchDao())
        backupRepository = BackupRepository(
            backupDao = db.backupDao(),
            categoryDao = db.categoryDao(),
            preferences = com.mttakao.resimemo.data.preferences.AppPreferences(context),
            filesDir = context.filesDir
        )
        runBlocking {
            categoryRepository.ensureInitialCategories()
            val categories = categoryRepository.getAllActiveCategories()
            val index = CategoryIndex(categories)
            salaryCategoryId = index.resolveCategoryIdFromPath("収入 > 給与 > 給与")!!
            otherIncomeCategoryId = index.resolveCategoryIdFromPath("収入 > その他 > その他収入")!!
        }
    }

    @Test
    fun getIncomeById_returnsSavedIncome() = runBlocking {
        val receivedAt = dayMillis(2026, Calendar.JUNE, 25)
        val id = incomeRepository.saveIncome(
            title = "給与",
            amount = 200_000,
            receivedAt = receivedAt,
            categoryId = salaryCategoryId,
            memo = "6月給与"
        )

        val loaded = incomeRepository.getIncomeById(id)

        assertNotNull(loaded)
        assertEquals("給与", loaded?.title)
        assertEquals(200_000, loaded?.amount)
    }

    @Test
    fun updateIncome_changesDate() = runBlocking {
        val id = saveSampleIncome()
        val newDate = dayMillis(2026, Calendar.JUNE, 20)

        assertTrue(
            incomeRepository.updateIncome(
                id = id,
                title = "給与",
                amount = 200_000,
                receivedAt = newDate,
                categoryId = salaryCategoryId,
                memo = ""
            )
        )

        assertEquals(
            DateUtils.startOfDay(newDate),
            DateUtils.startOfDay(incomeRepository.getIncomeById(id)!!.receivedAt)
        )
    }

    @Test
    fun updateIncome_changesTitle() = runBlocking {
        val id = saveSampleIncome()

        incomeRepository.updateIncome(
            id = id,
            title = "賞与",
            amount = 200_000,
            receivedAt = dayMillis(2026, Calendar.JUNE, 25),
            categoryId = salaryCategoryId,
            memo = ""
        )

        assertEquals("賞与", incomeRepository.getIncomeById(id)!!.title)
    }

    @Test
    fun updateIncome_changesAmount() = runBlocking {
        val id = saveSampleIncome()

        incomeRepository.updateIncome(
            id = id,
            title = "給与",
            amount = 210_000,
            receivedAt = dayMillis(2026, Calendar.JUNE, 25),
            categoryId = salaryCategoryId,
            memo = ""
        )

        assertEquals(210_000, incomeRepository.getIncomeById(id)!!.amount)
    }

    @Test
    fun updateIncome_changesCategory() = runBlocking {
        val id = saveSampleIncome()

        incomeRepository.updateIncome(
            id = id,
            title = "給与",
            amount = 200_000,
            receivedAt = dayMillis(2026, Calendar.JUNE, 25),
            categoryId = otherIncomeCategoryId,
            memo = ""
        )

        assertEquals(otherIncomeCategoryId, incomeRepository.getIncomeById(id)!!.categoryId)
    }

    @Test
    fun updateIncome_changesMemo() = runBlocking {
        val id = saveSampleIncome()

        incomeRepository.updateIncome(
            id = id,
            title = "給与",
            amount = 200_000,
            receivedAt = dayMillis(2026, Calendar.JUNE, 25),
            categoryId = salaryCategoryId,
            memo = "更新メモ"
        )

        assertEquals("更新メモ", incomeRepository.getIncomeById(id)!!.memo)
    }

    @Test
    fun saveIncome_persistsPositiveAmount() = runBlocking {
        val receivedAt = dayMillis(2026, Calendar.JUNE, 25)
        val id = incomeRepository.saveIncome(
            title = "給与",
            amount = 200_000,
            receivedAt = receivedAt,
            categoryId = salaryCategoryId,
            memo = "6月給与"
        )

        val monthStart = DateUtils.startOfMonth(receivedAt)
        val monthEnd = DateUtils.endOfMonth(receivedAt)
        val saved = incomeRepository.getInRange(monthStart, monthEnd).single()

        assertTrue(id > 0)
        assertEquals("給与", saved.title)
        assertEquals(200_000, saved.amount)
        assertEquals("6月給与", saved.memo)
    }

    @Test
    fun saveIncome_usesDefaultTitleWhenBlank() = runBlocking {
        val receivedAt = dayMillis(2026, Calendar.JUNE, 25)
        incomeRepository.saveIncome(
            title = "  ",
            amount = 1000,
            receivedAt = receivedAt,
            categoryId = null,
            memo = ""
        )

        val saved = incomeRepository.getInRange(
            DateUtils.startOfMonth(receivedAt),
            DateUtils.endOfMonth(receivedAt)
        ).single()

        assertEquals(IncomeRepository.DEFAULT_TITLE, saved.title)
    }

    @Test
    fun deleteIncome_removesRecord() = runBlocking {
        val id = saveSampleIncome()

        assertTrue(incomeRepository.deleteIncome(id))
        assertNull(incomeRepository.getIncomeById(id))
    }

    @Test
    fun deleteIncome_removesFromMonthlyAggregation() = runBlocking {
        val receivedAt = dayMillis(2026, Calendar.JUNE, 25)
        val id = saveSampleIncome(receivedAt = receivedAt)
        val monthStart = DateUtils.startOfMonth(receivedAt)

        incomeRepository.deleteIncome(id)

        val result = MonthlyAggregationCalculator.compute(
            receipts = emptyList(),
            items = emptyList(),
            categories = emptyList(),
            rangeStartMillis = monthStart,
            incomes = incomeRepository.getInRange(monthStart, DateUtils.endOfMonth(receivedAt))
        )
        assertEquals(0, result.dashboard.incomeTotal)
    }

    @Test
    fun deleteIncome_removesFromCalendarAggregation() = runBlocking {
        val receivedAt = dayMillis(2026, Calendar.JUNE, 25)
        val id = saveSampleIncome(receivedAt = receivedAt)
        val dayStart = DateUtils.startOfDay(receivedAt)

        incomeRepository.deleteIncome(id)

        val detail = CalendarViewModel.buildDayDetail(
            dayStart = dayStart,
            balance = DailyBalanceAggregator.aggregateByDay(emptyList(), emptyList())[dayStart]
        )
        assertTrue(detail.incomes.isEmpty())
        assertEquals(0, detail.incomeTotal)
    }

    @Test
    fun deleteIncome_removesFromSearchResults() = runBlocking {
        val receivedAt = dayMillis(2026, Calendar.JUNE, 25)
        val id = saveSampleIncome(receivedAt = receivedAt, title = "給与")

        incomeRepository.deleteIncome(id)

        val results = searchRepository.search(
            query = SearchQuery(keyword = "給与", target = SearchTarget.INCOME),
            categories = categoryRepository.getAllActiveCategories(),
            monthStartDay = 1
        )
        assertTrue(results.none { it.incomeId == id })
    }

    @Test
    fun dailyListIncomeTap_navigatesToIncomeEditRoute() {
        val incomeId = 42L
        assertEquals("income_edit/42", Routes.incomeEdit(incomeId))
        val groups = DailyListViewModel.buildDailyGroups(
            receipts = emptyList(),
            incomes = listOf(
                com.mttakao.resimemo.data.db.entity.IncomeEntity(
                    id = incomeId,
                    title = "給与",
                    amount = 100_000,
                    receivedAt = dayMillis(2026, Calendar.JUNE, 25),
                    categoryId = salaryCategoryId,
                    memo = "",
                    createdAt = 1L,
                    updatedAt = 1L
                )
            )
        )
        val entry = groups.single().entries.single() as DailyEntry.Income
        assertEquals(incomeId, entry.display.id)
    }

    @Test
    fun calendarIncomeTap_exposesIncomeIdForNavigation() = runBlocking {
        val receivedAt = dayMillis(2026, Calendar.JUNE, 25)
        val id = saveSampleIncome(receivedAt = receivedAt)
        val detail = CalendarViewModel.buildDayDetail(
            dayStart = DateUtils.startOfDay(receivedAt),
            balance = DailyBalanceAggregator.aggregateByDay(
                emptyList(),
                incomeRepository.getInRange(
                    DateUtils.startOfMonth(receivedAt),
                    DateUtils.endOfMonth(receivedAt)
                )
            )[DateUtils.startOfDay(receivedAt)]
        )

        assertEquals(id, detail.incomes.single().id)
        assertEquals(Routes.incomeEdit(id), Routes.incomeEdit(detail.incomes.single().id))
    }

    @Test
    fun searchIncomeTap_exposesIncomeIdForNavigation() = runBlocking {
        val id = saveSampleIncome(title = "給与")
        val results = searchRepository.search(
            query = SearchQuery(keyword = "給与", target = SearchTarget.INCOME),
            categories = categoryRepository.getAllActiveCategories(),
            monthStartDay = 1
        )

        assertEquals(id, results.single().incomeId)
        assertEquals(Routes.incomeEdit(id), Routes.incomeEdit(results.single().incomeId!!))
    }

    @Test
    fun backupAfterEdit_exportsUpdatedValues() = runBlocking {
        val id = saveSampleIncome()
        incomeRepository.updateIncome(
            id = id,
            title = "賞与",
            amount = 250_000,
            receivedAt = dayMillis(2026, Calendar.JUNE, 25),
            categoryId = salaryCategoryId,
            memo = "更新後"
        )

        val json = backupRepository.exportJson()
        val incomes = JSONObject(json).getJSONArray("incomes")
        val exported = incomes.getJSONObject(0)

        assertEquals("賞与", exported.getString("title"))
        assertEquals(250_000, exported.getInt("amount"))
        assertEquals("更新後", exported.getString("memo"))

        val document = (backupRepository.parseJson(json) as BackupParseResult.Success).document
        backupRepository.restore(document)
        val restored = db.backupDao().getAllIncomesSync().single()
        assertEquals("賞与", restored.title)
        assertEquals(250_000, restored.amount)
    }

    @Test
    fun zeroAmount_isRejectedByIncomeEntryViewModel() = runBlocking {
        val viewModel = IncomeEntryViewModel(incomeRepository, categoryRepository)
        viewModel.updateAmount("0")
        var saved = false
        viewModel.save { saved = true }

        assertFalse(saved)
        assertEquals("金額は1円以上で入力してください", viewModel.uiState.value.errorMessage)
    }

    private suspend fun saveSampleIncome(
        receivedAt: Long = dayMillis(2026, Calendar.JUNE, 25),
        title: String = "給与",
        amount: Int = 200_000
    ): Long = incomeRepository.saveIncome(
        title = title,
        amount = amount,
        receivedAt = receivedAt,
        categoryId = salaryCategoryId,
        memo = ""
    )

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
