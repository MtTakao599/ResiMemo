package com.mttakao.resimemo.ui.screens.receipt

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.mttakao.resimemo.ui.components.LoadingOverlay
import com.mttakao.resimemo.util.BitmapThumbnailUtils
import com.mttakao.resimemo.util.ReceiptImageLoadMessages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ReceiptCaptureConfirmContent(
    modifier: Modifier = Modifier,
    imagePath: String,
    fromGallery: Boolean
) {
    var previewBitmap by remember(imagePath) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var previewLoaded by remember(imagePath) { mutableStateOf(false) }
    LaunchedEffect(imagePath) {
        previewLoaded = false
        previewBitmap = withContext(Dispatchers.IO) {
            BitmapThumbnailUtils.decodeThumbnail(imagePath, maxSizePx = 960)?.asImageBitmap()
        }
        previewLoaded = true
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!fromGallery) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "レシートが小さい場合は撮り直してください",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "背景文字が入ると読み取り精度が下がります",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        when {
            previewBitmap != null -> Image(
                bitmap = previewBitmap!!,
                contentDescription = "レシート画像プレビュー",
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                contentScale = ContentScale.Fit
            )
            !previewLoaded -> LoadingOverlay("プレビューを読み込み中…")
            else -> Text(
                text = ReceiptImageLoadMessages.LOAD_FAILED,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}
