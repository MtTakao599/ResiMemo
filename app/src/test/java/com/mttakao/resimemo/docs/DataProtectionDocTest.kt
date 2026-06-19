package com.mttakao.resimemo.docs

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DataProtectionDocTest {

    @Test
    fun dataProtectionDoc_exists() {
        val candidates = listOf(
            File("docs/DATA_PROTECTION.md"),
            File("../docs/DATA_PROTECTION.md"),
            File("../../docs/DATA_PROTECTION.md")
        )
        val doc = candidates.firstOrNull { it.exists() }
        assertNotNull("docs/DATA_PROTECTION.md not found", doc)
        val text = doc!!.readText()
        assertTrue(text.contains("画像込みバックアップ"))
        assertTrue(text.contains("adb uninstall"))
    }
}
