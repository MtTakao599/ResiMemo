package com.mttakao.resimemo.domain.ai

/**
 * 開発者向け HTTP AI 解析のユニットテスト用ヘルパー。
 * release ビルドの [testReleaseUnitTest] でもオーケストレーター本体の挙動を検証できるようにする。
 *
 * 手動 AI 取り込み（貼り付け JSON）のテストでは使わないこと。
 */
object DeveloperAiParseTestSupport {
    fun enableDeveloperAiParse() {
        AiParseFeature.settingsEnabledOverride = true
    }

    fun reset() {
        AiParseFeature.settingsEnabledOverride = null
    }
}
