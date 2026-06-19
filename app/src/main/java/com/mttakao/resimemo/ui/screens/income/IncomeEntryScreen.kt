package com.mttakao.resimemo.ui.screens.income

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mttakao.resimemo.data.repository.IncomeRepository
import com.mttakao.resimemo.ui.components.CategoryPickerButton
import com.mttakao.resimemo.ui.components.LoadingOverlay
import com.mttakao.resimemo.ui.components.ResiMemoScaffold
import com.mttakao.resimemo.ui.components.formScrollContent
import com.mttakao.resimemo.util.CurrencyUtils
import kotlinx.coroutines.launch

@Composable
fun IncomeEntryScreen(
    viewModel: IncomeEntryViewModel,
    onNavigateUp: () -> Unit,
    onSaved: () -> Unit,
    onDeleted: () -> Unit = onNavigateUp
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var categoryDialogOpen by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val screenTitle = if (state.isEditMode) "収入を修正" else "収入を登録"
    val saveLabel = if (state.isEditMode) "変更を保存" else "保存"

    if (state.showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = viewModel::dismissDeleteConfirm,
            title = { Text("この収入を削除しますか？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = state.title.ifBlank { IncomeRepository.DEFAULT_TITLE },
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = CurrencyUtils.formatYen(
                            CurrencyUtils.parseYen(state.amountText) ?: 0
                        ),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text("この操作は元に戻せません。")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.delete {
                            scope.launch {
                                snackbarHostState.showSnackbar("収入を削除しました")
                                onDeleted()
                            }
                        }
                    },
                    enabled = !state.isDeleting
                ) {
                    Text("削除する", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissDeleteConfirm) {
                    Text("キャンセル")
                }
            }
        )
    }

    ResiMemoScaffold(
        title = screenTitle,
        onNavigateUp = onNavigateUp,
        snackbarHostState = snackbarHostState,
        bottomBar = if (!state.isLoading && state.loadErrorMessage == null) {
            {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { viewModel.save(onSaved) },
                        enabled = !state.isSaving && !state.isDeleting,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (state.isSaving) {
                            CircularProgressIndicator(modifier = Modifier.padding(end = 8.dp))
                        }
                        Text(saveLabel)
                    }
                    if (state.isEditMode) {
                        OutlinedButton(
                            onClick = viewModel::requestDeleteConfirm,
                            enabled = !state.isSaving && !state.isDeleting,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Text("削除")
                        }
                        OutlinedButton(
                            onClick = onNavigateUp,
                            enabled = !state.isSaving && !state.isDeleting,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("キャンセル")
                        }
                    }
                }
            }
        } else {
            null
        }
    ) { paddingModifier ->
        when {
            state.isLoading -> {
                Column(modifier = paddingModifier.fillMaxSize()) {
                    LoadingOverlay(message = "読み込み中...")
                }
            }
            state.loadErrorMessage != null -> {
                Column(
                    modifier = paddingModifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = state.loadErrorMessage ?: "",
                        color = MaterialTheme.colorScheme.error
                    )
                    OutlinedButton(onClick = onNavigateUp) {
                        Text("戻る")
                    }
                }
            }
            else -> {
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
                        value = state.title,
                        onValueChange = viewModel::updateTitle,
                        label = { Text("収入名") },
                        placeholder = { Text("給与") },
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
                        categories = state.categories,
                        onCategorySelected = viewModel::updateCategory,
                        modifier = Modifier.fillMaxWidth(),
                        showDialog = categoryDialogOpen,
                        onShowDialogChange = { categoryDialogOpen = it },
                        allowUnset = false
                    )
                    OutlinedTextField(
                        value = state.memo,
                        onValueChange = viewModel::updateMemo,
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
    }
}
