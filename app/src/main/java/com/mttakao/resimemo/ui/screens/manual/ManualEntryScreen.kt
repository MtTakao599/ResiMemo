package com.mttakao.resimemo.ui.screens.manual

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.text.KeyboardOptions
import com.mttakao.resimemo.ui.components.CategoryPickerButton
import com.mttakao.resimemo.ui.components.ResiMemoScaffold
import com.mttakao.resimemo.ui.components.formScrollContent

@Composable
fun ManualEntryScreen(
    viewModel: ManualEntryViewModel,
    onNavigateUp: () -> Unit,
    onSaved: () -> Unit,
    onSavedToDaily: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showCategoryDialog by remember { mutableStateOf(false) }

    ResiMemoScaffold(
        title = "手入力登録",
        onNavigateUp = onNavigateUp,
        bottomBar = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { viewModel.save(onSaved) },
                    enabled = !state.isSaving,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (state.isSaving) {
                        CircularProgressIndicator(modifier = Modifier.padding(end = 8.dp))
                    }
                    Text("保存してホームへ")
                }
                OutlinedButton(
                    onClick = { viewModel.save(onSavedToDaily) },
                    enabled = !state.isSaving,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("保存して日別一覧へ")
                }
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
            OutlinedTextField(
                value = state.dateText,
                onValueChange = viewModel::updateDate,
                label = { Text("日付 (yyyy-MM-dd)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = state.storeName,
                onValueChange = viewModel::updateStoreName,
                label = { Text("店舗名") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            CategoryPickerButton(
                categoryId = state.selectedCategoryId,
                categories = state.categories,
                onCategorySelected = viewModel::updateCategory,
                showDialog = showCategoryDialog,
                onShowDialogChange = { showCategoryDialog = it },
                allowUnset = true
            )

            OutlinedTextField(
                value = state.amountText,
                onValueChange = viewModel::updateAmount,
                label = { Text("金額") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            OutlinedTextField(
                value = state.note,
                onValueChange = viewModel::updateNote,
                label = { Text("メモ") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3
            )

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
