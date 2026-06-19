package com.mttakao.resimemo.ui.screens.receipt

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.mttakao.resimemo.data.db.ResiMemoDatabase
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.ReceiptItemEntity
import com.mttakao.resimemo.data.repository.CategoryRepository
import com.mttakao.resimemo.data.repository.ReceiptRepository
import com.mttakao.resimemo.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ReceiptDetailViewModelLoadTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = UnconfinedTestDispatcher()

    private lateinit var receiptRepository: ReceiptRepository
    private lateinit var categoryRepository: CategoryRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            ResiMemoDatabase::class.java
        )
            .allowMainThreadQueries()
            .fallbackToDestructiveMigration()
            .build()
        receiptRepository = ReceiptRepository(
            receiptDao = db.receiptDao(),
            storeDao = db.storeDao(),
            productDao = db.productDao()
        )
        categoryRepository = CategoryRepository(db.categoryDao(), receiptRepository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun loadReceipt_missingImagePathDoesNotCrash() = runBlocking {
        categoryRepository.ensureInitialCategories()
        val receiptId = receiptRepository.saveReceiptWithItems(
            storeName = "テスト店",
            purchasedAt = DateUtils.startOfDay(
                Calendar.getInstance(Locale.JAPAN).apply {
                    set(2026, Calendar.JUNE, 7, 12, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
            ),
            totalAmount = 500,
            taxAmount = null,
            note = "",
            imagePath = "/data/data/com.example/files/receipt_images/missing.jpg",
            items = listOf(
                ReceiptItemEntity(
                    receiptId = 0,
                    categoryId = null,
                    nameRaw = "テスト商品",
                    amount = 500
                )
            )
        )

        val viewModel = ReceiptDetailViewModel(
            receiptRepository = receiptRepository,
            categoryRepository = categoryRepository,
            receiptId = receiptId
        )
        val state = waitUntilLoaded(viewModel)

        assertEquals("テスト店", state.storeName)
        assertEquals(null, state.errorMessage)
    }

    @Test
    fun loadReceipt_showsCategoryLabel() = runBlocking {
        categoryRepository.ensureInitialCategories()
        val categories = categoryRepository.getAllActiveCategories()
        val categoryId = findMinorCategoryId(categories, "食費", "食材", "豆腐・大豆製品")
        val receiptId = saveReceipt(
            items = listOf(
                ReceiptItemEntity(
                    receiptId = 0,
                    categoryId = categoryId,
                    nameRaw = "木綿豆腐",
                    amount = 98
                )
            )
        )

        val viewModel = ReceiptDetailViewModel(
            receiptRepository = receiptRepository,
            categoryRepository = categoryRepository,
            receiptId = receiptId
        )
        val state = waitUntilLoaded(viewModel)

        assertEquals("食費 > 食材 > 豆腐・大豆製品", state.lineItems.single().categoryLabel)
    }

    @Test
    fun loadReceipt_backfillsNullCategoryAndShowsLabel() = runBlocking {
        categoryRepository.ensureInitialCategories()
        val receiptId = saveReceipt(
            items = listOf(
                ReceiptItemEntity(
                    receiptId = 0,
                    categoryId = null,
                    nameRaw = "特濃調製豆乳",
                    amount = 615
                )
            )
        )

        val viewModel = ReceiptDetailViewModel(
            receiptRepository = receiptRepository,
            categoryRepository = categoryRepository,
            receiptId = receiptId
        )
        val state = waitUntilLoaded(viewModel)

        assertTrue(state.lineItems.single().categoryLabel.contains("豆腐・大豆製品"))
    }

    @Test
    fun loadReceipt_nullCategoryShowsUnsetLabel() = runBlocking {
        categoryRepository.ensureInitialCategories()
        val receiptId = saveReceipt(
            items = listOf(
                ReceiptItemEntity(
                    receiptId = 0,
                    categoryId = null,
                    nameRaw = "zzz_unknown_product_xyz",
                    amount = 100
                )
            )
        )

        val viewModel = ReceiptDetailViewModel(
            receiptRepository = receiptRepository,
            categoryRepository = categoryRepository,
            receiptId = receiptId
        )
        val state = waitUntilLoaded(viewModel)

        assertEquals("カテゴリ未設定", state.lineItems.single().categoryLabel)
    }

    private suspend fun saveReceipt(items: List<ReceiptItemEntity>): Long {
        val purchasedAt = DateUtils.startOfDay(
            Calendar.getInstance(Locale.JAPAN).apply {
                set(2026, Calendar.JUNE, 7, 12, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        )
        return receiptRepository.saveReceiptWithItems(
            storeName = "オオゼキ",
            purchasedAt = purchasedAt,
            totalAmount = items.sumOf { it.amount },
            taxAmount = null,
            note = "",
            imagePath = null,
            items = items
        )
    }

    private suspend fun waitUntilLoaded(viewModel: ReceiptDetailViewModel): ReceiptDetailUiState {
        repeat(50) {
            val state = viewModel.uiState.value
            if (!state.isLoading && state.lineItems.isNotEmpty()) return state
            delay(10)
        }
        error("ViewModel did not load in time: ${viewModel.uiState.value}")
    }

    private fun findMinorCategoryId(
        all: List<CategoryEntity>,
        majorName: String,
        middleName: String,
        minorName: String
    ): Long {
        val major = all.first { it.name == majorName && it.parentId == null }
        val middle = all.first { it.name == middleName && it.parentId == major.id }
        return all.first { it.name == minorName && it.parentId == middle.id }.id
    }
}
