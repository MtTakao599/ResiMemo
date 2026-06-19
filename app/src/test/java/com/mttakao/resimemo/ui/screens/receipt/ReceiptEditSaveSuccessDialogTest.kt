package com.mttakao.resimemo.ui.screens.receipt

import android.app.Application
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.mttakao.resimemo.data.db.ResiMemoDatabase
import com.mttakao.resimemo.data.repository.CategoryRepository
import com.mttakao.resimemo.data.repository.ReceiptRepository
import com.mttakao.resimemo.domain.ocr.OcrExtractedData
import com.mttakao.resimemo.domain.ocr.OcrLineItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class ReceiptEditSaveSuccessDialogTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    @get:Rule
    val composeRule = createComposeRule()

    private var database: ResiMemoDatabase? = null
    private lateinit var receiptRepository: ReceiptRepository
    private lateinit var categoryRepository: CategoryRepository

    @After
    fun tearDown() {
        composeRule.waitForIdle()
        runBlocking {
            database?.let { db ->
                db.close()
            }
        }
        database = null
    }

    private fun ensureRepositories() {
        if (::receiptRepository.isInitialized) return
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(context, ResiMemoDatabase::class.java)
            .allowMainThreadQueries()
            .fallbackToDestructiveMigration()
            .build()
        database = db
        receiptRepository = ReceiptRepository(
            receiptDao = db.receiptDao(),
            storeDao = db.storeDao(),
            productDao = db.productDao()
        )
        categoryRepository = CategoryRepository(db.categoryDao(), receiptRepository)
    }

    @Test
    fun newOcrSave_navigatesHomeAutomatically() {
        runBlocking {
            val viewModel = createNewOcrViewModel()
            viewModel.save(onSuccess = {})

            var savedId: Long? = null
            var navigatedHome = false
            composeRule.setContent {
                MaterialTheme {
                    ReceiptEditScreen(
                        viewModel = viewModel,
                        onCancel = {},
                        onSaved = { savedId = it },
                        onGoHome = { navigatedHome = true }
                    )
                }
            }
            composeRule.waitForIdle()
            assertTrue(navigatedHome)
            assertTrue(savedId != null)
            assertTrue(composeRule.onAllNodesWithText("続けて撮影").fetchSemanticsNodes().isEmpty())
            assertTrue(composeRule.onAllNodesWithText("保存しました").fetchSemanticsNodes().isEmpty())
        }
    }

    @Test
    fun existingEdit_doesNotNavigateHomeOnSave() {
        runBlocking {
            ensureRepositories()
            val receiptId = saveSampleReceipt()
            val viewModel = ReceiptEditViewModel(
                receiptRepository = receiptRepository,
                categoryRepository = categoryRepository,
                source = ReceiptEditSource.Existing(receiptId)
            )
            for (i in 0 until 50) {
                if (!viewModel.uiState.value.isLoading) break
                delay(10)
            }

            var savedId: Long? = null
            var navigatedHome = false
            viewModel.save(onSuccess = { savedId = it })

            composeRule.setContent {
                MaterialTheme {
                    ReceiptEditScreen(
                        viewModel = viewModel,
                        onCancel = {},
                        onSaved = { savedId = it },
                        onGoHome = { navigatedHome = true },
                        simplifiedMode = true
                    )
                }
            }
            composeRule.waitForIdle()
            assertEquals(receiptId, savedId)
            assertTrue(!navigatedHome)
        }
    }

    private fun createNewOcrViewModel(): ReceiptEditViewModel {
        ensureRepositories()
        val ocrData = OcrExtractedData(
            rawText = "test",
            storeName = "テスト店",
            purchasedAt = samplePurchasedAtMillis(),
            totalAmount = 500,
            lineItems = listOf(OcrLineItem(name = "商品A", amount = 500))
        )
        return ReceiptEditViewModel(
            receiptRepository = receiptRepository,
            categoryRepository = categoryRepository,
            source = ReceiptEditSource.OcrNew(ocrData, imagePath = null, localOcrData = ocrData)
        )
    }

    private suspend fun saveSampleReceipt(): Long =
        receiptRepository.saveReceiptWithItems(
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

    private fun samplePurchasedAtMillis(): Long {
        val cal = Calendar.getInstance(Locale.JAPAN).apply {
            set(2026, Calendar.JUNE, 12, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }
}
