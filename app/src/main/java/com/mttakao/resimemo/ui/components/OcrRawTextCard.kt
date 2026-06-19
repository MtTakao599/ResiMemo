package com.mttakao.resimemo.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

private const val DEFAULT_PREVIEW_LINE_COUNT = 30

@Composable
fun OcrRawTextCard(
    rawText: String,
    modifier: Modifier = Modifier,
    defaultExpanded: Boolean = false,
    previewLineCount: Int = DEFAULT_PREVIEW_LINE_COUNT
) {
    var expanded by rememberSaveable { mutableStateOf(defaultExpanded) }
    val context = LocalContext.current
    val displayText = rawText.ifBlank { "OCR全文が空です" }
    val lines = remember(displayText) { displayText.lines() }
    val hasMoreLines = lines.size > previewLineCount
    val visibleLines = if (expanded || !hasMoreLines) lines else lines.take(previewLineCount)
    val maxHeight = if (expanded) 480.dp else 240.dp

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { copyToClipboard(context, displayText) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("コピー")
                }
                if (hasMoreLines) {
                    OutlinedButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (expanded) "行数を戻す" else "全文を表示")
                    }
                }
            }
            Text(
                text = "${lines.size}行",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
            ) {
                itemsIndexed(
                    items = visibleLines,
                    key = { index, line -> "$index:$line" }
                ) { _, line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            if (!expanded && hasMoreLines) {
                Text(
                    text = "… 残り${lines.size - previewLineCount}行（全文を表示で展開）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("OCR全文", text))
}
