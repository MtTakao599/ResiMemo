package com.mttakao.resimemo.util

object TextNormalizer {
    fun normalize(text: String): String =
        text.trim()
            .lowercase()
            .replace(Regex("\\s+"), "")
            .replace("　", "")
}
