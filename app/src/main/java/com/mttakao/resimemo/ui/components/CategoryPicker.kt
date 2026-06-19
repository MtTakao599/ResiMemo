package com.mttakao.resimemo.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.domain.category.CategoryIndex

private enum class CategoryPickerLevel {
    MAJOR,
    MIDDLE,
    MINOR
}

@Composable
fun CategoryPickerButton(
    categoryId: Long?,
    categories: List<CategoryEntity>,
    onCategorySelected: (Long?) -> Unit,
    modifier: Modifier = Modifier,
    showDialog: Boolean,
    onShowDialogChange: (Boolean) -> Unit,
    allowUnset: Boolean = true
) {
    val index = remember(categories) { CategoryIndex(categories) }
    val label = remember(categoryId, categories) { index.pathLabel(categoryId) }

    OutlinedButton(
        onClick = { onShowDialogChange(true) },
        modifier = modifier.fillMaxWidth()
    ) {
        Text(label)
    }

    if (showDialog) {
        CategoryPickerDialog(
            categories = categories,
            selectedCategoryId = categoryId,
            onDismiss = { onShowDialogChange(false) },
            onSelect = { selected ->
                onCategorySelected(selected)
                onShowDialogChange(false)
            },
            allowUnset = allowUnset
        )
    }
}

@Composable
fun CategoryPickerDialog(
    categories: List<CategoryEntity>,
    selectedCategoryId: Long?,
    onDismiss: () -> Unit,
    onSelect: (Long?) -> Unit,
    allowUnset: Boolean = true
) {
    val index = remember(categories) { CategoryIndex(categories) }
    var level by remember(categories) { mutableStateOf(CategoryPickerLevel.MAJOR) }
    var selectedMajorId by remember(categories) { mutableStateOf<Long?>(null) }
    var selectedMiddleId by remember(categories) { mutableStateOf<Long?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val isSearching = searchQuery.isNotBlank()
    val searchResults = remember(categories, searchQuery) {
        index.searchPickerOptions(searchQuery)
    }

    val dialogTitle = when {
        isSearching -> "カテゴリを選択"
        level == CategoryPickerLevel.MAJOR -> "カテゴリを選択"
        level == CategoryPickerLevel.MIDDLE ->
            "カテゴリを選択 > ${index.pathLabel(selectedMajorId)}"
        else ->
            "カテゴリを選択 > ${index.pathLabel(selectedMajorId)} > ${index.middleCategoryName(selectedMiddleId)}"
    }

    val showBack = !isSearching && level != CategoryPickerLevel.MAJOR

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBack) {
                    IconButton(
                        onClick = {
                            when (level) {
                                CategoryPickerLevel.MINOR -> {
                                    level = CategoryPickerLevel.MIDDLE
                                    selectedMiddleId = null
                                }
                                CategoryPickerLevel.MIDDLE -> {
                                    level = CategoryPickerLevel.MAJOR
                                    selectedMajorId = null
                                    selectedMiddleId = null
                                }
                                CategoryPickerLevel.MAJOR -> Unit
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "戻る")
                    }
                }
                Text(
                    text = dialogTitle,
                    modifier = Modifier.weight(1f)
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                item(key = "search") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("カテゴリを検索") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        singleLine = true
                    )
                }

                if (allowUnset && !isSearching && level == CategoryPickerLevel.MAJOR) {
                    item(key = "unset") {
                        CategoryPickerRow(
                            label = "カテゴリ未設定",
                            selected = selectedCategoryId == null,
                            onClick = { onSelect(null) },
                            subdued = true
                        )
                    }
                }

                if (isSearching) {
                    if (searchResults.isEmpty()) {
                        item(key = "search-empty") {
                            Text(
                                text = "該当するカテゴリがありません",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    } else {
                        items(searchResults, key = { it.categoryId }) { option ->
                            CategoryPickerRow(
                                label = option.displayLabel,
                                selected = option.categoryId == selectedCategoryId,
                                onClick = { onSelect(option.categoryId) }
                            )
                        }
                    }
                } else {
                    when (level) {
                        CategoryPickerLevel.MAJOR -> {
                            items(index.orderedMajorCategories(), key = { it.id }) { major ->
                                CategoryPickerRow(
                                    label = major.name,
                                    selected = selectedCategoryId == major.id,
                                    onClick = {
                                        if (index.hasChildCategories(major.id)) {
                                            selectedMajorId = major.id
                                            level = CategoryPickerLevel.MIDDLE
                                        } else {
                                            onSelect(major.id)
                                        }
                                    }
                                )
                            }
                        }
                        CategoryPickerLevel.MIDDLE -> {
                            val majorId = selectedMajorId ?: return@LazyColumn
                            items(index.orderedChildren(majorId), key = { it.id }) { middle ->
                                CategoryPickerRow(
                                    label = middle.name,
                                    selected = selectedCategoryId == middle.id,
                                    onClick = {
                                        if (index.hasChildCategories(middle.id)) {
                                            selectedMiddleId = middle.id
                                            level = CategoryPickerLevel.MINOR
                                        } else {
                                            onSelect(middle.id)
                                        }
                                    }
                                )
                            }
                        }
                        CategoryPickerLevel.MINOR -> {
                            val middleId = selectedMiddleId ?: return@LazyColumn
                            items(index.orderedChildren(middleId), key = { it.id }) { minor ->
                                CategoryPickerRow(
                                    label = minor.name,
                                    selected = selectedCategoryId == minor.id,
                                    onClick = { onSelect(minor.id) }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("閉じる")
            }
        }
    )
}

@Composable
private fun CategoryPickerRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    subdued: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (selected) {
                MaterialTheme.typography.bodyLarge
            } else {
                MaterialTheme.typography.bodyMedium
            },
            color = when {
                selected -> MaterialTheme.colorScheme.primary
                subdued -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}
