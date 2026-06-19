package com.mttakao.resimemo.domain.ocr

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.core.net.toUri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class OcrEngine {
    JAPANESE,
    LATIN
}

data class OcrRecognizeResult(
    val data: OcrExtractedData,
    val usedFallback: Boolean,
    val engine: OcrEngine,
    val visionLineCount: Int = 0
)

class OcrProcessor(private val context: Context) {
    private val japaneseRecognizer: TextRecognizer = TextRecognition.getClient(
        JapaneseTextRecognizerOptions.Builder().build()
    )
    private val latinRecognizer: TextRecognizer = TextRecognition.getClient(
        TextRecognizerOptions.DEFAULT_OPTIONS
    )

    suspend fun recognize(
        imagePath: String,
        onStep: (String) -> Unit = {}
    ): OcrRecognizeResult {
        val uri = validateImageFile(imagePath, onStep)
        val inputImage = createInputImage(uri, onStep)
        return runRecognition(inputImage, onStep)
    }

    suspend fun recognize(
        uri: Uri,
        onStep: (String) -> Unit = {}
    ): OcrRecognizeResult {
        onStep("画像URI: $uri")
        Log.i(TAG, "Image URI=$uri")
        validateReadableUri(uri, onStep)
        val inputImage = createInputImage(uri, onStep)
        return runRecognition(inputImage, onStep)
    }

    private suspend fun runRecognition(
        inputImage: InputImage,
        onStep: (String) -> Unit
    ): OcrRecognizeResult {
        onStep("日本語OCR開始")
        Log.i(TAG, "Starting Japanese OCR")
        try {
            val mlKitResult = recognizeMlKit(japaneseRecognizer, inputImage, "Japanese")
            onStep("日本語OCR成功（座標行=${mlKitResult.visionLines.size}件）")
            return OcrRecognizeResult(
                data = OcrExtractor.extract(mlKitResult.text, mlKitResult.visionLines),
                usedFallback = false,
                engine = OcrEngine.JAPANESE,
                visionLineCount = mlKitResult.visionLines.size
            )
        } catch (e: Exception) {
            Log.e(TAG, "OCR failed (Japanese)", e)
            onStep("日本語OCR失敗: ${e.message}")

            onStep("Latin OCRフォールバック開始")
            Log.i(TAG, "Starting Latin OCR fallback")
            try {
                val mlKitResult = recognizeMlKit(latinRecognizer, inputImage, "Latin")
                onStep("Latin OCR成功（座標行=${mlKitResult.visionLines.size}件）")
                return OcrRecognizeResult(
                    data = OcrExtractor.extract(mlKitResult.text, mlKitResult.visionLines),
                    usedFallback = true,
                    engine = OcrEngine.LATIN,
                    visionLineCount = mlKitResult.visionLines.size
                )
            } catch (fallback: Exception) {
                Log.e(TAG, "OCR failed (Latin fallback)", fallback)
                onStep("Latin OCR失敗: ${fallback.message}")
                throw fallback
            }
        }
    }

    private fun validateImageFile(imagePath: String, onStep: (String) -> Unit): Uri {
        val file = File(imagePath)
        val uri = file.toUri()
        onStep("画像URI: $uri")
        Log.i(
            TAG,
            "Image path=$imagePath uri=$uri exists=${file.exists()} " +
                "size=${file.length()} readable=${file.canRead()}"
        )

        if (!file.exists()) {
            onStep("画像の読み込み失敗: ファイルが存在しません")
            throw IllegalArgumentException("画像ファイルが存在しません: $imagePath")
        }
        if (!file.canRead()) {
            onStep("画像の読み込み失敗: 読み取り権限がありません")
            throw IllegalArgumentException("画像ファイルを読み込めません")
        }
        if (file.length() == 0L) {
            onStep("画像の読み込み失敗: ファイルが空です")
            throw IllegalArgumentException("画像ファイルが空です")
        }

        verifyImageDecodable(imagePath, onStep)
        return uri
    }

    private fun validateReadableUri(uri: Uri, onStep: (String) -> Unit) {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(input, null, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                onStep("画像の読み込み失敗: 画像形式が不正です")
                throw IllegalArgumentException("画像形式が不正です")
            }
            onStep("画像の読み込み成功 (${bounds.outWidth}x${bounds.outHeight})")
            Log.i(TAG, "Image decode OK: ${bounds.outWidth}x${bounds.outHeight}")
        } ?: run {
            onStep("画像の読み込み失敗: URIを開けません")
            throw IllegalArgumentException("画像URIを開けません: $uri")
        }
    }

    private fun verifyImageDecodable(imagePath: String, onStep: (String) -> Unit) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(imagePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            onStep("画像の読み込み失敗: 画像形式が不正です")
            throw IllegalArgumentException("画像形式が不正です")
        }
        onStep("画像の読み込み成功 (${bounds.outWidth}x${bounds.outHeight})")
        Log.i(TAG, "Image decode OK: ${bounds.outWidth}x${bounds.outHeight}")
    }

    private fun createInputImage(uri: Uri, onStep: (String) -> Unit): InputImage {
        return try {
            InputImage.fromFilePath(context, uri).also {
                onStep("InputImage生成成功")
                Log.i(TAG, "InputImage created from URI: $uri")
            }
        } catch (e: Exception) {
            Log.e(TAG, "InputImage creation failed", e)
            onStep("InputImage生成失敗: ${e.message}")
            throw e
        }
    }

    private data class MlKitTextResult(
        val text: String,
        val visionLines: List<OcrVisionLine>
    )

    private suspend fun recognizeMlKit(
        recognizer: TextRecognizer,
        image: InputImage,
        label: String
    ): MlKitTextResult = suspendCancellableCoroutine { cont ->
        recognizer.process(image)
            .addOnSuccessListener { result ->
                val visionLines = OcrVisionParser.parse(result)
                Log.i(
                    TAG,
                    "$label OCR success, textLength=${result.text.length}, visionLines=${visionLines.size}"
                )
                cont.resume(MlKitTextResult(text = result.text, visionLines = visionLines))
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "$label OCR recognizer failed", e)
                cont.resumeWithException(e)
            }
    }

    companion object {
        private const val TAG = "ResiMemoOcr"
    }
}
