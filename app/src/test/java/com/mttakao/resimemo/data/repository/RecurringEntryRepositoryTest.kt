package com.mttakao.resimemo.data.repository

import com.mttakao.resimemo.data.db.ResiMemoDatabase
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.ReceiptListRowEntity
import com.mttakao.resimemo.data.preferences.AppPreferences
import com.mttakao.resimemo.domain.backup.BackupParseResult
import com.mttakao.resimemo.domain.calendar.DailyBalanceAggregator
import com.mttakao.resimemo.domain.recurring.RecurringDateCalculator
import com.mttakao.resimemo.domain.recurring.RecurringEntryDefaults
import com.mttakao.resimemo.domain.recurring.RecurringEntryListBuilder
import com.mttakao.resimemo.domain.recurring.RecurringEntryType
import com.mttakao.resimemo.util.DateUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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
class RecurringEntryRepositoryTest {

    private lateinit var database: ResiMemoDatabase
    private lateinit var recurringEntryRepository: RecurringEntryRepository
    private lateinit var receiptRepository: ReceiptRepository
    private lateinit var incomeRepository: IncomeRepository
    private lateinit var backupRepository: BackupRepository

    private val yearMonth = "2026-06"
    private val expenseCategoryId = 3L
    private val incomeCategoryId = 1L

    @Before
    fun setUp() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        database = androidx.room.Room.inMemoryDatabaseBuilder(context, ResiMemoDatabase::class.java)
            .allowMainThreadQueries()
            .fallbackToDestructiveMigration()
            .build()
        receiptRepository = ReceiptRepository(
            receiptDao = database.receiptDao(),
            storeDao = database.storeDao(),
            productDao = database.productDao()
        )
        incomeRepository = IncomeRepository(database.incomeDao(), database.recurringOccurrenceDao())
        recurringEntryRepository = RecurringEntryRepository(
            templateDao = database.recurringTemplateDao(),
            occurrenceDao = database.recurringOccurrenceDao(),
            receiptRepository = receiptRepository,
            incomeRepository = incomeRepository
        )
        backupRepository = BackupRepository(
            backupDao = database.backupDao(),
            categoryDao = database.categoryDao(),
            preferences = AppPreferences(context),
            filesDir = context.filesDir
        )
        runBlocking { seedCategories() }
    }

    @Test
    fun saveTemplate_createsExpenseTemplate() = runBlocking {
        val id = recurringEntryRepository.saveTemplate(
            type = RecurringEntryType.EXPENSE,
            title = "家賃",
            amount = 80_000,
            categoryId = expenseCategoryId,
            dayOfMonth = 25,
            memo = "",
            isActive = true
        )
        val template = recurringEntryRepository.getTemplateById(id)
        assertEquals("expense", template?.type)
        assertEquals("家賃", template?.title)
        assertEquals(80_000, template?.amount)
    }

    @Test
    fun saveTemplate_createsIncomeTemplate() = runBlocking {
        val id = recurringEntryRepository.saveTemplate(
            type = RecurringEntryType.INCOME,
            title = "給与",
            amount = 200_000,
            categoryId = incomeCategoryId,
            dayOfMonth = 25,
            memo = "",
            isActive = true
        )
        val template = recurringEntryRepository.getTemplateById(id)
        assertEquals("income", template?.type)
        assertEquals("給与", template?.title)
    }

    @Test
    fun partition_showsUnregisteredTemplateAsCandidate() = runBlocking {
        val templateId = createExpenseTemplate()
        val templates = recurringEntryRepository.getAllTemplatesSync()
        val occurrences = recurringEntryRepository.observeOccurrencesForMonth(yearMonth).first()
        val partition = RecurringEntryListBuilder.partitionForMonth(templates, occurrences, yearMonth)
        assertEquals(1, partition.candidates.size)
        assertEquals(templateId, partition.candidates.single().template.id)
        assertTrue(partition.registered.isEmpty())
    }

    @Test
    fun registerForMonth_createsExpenseReceiptAndOccurrence() = runBlocking {
        val templateId = createExpenseTemplate()
        val result = recurringEntryRepository.registerForMonth(templateId, yearMonth)
        assertTrue(result is RegisterRecurringMonthResult.Success)

        val receipts = database.backupDao().getAllReceiptsSync()
        assertEquals(1, receipts.size)
        assertEquals("家賃", receipts.single().storeName)
        assertEquals(80_000, receipts.single().totalAmount)
        assertTrue(receipts.single().note.contains(RecurringEntryDefaults.GENERATED_NOTE))

        val items = database.backupDao().getAllReceiptItemsSync()
        assertEquals(1, items.size)
        assertEquals("家賃", items.single().nameRaw)
        assertEquals(expenseCategoryId, items.single().categoryId)

        val occurrences = database.recurringOccurrenceDao().getForMonth(yearMonth)
        assertEquals(1, occurrences.size)
        assertEquals(templateId, occurrences.single().templateId)
        assertEquals(receipts.single().id, occurrences.single().generatedReceiptId)
    }

    @Test
    fun registerForMonth_createsIncomeAndOccurrence() = runBlocking {
        val templateId = createIncomeTemplate()
        val result = recurringEntryRepository.registerForMonth(templateId, yearMonth)
        assertTrue(result is RegisterRecurringMonthResult.Success)

        val incomes = database.backupDao().getAllIncomesSync()
        assertEquals(1, incomes.size)
        assertEquals("給与", incomes.single().title)
        assertEquals(200_000, incomes.single().amount)
        assertTrue(incomes.single().memo.contains(RecurringEntryDefaults.GENERATED_NOTE))

        val occurrences = database.recurringOccurrenceDao().getForMonth(yearMonth)
        assertEquals(incomes.single().id, occurrences.single().generatedIncomeId)
    }

    @Test
    fun registerForMonth_preventsDuplicateRegistration() = runBlocking {
        val templateId = createExpenseTemplate()
        assertTrue(recurringEntryRepository.registerForMonth(templateId, yearMonth) is RegisterRecurringMonthResult.Success)
        assertEquals(
            RegisterRecurringMonthResult.AlreadyRegistered,
            recurringEntryRepository.registerForMonth(templateId, yearMonth)
        )
        assertEquals(1, database.backupDao().getAllReceiptsSync().size)
    }

    @Test
    fun inactiveTemplate_isExcludedFromCandidates() = runBlocking {
        val templateId = createExpenseTemplate()
        recurringEntryRepository.setTemplateActive(templateId, false)
        val partition = RecurringEntryListBuilder.partitionForMonth(
            recurringEntryRepository.getAllTemplatesSync(),
            emptyList(),
            yearMonth
        )
        assertTrue(partition.candidates.isEmpty())
    }

    @Test
    fun reactivatedTemplate_returnsToCandidates() = runBlocking {
        val templateId = createExpenseTemplate()
        recurringEntryRepository.setTemplateActive(templateId, false)
        recurringEntryRepository.setTemplateActive(templateId, true)
        val partition = RecurringEntryListBuilder.partitionForMonth(
            recurringEntryRepository.getAllTemplatesSync(),
            emptyList(),
            yearMonth
        )
        assertEquals(1, partition.candidates.size)
    }

    @Test
    fun updateTemplate_doesNotChangeGeneratedRecords() = runBlocking {
        val templateId = createExpenseTemplate()
        recurringEntryRepository.registerForMonth(templateId, yearMonth)
        recurringEntryRepository.updateTemplate(
            id = templateId,
            title = "家賃（更新後）",
            amount = 90_000,
            categoryId = expenseCategoryId,
            dayOfMonth = 28,
            memo = "更新",
            isActive = true
        )
        val receipt = database.backupDao().getAllReceiptsSync().single()
        assertEquals("家賃", receipt.storeName)
        assertEquals(80_000, receipt.totalAmount)
    }

    @Test
    fun backup_includesRecurringData() = runBlocking {
        val templateId = createExpenseTemplate()
        recurringEntryRepository.registerForMonth(templateId, yearMonth)
        val json = backupRepository.exportJson()
        val root = org.json.JSONObject(json)
        assertEquals(2, root.getInt("schemaVersion"))
        assertEquals(1, root.getJSONArray("recurringTemplates").length())
        assertEquals(1, root.getJSONArray("recurringOccurrences").length())
    }

    @Test
    fun restore_schemaVersion2_preservesOccurrenceState() = runBlocking {
        val templateId = createExpenseTemplate()
        recurringEntryRepository.registerForMonth(templateId, yearMonth)
        val document = (backupRepository.parseJson(backupRepository.exportJson()) as BackupParseResult.Success).document
        database.close()
        setUp()
        backupRepository.restore(document)

        assertEquals(1, database.recurringTemplateDao().getAllSync().size)
        assertEquals(1, database.recurringOccurrenceDao().getForMonth(yearMonth).size)
        assertEquals(
            RegisterRecurringMonthResult.AlreadyRegistered,
            recurringEntryRepository.registerForMonth(
                database.recurringTemplateDao().getAllSync().single().id,
                yearMonth
            )
        )
    }

    @Test
    fun generatedExpense_reflectsInMonthlyAndCalendarAggregation() = runBlocking {
        val templateId = createExpenseTemplate()
        recurringEntryRepository.registerForMonth(templateId, yearMonth)
        val date = RecurringDateCalculator.resolveDateForMonth(yearMonth, 25)
        val monthStart = DateUtils.startOfMonth(date)
        val monthEnd = DateUtils.endOfMonth(date)

        val total = receiptRepository.observeTotalInRange(monthStart, monthEnd).first()
        assertEquals(80_000, total)

        val receipts = receiptRepository.observeReceiptListInRange(monthStart, monthEnd).first()
        val incomes = incomeRepository.getInRange(monthStart, monthEnd)
        val dayBalance = DailyBalanceAggregator.aggregateByDay(receipts, incomes)
            .getValue(DateUtils.startOfDay(date))
        assertEquals(80_000, dayBalance.expenseTotal)
        assertEquals(1, dayBalance.receiptCount)
    }

    @Test
    fun generatedIncome_reflectsInMonthlyAndCalendarAggregation() = runBlocking {
        val templateId = createIncomeTemplate()
        recurringEntryRepository.registerForMonth(templateId, yearMonth)
        val date = RecurringDateCalculator.resolveDateForMonth(yearMonth, 25)
        val monthStart = DateUtils.startOfMonth(date)
        val monthEnd = DateUtils.endOfMonth(date)

        val total = incomeRepository.observeTotalInRange(monthStart, monthEnd).first()
        assertEquals(200_000, total)

        val receipts = receiptRepository.observeReceiptListInRange(monthStart, monthEnd).first()
        val incomes = incomeRepository.getInRange(monthStart, monthEnd)
        val dayBalance = DailyBalanceAggregator.aggregateByDay(receipts, incomes)
            .getValue(DateUtils.startOfDay(date))
        assertEquals(200_000, dayBalance.incomeTotal)
        assertEquals(1, dayBalance.incomeCount)
    }

    private suspend fun seedCategories() {
        database.backupDao().insertCategories(
            listOf(
                CategoryEntity(id = 1, name = "収入", parentId = null, sortOrder = 0, isActive = true),
                CategoryEntity(id = 2, name = "住居", parentId = null, sortOrder = 1, isActive = true),
                CategoryEntity(id = 3, name = "家賃", parentId = 2, sortOrder = 0, isActive = true)
            )
        )
    }

    private suspend fun createExpenseTemplate(): Long =
        recurringEntryRepository.saveTemplate(
            type = RecurringEntryType.EXPENSE,
            title = "家賃",
            amount = 80_000,
            categoryId = expenseCategoryId,
            dayOfMonth = 25,
            memo = "",
            isActive = true
        )

    @Test
    fun editGeneratedIncome_doesNotChangeTemplate() = runBlocking {
        val templateId = createIncomeTemplate()
        recurringEntryRepository.registerForMonth(templateId, yearMonth)
        val incomeId = database.backupDao().getAllIncomesSync().single().id

        incomeRepository.updateIncome(
            id = incomeId,
            title = "給与",
            amount = 210_000,
            receivedAt = RecurringDateCalculator.resolveDateForMonth(yearMonth, 25),
            categoryId = incomeCategoryId,
            memo = "編集済み"
        )

        val template = recurringEntryRepository.getTemplateById(templateId)
        assertEquals(200_000, template?.amount)
        assertEquals(210_000, incomeRepository.getIncomeById(incomeId)?.amount)
    }

    @Test
    fun deleteGeneratedIncome_removesRecurringOccurrence() = runBlocking {
        val templateId = createIncomeTemplate()
        recurringEntryRepository.registerForMonth(templateId, yearMonth)
        val incomeId = database.backupDao().getAllIncomesSync().single().id

        assertTrue(incomeRepository.deleteIncome(incomeId))
        assertTrue(database.recurringOccurrenceDao().getForMonth(yearMonth).isEmpty())
    }

    @Test
    fun deleteGeneratedIncome_returnsTemplateToCandidates() = runBlocking {
        val templateId = createIncomeTemplate()
        recurringEntryRepository.registerForMonth(templateId, yearMonth)
        val incomeId = database.backupDao().getAllIncomesSync().single().id

        incomeRepository.deleteIncome(incomeId)

        val partition = RecurringEntryListBuilder.partitionForMonth(
            recurringEntryRepository.getAllTemplatesSync(),
            database.recurringOccurrenceDao().getForMonth(yearMonth),
            yearMonth
        )
        assertEquals(1, partition.candidates.size)
        assertEquals(templateId, partition.candidates.single().template.id)
        assertTrue(partition.registered.isEmpty())
    }

    private suspend fun createIncomeTemplate(): Long =
        recurringEntryRepository.saveTemplate(
            type = RecurringEntryType.INCOME,
            title = "給与",
            amount = 200_000,
            categoryId = incomeCategoryId,
            dayOfMonth = 25,
            memo = "",
            isActive = true
        )
}
