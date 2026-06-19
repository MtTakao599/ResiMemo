package com.mttakao.resimemo.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.preferences.AppPreferences
import com.mttakao.resimemo.data.repository.AppLockRepository
import com.mttakao.resimemo.data.repository.BackupImportPayload
import com.mttakao.resimemo.data.repository.BackupRepository
import com.mttakao.resimemo.data.repository.CategoryRepository
import com.mttakao.resimemo.domain.ai.AiParseMode
import com.mttakao.resimemo.domain.backup.ResiMemoBackupSettings
import com.mttakao.resimemo.domain.backup.BackupPreview
import com.mttakao.resimemo.domain.backup.ResiMemoBackupDocument
import com.mttakao.resimemo.domain.category.AddCategoryResult
import com.mttakao.resimemo.domain.category.CategoryDisplayItem
import com.mttakao.resimemo.domain.category.CategoryManagement
import com.mttakao.resimemo.domain.category.CategoryManagementLevel
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.settings.AppThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import android.content.ContentResolver
import android.net.Uri

data class SettingsUiState(
    val categories: List<CategoryEntity> = emptyList(),
    val categoryTab: CategoryManagementLevel = CategoryManagementLevel.MAJOR,
    val newCategoryName: String = "",
    val selectedMajorId: Long? = null,
    val selectedMiddleId: Long? = null,
    val categoryMessage: String? = null,
    val filteredCategoryItems: List<CategoryDisplayItem> = emptyList(),
    val majorOptions: List<CategoryParentOption> = emptyList(),
    val middleOptions: List<CategoryParentOption> = emptyList(),
    val editingCategory: CategoryDisplayItem? = null,
    val editingCategoryName: String = "",
    val ocrDebugDisplay: Boolean = false,
    val dualOcrEnabled: Boolean = false,
    val aiParseMode: AiParseMode = AiParseMode.OFF,
    val aiParseEndpoint: String = "",
    val aiParseToken: String = "",
    val aiParseTimeoutSeconds: String = AppPreferences.DEFAULT_AI_PARSE_TIMEOUT_SECONDS.toString(),
    val showAiParseConfirmDialog: Boolean = false,
    val pendingAiParseMode: AiParseMode? = null,
    val message: String? = null,
    val backupMessage: String? = null,
    val restorePreview: BackupPreview? = null,
    val showRestorePreviewDialog: Boolean = false,
    val showRestoreFinalConfirmDialog: Boolean = false,
    val restoreIncludesImages: Boolean = false,
    val monthStartDay: Int = ResiMemoBackupSettings.DEFAULT_MONTH_START_DAY,
    val showMonthStartDayDialog: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val showThemeModeDialog: Boolean = false,
    val appLockEnabled: Boolean = false
)

class SettingsViewModel(
    private val categoryRepository: CategoryRepository,
    private val preferences: AppPreferences,
    private val backupRepository: BackupRepository,
    appLockRepository: AppLockRepository
) : ViewModel() {

    private var pendingRestoreDocument: ResiMemoBackupDocument? = null
    private var pendingRestoreZipBytes: ByteArray? = null

    private val _uiState = MutableStateFlow(
        SettingsUiState(
            ocrDebugDisplay = preferences.isOcrDebugDisplayEnabled(),
            dualOcrEnabled = preferences.isDualOcrEnabled(),
            aiParseMode = preferences.getAiParseMode(),
            aiParseEndpoint = preferences.getAiParseEndpoint(),
            aiParseToken = preferences.getAiParseToken(),
            aiParseTimeoutSeconds = preferences.getAiParseTimeoutSeconds().toString(),
            monthStartDay = preferences.getMonthStartDay(),
            themeMode = preferences.getThemeMode()
        )
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    val categories = categoryRepository.observeAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            categories.collect { list ->
                _uiState.update { current -> rebuildCategoryState(current, list) }
            }
        }
        viewModelScope.launch {
            preferences.ocrDebugDisplay.collect { enabled ->
                _uiState.update { it.copy(ocrDebugDisplay = enabled) }
            }
        }
        viewModelScope.launch {
            preferences.dualOcrEnabled.collect { enabled ->
                _uiState.update { it.copy(dualOcrEnabled = enabled) }
            }
        }
        viewModelScope.launch {
            preferences.aiParseMode.collect { mode ->
                _uiState.update { it.copy(aiParseMode = mode) }
            }
        }
        viewModelScope.launch {
            preferences.aiParseEndpoint.collect { endpoint ->
                _uiState.update { it.copy(aiParseEndpoint = endpoint) }
            }
        }
        viewModelScope.launch {
            preferences.aiParseToken.collect { token ->
                _uiState.update { it.copy(aiParseToken = token) }
            }
        }
        viewModelScope.launch {
            preferences.aiParseTimeoutSeconds.collect { timeout ->
                _uiState.update { it.copy(aiParseTimeoutSeconds = timeout.toString()) }
            }
        }
        viewModelScope.launch {
            preferences.monthStartDay.collect { day ->
                _uiState.update { it.copy(monthStartDay = day) }
            }
        }
        viewModelScope.launch {
            preferences.themeMode.collect { mode ->
                _uiState.update { it.copy(themeMode = mode) }
            }
        }
        viewModelScope.launch {
            appLockRepository.isEnabled.collect { enabled ->
                _uiState.update { it.copy(appLockEnabled = enabled) }
            }
        }
    }

    fun setCategoryTab(tab: CategoryManagementLevel) {
        _uiState.update { current ->
            val majors = CategoryManagement.majorCategories(current.categories)
            val majorId = current.selectedMajorId?.takeIf { id -> majors.any { it.id == id } }
                ?: majors.firstOrNull()?.id
            val middles = CategoryManagement.middleCategories(current.categories, majorId)
            val middleId = when (tab) {
                CategoryManagementLevel.MINOR ->
                    current.selectedMiddleId?.takeIf { id -> middles.any { it.id == id } }
                        ?: middles.firstOrNull()?.id
                else -> null
            }
            rebuildCategoryState(
                current.copy(
                    categoryTab = tab,
                    categoryMessage = null,
                    selectedMajorId = majorId,
                    selectedMiddleId = middleId
                ),
                current.categories
            )
        }
    }

    fun updateNewCategoryName(name: String) {
        _uiState.update { it.copy(newCategoryName = name, categoryMessage = null) }
    }

    fun selectMajorCategory(majorId: Long?) {
        _uiState.update { current ->
            rebuildCategoryState(
                current.copy(
                    selectedMajorId = majorId,
                    selectedMiddleId = null,
                    categoryMessage = null
                ),
                current.categories
            )
        }
    }

    fun selectMiddleCategory(middleId: Long?) {
        _uiState.update { current ->
            rebuildCategoryState(
                current.copy(selectedMiddleId = middleId, categoryMessage = null),
                current.categories
            )
        }
    }

    fun addCategoryForCurrentTab() {
        val state = _uiState.value
        viewModelScope.launch {
            when (
                categoryRepository.addCategory(
                    name = state.newCategoryName,
                    level = state.categoryTab,
                    majorId = state.selectedMajorId,
                    middleId = state.selectedMiddleId
                )
            ) {
                AddCategoryResult.Success -> {
                    _uiState.update {
                        it.copy(newCategoryName = "", categoryMessage = "${state.categoryTab.label}を追加しました")
                    }
                }
                AddCategoryResult.EmptyName -> {
                    _uiState.update { it.copy(categoryMessage = "分類名を入力してください") }
                }
                AddCategoryResult.Duplicate -> {
                    _uiState.update { it.copy(categoryMessage = "同じ分類がすでに存在します。") }
                }
                AddCategoryResult.MissingParent -> {
                    _uiState.update { it.copy(categoryMessage = "親分類を選択してください") }
                }
            }
        }
    }

    fun toggleCategory(item: CategoryDisplayItem) {
        viewModelScope.launch {
            categoryRepository.toggleActive(item.category, !item.category.isActive)
        }
    }

    fun beginEditCategory(item: CategoryDisplayItem) {
        _uiState.update {
            it.copy(
                editingCategory = item,
                editingCategoryName = item.category.name,
                categoryMessage = null
            )
        }
    }

    fun updateEditingCategoryName(name: String) {
        _uiState.update { it.copy(editingCategoryName = name) }
    }

    fun dismissEditCategory() {
        _uiState.update { it.copy(editingCategory = null, editingCategoryName = "") }
    }

    fun saveEditedCategory() {
        val editing = _uiState.value.editingCategory ?: return
        val newName = _uiState.value.editingCategoryName
        viewModelScope.launch {
            when (categoryRepository.renameCategory(editing.category.id, newName)) {
                AddCategoryResult.Success -> {
                    _uiState.update {
                        it.copy(
                            editingCategory = null,
                            editingCategoryName = "",
                            categoryMessage = "分類名を更新しました"
                        )
                    }
                }
                AddCategoryResult.EmptyName -> {
                    _uiState.update { it.copy(categoryMessage = "分類名を入力してください") }
                }
                AddCategoryResult.Duplicate -> {
                    _uiState.update { it.copy(categoryMessage = "同じ分類がすでに存在します。") }
                }
                AddCategoryResult.MissingParent -> Unit
            }
        }
    }

    fun setOcrDebugDisplay(enabled: Boolean) {
        preferences.setOcrDebugDisplay(enabled)
    }

    fun setDualOcrEnabled(enabled: Boolean) {
        preferences.setDualOcrEnabled(enabled)
    }

    fun setAiParseMode(mode: AiParseMode) {
        if (mode.isEnabled && !preferences.hasAiParseEnableConfirmed()) {
            _uiState.update {
                it.copy(showAiParseConfirmDialog = true, pendingAiParseMode = mode)
            }
            return
        }
        preferences.setAiParseMode(mode)
    }

    fun confirmAiParseEnable() {
        val pending = _uiState.value.pendingAiParseMode ?: AiParseMode.WHEN_NEEDED
        preferences.setAiParseEnableConfirmed(true)
        preferences.setAiParseMode(pending)
        _uiState.update {
            it.copy(showAiParseConfirmDialog = false, pendingAiParseMode = null)
        }
    }

    fun dismissAiParseConfirmDialog() {
        _uiState.update {
            it.copy(showAiParseConfirmDialog = false, pendingAiParseMode = null)
        }
    }

    fun updateAiParseEndpoint(url: String) {
        preferences.setAiParseEndpoint(url)
    }

    fun updateAiParseToken(token: String) {
        preferences.setAiParseToken(token)
    }

    fun updateAiParseTimeoutSeconds(text: String) {
        _uiState.update { it.copy(aiParseTimeoutSeconds = text) }
        text.toIntOrNull()?.let { preferences.setAiParseTimeoutSeconds(it) }
    }

    fun openMonthStartDayDialog() {
        _uiState.update { it.copy(showMonthStartDayDialog = true) }
    }

    fun dismissMonthStartDayDialog() {
        _uiState.update { it.copy(showMonthStartDayDialog = false) }
    }

    fun setMonthStartDay(day: Int) {
        preferences.setMonthStartDay(day)
        _uiState.update { it.copy(showMonthStartDayDialog = false) }
    }

    fun openThemeModeDialog() {
        _uiState.update { it.copy(showThemeModeDialog = true) }
    }

    fun dismissThemeModeDialog() {
        _uiState.update { it.copy(showThemeModeDialog = false) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        preferences.setThemeMode(mode)
        _uiState.update { it.copy(showThemeModeDialog = false) }
    }

    fun clearBackupMessage() {
        _uiState.update { it.copy(backupMessage = null) }
    }

    fun exportBackup(uri: Uri, contentResolver: ContentResolver) {
        viewModelScope.launch {
            val json = backupRepository.exportJson()
            backupRepository.writeJsonToUri(contentResolver, uri, json)
                .onSuccess {
                    _uiState.update { it.copy(backupMessage = "バックアップを作成しました") }
                }
                .onFailure {
                    _uiState.update { it.copy(backupMessage = "バックアップを作成できませんでした") }
                }
        }
    }

    fun exportFullBackup(uri: Uri, contentResolver: ContentResolver) {
        viewModelScope.launch {
            backupRepository.writeFullZipToUri(contentResolver, uri)
                .onSuccess {
                    _uiState.update { it.copy(backupMessage = "画像込みバックアップを作成しました") }
                }
                .onFailure {
                    _uiState.update { it.copy(backupMessage = "画像込みバックアップを作成できませんでした") }
                }
        }
    }

    fun prepareRestore(uri: Uri, contentResolver: ContentResolver, expectFullZip: Boolean = false) {
        viewModelScope.launch {
            val bytesResult = backupRepository.readBytesFromUri(contentResolver, uri)
            val bytes = bytesResult.getOrElse {
                _uiState.update { it.copy(backupMessage = BACKUP_READ_ERROR_MESSAGE) }
                return@launch
            }
            val payload = backupRepository.parseImportPayload(bytes)
            if (payload == null) {
                _uiState.update { it.copy(backupMessage = BACKUP_READ_ERROR_MESSAGE) }
                return@launch
            }
            when (payload) {
                is BackupImportPayload.Json -> {
                    if (expectFullZip) {
                        _uiState.update { it.copy(backupMessage = BACKUP_READ_ERROR_MESSAGE) }
                        return@launch
                    }
                    pendingRestoreZipBytes = null
                    pendingRestoreDocument = payload.document
                    _uiState.update {
                        it.copy(
                            restorePreview = BackupPreview.from(payload.document),
                            restoreIncludesImages = false,
                            showRestorePreviewDialog = true,
                            backupMessage = null
                        )
                    }
                }
                is BackupImportPayload.FullZip -> {
                    pendingRestoreZipBytes = payload.zipBytes
                    pendingRestoreDocument = payload.payload.document
                    _uiState.update {
                        it.copy(
                            restorePreview = BackupPreview.from(
                                payload.payload.document,
                                payload.payload.manifest
                            ),
                            restoreIncludesImages = true,
                            showRestorePreviewDialog = true,
                            backupMessage = null
                        )
                    }
                }
            }
        }
    }

    fun prepareFullRestore(uri: Uri, contentResolver: ContentResolver) {
        prepareRestore(uri, contentResolver, expectFullZip = true)
    }

    fun dismissRestorePreview() {
        pendingRestoreDocument = null
        pendingRestoreZipBytes = null
        _uiState.update {
            it.copy(
                restorePreview = null,
                restoreIncludesImages = false,
                showRestorePreviewDialog = false,
                showRestoreFinalConfirmDialog = false
            )
        }
    }

    fun requestRestoreFinalConfirm() {
        _uiState.update {
            it.copy(
                showRestorePreviewDialog = false,
                showRestoreFinalConfirmDialog = true
            )
        }
    }

    fun dismissRestoreFinalConfirm() {
        val preview = _uiState.value.restorePreview
        _uiState.update {
            it.copy(
                showRestoreFinalConfirmDialog = false,
                showRestorePreviewDialog = preview != null
            )
        }
    }

    fun confirmRestore() {
        val document = pendingRestoreDocument ?: return
        val zipBytes = pendingRestoreZipBytes
        viewModelScope.launch {
            runCatching {
                if (zipBytes != null) {
                    backupRepository.restoreFullZip(zipBytes)
                } else {
                    backupRepository.restore(document)
                }
            }.onSuccess {
                pendingRestoreDocument = null
                pendingRestoreZipBytes = null
                _uiState.update {
                    it.copy(
                        restorePreview = null,
                        restoreIncludesImages = false,
                        showRestorePreviewDialog = false,
                        showRestoreFinalConfirmDialog = false,
                        backupMessage = if (zipBytes != null) {
                            "画像込みバックアップから復元しました"
                        } else {
                            "バックアップから復元しました"
                        }
                    )
                }
            }.onFailure {
                _uiState.update {
                    it.copy(
                        showRestoreFinalConfirmDialog = false,
                        backupMessage = BACKUP_READ_ERROR_MESSAGE
                    )
                }
            }
        }
    }

    internal companion object {
        const val BACKUP_READ_ERROR_MESSAGE =
            "このバックアップファイルは読み込めません。形式が正しくないか、対応していないバージョンです。"

        fun rebuildCategoryState(
            state: SettingsUiState,
            categories: List<CategoryEntity>
        ): SettingsUiState {
            val index = CategoryIndex(categories)
            val majors = CategoryManagement.majorCategories(categories)
            val majorOptions = majors.map { CategoryParentOption(it.id, it.name) }
            val resolvedMajorId = state.selectedMajorId?.takeIf { id -> majors.any { it.id == id } }
                ?: if (state.categoryTab != CategoryManagementLevel.MAJOR) {
                    majors.firstOrNull()?.id
                } else {
                    state.selectedMajorId
                }
            val middleEntities = CategoryManagement.middleCategories(categories, resolvedMajorId)
            val middleOptions = middleEntities.map { middle ->
                CategoryParentOption(
                    id = middle.id,
                    label = index.pathLabel(middle.id)
                )
            }
            val resolvedMiddleId = state.selectedMiddleId?.takeIf { id ->
                middleOptions.any { it.id == id }
            } ?: if (state.categoryTab == CategoryManagementLevel.MINOR) {
                middleOptions.firstOrNull()?.id
            } else {
                state.selectedMiddleId
            }
            val filtered = when (state.categoryTab) {
                CategoryManagementLevel.MAJOR ->
                    CategoryManagement.buildDisplayItems(categories, CategoryManagementLevel.MAJOR)
                CategoryManagementLevel.MIDDLE ->
                    CategoryManagement.buildDisplayItems(
                        categories,
                        CategoryManagementLevel.MIDDLE,
                        filterMajorId = resolvedMajorId
                    )
                CategoryManagementLevel.MINOR ->
                    CategoryManagement.buildDisplayItems(
                        categories,
                        CategoryManagementLevel.MINOR,
                        filterMiddleId = resolvedMiddleId
                    )
            }
            return state.copy(
                categories = categories,
                filteredCategoryItems = filtered,
                majorOptions = majorOptions,
                middleOptions = middleOptions,
                selectedMajorId = resolvedMajorId,
                selectedMiddleId = resolvedMiddleId
            )
        }
    }
}

class SettingsViewModelFactory(
    private val categoryRepository: CategoryRepository,
    private val preferences: AppPreferences,
    private val backupRepository: BackupRepository,
    private val appLockRepository: AppLockRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return SettingsViewModel(
            categoryRepository,
            preferences,
            backupRepository,
            appLockRepository
        ) as T
    }
}
