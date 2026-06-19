package com.mttakao.resimemo.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mttakao.resimemo.data.preferences.AppPreferences
import com.mttakao.resimemo.data.repository.CategoryRepository
import com.mttakao.resimemo.data.repository.SearchRepository
import com.mttakao.resimemo.domain.search.SearchPeriodPreset
import com.mttakao.resimemo.domain.search.SearchQuery
import com.mttakao.resimemo.domain.search.SearchResultItem
import com.mttakao.resimemo.domain.search.SearchTarget
import com.mttakao.resimemo.util.DateUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val keyword: String = "",
    val target: SearchTarget = SearchTarget.ALL,
    val periodPreset: SearchPeriodPreset = SearchPeriodPreset.ALL,
    val customStartText: String = "",
    val customEndText: String = "",
    val selectedCategoryId: Long? = null,
    val selectedCategoryLabel: String = "指定なし",
    val results: List<SearchResultItem> = emptyList(),
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val showCategoryPicker: Boolean = false
) {
    val isEmptyKeyword: Boolean get() = keyword.isBlank()
    val showRecentHint: Boolean get() = !hasSearched && isEmptyKeyword && results.isEmpty()
    val showNoResults: Boolean get() = hasSearched && results.isEmpty()
}

class SearchViewModel(
    private val searchRepository: SearchRepository,
    private val categoryRepository: CategoryRepository,
    private val preferences: AppPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    init {
        search()
    }

    fun updateKeyword(value: String) {
        _uiState.update { it.copy(keyword = value) }
    }

    fun setTarget(target: SearchTarget) {
        _uiState.update { it.copy(target = target) }
    }

    fun setPeriodPreset(preset: SearchPeriodPreset) {
        _uiState.update { it.copy(periodPreset = preset) }
    }

    fun updateCustomStartText(value: String) {
        _uiState.update { it.copy(customStartText = value) }
    }

    fun updateCustomEndText(value: String) {
        _uiState.update { it.copy(customEndText = value) }
    }

    fun openCategoryPicker() {
        _uiState.update { it.copy(showCategoryPicker = true) }
    }

    fun dismissCategoryPicker() {
        _uiState.update { it.copy(showCategoryPicker = false) }
    }

    fun selectCategory(categoryId: Long?, label: String) {
        _uiState.update {
            it.copy(
                selectedCategoryId = categoryId,
                selectedCategoryLabel = label,
                showCategoryPicker = false
            )
        }
    }

    fun clearCategory() {
        selectCategory(null, "指定なし")
    }

    fun search() {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true) }
            val categories = categoryRepository.getAllActiveCategories()
            val customStart = DateUtils.parseInputDate(state.customStartText)
            val customEnd = DateUtils.parseInputDate(state.customEndText)
            val results = searchRepository.search(
                query = SearchQuery(
                    keyword = state.keyword,
                    target = state.target,
                    periodPreset = state.periodPreset,
                    customStartMillis = customStart,
                    customEndExclusiveMillis = customEnd,
                    categoryId = state.selectedCategoryId
                ),
                categories = categories,
                monthStartDay = preferences.getMonthStartDay()
            )
            _uiState.update {
                it.copy(
                    results = results,
                    isSearching = false,
                    hasSearched = true
                )
            }
        }
    }
}

class SearchViewModelFactory(
    private val searchRepository: SearchRepository,
    private val categoryRepository: CategoryRepository,
    private val preferences: AppPreferences
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return SearchViewModel(searchRepository, categoryRepository, preferences) as T
    }
}
