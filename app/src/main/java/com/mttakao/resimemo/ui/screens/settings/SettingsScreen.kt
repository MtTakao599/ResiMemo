package com.mttakao.resimemo.ui.screens.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mttakao.resimemo.BuildConfig
import com.mttakao.resimemo.domain.ai.AiParseFeature
import com.mttakao.resimemo.domain.ai.AiParseMode
import com.mttakao.resimemo.domain.backup.FULL_BACKUP_MIME_TYPE
import com.mttakao.resimemo.domain.backup.ResiMemoBackupDateCodec
import com.mttakao.resimemo.domain.backup.ResiMemoBackupSchema
import com.mttakao.resimemo.data.db.ResiMemoDatabaseFactory
import com.mttakao.resimemo.data.db.ResiMemoDatabaseMigrations
import com.mttakao.resimemo.ui.applock.AppLockSettingRow
import com.mttakao.resimemo.ui.components.InfoCard
import com.mttakao.resimemo.ui.components.ResiMemoScaffold
import com.mttakao.resimemo.ui.components.screenScrollContentPadding
import com.mttakao.resimemo.util.BackupFileHelper
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateUp: () -> Unit,
    onNavigateToRecurringEntries: () -> Unit = {},
    onNavigateToAppLockSettings: () -> Unit = {},
    enableAiParseSettings: Boolean = AiParseFeature.isSettingsEnabled
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val contentResolver = context.contentResolver

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ResiMemoBackupSchema.MIME_TYPE)
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackup(uri, contentResolver)
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.prepareRestore(uri, contentResolver, expectFullZip = false)
        }
    }

    val createFullBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(FULL_BACKUP_MIME_TYPE)
    ) { uri ->
        if (uri != null) {
            viewModel.exportFullBackup(uri, contentResolver)
        }
    }

    val openFullBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.prepareFullRestore(uri, contentResolver)
        }
    }

    LaunchedEffect(state.backupMessage) {
        val message = state.backupMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearBackupMessage()
    }

    state.restorePreview?.let { preview ->
        if (state.showRestorePreviewDialog) {
            AlertDialog(
                onDismissRequest = viewModel::dismissRestorePreview,
                title = { Text("バックアップ内容を確認") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("作成日時:\n${ResiMemoBackupDateCodec.formatPreviewDateTime(preview.exportedAt)}")
                        Text("アプリバージョン:\n${preview.appVersion}")
                        Text(
                            text = buildString {
                                appendLine("内容:")
                                appendLine("レシート ${preview.receiptCount}件")
                                appendLine("明細 ${preview.itemCount}件")
                                appendLine("収入 ${preview.incomeCount}件")
                                appendLine("カテゴリ ${preview.categoryCount}件")
                                if (preview.recurringTemplateCount > 0 || preview.recurringOccurrenceCount > 0) {
                                    appendLine("定期テンプレート ${preview.recurringTemplateCount}件")
                                    appendLine("定期登録済み ${preview.recurringOccurrenceCount}件")
                                }
                                if (preview.includesImages) {
                                    appendLine("画像 ${preview.imageCount}件")
                                    if (preview.missingImageCount > 0) {
                                        appendLine("欠落画像 ${preview.missingImageCount}件")
                                    }
                                }
                            }
                        )
                        Text(
                            text = if (preview.includesImages) {
                                "注意:\n現在のデータはバックアップの内容で置き換えられます。\n" +
                                    "レシート画像も含めて復元されます。"
                            } else {
                                "注意:\n現在のデータはバックアップの内容で置き換えられます。\n" +
                                    ResiMemoBackupSchema.IMAGES_NOT_INCLUDED_USER_MESSAGE
                            }
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = viewModel::requestRestoreFinalConfirm) {
                        Text("復元する")
                    }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::dismissRestorePreview) {
                        Text("キャンセル")
                    }
                }
            )
        }
    }

    if (state.showRestoreFinalConfirmDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissRestoreFinalConfirm,
            title = {
                Text(
                    if (state.restoreIncludesImages) {
                        "画像込みバックアップから復元します"
                    } else {
                        "データを復元しますか？"
                    }
                )
            },
            text = {
                Text(
                    if (state.restoreIncludesImages) {
                        "現在の家計簿データ、収入、分類、固定費、レシート画像はすべて置き換えられます。\n\n" +
                            "この操作は元に戻せません。\n\n" +
                            "復元しますか？"
                    } else {
                        "現在のデータはバックアップの内容で置き換えられます。\n" +
                            "この操作は元に戻せません。\n" +
                            "必要な場合は、先に現在のデータをバックアップしてください。"
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmRestore) {
                    Text("復元する")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissRestoreFinalConfirm) {
                    Text("キャンセル")
                }
            }
        )
    }

    if (state.showAiParseConfirmDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissAiParseConfirmDialog,
            title = { Text("AI解析を有効にしますか？") },
            text = {
                Text(
                    "AI解析を使うと、OCRで読み取った文字情報を外部AIサービスへ送信します。" +
                        "レシート画像そのものは送信しません。"
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmAiParseEnable) {
                    Text("有効にする")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissAiParseConfirmDialog) {
                    Text("キャンセル")
                }
            }
        )
    }

    if (state.showMonthStartDayDialog) {
        MonthStartDayPickerDialog(
            selectedDay = state.monthStartDay,
            onDismiss = viewModel::dismissMonthStartDayDialog,
            onSelect = viewModel::setMonthStartDay
        )
    }

    if (state.showThemeModeDialog) {
        ThemeModePickerDialog(
            selectedMode = state.themeMode,
            onDismiss = viewModel::dismissThemeModeDialog,
            onSelect = viewModel::setThemeMode
        )
    }

    ResiMemoScaffold(title = "設定", onNavigateUp = onNavigateUp) { paddingModifier ->
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { _ ->
            LazyColumn(
                modifier = paddingModifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = screenScrollContentPadding(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    SettingsSectionTitle("家計簿設定")
                }

                item {
                    SettingsSubsectionTitle("分類管理")
                }

                item {
                    CategoryManagementSection(
                        state = state,
                        onTabSelected = viewModel::setCategoryTab,
                        onNameChange = viewModel::updateNewCategoryName,
                        onMajorSelected = viewModel::selectMajorCategory,
                        onMiddleSelected = viewModel::selectMiddleCategory,
                        onAddCategory = viewModel::addCategoryForCurrentTab,
                        onToggleCategory = viewModel::toggleCategory,
                        onEditCategory = viewModel::beginEditCategory,
                        onDismissEdit = viewModel::dismissEditCategory,
                        onEditingNameChange = viewModel::updateEditingCategoryName,
                        onSaveEdit = viewModel::saveEditedCategory
                    )
                }

                item {
                    SettingsSubsectionTitle("固定費・定期収入")
                }

                item {
                    OutlinedButton(
                        onClick = onNavigateToRecurringEntries,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("固定費・定期収入")
                    }
                }

                item {
                    SettingsSubsectionTitle("月の開始日")
                }

                item {
                    MonthStartDaySettingRow(
                        monthStartDay = state.monthStartDay,
                        onClick = viewModel::openMonthStartDayDialog
                    )
                }

                item {
                    SettingsSectionTitle("表示")
                }

                item {
                    SettingsSubsectionTitle("テーマ")
                }

                item {
                    ThemeModeSettingRow(
                        themeMode = state.themeMode,
                        onClick = viewModel::openThemeModeDialog
                    )
                }

                item {
                    SettingsSectionTitle("セキュリティ")
                }

                item {
                    AppLockSettingRow(
                        isEnabled = state.appLockEnabled,
                        onClick = onNavigateToAppLockSettings
                    )
                }

                item {
                    SettingsSectionTitle("データ")
                }

                item {
                    BackupRestoreSection(
                        onCreateBackup = {
                            createBackupLauncher.launch(BackupFileHelper.defaultBackupFileName())
                        },
                        onRestoreBackup = {
                            openBackupLauncher.launch(
                                arrayOf(
                                    ResiMemoBackupSchema.MIME_TYPE,
                                    "text/plain",
                                    "application/*"
                                )
                            )
                        },
                        onCreateFullBackup = {
                            createFullBackupLauncher.launch(BackupFileHelper.defaultFullBackupFileName())
                        },
                        onRestoreFullBackup = {
                            openFullBackupLauncher.launch(
                                arrayOf(
                                    FULL_BACKUP_MIME_TYPE,
                                    "application/octet-stream",
                                    "*/*"
                                )
                            )
                        },
                        debugDatabaseInfo = if (BuildConfig.DEBUG) {
                            "DBバージョン: ${ResiMemoDatabaseMigrations.DATABASE_VERSION}\n" +
                                "DBパス: ${ResiMemoDatabaseFactory.databaseFilePath(context)}"
                        } else {
                            null
                        }
                    )
                }

                item {
                    SettingsSectionTitle("アプリ情報")
                }

                item {
                    InfoCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("プライバシー", style = MaterialTheme.typography.titleMedium)
                            AppInfoTexts.PRIVACY_BULLETS.forEach { bullet ->
                                Text(
                                    text = "・$bullet",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = AppInfoTexts.BACKUP_NOTE,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    InfoCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("アプリについて", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "レシメモ (ResiMemo)",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = AppInfoTexts.ABOUT,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                item {
                    InfoCard {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("バージョン", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = BuildConfig.VERSION_NAME,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (enableAiParseSettings) {
                    item {
                        SettingsDeveloperSection(
                            state = state,
                            onOcrDebugChange = viewModel::setOcrDebugDisplay,
                            onDualOcrChange = viewModel::setDualOcrEnabled,
                            onAiParseModeChange = viewModel::setAiParseMode,
                            onAiParseEndpointChange = viewModel::updateAiParseEndpoint,
                            onAiParseTokenChange = viewModel::updateAiParseToken,
                            onAiParseTimeoutChange = viewModel::updateAiParseTimeoutSeconds
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsDeveloperSection(
    state: SettingsUiState,
    onOcrDebugChange: (Boolean) -> Unit,
    onDualOcrChange: (Boolean) -> Unit,
    onAiParseModeChange: (AiParseMode) -> Unit,
    onAiParseEndpointChange: (String) -> Unit,
    onAiParseTokenChange: (String) -> Unit,
    onAiParseTimeoutChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SettingsSectionTitle("開発者向け")

        InfoCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("OCRデバッグ表示", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "処理状況ログをOCR画面に表示します",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = state.ocrDebugDisplay,
                    onCheckedChange = onOcrDebugChange
                )
            }
        }

        InfoCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("読み取り精度を上げる", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "2通りの切り抜きで読み取り、うまく読めた方を使います",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = state.dualOcrEnabled,
                    onCheckedChange = onDualOcrChange
                )
            }
        }

        InfoCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("AI解析モード", style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = "外部AIサービスを利用してOCR結果を解析します。通常利用ではオフのままで問題ありません。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AiParseMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = state.aiParseMode == mode,
                                onClick = { onAiParseModeChange(mode) }
                            )
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = state.aiParseMode == mode,
                            onClick = { onAiParseModeChange(mode) }
                        )
                        Column(modifier = Modifier.padding(start = 8.dp)) {
                            Text(text = mode.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                val aiFieldsEnabled = state.aiParseMode.isEnabled
                OutlinedTextField(
                    value = state.aiParseEndpoint,
                    onValueChange = onAiParseEndpointChange,
                    label = { Text("AI解析エンドポイント") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = aiFieldsEnabled
                )
                OutlinedTextField(
                    value = state.aiParseToken,
                    onValueChange = onAiParseTokenChange,
                    label = { Text("AI解析トークン") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = aiFieldsEnabled,
                    visualTransformation = PasswordVisualTransformation()
                )
                OutlinedTextField(
                    value = state.aiParseTimeoutSeconds,
                    onValueChange = onAiParseTimeoutChange,
                    label = { Text("AI解析タイムアウト（秒）") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = aiFieldsEnabled
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionTitle(text: String) {
    Text(text = text, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun SettingsSubsectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp)
    )
}
