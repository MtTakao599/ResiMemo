package com.mttakao.resimemo.domain.ai

enum class AiParseMode(val storageValue: String, val label: String) {
    OFF("off", "使わない"),
    WHEN_NEEDED("when_needed", "必要時のみ使う"),
    ALWAYS("always", "常に使う");

    val isEnabled: Boolean get() = this != OFF

    companion object {
        fun fromStorage(value: String?): AiParseMode =
            entries.firstOrNull { it.storageValue == value?.trim() } ?: OFF

        /** 旧 boolean 設定からの移行用 */
        fun fromLegacyEnabled(enabled: Boolean): AiParseMode =
            if (enabled) ALWAYS else OFF
    }
}
