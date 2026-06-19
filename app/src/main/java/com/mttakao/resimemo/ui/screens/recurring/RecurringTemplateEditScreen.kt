package com.mttakao.resimemo.ui.screens.recurring

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mttakao.resimemo.domain.recurring.RecurringEntryType
import com.mttakao.resimemo.ui.components.CategoryPickerButton
import com.mttakao.resimemo.ui.components.ResiMemoScaffold
import com.mttakao.resimemo.ui.components.formScrollContent

@Composable
fun RecurringTemplateEditScreen(
    viewModel: RecurringTemplateEditViewModel,
    onNavigateUp: () -> Unit,
    onSaved: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showCategoryDialog by remember { mutableStateOf(false) }

    ResiMemoScaffold(
        title = if (state.isEditMode) "テンプレートを編集" else "テンプレートを追加",
        onNavigateUp = onNavigateUp,
        bottomBar = {
            Button(
                onClick = { viewModel.save(onSaved) },
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(modifier = Modifier.padding(end = 8.dp))
                }
                Text("保存")
            }
        }
    ) { paddingModifier ->
        Column(
            modifier = paddingModifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .formScrollContent()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("種別", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TypeOption(
                    label = "支出",
                    selected = state.type == RecurringEntryType.EXPENSE,
                    enabled = !state.isEditMode,
                    onSelect = { viewModel.updateType(RecurringEntryType.EXPENSE) }
                )
                TypeOption(
                    label = "収入",
                    selected = state.type == RecurringEntryType.INCOME,
                    enabled = !state.isEditMode,
                    onSelect = { viewModel.updateType(RecurringEntryType.INCOME) }
                )
            }

            OutlinedTextField(
                value = state.title,
                onValueChange = viewModel::updateTitle,
                label = { Text("名称") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = state.amountText,
                onValueChange = viewModel::updateAmount,
                label = { Text("金額") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )

            CategoryPickerButton(
                categoryId = state.selectedCategoryId,
                categories = state.pickerCategories,
                onCategorySelected = viewModel::updateCategory,
                modifier = Modifier.fillMaxWidth(),
                showDialog = showCategoryDialog,
                onShowDialogChange = { showCategoryDialog = it }
            )

            OutlinedTextField(
                value = state.dayOfMonthText,
                onValueChange = viewModel::updateDayOfMonth,
                label = { Text("毎月の日付 (1〜31)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                supportingText = { Text("月に存在しない日は月末に丸めます") }
            )

            OutlinedTextField(
                value = state.memo,
                onValueChange = viewModel::updateMemo,
                label = { Text("メモ（任意）") },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("有効")
                Switch(
                    checked = state.isActive,
                    onCheckedChange = viewModel::updateActive
                )
            }

            state.errorMessage?.let { message ->
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun TypeOption(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit
) {
    Row(
        modifier = Modifier
            .selectable(selected = selected, enabled = enabled, onClick = onSelect)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onSelect, enabled = enabled)
        Text(label)
    }
}
