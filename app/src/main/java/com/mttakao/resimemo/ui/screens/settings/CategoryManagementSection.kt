package com.mttakao.resimemo.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mttakao.resimemo.domain.category.CategoryDisplayItem
import com.mttakao.resimemo.domain.category.CategoryManagementLevel
import com.mttakao.resimemo.ui.components.InfoCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryManagementSection(
    state: SettingsUiState,
    onTabSelected: (CategoryManagementLevel) -> Unit,
    onNameChange: (String) -> Unit,
    onMajorSelected: (Long?) -> Unit,
    onMiddleSelected: (Long?) -> Unit,
    onAddCategory: () -> Unit,
    onToggleCategory: (CategoryDisplayItem) -> Unit,
    onEditCategory: (CategoryDisplayItem) -> Unit,
    onDismissEdit: () -> Unit,
    onEditingNameChange: (String) -> Unit,
    onSaveEdit: () -> Unit
) {
    state.editingCategory?.let { editing ->
        AlertDialog(
            onDismissRequest = onDismissEdit,
            title = { Text("分類名を編集") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = editing.fullPath,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = state.editingCategoryName,
                        onValueChange = onEditingNameChange,
                        label = { Text("分類名") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = onSaveEdit) {
                    Text("保存")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissEdit) {
                    Text("キャンセル")
                }
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "支出・収入の分類を、大項目・中項目・小項目の3階層で管理します。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            CategoryManagementLevel.entries.forEachIndexed { index, level ->
                SegmentedButton(
                    selected = state.categoryTab == level,
                    onClick = { onTabSelected(level) },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = CategoryManagementLevel.entries.size
                    )
                ) {
                    Text(level.label)
                }
            }
        }

        InfoCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "${state.categoryTab.label}を追加",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )

                when (state.categoryTab) {
                    CategoryManagementLevel.MAJOR -> Unit
                    CategoryManagementLevel.MIDDLE -> {
                        ParentMajorDropdown(
                            label = "親の大項目",
                            options = state.majorOptions,
                            selectedId = state.selectedMajorId,
                            onSelected = onMajorSelected
                        )
                    }
                    CategoryManagementLevel.MINOR -> {
                        ParentMajorDropdown(
                            label = "大項目",
                            options = state.majorOptions,
                            selectedId = state.selectedMajorId,
                            onSelected = onMajorSelected
                        )
                        ParentMiddleDropdown(
                            label = "中項目",
                            options = state.middleOptions,
                            selectedId = state.selectedMiddleId,
                            enabled = state.selectedMajorId != null,
                            onSelected = onMiddleSelected
                        )
                    }
                }

                OutlinedTextField(
                    value = state.newCategoryName,
                    onValueChange = onNameChange,
                    label = {
                        Text(
                            when (state.categoryTab) {
                                CategoryManagementLevel.MAJOR -> "新しい大項目名"
                                CategoryManagementLevel.MIDDLE -> "新しい中項目名"
                                CategoryManagementLevel.MINOR -> "新しい小項目名"
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Button(
                    onClick = onAddCategory,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(state.categoryTab.addButtonLabel)
                }

                state.categoryMessage?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (message.contains("すでに存在")) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }
            }
        }

        when (state.categoryTab) {
            CategoryManagementLevel.MIDDLE -> {
                Text(
                    text = "表示対象",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                ParentMajorDropdown(
                    label = "大項目",
                    options = state.majorOptions,
                    selectedId = state.selectedMajorId,
                    onSelected = onMajorSelected
                )
            }
            CategoryManagementLevel.MINOR -> {
                Text(
                    text = "表示対象",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                ParentMajorDropdown(
                    label = "大項目",
                    options = state.majorOptions,
                    selectedId = state.selectedMajorId,
                    onSelected = onMajorSelected
                )
                ParentMiddleDropdown(
                    label = "中項目",
                    options = state.middleOptions,
                    selectedId = state.selectedMiddleId,
                    enabled = state.selectedMajorId != null,
                    onSelected = onMiddleSelected
                )
            }
            CategoryManagementLevel.MAJOR -> Unit
        }

        if (state.filteredCategoryItems.isEmpty()) {
            InfoCard {
                Text(
                    text = "${state.categoryTab.label}はまだ登録されていません。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            state.filteredCategoryItems.forEach { item ->
                CategoryListRow(
                    item = item,
                    onEdit = { onEditCategory(item) },
                    onToggleActive = { onToggleCategory(item) }
                )
            }
        }
    }
}

@Composable
private fun CategoryListRow(
    item: CategoryDisplayItem,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit
) {
    InfoCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = item.fullPath,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "階層: ${item.level.label}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (item.category.isActive) "状態: 有効" else "状態: 無効",
                style = MaterialTheme.typography.bodyMedium,
                color = if (item.category.isActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onEdit) {
                    Text("編集")
                }
                TextButton(onClick = onToggleActive) {
                    Text(if (item.category.isActive) "無効化" else "復帰")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ParentMajorDropdown(
    label: String,
    options: List<CategoryParentOption>,
    selectedId: Long?,
    onSelected: (Long?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.id == selectedId }?.label ?: "選択してください"

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = {
                        onSelected(option.id)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ParentMiddleDropdown(
    label: String,
    options: List<CategoryParentOption>,
    selectedId: Long?,
    enabled: Boolean,
    onSelected: (Long?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.id == selectedId }?.label ?: "選択してください"

    ExposedDropdownMenuBox(
        expanded = expanded && enabled,
        onExpandedChange = { if (enabled) expanded = it }
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded && enabled,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = {
                        onSelected(option.id)
                        expanded = false
                    }
                )
            }
        }
    }
}

data class CategoryParentOption(
    val id: Long,
    val label: String
)
