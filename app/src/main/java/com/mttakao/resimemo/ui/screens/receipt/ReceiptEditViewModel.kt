package com.mttakao.resimemo.ui.screens.receipt

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.ReceiptItemEntity
import com.mttakao.resimemo.data.repository.CategoryRepository
import com.mttakao.resimemo.data.repository.ReceiptRepository
import com.mttakao.resimemo.domain.ai.AiParseFeature
import com.mttakao.resimemo.domain.ai.AiReparseButtonVisibility
import com.mttakao.resimemo.domain.ai.AiParseRuntimeConfig
import com.mttakao.resimemo.domain.ai.ReceiptAiParseRunner
import com.mttakao.resimemo.domain.category.CategoryClassifier
import com.mttakao.resimemo.domain.category.DiscountCategoryRules
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.ocr.OcrExtractedData
import com.mttakao.resimemo.domain.receipt.ReceiptSubtotalChecker
import com.mttakao.resimemo.domain.receipt.ReceiptSubtotalLineItem
import com.mttakao.resimemo.domain.receipt.ReceiptTaxIncludedResolver
import com.mttakao.resimemo.domain.receipt.ReceiptTotalCheckPattern
import com.mttakao.resimemo.domain.receipt.ReceiptTotalCheckResult
import com.mttakao.resimemo.domain.receipt.ReceiptTotalChecker
import com.mttakao.resimemo.util.CurrencyUtils
import com.mttakao.resimemo.util.DateUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

sealed class ReceiptEditSource {
    data class OcrNew(
        val data: OcrExtractedData,
        val imagePath: String?,
        val localOcrData: OcrExtractedData
    ) : ReceiptEditSource()
    data class Existing(val receiptId: Long) : ReceiptEditSource()
}

data class EditableLineItem(
    /** 未保存明細の UI 一意ID（LazyColumn key 用） */
    val tempId: String = UUID.randomUUID().toString(),
    /** 保存済み明細の DB id（あれば key に優先使用） */
    val itemId: Long? = null,
    val name: String,
    val amountText: String,
    val quantityText: String,
    val categoryId: Long?,
    val rawLine: String? = null,
    val storeItemCode: String? = null,
    val taxType: String? = null,
    /** OCR 読み取り時の商品名（ユーザー修正辞書用・将来適用） */
    val ocrName: String? = null
)

data class SubtotalCheckState(
    val itemsTotal: Int = 0,
    val ocrSubtotal: Int? = null,
    val difference: Int? = null,
    val isMatched: Boolean = false,
    val isAdjustmentReconciled: Boolean = false,
    val isTotalReconciled: Boolean = false,
    val missingItemAmountCount: Int = 0,
    val hasMissingItemAmounts: Boolean = false,
    val statusMessage: String? = null
) {
    val isOkDisplay: Boolean get() = isMatched || isAdjustmentReconciled || isTotalReconciled
}

data class ReceiptEditUiState(
    val storeName: String = "",
    val dateText: String = "",
    val totalAmountText: String = "",
    val note: String = "",
    val lineItems: List<EditableLineItem> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val taxAmountText: String = "",
    val ocrSubtotalAmount: Int? = null,
    /** AI/OCR が示した内税フラグ（ヒント）。合計チェック時に金額と照合して解決する */
    val taxIncludedHint: Boolean? = null,
    /** 金額から解決した内税フラグ（小計・合計チェックで共通利用） */
    val resolvedTaxIncluded: Boolean? = null,
    /** 購入日が未来日付のときの警告文 */
    val dateWarning: String? = null,
    val subtotalCheck: SubtotalCheckState = SubtotalCheckState(),
    val totalCheck: ReceiptTotalCheckResult = ReceiptTotalCheckResult(
        itemSum = 0,
        itemCount = 0,
        taxAmount = null,
        totalAmount = null,
        pattern = ReceiptTotalCheckPattern.INCOMPLETE
    ),
    val isSaving: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val showMissingAmountConfirm: Boolean = false,
    val showDiscardConfirm: Boolean = false,
    val isExistingEdit: Boolean = false,
    /** AI解析結果の採用状況メッセージ（確認画面用） */
    val aiParseStatusMessage: String? = null,
    val isAiReparseRunning: Boolean = false,
    val showAiReparseButton: Boolean = false,
    /** 新規保存成功後のレシート ID（続けて登録ダイアログ表示用） */
    val savedReceiptId: Long? = null
)

class ReceiptEditViewModel(
    private val receiptRepository: ReceiptRepository,
    private val categoryRepository: CategoryRepository,
    private val source: ReceiptEditSource,
    private val aiParseRunner: ReceiptAiParseRunner? = null,
    private val aiParseConfig: AiParseRuntimeConfig? = null
) : ViewModel() {
    private val existingReceiptId: Long? =
        (source as? ReceiptEditSource.Existing)?.receiptId

    private val imagePath: String? =
        (source as? ReceiptEditSource.OcrNew)?.imagePath

    private var initialSnapshot: ReceiptEditDraft.Snapshot? = null
    private var categoriesInferred = false

    private val ocrSource: ReceiptEditSource.OcrNew? =
        source as? ReceiptEditSource.OcrNew

    private val localOcrData: OcrExtractedData? = ocrSource?.localOcrData

    private val showAiReparseButton: Boolean =
        ocrSource != null &&
            localOcrData != null &&
            aiParseRunner != null &&
            aiParseConfig != null &&
            AiReparseButtonVisibility.shouldShow(aiParseConfig)

    private val _uiState = MutableStateFlow(
        when (source) {
            is ReceiptEditSource.OcrNew -> {
                val state = withChecks(buildInitialStateFromOcr(source.data))
                    .copy(isExistingEdit = false, showAiReparseButton = showAiReparseButton)
                initialSnapshot = ReceiptEditDraft.snapshotFrom(state)
                state
            }
            is ReceiptEditSource.Existing -> ReceiptEditUiState(
                isLoading = true,
                isExistingEdit = true
            )
        }
    )
    val uiState: StateFlow<ReceiptEditUiState> = _uiState.asStateFlow()

    val categories = categoryRepository.observeActiveCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            if (ocrSource != null) {
                categoryRepository.ensureInitialCategories()
                val seeded = categoryRepository.getAllActiveCategories()
                if (seeded.isNotEmpty()) {
                    categoriesInferred = true
                    val loaded = withChecks(
                        buildInitialStateFromOcr(ocrSource.data, seeded)
                            .copy(isExistingEdit = false, showAiReparseButton = showAiReparseButton)
                    )
                    initialSnapshot = ReceiptEditDraft.snapshotFrom(loaded)
                    _uiState.update { loaded }
                }
            }
            categories.collect { list ->
                val expenseCategories = CategoryIndex(list).categoriesForExpensePicker(list)
                _uiState.update { state ->
                    val next = if (
                        ocrSource != null &&
                        expenseCategories.isNotEmpty() &&
                        !categoriesInferred
                    ) {
                        categoriesInferred = true
                        applyInferredCategories(state.copy(categories = expenseCategories), expenseCategories)
                    } else {
                        withChecks(state.copy(categories = expenseCategories))
                    }
                    next
                }
            }
        }
        if (source is ReceiptEditSource.Existing) {
            viewModelScope.launch { loadExistingReceipt(source.receiptId) }
        }
    }

    private suspend fun loadExistingReceipt(receiptId: Long) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        try {
            val allCategories = categoryRepository.getAllActiveCategories()
            val categories = CategoryIndex(allCategories).categoriesForExpensePicker(allCategories)
            receiptRepository.backfillMissingCategoriesForReceipt(receiptId, allCategories)
            val data = receiptRepository.getReceiptWithItems(receiptId)
            if (data == null) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "レシートが見つかりません")
                }
                return
            }
            val receipt = data.receipt
            val loadedState = withChecks(
                ReceiptEditUiState(
                    storeName = receipt.storeName,
                    dateText = receipt.purchasedAt?.let { purchasedAt ->
                        DateUtils.formatInputDate(purchasedAt)
                    } ?: DateUtils.formatInputDate(receipt.createdAt),
                    totalAmountText = receipt.totalAmount.toString(),
                    taxAmountText = receipt.taxAmount?.toString().orEmpty(),
                    note = receipt.note,
                    categories = categories,
                    lineItems = data.items.map { item ->
                        EditableLineItem(
                            itemId = item.id,
                            tempId = "db_${item.id}",
                            name = item.nameRaw,
                            amountText = item.amount.toString(),
                            quantityText = item.quantity?.toString() ?: "1",
                            categoryId = item.categoryId,
                            rawLine = item.rawLine,
                            storeItemCode = item.storeItemCode,
                            taxType = item.taxType
                        )
                    },
                    isExistingEdit = true,
                    isLoading = false
                )
            )
            initialSnapshot = ReceiptEditDraft.snapshotFrom(loadedState)
            _uiState.update { loadedState }
        } catch (e: Exception) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = "読み込みに失敗しました: ${e.message}"
                )
            }
        }
    }

    private fun buildInitialStateFromOcr(
        initialData: OcrExtractedData,
        categories: List<CategoryEntity> = emptyList()
    ): ReceiptEditUiState {
        val index = categories.takeIf { it.isNotEmpty() }?.let { CategoryIndex(it) }
        val isAiImport = initialData.debug.lineItemSource == "ai_assist_json"
        return ReceiptEditUiState(
            storeName = initialData.storeName,
            dateText = if (isAiImport) {
                DateUtils.initialDateTextForAiImport(
                    initialData.purchasedAt,
                    initialData.dateDisplayText
                )
            } else {
                DateUtils.initialDateTextFromOcr(
                    initialData.purchasedAt,
                    initialData.dateDisplayText
                )
            },
            totalAmountText = initialData.totalAmount?.toString().orEmpty(),
            taxAmountText = initialData.taxAmount?.toString().orEmpty(),
            ocrSubtotalAmount = initialData.subtotalAmount,
            taxIncludedHint = initialData.taxIncluded,
            categories = categories,
            aiParseStatusMessage = resolveAiParseStatusMessage(initialData),
            lineItems = initialData.lineItems.map {
                EditableLineItem(
                    name = it.name,
                    amountText = it.amount?.toString().orEmpty(),
                    quantityText = it.quantity?.toString() ?: "1",
                    categoryId = resolveCategoryId(
                        aiCategoryPath = it.aiCategoryPath,
                        productName = it.name,
                        storeName = initialData.storeName,
                        index = index,
                        amount = it.amount
                    ),
                    rawLine = it.rawLine,
                    storeItemCode = it.storeItemCode,
                    taxType = it.taxType,
                    ocrName = it.name
                )
            }
        )
    }

    private fun withChecks(state: ReceiptEditUiState): ReceiptEditUiState =
        applyChecks(state)

    internal companion object {
        data class ReceiptCheckAmounts(
            val itemsTotal: Int,
            val itemCount: Int,
            val missingItemAmountCount: Int,
            val tax: Int?,
            val total: Int?
        )

        fun resolveCheckAmounts(state: ReceiptEditUiState): ReceiptCheckAmounts {
            val missingCount = state.lineItems.count { line ->
                line.name.isNotBlank() && CurrencyUtils.parseYen(line.amountText) == null
            }
            return ReceiptCheckAmounts(
                itemsTotal = state.lineItems.sumOf { CurrencyUtils.parseYen(it.amountText) ?: 0 },
                itemCount = state.lineItems.count { it.name.isNotBlank() },
                missingItemAmountCount = missingCount,
                tax = CurrencyUtils.parseYen(state.taxAmountText),
                total = CurrencyUtils.parseYen(state.totalAmountText)
            )
        }

        fun resolveTaxIncluded(
            hint: Boolean?,
            amounts: ReceiptCheckAmounts
        ): Boolean? = ReceiptTaxIncludedResolver.resolve(
            explicit = hint,
            itemSum = amounts.itemsTotal,
            taxAmount = amounts.tax,
            totalAmount = amounts.total
        )

        fun applyChecks(state: ReceiptEditUiState): ReceiptEditUiState {
            val amounts = resolveCheckAmounts(state)
            val resolvedTaxIncluded = resolveTaxIncluded(state.taxIncludedHint, amounts)
            val checked = state.copy(resolvedTaxIncluded = resolvedTaxIncluded)
            return checked.copy(
                dateWarning = resolveDateWarning(checked.dateText),
                subtotalCheck = computeSubtotalCheck(
                    checked.lineItems,
                    checked.ocrSubtotalAmount,
                    amounts.total,
                    amounts.tax
                ),
                totalCheck = computeTotalCheck(amounts, resolvedTaxIncluded)
            )
        }

        private fun resolveDateWarning(dateText: String): String? {
            val parsed = DateUtils.parseInputDate(dateText) ?: return null
            return if (DateUtils.isFuturePurchaseDate(parsed)) {
                "購入日が未来の日付です。確認してください"
            } else {
                null
            }
        }

        fun resolveAiParseStatusMessage(data: OcrExtractedData): String? {
            if (!AiParseFeature.isSettingsEnabled) return null
            val debug = data.debug
            if (!debug.aiParseEnabled && !debug.aiParseSkippedByPolicy) return null
            return when {
                debug.aiParseSkippedByPolicy ->
                    "ローカル解析で十分なため、AI解析をスキップしました"
                debug.aiParseAdopted -> "AI解析結果を使用しています（β）"
                debug.aiParseAttempted && !debug.aiParseAdopted ->
                    "AI解析結果は不整合のため、ローカル解析結果を使用しました"
                else -> null
            }
        }

        fun resolveCategoryId(
            aiCategoryPath: String?,
            productName: String,
            storeName: String,
            index: CategoryIndex?,
            amount: Int? = null
        ): Long? {
            if (index == null) return null
            if (DiscountCategoryRules.matchesDiscountLine(productName, amount)) {
                return DiscountCategoryRules.resolveCategoryId(index, productName, amount)
            }
            aiCategoryPath?.let { path ->
                index.resolveCategoryIdFromPath(path)?.let { return it }
            }
            return CategoryClassifier.classify(
                productName = productName,
                storeName = storeName,
                index = index,
                amount = amount
            )
        }

        fun computeSubtotalCheck(
            lineItems: List<EditableLineItem>,
            ocrSubtotal: Int?,
            receiptTotal: Int? = null,
            taxAmount: Int? = null
        ): SubtotalCheckState {
            val result = ReceiptSubtotalChecker.evaluate(
                lineItems = lineItems.map { item ->
                    ReceiptSubtotalLineItem(
                        name = item.name,
                        amount = CurrencyUtils.parseYen(item.amountText)
                    )
                },
                ocrSubtotal = ocrSubtotal,
                receiptTotal = receiptTotal,
                taxAmount = taxAmount
            )
            return SubtotalCheckState(
                itemsTotal = result.itemsTotal,
                ocrSubtotal = result.ocrSubtotal,
                difference = result.difference,
                isMatched = result.isMatched,
                isAdjustmentReconciled = result.isAdjustmentReconciled,
                isTotalReconciled = result.isTotalReconciled,
                missingItemAmountCount = result.missingItemAmountCount,
                hasMissingItemAmounts = result.hasMissingItemAmounts,
                statusMessage = result.message.takeIf { result.isOkDisplay }
            )
        }

        fun computeTotalCheck(
            amounts: ReceiptCheckAmounts,
            taxIncluded: Boolean?
        ): ReceiptTotalCheckResult =
            ReceiptTotalChecker.evaluate(
                itemSum = amounts.itemsTotal,
                itemCount = amounts.itemCount,
                taxAmount = amounts.tax,
                totalAmount = amounts.total,
                missingItemAmountCount = amounts.missingItemAmountCount,
                taxIncluded = taxIncluded
            )
    }

    private fun applyInferredCategories(
        state: ReceiptEditUiState,
        categories: List<CategoryEntity>
    ): ReceiptEditUiState {
        val index = CategoryIndex(categories)
        val updatedItems = state.lineItems.map { item ->
            if (item.categoryId != null) {
                item
            } else {
                item.copy(
                    categoryId = resolveCategoryId(
                        aiCategoryPath = null,
                        productName = item.name,
                        storeName = state.storeName,
                        index = index,
                        amount = CurrencyUtils.parseYen(item.amountText)
                    )
                )
            }
        }
        return withChecks(state.copy(lineItems = updatedItems))
    }

    fun updateStoreName(value: String) = _uiState.update { withChecks(it.copy(storeName = value)) }
    fun updateDate(value: String) = _uiState.update { withChecks(it.copy(dateText = value)) }
    fun updateTotalAmount(value: String) = _uiState.update { withChecks(it.copy(totalAmountText = value)) }
    fun updateTaxAmount(value: String) = _uiState.update { withChecks(it.copy(taxAmountText = value)) }
    fun updateNote(value: String) = _uiState.update { withChecks(it.copy(note = value)) }

    fun updateLineItem(index: Int, item: EditableLineItem) {
        _uiState.update { state ->
            withChecks(
                state.copy(lineItems = state.lineItems.toMutableList().also { it[index] = item })
            )
        }
    }

    fun addLineItem() {
        _uiState.update {
            withChecks(it.copy(lineItems = it.lineItems + EditableLineItem(name = "", amountText = "", quantityText = "1", categoryId = null)))
        }
    }

    fun removeLineItem(index: Int) {
        _uiState.update { state ->
            withChecks(state.copy(lineItems = state.lineItems.filterIndexed { i, _ -> i != index }))
        }
    }

    fun requestAiReparse() {
        if (!AiParseFeature.isSettingsEnabled || !_uiState.value.showAiReparseButton) return
        val local = localOcrData ?: return
        val runner = aiParseRunner ?: return
        val config = aiParseConfig ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isAiReparseRunning = true, errorMessage = null) }
            try {
                val enhanced = runner.enhance(
                    localData = local,
                    config = config,
                    forceRun = true
                )
                val categories = _uiState.value.categories.ifEmpty {
                    categoryRepository.getAllActiveCategories()
                }
                val newState = withChecks(buildInitialStateFromOcr(enhanced, categories))
                    .copy(
                        isExistingEdit = false,
                        showAiReparseButton = showAiReparseButton,
                        isAiReparseRunning = false
                    )
                _uiState.update { newState }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isAiReparseRunning = false,
                        errorMessage = "AI再解析に失敗しました: ${e.message}"
                    )
                }
            }
        }
    }

    internal fun hasUnsavedChanges(): Boolean =
        ReceiptEditDraft.hasUnsavedChanges(initialSnapshot, _uiState.value)

    fun requestCancel(onNavigateAway: () -> Unit) {
        if (hasUnsavedChanges()) {
            _uiState.update { it.copy(showDiscardConfirm = true) }
        } else {
            onNavigateAway()
        }
    }

    fun dismissDiscardConfirm() {
        _uiState.update { it.copy(showDiscardConfirm = false) }
    }

    fun confirmDiscard(onNavigateAway: () -> Unit) {
        _uiState.update { it.copy(showDiscardConfirm = false) }
        onNavigateAway()
    }

    fun save(onSuccess: (Long) -> Unit, allowMissingAmounts: Boolean = false) {
        val state = _uiState.value
        if (state.isSaving || state.savedReceiptId != null) return
        val total = CurrencyUtils.parseYen(state.totalAmountText)
        val date = DateUtils.parseInputDate(state.dateText)
        when {
            total == null || total < 0 -> {
                _uiState.update { it.copy(errorMessage = "合計金額を0円以上で入力してください", showMissingAmountConfirm = false) }
                return
            }
            date == null -> {
                _uiState.update { it.copy(errorMessage = "購入日を yyyy-MM-dd 形式で入力してください", showMissingAmountConfirm = false) }
                return
            }
        }

        val missingAmountLines = state.lineItems.filter { line ->
            line.name.isNotBlank() && CurrencyUtils.parseYen(line.amountText) == null
        }
        if (missingAmountLines.isNotEmpty() && !allowMissingAmounts) {
            _uiState.update {
                it.copy(
                    errorMessage = "未入力の明細があります。金額を入力するか、行を削除してください。",
                    showMissingAmountConfirm = true
                )
            }
            return
        }

        performSave(state, total, date, onSuccess)
    }

    fun dismissMissingAmountConfirm() {
        _uiState.update { it.copy(showMissingAmountConfirm = false) }
    }

    fun confirmSaveWithMissingAmounts(onSuccess: (Long) -> Unit) {
        val state = _uiState.value
        if (state.isSaving || state.savedReceiptId != null) return
        val total = CurrencyUtils.parseYen(state.totalAmountText) ?: return
        val date = DateUtils.parseInputDate(state.dateText) ?: return
        _uiState.update { it.copy(showMissingAmountConfirm = false, errorMessage = null) }
        performSave(state, total, date, onSuccess, skipLinesWithMissingAmount = true)
    }

    private fun performSave(
        state: ReceiptEditUiState,
        total: Int,
        date: Long,
        onSuccess: (Long) -> Unit,
        skipLinesWithMissingAmount: Boolean = false
    ) {
        val items = state.lineItems.mapNotNull { line ->
            val amount = CurrencyUtils.parseYen(line.amountText)
            if (line.name.isBlank()) return@mapNotNull null
            if (amount == null) {
                if (skipLinesWithMissingAmount) return@mapNotNull null
                return@mapNotNull null
            }
            ReceiptItemEntity(
                receiptId = 0,
                productId = null,
                categoryId = line.categoryId,
                nameRaw = line.name.trim(),
                amount = amount,
                quantity = line.quantityText.toDoubleOrNull(),
                unitPrice = null,
                rawLine = line.rawLine,
                storeItemCode = line.storeItemCode,
                taxType = line.taxType
            )
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            try {
                val taxAmount = CurrencyUtils.parseYen(state.taxAmountText)
                val savedItems = items.ifEmpty {
                    listOf(
                        ReceiptItemEntity(
                            receiptId = 0,
                            categoryId = null,
                            nameRaw = state.storeName.ifBlank { "レシート" },
                            amount = total
                        )
                    )
                }
                val receiptId = existingReceiptId?.let { id ->
                    receiptRepository.updateReceiptWithItems(
                        receiptId = id,
                        storeName = state.storeName,
                        purchasedAt = date,
                        totalAmount = total,
                        taxAmount = taxAmount,
                        note = state.note,
                        items = savedItems
                    )
                } ?: receiptRepository.saveReceiptWithItems(
                    storeName = state.storeName,
                    purchasedAt = date,
                    totalAmount = total,
                    taxAmount = taxAmount,
                    note = state.note,
                    imagePath = imagePath,
                    items = savedItems
                )
                if (existingReceiptId != null) {
                    _uiState.update { it.copy(isSaving = false) }
                    onSuccess(receiptId)
                } else {
                    _uiState.update {
                        it.copy(isSaving = false, savedReceiptId = receiptId)
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isSaving = false, errorMessage = "保存に失敗しました: ${e.message}")
                }
            }
        }
    }
}

class ReceiptEditViewModelFactory(
    private val receiptRepository: ReceiptRepository,
    private val categoryRepository: CategoryRepository,
    private val source: ReceiptEditSource,
    private val aiParseRunner: ReceiptAiParseRunner? = null,
    private val aiParseConfig: AiParseRuntimeConfig? = null
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return ReceiptEditViewModel(
            receiptRepository,
            categoryRepository,
            source,
            aiParseRunner,
            aiParseConfig
        ) as T
    }
}
