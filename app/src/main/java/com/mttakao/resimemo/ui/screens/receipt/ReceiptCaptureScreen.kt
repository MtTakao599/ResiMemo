package com.mttakao.resimemo.ui.screens.receipt

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.mttakao.resimemo.ui.components.LoadingOverlay
import com.mttakao.resimemo.ui.components.ResiMemoScaffold
import com.mttakao.resimemo.util.CropConfidence
import com.mttakao.resimemo.util.OcrImageCandidate
import com.mttakao.resimemo.util.ReceiptImageLoadMessages
import com.mttakao.resimemo.util.ReceiptImageLoadResult
import com.mttakao.resimemo.util.ReceiptImageLoader
import com.mttakao.resimemo.util.WhiteRegionCropRect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ReceiptCaptureResult(
    val originalImagePath: String,
    val ocrImagePath: String,
    val guideImagePath: String,
    val whiteCropImagePath: String?,
    val wasCropped: Boolean,
    val ocrImageWidth: Int,
    val ocrImageHeight: Int,
    val guideCropped: Boolean = false,
    val whiteRegionDetected: Boolean = false,
    val whiteRegionScore: Float? = null,
    val whiteRegionFailureReason: String? = null,
    val whiteCropRect: WhiteRegionCropRect? = null,
    val cropConfidence: CropConfidence? = null,
    val shadowCorrectionApplied: Boolean = false,
    val averageLuminance: Float? = null,
    val ocrCandidates: List<OcrImageCandidate> = emptyList(),
    val originalImageSizeLabel: String = "",
    val guideOcrImagePath: String = "",
    val captureSource: String = "gallery"
)

private enum class GalleryStep {
    SELECT,
    CONFIRM
}

@Composable
fun ReceiptCaptureScreen(
    onNavigateUp: () -> Unit,
    onImageReady: (ReceiptCaptureResult) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var step by remember { mutableStateOf(GalleryStep.SELECT) }
    var pendingImagePath by remember { mutableStateOf<String?>(null) }
    var isPreparing by remember { mutableStateOf(false) }
    var galleryPromptLaunched by remember { mutableStateOf(false) }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        scope.launch {
            handleSelectedGalleryUri(
                context = context,
                uri = uri,
                snackbarHostState = snackbarHostState,
                onSuccess = { path ->
                    pendingImagePath = path
                    step = GalleryStep.CONFIRM
                }
            )
        }
    }

    LaunchedEffect(galleryPromptLaunched) {
        if (!galleryPromptLaunched) {
            galleryPromptLaunched = true
            galleryLauncher.launch("image/*")
        }
    }

    val screenTitle = when (step) {
        GalleryStep.CONFIRM -> ReceiptCaptureUiLabels.CONFIRM_TITLE
        GalleryStep.SELECT -> ReceiptCaptureUiLabels.GALLERY_TITLE
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ResiMemoScaffold(
            title = screenTitle,
            onNavigateUp = {
                when (step) {
                    GalleryStep.CONFIRM -> {
                        pendingImagePath = null
                        step = GalleryStep.SELECT
                        galleryLauncher.launch("image/*")
                    }
                    GalleryStep.SELECT -> onNavigateUp()
                }
            },
            bottomBar = when (step) {
                GalleryStep.SELECT -> {
                    {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { galleryLauncher.launch("image/*") },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(ReceiptCaptureUiLabels.SELECT_RECEIPT_IMAGE)
                            }
                            OutlinedButton(
                                onClick = onNavigateUp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("キャンセル")
                            }
                        }
                    }
                }
                GalleryStep.CONFIRM -> pendingImagePath?.let {
                    {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (isPreparing) return@Button
                                    isPreparing = true
                                    scope.launch {
                                        try {
                                            val prepared = ReceiptCaptureHelper.prepareCaptureResult(
                                                context = context,
                                                imagePath = it
                                            )
                                            if (prepared != null) {
                                                onImageReady(prepared)
                                            } else {
                                                snackbarHostState.showSnackbar(
                                                    ReceiptImageLoadMessages.LOAD_FAILED
                                                )
                                            }
                                        } finally {
                                            isPreparing = false
                                        }
                                    }
                                },
                                enabled = !isPreparing,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    if (isPreparing) {
                                        "画像を準備中…"
                                    } else {
                                        ReceiptCaptureUiLabels.READ_WITH_THIS_IMAGE
                                    }
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    pendingImagePath = null
                                    step = GalleryStep.SELECT
                                    galleryLauncher.launch("image/*")
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(ReceiptCaptureUiLabels.RESELECT_IMAGE)
                            }
                        }
                    }
                }
            }
        ) { paddingModifier ->
            when (step) {
                GalleryStep.SELECT -> Column(
                    modifier = paddingModifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = ReceiptCaptureUiLabels.SELECT_RECEIPT_IMAGE,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = "端末内に保存したレシート画像を選んで読み取ります。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                GalleryStep.CONFIRM -> pendingImagePath?.let { path ->
                    Box(modifier = paddingModifier.fillMaxSize()) {
                        ReceiptCaptureConfirmContent(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            imagePath = path,
                            fromGallery = true
                        )
                        if (isPreparing) {
                            LoadingOverlay("レシート画像を準備しています…")
                        }
                    }
                }
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 72.dp)
        )
    }
}

private suspend fun handleSelectedGalleryUri(
    context: Context,
    uri: Uri?,
    snackbarHostState: SnackbarHostState,
    onSuccess: (String) -> Unit
) {
    val result = withContext(Dispatchers.IO) {
        ReceiptImageLoader.loadFromUri(context, uri)
    }
    when (result) {
        is ReceiptImageLoadResult.Success -> onSuccess(result.path)
        is ReceiptImageLoadResult.Error -> snackbarHostState.showSnackbar(result.message)
    }
}
