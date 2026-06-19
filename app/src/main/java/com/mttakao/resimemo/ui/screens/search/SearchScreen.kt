package com.mttakao.resimemo.ui.screens.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.category.DiscountCategoryRules
import com.mttakao.resimemo.domain.search.SearchPeriodPreset
import com.mttakao.resimemo.domain.search.SearchResultItem
import com.mttakao.resimemo.domain.search.SearchResultType
import com.mttakao.resimemo.domain.search.SearchTarget
import com.mttakao.resimemo.ui.components.CategoryPickerDialog
import com.mttakao.resimemo.ui.components.InfoCard
import com.mttakao.resimemo.ui.components.ResiMemoScaffold
import com.mttakao.resimemo.ui.components.screenScrollContentPadding
import com.mttakao.resimemo.ui.theme.AmountColors
import com.mttakao.resimemo.util.CurrencyUtils
import com.mttakao.resimemo.util.DateUtils

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    categories: List<com.mttakao.resimemo.data.db.entity.CategoryEntity>,
    onNavigateUp: () -> Unit,
    onReceiptClick: (Long) -> Unit,
    onIncomeClick: (Long) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pickerCategories = remember(categories, state.target) {
        val index = CategoryIndex(categories)
        when (state.target) {
            SearchTarget.EXPENSE -> index.categoriesForExpensePicker(categories)
            SearchTarget.INCOME -> index.categoriesForIncomePicker(categories)
            SearchTarget.ALL -> categories
        }
    }

    if (state.showCategoryPicker) {
        CategoryPickerDialog(
            categories = pickerCategories,
            selectedCategoryId = state.selectedCategoryId,
            onDismiss = viewModel::dismissCategoryPicker,
            onSelect = { categoryId ->
                if (categoryId == null) {
                    viewModel.clearCategory()
                } else {
                    val label = CategoryIndex(categories).pathLabel(categoryId)
                    viewModel.selectCategory(categoryId, label)
                }
            },
            allowUnset = true
        )
    }

    ResiMemoScaffold(title = "検索", onNavigateUp = onNavigateUp) { paddingModifier ->
        LazyColumn(
            modifier = paddingModifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = screenScrollContentPadding(top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = state.keyword,
                    onValueChange = viewModel::updateKeyword,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("キーワード") },
                    placeholder = { Text("商品名・店舗名・メモ") },
                    singleLine = true
                )
            }

            item {
                Text("対象", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SearchTarget.entries.forEach { target ->
                        FilterChip(
                            selected = state.target == target,
                            onClick = { viewModel.setTarget(target) },
                            label = { Text(target.label) }
                        )
                    }
                }
            }

            item {
                Text("期間", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SearchPeriodPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = state.periodPreset == preset,
                            onClick = { viewModel.setPeriodPreset(preset) },
                            label = { Text(preset.label) }
                        )
                    }
                }
            }

            if (state.periodPreset == SearchPeriodPreset.CUSTOM) {
                item {
                    OutlinedTextField(
                        value = state.customStartText,
                        onValueChange = viewModel::updateCustomStartText,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("開始日 (yyyy-MM-dd)") },
                        singleLine = true
                    )
                }
                item {
                    OutlinedTextField(
                        value = state.customEndText,
                        onValueChange = viewModel::updateCustomEndText,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("終了日 (yyyy-MM-dd)") },
                        singleLine = true
                    )
                }
            }

            item {
                Text("カテゴリ", style = MaterialTheme.typography.labelLarge)
                OutlinedButton(
                    onClick = viewModel::openCategoryPicker,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(state.selectedCategoryLabel)
                }
                if (state.selectedCategoryId != null) {
                    TextButton(onClick = viewModel::clearCategory) {
                        Text("カテゴリ指定をクリア")
                    }
                }
            }

            item {
                Button(
                    onClick = viewModel::search,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.isSearching
                ) {
                    Text(if (state.isSearching) "検索中..." else "検索")
                }
            }

            item {
                Text(
                    text = if (state.isEmptyKeyword && state.results.isNotEmpty()) {
                        "最近の記録"
                    } else {
                        "検索結果"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (state.showNoResults) {
                item {
                    Text(
                        text = "該当する記録はありません",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(state.results, key = { "${it.type}:${it.id}" }) { item ->
                    SearchResultCard(
                        item = item,
                        onClick = {
                            when (item.type) {
                                SearchResultType.EXPENSE_ITEM -> item.receiptId?.let(onReceiptClick)
                                SearchResultType.INCOME -> item.incomeId?.let(onIncomeClick)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchResultCard(
    item: SearchResultItem,
    onClick: () -> Unit
) {
    val typeLabel = when (item.type) {
        SearchResultType.EXPENSE_ITEM -> "支出"
        SearchResultType.INCOME -> "収入"
    }
    val amountColor = when {
        item.type == SearchResultType.INCOME -> AmountColors.incomeAmountColor()
        DiscountCategoryRules.matchesDiscountLine(item.title, item.amount) ->
            AmountColors.adjustmentAmountColor()
        else -> AmountColors.expenseAmountColor()
    }
    val amountText = when (item.type) {
        SearchResultType.INCOME -> CurrencyUtils.formatSignedYen(item.amount)
        else -> CurrencyUtils.formatYen(item.amount)
    }

    InfoCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "${DateUtils.formatInputDate(item.dateMillis)} $typeLabel",
                style = MaterialTheme.typography.labelMedium,
                color = AmountColors.secondaryAmountColor()
            )
            Text(text = item.title, style = MaterialTheme.typography.titleMedium)
            if (item.subtitle.isNotBlank()) {
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = amountText,
                style = MaterialTheme.typography.titleMedium,
                color = amountColor
            )
            Text(
                text = item.categoryPath,
                style = MaterialTheme.typography.bodySmall,
                color = AmountColors.secondaryAmountColor()
            )
        }
    }
}

private val SearchTarget.label: String
    get() = when (this) {
        SearchTarget.ALL -> "すべて"
        SearchTarget.EXPENSE -> "支出"
        SearchTarget.INCOME -> "収入"
    }

private val SearchPeriodPreset.label: String
    get() = when (this) {
        SearchPeriodPreset.THIS_MONTH -> "今月"
        SearchPeriodPreset.LAST_MONTH -> "先月"
        SearchPeriodPreset.ALL -> "すべて"
        SearchPeriodPreset.CUSTOM -> "カスタム"
    }
