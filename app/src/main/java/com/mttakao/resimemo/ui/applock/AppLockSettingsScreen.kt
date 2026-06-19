package com.mttakao.resimemo.ui.applock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mttakao.resimemo.ui.components.InfoCard
import com.mttakao.resimemo.ui.components.ResiMemoScaffold
import com.mttakao.resimemo.ui.components.screenScrollContentPadding

@Composable
fun AppLockSettingsScreen(
    viewModel: AppLockSettingsViewModel,
    onNavigateUp: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.refreshEnabledState()
    }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeMessage()
    }

    ResiMemoScaffold(title = "アプリロック", onNavigateUp = onNavigateUp) { paddingModifier ->
        Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { _ ->
            if (state.flow == AppLockSettingsFlow.MAIN) {
                LazyColumn(
                    modifier = paddingModifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    contentPadding = screenScrollContentPadding(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        InfoCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "アプリロック",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "アプリを開くときにPIN入力を求めます。",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "現在の状態: ${if (state.isEnabled) "オン" else "オフ"}",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                        }
                    }
                    item {
                        InfoCard {
                            Text(
                                text = "アプリロックは、アプリを開くときの簡易保護です。\n" +
                                    "バックアップファイルを共有・保存する場合は、保存先にご注意ください。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!state.isEnabled) {
                        item {
                            OutlinedButton(
                                onClick = viewModel::startEnableFlow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("アプリロックを有効にする")
                            }
                        }
                    } else {
                        item {
                            OutlinedButton(
                                onClick = viewModel::startChangePinFlow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("PINを変更")
                            }
                        }
                        item {
                            OutlinedButton(
                                onClick = viewModel::startDisableFlow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("アプリロックを無効にする")
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = paddingModifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = state.prompt,
                        style = MaterialTheme.typography.titleMedium
                    )
                    PinDotsDisplay(enteredLength = state.pinInput.length)
                    state.errorMessage?.let { message ->
                        Text(
                            text = message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    PinKeypad(
                        onDigit = viewModel::appendDigit,
                        onDelete = viewModel::deleteDigit,
                        onConfirm = viewModel::submitPin,
                        confirmEnabled = state.pinInput.isNotEmpty()
                    )
                    TextButton(
                        onClick = viewModel::cancelFlow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("キャンセル")
                    }
                }
            }
        }
    }
}
