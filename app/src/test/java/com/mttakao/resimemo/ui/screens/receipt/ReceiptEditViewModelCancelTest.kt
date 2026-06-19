package com.mttakao.resimemo.ui.screens.receipt

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
class ReceiptEditViewModelCancelTest {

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
            com.mttakao.resimemo.data.db.ResiMemoDatabase::class.java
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
    fun cancelWithoutChanges_navigatesWithoutDialog() = runBlocking {
        val receiptId = saveSampleReceipt()
        val viewModel = ReceiptEditViewModel(
            receiptRepository = receiptRepository,
            categoryRepository = categoryRepository,
            source = ReceiptEditSource.Existing(receiptId)
        )
        waitUntilLoaded(viewModel)

        var navigated = false
        viewModel.requestCancel { navigated = true }

        assertTrue(navigated)
        assertFalse(viewModel.uiState.value.showDiscardConfirm)
        assertNotNull(receiptRepository.getReceiptWithItems(receiptId))
    }

    @Test
    fun cancelWithChanges_showsDiscardDialog() = runBlocking {
        val receiptId = saveSampleReceipt()
        val viewModel = ReceiptEditViewModel(
            receiptRepository = receiptRepository,
            categoryRepository = categoryRepository,
            source = ReceiptEditSource.Existing(receiptId)
        )
        waitUntilLoaded(viewModel)

        viewModel.updateStoreName("変更後店舗")
        var navigated = false
        viewModel.requestCancel { navigated = true }

        assertFalse(navigated)
        assertTrue(viewModel.uiState.value.showDiscardConfirm)
    }

    @Test
    fun cancelWithChanges_afterDiscard_doesNotUpdateDatabase() = runBlocking {
        val receiptId = saveSampleReceipt()
        val before = receiptRepository.getReceiptWithItems(receiptId)!!.receipt.storeName
        val viewModel = ReceiptEditViewModel(
            receiptRepository = receiptRepository,
            categoryRepository = categoryRepository,
            source = ReceiptEditSource.Existing(receiptId)
        )
        waitUntilLoaded(viewModel)

        viewModel.updateStoreName("変更後店舗")
        viewModel.confirmDiscard {}

        val after = receiptRepository.getReceiptWithItems(receiptId)!!.receipt.storeName
        assertTrue(before == after)
    }

    private suspend fun saveSampleReceipt(): Long {
        val purchasedAt = Calendar.getInstance(Locale.JAPAN).apply {
            set(2026, Calendar.JUNE, 7, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return receiptRepository.saveReceiptWithItems(
            storeName = "オオゼキ",
            purchasedAt = purchasedAt,
            totalAmount = 2145,
            taxAmount = 158,
            note = "",
            imagePath = null,
            items = listOf(
                ReceiptItemEntity(
                    receiptId = 0,
                    nameRaw = "牛乳",
                    amount = 615
                )
            )
        )
    }

    private suspend fun waitUntilLoaded(viewModel: ReceiptEditViewModel) {
        repeat(50) {
            val state = viewModel.uiState.value
            if (!state.isLoading && state.storeName == "オオゼキ") return
            delay(10)
        }
        error("ViewModel did not load in time: ${viewModel.uiState.value}")
    }
}
