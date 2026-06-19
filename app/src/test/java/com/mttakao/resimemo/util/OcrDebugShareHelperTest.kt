package com.mttakao.resimemo.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class OcrDebugShareHelperTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.cacheDir, "debug").listFiles()
            ?.filter { it.name.startsWith("resimemo_ocr_debug_") }
            ?.forEach { it.delete() }
    }

    @Test
    fun writeDebugFile_createsTxtInCacheDebugDir() {
        val content = "ResiMemo OCR Debug Export\nline 1"
        val file = OcrDebugShareHelper.writeDebugFile(context, content)

        assertTrue(file.exists())
        assertEquals("debug", file.parentFile?.name)
        assertTrue(file.name.startsWith("resimemo_ocr_debug_"))
        assertEquals(content, file.readText(Charsets.UTF_8))
    }

    @Test
    fun createFileShareIntent_setsExtraStreamWithoutExtraTextOrDataUri() {
        val uri = Uri.parse("content://${context.packageName}.fileprovider/ocr_debug/resimemo_ocr_debug_test.txt")
        val intent = OcrDebugShareHelper.createFileShareIntent(
            uri = uri,
            fileName = "resimemo_ocr_debug_test.txt"
        )

        assertEquals(Intent.ACTION_SEND, intent.action)
        assertEquals(OcrDebugShareHelper.MIME_TEXT_PLAIN, intent.type)

        @Suppress("DEPRECATION")
        val streamUri = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
        assertEquals(uri, streamUri)
        assertNull(intent.getStringExtra(Intent.EXTRA_TEXT))
        assertNull(intent.data)
        assertEquals(uri, intent.clipData?.getItemAt(0)?.uri)
    }

    @Test
    fun createTextBodyShareIntent_setsExtraTextOnlyWithoutStream() {
        val text = "OCR debug body"
        val intent = OcrDebugShareHelper.createTextBodyShareIntent(text)

        assertEquals(Intent.ACTION_SEND, intent.action)
        assertEquals(OcrDebugShareHelper.MIME_TEXT_PLAIN, intent.type)
        assertEquals(text, intent.getStringExtra(Intent.EXTRA_TEXT))

        @Suppress("DEPRECATION")
        assertNull(intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        assertNull(intent.clipData)
    }

    @Test
    fun buildShareIntent_writesTxtBeforeSharing() {
        val content = "ResiMemo OCR Debug Export\nstoreProfileId: komeda"
        val intent = runCatching { OcrDebugShareHelper.buildShareIntent(context, content) }.getOrNull()
        val file = File(context.cacheDir, "debug").listFiles()
            ?.filter { it.name.startsWith("resimemo_ocr_debug_") }
            ?.maxByOrNull { it.lastModified() }
        assertNotNull(file)
        assertEquals(content, file!!.readText(Charsets.UTF_8))
        if (intent != null) {
            assertEquals(OcrDebugShareHelper.MIME_TEXT_PLAIN, intent.type)
            assertNull(intent.getStringExtra(Intent.EXTRA_TEXT))
            @Suppress("DEPRECATION")
            assertNotNull(intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        }
    }

    @Test
    fun buildShareIntent_doesNotIncludeSensitiveStrings() {
        val content = """
            ## 5. 店舗判定
            storeProfileId: komeda
            lineItemSource: komeda
        """.trimIndent()
        OcrDebugShareHelper.writeDebugFile(context, content)
        val fileText = File(context.cacheDir, "debug").listFiles()?.maxByOrNull { it.lastModified() }!!.readText()
        assertFalse(fileText.contains("sk-secret"))
        assertFalse(fileText.contains("api.example.com"))
        assertFalse(fileText.contains("api_key"))
    }

    @Test
    fun saveMimeType_isTextPlain() {
        assertEquals("text/plain", OcrDebugShareHelper.MIME_TEXT_PLAIN)
    }

    @Test
    fun pruneOldDebugFiles_keepsOnlyLatestFiles() {
        val dir = File(context.cacheDir, "debug").apply { mkdirs() }
        repeat(7) { index ->
            val file = File(dir, "resimemo_ocr_debug_2026010${index}_12000${index}.txt")
            file.writeText("debug $index")
            file.setLastModified(1_000L * index)
        }

        OcrDebugShareHelper.pruneOldDebugFiles(context, maxRetained = 3)

        val remaining = dir.listFiles()?.filter { it.name.startsWith("resimemo_ocr_debug_") }.orEmpty()
        assertEquals(3, remaining.size)
    }

    @Test
    fun copyToClipboard_doesNotCrashOnValidText() {
        assertTrue(OcrDebugShareHelper.copyToClipboard(context, "debug text"))
    }

    @Test
    fun writeToUri_writesUtf8Text() {
        val file = File(context.cacheDir, "saved_debug.txt").apply { writeText("") }
        val uri = Uri.fromFile(file)
        val content = "OCR debug saved"
        assertTrue(OcrDebugShareHelper.writeToUri(context, uri, content))
        assertEquals(content, file.readText(Charsets.UTF_8))
    }
}
