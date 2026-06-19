package com.mttakao.resimemo.ui.screens.receipt

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import android.view.Surface
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mttakao.resimemo.ui.components.LoadingOverlay
import com.mttakao.resimemo.ui.components.ReceiptGuideOverlay
import com.mttakao.resimemo.ui.components.ResiMemoScaffold
import com.mttakao.resimemo.util.ReceiptImageLoadMessages
import java.util.concurrent.Executor
import kotlinx.coroutines.launch

private enum class CameraStep {
    PREVIEW,
    CONFIRM
}

@Composable
fun ReceiptCameraScreen(
    onNavigateUp: () -> Unit,
    onImageReady: (ReceiptCaptureResult) -> Unit,
    onOpenGallery: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var step by remember { mutableStateOf(CameraStep.PREVIEW) }
    var pendingImagePath by remember { mutableStateOf<String?>(null) }
    var isPreparing by remember { mutableStateOf(false) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            scope.launch {
                snackbarHostState.showSnackbar(ReceiptCameraUiLabels.PERMISSION_REQUIRED)
            }
        }
    }

    DisposableEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
        onDispose { }
    }

    val screenTitle = when (step) {
        CameraStep.PREVIEW -> ReceiptCaptureUiLabels.CAPTURE_TITLE
        CameraStep.CONFIRM -> ReceiptCaptureUiLabels.CONFIRM_TITLE
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ResiMemoScaffold(
            title = screenTitle,
            onNavigateUp = {
                when (step) {
                    CameraStep.CONFIRM -> {
                        pendingImagePath = null
                        step = CameraStep.PREVIEW
                    }
                    CameraStep.PREVIEW -> onNavigateUp()
                }
            },
            bottomBar = when (step) {
                CameraStep.PREVIEW -> if (hasCameraPermission) {
                    {
                        OutlinedButton(
                            onClick = onOpenGallery,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(ReceiptCaptureUiLabels.SELECT_IMAGE)
                        }
                    }
                } else {
                    null
                }
                CameraStep.CONFIRM -> pendingImagePath?.let {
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
                                                onImageReady(prepared.copy(captureSource = "camera"))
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
                                    step = CameraStep.PREVIEW
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(ReceiptCaptureUiLabels.RETAKE_PHOTO)
                            }
                        }
                    }
                }
            }
        ) { paddingModifier ->
            when (step) {
                CameraStep.PREVIEW -> Column(
                    modifier = paddingModifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (hasCameraPermission) {
                        ReceiptCameraPreviewSection(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            onCaptured = { path ->
                                if (path != null) {
                                    pendingImagePath = path
                                    step = CameraStep.CONFIRM
                                }
                            },
                            onCaptureFailed = { message ->
                                scope.launch { snackbarHostState.showSnackbar(message) }
                            }
                        )
                    } else {
                        ReceiptCameraPermissionPrompt(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            onRequestPermission = {
                                permissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        )
                    }
                }
                CameraStep.CONFIRM -> pendingImagePath?.let { path ->
                    Box(modifier = paddingModifier.fillMaxSize()) {
                        ReceiptCaptureConfirmContent(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            imagePath = path,
                            fromGallery = false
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

@Composable
private fun ReceiptCameraPermissionPrompt(
    modifier: Modifier = Modifier,
    onRequestPermission: () -> Unit
) {
    Column(
        modifier = modifier.padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = ReceiptCameraUiLabels.PERMISSION_REQUIRED,
            style = MaterialTheme.typography.bodyLarge
        )
        Button(onClick = onRequestPermission) {
            Text(ReceiptCameraUiLabels.PERMISSION_REQUEST)
        }
    }
}

@Composable
private fun ReceiptCameraPreviewSection(
    modifier: Modifier = Modifier,
    onCaptured: (String?) -> Unit,
    onCaptureFailed: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    val preview = remember { Preview.Builder().build() }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .build()
    }
    val executor: Executor = remember { ContextCompat.getMainExecutor(context) }
    var isCapturing by remember { mutableStateOf(false) }
    var cameraBindFailed by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            runCatching {
                val cameraProvider = cameraProviderFuture.get()
                val rotation = previewView.display?.rotation ?: Surface.ROTATION_0
                preview.targetRotation = rotation
                imageCapture.targetRotation = rotation
                preview.surfaceProvider = previewView.surfaceProvider
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture
                )
                cameraBindFailed = false
            }.onFailure {
                cameraBindFailed = true
            }
        }
        cameraProviderFuture.addListener(listener, executor)
        onDispose {
            runCatching { cameraProviderFuture.get().unbindAll() }
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize(),
            update = { view ->
                val rotation = view.display?.rotation ?: Surface.ROTATION_0
                preview.targetRotation = rotation
                imageCapture.targetRotation = rotation
            }
        )
        ReceiptGuideOverlay(modifier = Modifier.fillMaxSize())
        Card(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
            )
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = ReceiptCameraUiLabels.GUIDE_MAIN,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = ReceiptCameraUiLabels.GUIDE_SHADOW,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = ReceiptCameraUiLabels.GUIDE_FOCUS,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (cameraBindFailed) {
            Text(
                text = ReceiptCameraUiLabels.CAMERA_BIND_FAILED,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp)
            )
        }
        Button(
            onClick = {
                if (isCapturing || cameraBindFailed) return@Button
                isCapturing = true
                ReceiptCameraCapture.captureToReceiptPath(
                    context = context,
                    imageCapture = imageCapture,
                    executor = executor,
                    onResult = { result ->
                        isCapturing = false
                        result.fold(
                            onSuccess = onCaptured,
                            onFailure = {
                                onCaptureFailed(
                                    when (it) {
                                        is ImageCaptureException ->
                                            ReceiptCameraUiLabels.CAPTURE_FAILED
                                        else -> ReceiptCameraUiLabels.SAVE_FAILED
                                    }
                                )
                            }
                        )
                    }
                )
            },
            enabled = !isCapturing && !cameraBindFailed,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Text(if (isCapturing) ReceiptCameraUiLabels.CAPTURING else ReceiptCameraUiLabels.CAPTURE_BUTTON)
        }
    }
}
