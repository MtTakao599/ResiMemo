package com.mttakao.resimemo.ui.navigation

object Routes {
    const val INCOME_ENTRY = "income_entry"
    const val INCOME_EDIT = "income_edit/{incomeId}"

    const val HOME = "home"
    const val MANUAL_ENTRY = "manual_entry"
    const val RECEIPT_CAPTURE = "receipt_capture"
    const val RECEIPT_CAPTURE_GALLERY = "receipt_capture/gallery"
    const val RECEIPT_OCR = "receipt_ocr"
    const val RECEIPT_EDIT = "receipt_edit"
    const val RECEIPT_EDIT_EXISTING = "receipt_edit/{receiptId}"
    const val RECEIPT_DETAIL = "receipt_detail/{receiptId}"
    const val DAILY_LIST = "daily_list"
    const val CALENDAR = "calendar"
    const val SUMMARY = "summary"
    const val SEARCH = "search"
    const val PRODUCT_PRICE = "product_price"
    const val SETTINGS = "settings"
    const val APP_LOCK_SETTINGS = "app_lock_settings"
    const val RECURRING_ENTRIES = "recurring_entries"
    const val RECURRING_TEMPLATE_ADD = "recurring_template_add"
    const val RECURRING_TEMPLATE_EDIT = "recurring_template_edit/{templateId}"
    const val AI_JSON_IMPORT = "ai_json_import"

    fun recurringTemplateEdit(templateId: Long): String = "recurring_template_edit/$templateId"

    fun receiptDetail(receiptId: Long): String = "receipt_detail/$receiptId"

    fun receiptEditExisting(receiptId: Long): String = "receipt_edit/$receiptId"

    fun incomeEdit(incomeId: Long): String = "income_edit/$incomeId"
}
