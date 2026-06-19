package com.mttakao.resimemo.ui.screens.receipt

import android.app.Application
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.mttakao.resimemo.data.repository.CategoryRepository
import com.mttakao.resimemo.data.repository.ReceiptRepository
import com.mttakao.resimemo.domain.ocr.OcrExtractedData
import com.mttakao.resimemo.domain.ocr.OcrLineItem
import com.mttakao.resimemo.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class ReceiptEditViewModelSaveSuccessTest {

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
    fun newOcrSave_setsSavedReceiptIdWithoutCallingOnSuccess() = runBlocking {
        val viewModel = createNewOcrViewModel()
        waitUntilReady(viewModel)

        var onSuccessCalled = false
        viewModel.save(onSuccess = { onSuccessCalled = true })

        val state = viewModel.uiState.value
        assertFalse(onSuccessCalled)
        assertNotNull(state.savedReceiptId)
        assertFalse(state.isSaving)
    }

    @Test
    fun existingSave_callsOnSuccessWithoutSavedReceiptId() = runBlocking {
        val receiptId = saveSampleReceipt()
        val viewModel = ReceiptEditViewModel(
            receiptRepository = receiptRepository,
            categoryRepository = categoryRepository,
            source = ReceiptEditSource.Existing(receiptId)
        )
        waitUntilLoaded(viewModel)

        var savedId: Long? = null
        viewModel.save(onSuccess = { savedId = it })

        val state = viewModel.uiState.value
        assertEquals(receiptId, savedId)
        assertNull(state.savedReceiptId)
        assertFalse(state.isSaving)
    }

    @Test
    fun cannotDoubleSaveWhileSavingOrAfterSuccess() = runBlocking {
        val viewModel = createNewOcrViewModel()
        waitUntilReady(viewModel)

        viewModel.save(onSuccess = {})
        val firstId = viewModel.uiState.value.savedReceiptId
        assertNotNull(firstId)

        var secondSuccess = false
        viewModel.save(onSuccess = { secondSuccess = true })
        assertFalse(secondSuccess)
        assertEquals(firstId, viewModel.uiState.value.savedReceiptId)
    }

    private fun createNewOcrViewModel(): ReceiptEditViewModel {
        val ocrData = sampleOcrData()
        return ReceiptEditViewModel(
            receiptRepository = receiptRepository,
            categoryRepository = categoryRepository,
            source = ReceiptEditSource.OcrNew(ocrData, imagePath = null, localOcrData = ocrData)
        )
    }

    private fun sampleOcrData(): OcrExtractedData =
        OcrExtractedData(
            rawText = "test",
            storeName = "テスト店",
            purchasedAt = samplePurchasedAtMillis(),
            totalAmount = 500,
            lineItems = listOf(OcrLineItem(name = "商品A", amount = 500))
        )

    private fun samplePurchasedAtMillis(): Long {
        val cal = Calendar.getInstance(Locale.JAPAN).apply {
            set(2026, Calendar.JUNE, 12, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private suspend fun saveSampleReceipt(): Long {
        return receiptRepository.saveReceiptWithItems(
            storeName = "既存店",
            purchasedAt = samplePurchasedAtMillis(),
            totalAmount = 300,
            taxAmount = null,
            note = "",
            imagePath = null,
            items = listOf(
                com.mttakao.resimemo.data.db.entity.ReceiptItemEntity(
                    receiptId = 0,
                    nameRaw = "商品",
                    amount = 300
                )
            )
        )
    }

    private suspend fun waitUntilReady(viewModel: ReceiptEditViewModel) {
        repeat(50) {
            val state = viewModel.uiState.value
            if (state.totalAmountText.isNotBlank() && state.dateText.isNotBlank()) return
            delay(10)
        }
        error("ViewModel not ready: ${viewModel.uiState.value}")
    }

    private suspend fun waitUntilLoaded(viewModel: ReceiptEditViewModel) {
        repeat(50) {
            if (!viewModel.uiState.value.isLoading) return
            delay(10)
        }
        error("ViewModel did not load in time")
    }
}
