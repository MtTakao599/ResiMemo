package com.mttakao.resimemo.domain.ai

/**
 * 「AIで再解析（β）」ボタンの表示可否。
 * 開発者向け β 機能として、設定が揃っている場合のみ UI に出す。
 */
object AiReparseButtonVisibility {

    fun shouldShow(
        settingsEnabled: Boolean = AiParseFeature.isSettingsEnabled,
        mode: AiParseMode,
        endpointUrl: String,
        authToken: String
    ): Boolean =
        settingsEnabled &&
            mode.isEnabled &&
            endpointUrl.isNotBlank() &&
            authToken.isNotBlank()

    fun shouldShow(config: AiParseRuntimeConfig): Boolean =
        shouldShow(
            mode = config.mode,
            endpointUrl = config.endpointUrl,
            authToken = config.authToken
        )
}
