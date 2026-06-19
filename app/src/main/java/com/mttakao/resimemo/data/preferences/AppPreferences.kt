package com.mttakao.resimemo.data.preferences

import android.content.Context
import com.mttakao.resimemo.BuildConfig
import com.mttakao.resimemo.domain.ai.AiParseMode
import com.mttakao.resimemo.domain.backup.ResiMemoBackupSettings
import com.mttakao.resimemo.domain.calendar.MonthlyPeriodCalculator
import com.mttakao.resimemo.domain.settings.AppThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AppPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _ocrDebugDisplay = MutableStateFlow(
        prefs.getBoolean(KEY_OCR_DEBUG, BuildConfig.ENABLE_AI_PARSE_SETTINGS)
    )
    private val _dualOcrEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_DUAL_OCR, false)
    )
    private val _aiParseMode = MutableStateFlow(readAiParseMode())
    private val _aiParseEndpoint = MutableStateFlow(
        prefs.getString(KEY_AI_PARSE_ENDPOINT, "").orEmpty()
    )
    private val _aiParseToken = MutableStateFlow(
        prefs.getString(KEY_AI_PARSE_TOKEN, "").orEmpty()
    )
    private val _aiParseTimeoutSeconds = MutableStateFlow(
        prefs.getInt(KEY_AI_PARSE_TIMEOUT, DEFAULT_AI_PARSE_TIMEOUT_SECONDS)
    )
    private val _monthStartDay = MutableStateFlow(readMonthStartDay())
    private val _themeMode = MutableStateFlow(readThemeMode())

    val ocrDebugDisplay: StateFlow<Boolean> = _ocrDebugDisplay.asStateFlow()
    val dualOcrEnabled: StateFlow<Boolean> = _dualOcrEnabled.asStateFlow()
    val aiParseMode: StateFlow<AiParseMode> = _aiParseMode.asStateFlow()
    val aiParseEndpoint: StateFlow<String> = _aiParseEndpoint.asStateFlow()
    val aiParseToken: StateFlow<String> = _aiParseToken.asStateFlow()
    val aiParseTimeoutSeconds: StateFlow<Int> = _aiParseTimeoutSeconds.asStateFlow()
    val monthStartDay: StateFlow<Int> = _monthStartDay.asStateFlow()
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    fun isOcrDebugDisplayEnabled(): Boolean = _ocrDebugDisplay.value

    fun isDualOcrEnabled(): Boolean = _dualOcrEnabled.value

    fun getAiParseMode(): AiParseMode = _aiParseMode.value

    /** @deprecated [getAiParseMode] を使用 */
    fun isAiParseEnabled(): Boolean = getAiParseMode().isEnabled

    fun getAiParseEndpoint(): String = _aiParseEndpoint.value

    fun getAiParseToken(): String = _aiParseToken.value

    fun getAiParseTimeoutSeconds(): Int = _aiParseTimeoutSeconds.value

    fun setOcrDebugDisplay(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_OCR_DEBUG, enabled).apply()
        _ocrDebugDisplay.value = enabled
    }

    fun setDualOcrEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DUAL_OCR, enabled).apply()
        _dualOcrEnabled.value = enabled
    }

    fun setAiParseMode(mode: AiParseMode) {
        prefs.edit()
            .putString(KEY_AI_PARSE_MODE, mode.storageValue)
            .putBoolean(KEY_AI_PARSE_ENABLED, mode.isEnabled)
            .apply()
        _aiParseMode.value = mode
    }

    /** @deprecated [setAiParseMode] を使用 */
    fun setAiParseEnabled(enabled: Boolean) {
        setAiParseMode(AiParseMode.fromLegacyEnabled(enabled))
    }

    fun setAiParseEndpoint(url: String) {
        prefs.edit().putString(KEY_AI_PARSE_ENDPOINT, url.trim()).apply()
        _aiParseEndpoint.value = url.trim()
    }

    fun setAiParseToken(token: String) {
        prefs.edit().putString(KEY_AI_PARSE_TOKEN, token.trim()).apply()
        _aiParseToken.value = token.trim()
    }

    fun setAiParseTimeoutSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(MIN_AI_PARSE_TIMEOUT_SECONDS, MAX_AI_PARSE_TIMEOUT_SECONDS)
        prefs.edit().putInt(KEY_AI_PARSE_TIMEOUT, clamped).apply()
        _aiParseTimeoutSeconds.value = clamped
    }

    fun hasAiParseEnableConfirmed(): Boolean =
        prefs.getBoolean(KEY_AI_PARSE_ENABLE_CONFIRMED, false)

    fun setAiParseEnableConfirmed(confirmed: Boolean) {
        prefs.edit().putBoolean(KEY_AI_PARSE_ENABLE_CONFIRMED, confirmed).apply()
    }

    fun getMonthStartDay(): Int = _monthStartDay.value

    fun setMonthStartDay(day: Int) {
        val sanitized = MonthlyPeriodCalculator.sanitizeMonthStartDay(day)
        prefs.edit().putInt(KEY_MONTH_START_DAY, sanitized).apply()
        _monthStartDay.value = sanitized
    }

    fun getThemeMode(): AppThemeMode = _themeMode.value

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.storageValue).apply()
        _themeMode.value = mode
    }

    private fun readMonthStartDay(): Int {
        if (!prefs.contains(KEY_MONTH_START_DAY)) {
            return ResiMemoBackupSettings.DEFAULT_MONTH_START_DAY
        }
        return MonthlyPeriodCalculator.sanitizeMonthStartDay(
            prefs.getInt(KEY_MONTH_START_DAY, ResiMemoBackupSettings.DEFAULT_MONTH_START_DAY)
        )
    }

    private fun readThemeMode(): AppThemeMode =
        AppThemeMode.fromStorage(prefs.getString(KEY_THEME_MODE, null))

    private fun readAiParseMode(): AiParseMode {
        if (prefs.contains(KEY_AI_PARSE_MODE)) {
            return AiParseMode.fromStorage(prefs.getString(KEY_AI_PARSE_MODE, null))
        }
        return AiParseMode.fromLegacyEnabled(prefs.getBoolean(KEY_AI_PARSE_ENABLED, false))
    }

    companion object {
        private const val PREFS_NAME = "resimemo_prefs"
        private const val KEY_OCR_DEBUG = "ocr_debug_display"
        private const val KEY_DUAL_OCR = "ocr_dual_run"
        private const val KEY_AI_PARSE_ENABLED = "ai_parse_enabled"
        private const val KEY_AI_PARSE_MODE = "ai_parse_mode"
        private const val KEY_AI_PARSE_ENDPOINT = "ai_parse_endpoint"
        private const val KEY_AI_PARSE_TOKEN = "ai_parse_token"
        private const val KEY_AI_PARSE_TIMEOUT = "ai_parse_timeout_seconds"
        private const val KEY_AI_PARSE_ENABLE_CONFIRMED = "ai_parse_enable_confirmed"
        private const val KEY_MONTH_START_DAY = "month_start_day"
        private const val KEY_THEME_MODE = "theme_mode"
        const val DEFAULT_AI_PARSE_TIMEOUT_SECONDS = 15
        const val MIN_AI_PARSE_TIMEOUT_SECONDS = 5
        const val MAX_AI_PARSE_TIMEOUT_SECONDS = 120
    }
}
