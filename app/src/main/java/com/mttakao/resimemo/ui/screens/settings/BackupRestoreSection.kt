package com.mttakao.resimemo.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mttakao.resimemo.domain.backup.ResiMemoBackupSchema
import com.mttakao.resimemo.ui.components.InfoCard

@Composable
fun BackupRestoreSection(
    onCreateBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onCreateFullBackup: () -> Unit,
    onRestoreFullBackup: () -> Unit,
    debugDatabaseInfo: String? = null
) {
    InfoCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("バックアップ・復元", style = MaterialTheme.typography.titleMedium)

            Text(
                text = "アプリをアンインストールすると、端末内の家計簿データとレシート画像は削除されます。再インストール前や端末変更前には、画像込みバックアップを作成してください。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text("通常バックアップ", style = MaterialTheme.typography.titleSmall)
            Text(
                text = "通常バックアップは家計簿データのみを保存します。レシート画像は含まれません。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "バックアップファイルには、店舗名・購入日・明細・金額・収入などの家計簿データが含まれます。保存先や共有先の管理にご注意ください。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onCreateBackup,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("バックアップを作成")
            }
            OutlinedButton(
                onClick = onRestoreBackup,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("バックアップから復元")
            }

            Text("完全バックアップ", style = MaterialTheme.typography.titleSmall)
            Text(
                text = "画像込みバックアップは、家計簿データとレシート画像をZIP形式で保存します。端末移行や再インストール前の保存に使用してください。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Excel出力は集計・確認用です。データ移行にはバックアップ・復元を使用してください。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onCreateFullBackup,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("画像込みバックアップを作成")
            }
            OutlinedButton(
                onClick = onRestoreFullBackup,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("画像込みバックアップから復元")
            }

            debugDatabaseInfo?.let { info ->
                Text("開発用情報", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = info,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
