package com.mttakao.resimemo.ui.screens.receipt

object AiAssistUiLabels {
    const val SCREEN_TITLE = "AIでレシート登録"
    const val SECTION_HOW_TO = "使い方"
    const val STEP_1 = "1. 下のボタンでAI相談文をコピーします"
    const val STEP_2 = "2. ChatGPTやGeminiに貼り付けます"
    const val STEP_3 = "3. AIアプリでレシートを撮影、または画像を添付します"
    const val STEP_4 = "4. AIが返した結果をこの画面に貼り付けます"
    const val STEP_5 = "5. 内容を確認して保存します"
    const val DESC_INTRO =
        "コピーした文章をChatGPTやGeminiに貼り付け、AIアプリでレシートを撮影または画像を添付してください。AIが返した結果をこの画面に貼り付けて取り込みます。"
    const val COPY_PROMPT = "AI相談文をコピー"
    const val COPY_PROMPT_DONE = "AI相談文をコピーしました"
    const val PASTE_LABEL = "AI結果を貼り付け:"
    const val PASTE_PLACEHOLDER = "AIが返した結果を貼り付け"
    const val IMPORT_BUTTON = "取り込む"
    const val SELECT_FILE = "AI結果ファイルを選択"
    const val PRIVACY_NOTE =
        "レシメモはレシート画像を外部AIへ自動送信しません。AIアプリへの送信はユーザー自身の操作で行います。"
    const val IMPORT_CONFIRM_TITLE = "AI結果の取り込み確認"
    const val IMPORT_ERROR_TITLE = "取り込みエラー"
    const val FILE_READ_ERROR = "ファイルを読み取れませんでした。"

    // 埋め込みパネル（OCR画面・設定）用
    const val SECTION_TITLE = SCREEN_TITLE
    const val PASTE_RESULT = IMPORT_BUTTON
}
