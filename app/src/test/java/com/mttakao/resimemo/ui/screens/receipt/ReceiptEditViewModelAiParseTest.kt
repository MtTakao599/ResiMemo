package com.mttakao.resimemo.ui.screens.receipt

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.mttakao.resimemo.data.db.ResiMemoDatabase
import com.mttakao.resimemo.data.preferences.AppPreferences
import com.mttakao.resimemo.data.repository.CategoryRepository
import com.mttakao.resimemo.data.repository.ReceiptRepository
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.ai.DeveloperAiParseTestSupport
import com.mttakao.resimemo.domain.ocr.OcrExtractedData
import com.mttakao.resimemo.domain.ocr.OcrExtractionDebug
import com.mttakao.resimemo.domain.ocr.OcrLineItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 開発者向け HTTP AI 解析の編集画面ステータス表示テスト（debug 専用 UI）。
 * release では [AiParseFeature.isSettingsEnabled] が false のためメッセージは非表示。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ReceiptEditViewModelAiParseTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = UnconfinedTestDispatcher()

    private lateinit var receiptRepository: ReceiptRepository
    private lateinit var categoryRepository: CategoryRepository

    @Before
    fun setUp() {
        DeveloperAiParseTestSupport.enableDeveloperAiParse()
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
        DeveloperAiParseTestSupport.reset()
        Dispatchers.resetMain()
    }

    @Test
    fun aiAdopted_showsStatusMessageOnEditScreen() = runBlocking {
        val ocrData = aiAdoptedOcrData()
        val viewModel = ReceiptEditViewModel(
            receiptRepository = receiptRepository,
            categoryRepository = categoryRepository,
            source = ReceiptEditSource.OcrNew(ocrData, imagePath = null, localOcrData = ocrData)
        )
        assertEquals("AI解析結果を使用しています（β）", viewModel.uiState.value.aiParseStatusMessage)
    }

    @Test
    fun aiRejected_showsFallbackMessage() = runBlocking {
        val ocrData = localOcrData().copy(
            debug = localOcrData().debug.copy(
                aiParseEnabled = true,
                aiParseAttempted = true,
                aiParseAdopted = false,
                aiParseRejectedReason = "合計不整合"
            )
        )
        val viewModel = ReceiptEditViewModel(
            receiptRepository = receiptRepository,
            categoryRepository = categoryRepository,
            source = ReceiptEditSource.OcrNew(ocrData, imagePath = null, localOcrData = ocrData)
        )
        assertEquals(
            "AI解析結果は不整合のため、ローカル解析結果を使用しました",
            viewModel.uiState.value.aiParseStatusMessage
        )
    }

    @Test
    fun aiCategoryPathMatching_assignsCategoryId() = runBlocking {
        categoryRepository.ensureInitialCategories()
        val ocrData = OcrExtractedData(
            rawText = "test",
            storeName = "スーパー",
            purchasedAt = null,
            totalAmount = 199,
            lineItems = listOf(
                OcrLineItem(
                    name = "ブロッコリー",
                    amount = 199,
                    aiCategoryPath = "食費 > 食材 > 野菜"
                )
            ),
            debug = OcrExtractionDebug(aiParseAdopted = true, aiParseEnabled = true)
        )
        val viewModel = ReceiptEditViewModel(
            receiptRepository = receiptRepository,
            categoryRepository = categoryRepository,
            source = ReceiptEditSource.OcrNew(ocrData, imagePath = null, localOcrData = ocrData)
        )
        val state = waitUntilCategoriesApplied(viewModel)
        val categoryId = state.lineItems.single().categoryId
        assertNotNull(categoryId)
        assertEquals("食費 > 食材 > 野菜", CategoryIndex(state.categories).pathLabel(categoryId))
    }

    @Test
    fun aiCategoryPathMismatch_fallsBackToClassifier() = runBlocking {
        categoryRepository.ensureInitialCategories()
        val ocrData = OcrExtractedData(
            rawText = "test",
            storeName = "京王ストア",
            purchasedAt = null,
            totalAmount = 199,
            lineItems = listOf(
                OcrLineItem(
                    name = "ブロッコリー",
                    amount = 199,
                    aiCategoryPath = "存在しない > カテゴリ > パス"
                )
            ),
            debug = OcrExtractionDebug(aiParseAdopted = true, aiParseEnabled = true)
        )
        val viewModel = ReceiptEditViewModel(
            receiptRepository = receiptRepository,
            categoryRepository = categoryRepository,
            source = ReceiptEditSource.OcrNew(ocrData, imagePath = null, localOcrData = ocrData)
        )
        val state = waitUntilCategoriesApplied(viewModel)
        val categoryId = state.lineItems.single().categoryId
        assertNotNull(categoryId)
        assertEquals("食費 > 食材 > 野菜", CategoryIndex(state.categories).pathLabel(categoryId))
    }

    @Test
    fun resolveCategoryId_prefersAiPathOverClassifier() {
        val categories = runBlocking { categoryRepository.ensureInitialCategories(); categoryRepository.getAllActiveCategories() }
        val index = CategoryIndex(categories)
        val id = ReceiptEditViewModel.resolveCategoryId(
            aiCategoryPath = "食費 > 食材 > 肉",
            productName = "ブロッコリー",
            storeName = "店",
            index = index
        )
        assertNotNull(id)
        assertEquals("食費 > 食材 > 肉", index.pathLabel(id))
    }

    private fun aiAdoptedOcrData(): OcrExtractedData =
        OcrExtractedData(
            rawText = "AI採用テスト",
            storeName = "AI店",
            purchasedAt = null,
            totalAmount = 440,
            subtotalAmount = 400,
            taxAmount = 40,
            lineItems = listOf(OcrLineItem(name = "商品", amount = 440)),
            debug = OcrExtractionDebug(
                aiParseEnabled = true,
                aiParseAttempted = true,
                aiParseSucceeded = true,
                aiParseAdopted = true
            )
        )

    private fun localOcrData(): OcrExtractedData =
        OcrExtractedData(
            rawText = "local",
            storeName = "ローカル店",
            purchasedAt = null,
            totalAmount = 100,
            lineItems = listOf(OcrLineItem(name = "商品", amount = 100))
        )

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
