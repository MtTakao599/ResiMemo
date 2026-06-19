package com.mttakao.resimemo.domain.settings

enum class AppThemeMode(val storageValue: String, val label: String) {
    SYSTEM("system", "システム設定に合わせる"),
    LIGHT("light", "ライト"),
    DARK("dark", "ダーク");

    fun resolveDarkTheme(systemInDarkTheme: Boolean): Boolean = when (this) {
        LIGHT -> false
        DARK -> true
        SYSTEM -> systemInDarkTheme
    }

    companion object {
        val DEFAULT: AppThemeMode = LIGHT

        fun fromStorage(value: String?): AppThemeMode =
            entries.firstOrNull { it.storageValue == value?.trim() } ?: DEFAULT
    }
}
