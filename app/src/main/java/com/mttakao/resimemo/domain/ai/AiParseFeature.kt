package com.mttakao.resimemo.domain.ai

import com.mttakao.resimemo.BuildConfig

/**
 * AI解析（β・開発者向け）機能のビルド/実行可否。
 * release では [BuildConfig.ENABLE_AI_PARSE_SETTINGS] が false になり UI・実行とも無効化される。
 */
object AiParseFeature {
    /** ユニットテスト用。null のとき [BuildConfig] を参照する。 */
    @Volatile
    var settingsEnabledOverride: Boolean? = null

    val isSettingsEnabled: Boolean
        get() = settingsEnabledOverride ?: BuildConfig.ENABLE_AI_PARSE_SETTINGS

    /** release では AI 関連の進捗メッセージを通常 UI から除外する。 */
    fun filterProgressStepsForDisplay(steps: List<String>): List<String> =
        if (isSettingsEnabled) steps else steps.filterNot { it.contains("AI") }

    /** OCR デバッグ UI（設定トグル・詳細ログ）は debug ビルドかつ設定 ON のときのみ。 */
    fun isOcrDebugUiEnabled(preferenceEnabled: Boolean): Boolean =
        isSettingsEnabled && preferenceEnabled
}
