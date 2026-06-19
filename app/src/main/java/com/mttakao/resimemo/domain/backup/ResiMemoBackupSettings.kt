package com.mttakao.resimemo.domain.backup

import com.mttakao.resimemo.domain.settings.AppThemeMode

data class ResiMemoBackupSettings(
    val monthStartDay: Int = DEFAULT_MONTH_START_DAY,
    val themeMode: AppThemeMode = AppThemeMode.LIGHT
) {
    companion object {
        const val DEFAULT_MONTH_START_DAY = 1
    }
}
