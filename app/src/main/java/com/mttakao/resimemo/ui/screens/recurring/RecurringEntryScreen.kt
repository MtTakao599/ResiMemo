package com.mttakao.resimemo.ui.screens.recurring

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mttakao.resimemo.domain.recurring.RecurringEntryType
import com.mttakao.resimemo.ui.components.navigationBarBottomInset
import com.mttakao.resimemo.ui.components.ResiMemoScaffold
import com.mttakao.resimemo.ui.theme.AmountColors

@Composable
fun RecurringEntryScreen(
    viewModel: RecurringEntryViewModel,
    onNavigateUp: () -> Unit,
    onAddTemplate: () -> Unit,
    onEditTemplate: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.consumeSnackbar()
        }
    }

    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.consumeError()
        }
    }

    state.confirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = viewModel::dismissConfirm,
            title = { Text("今月分を登録しますか？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(target.title, style = MaterialTheme.typography.titleMedium)
                    Text(target.scheduledDateLabel)
                    Text(target.amountText)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmRegister,
                    enabled = !state.isRegistering
                ) {
                    Text("登録する")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissConfirm) {
                    Text("キャンセル")
                }
            }
        )
    }

    val scrollBottomPadding = navigationBarBottomInset(16.dp)

    ResiMemoScaffold(
        title = "固定費・定期収入",
        onNavigateUp = onNavigateUp,
        snackbarHostState = snackbarHostState
    ) { paddingModifier ->
        Column(
            modifier = paddingModifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 16.dp, bottom = scrollBottomPadding),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SectionTitle("今月の登録候補")
            if (state.candidates.isEmpty()) {
                Text(
                    text = "登録候補はありません",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                state.candidates.forEach { candidate ->
                    CandidateRow(
                        candidate = candidate,
                        isRegistering = state.isRegistering,
                        onRegister = { viewModel.requestRegister(candidate) }
                    )
                }
            }

            SectionTitle("登録済み")
            if (state.registered.isEmpty()) {
                Text(
                    text = "今月の登録済みはありません",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                state.registered.forEach { item ->
                    RegisteredRow(item = item)
                }
            }

            SectionTitle("テンプレート")
            state.templates.forEach { template ->
                TemplateRow(
                    item = template,
                    onClick = { onEditTemplate(template.id) },
                    onToggleActive = { viewModel.setTemplateActive(template.id, !template.isActive) }
                )
            }

            OutlinedButton(
                onClick = onAddTemplate,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("テンプレートを追加")
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium
    )
}

@Composable
private fun CandidateRow(
    candidate: RecurringCandidateUi,
    isRegistering: Boolean,
    onRegister: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(candidate.title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = "${candidate.amountText}  ${candidate.monthDayLabel}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = amountColorFor(candidate.type)
                )
            }
        }
        OutlinedButton(
            onClick = onRegister,
            enabled = !isRegistering,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isRegistering) {
                CircularProgressIndicator(modifier = Modifier.padding(end = 8.dp))
            }
            Text("今月分を登録")
        }
    }
}

@Composable
private fun RegisteredRow(item: RecurringRegisteredUi) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = item.amountText,
                style = MaterialTheme.typography.bodyMedium,
                color = amountColorFor(item.type)
            )
        }
        Text(
            text = "登録済み",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun TemplateRow(
    item: RecurringTemplateListItemUi,
    onClick: () -> Unit,
    onToggleActive: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (item.isActive) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Text(
                    text = "${item.amountText}  毎月${item.dayOfMonth}日  ${item.categoryPath}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!item.isActive) {
                    Text(
                        text = "無効",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        TextButton(onClick = onToggleActive) {
            Text(if (item.isActive) "無効化" else "有効に戻す")
        }
    }
}

@Composable
private fun amountColorFor(type: RecurringEntryType) = when (type) {
    RecurringEntryType.EXPENSE -> AmountColors.expenseAmountColor()
    RecurringEntryType.INCOME -> AmountColors.incomeAmountColor()
}
