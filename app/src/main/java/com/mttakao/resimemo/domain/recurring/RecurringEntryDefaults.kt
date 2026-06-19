package com.mttakao.resimemo.domain.recurring

object RecurringEntryDefaults {
    const val GENERATED_NOTE = "定期記録から登録"

    fun buildGeneratedNote(templateMemo: String): String =
        if (templateMemo.isBlank()) GENERATED_NOTE
        else "${templateMemo.trim()}\n$GENERATED_NOTE"
}
