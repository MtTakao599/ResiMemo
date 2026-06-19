package com.mttakao.resimemo.ui.screens.receipt

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.mttakao.resimemo.data.db.ResiMemoDatabase
import com.mttakao.resimemo.data.repository.CategoryRepository
import com.mttakao.resimemo.data.repository.ReceiptRepository
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.ocr.OcrExtractor
import com.mttakao.resimemo.domain.ocr.OcrExtractedData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ReceiptEditViewModelOcrCategoryTest {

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
    fun ocrNew_keioBroccoli_assignsVegetableCategory() = runBlocking {
        categoryRepository.ensureInitialCategories()
        val ocrData = keioBroccoliOcrData()

        val viewModel = ReceiptEditViewModel(
            receiptRepository = receiptRepository,
            categoryRepository = categoryRepository,
            source = ReceiptEditSource.OcrNew(ocrData, imagePath = null, localOcrData = ocrData)
        )
        val state = waitUntilCategoriesApplied(viewModel)
        val index = CategoryIndex(state.categories)
        val categoryId = state.lineItems.single().categoryId

        assertEquals("ブロッコリー", state.lineItems.single().name)
        assertNotNull(categoryId)
        assertEquals("食費 > 食材 > 野菜", index.pathLabel(categoryId))
    }

    private fun keioBroccoliOcrData(): OcrExtractedData {
        val raw = """
            京王ストア
            八幡山 店
            買No00000354
            ※33 ブロッコリー ¥199
            小計 ¥199
            外8% ¥15
            合計 ¥214
        """.trimIndent()
        return OcrExtractor.extract(raw)
    }

    private suspend fun waitUntilCategoriesApplied(viewModel: ReceiptEditViewModel): ReceiptEditUiState {
        repeat(50) {
            val state = viewModel.uiState.value
            if (state.categories.isNotEmpty() && state.lineItems.isNotEmpty()) {
                return state
            }
            delay(10)
        }
        error("ViewModel did not apply categories in time: ${viewModel.uiState.value}")
    }
}
