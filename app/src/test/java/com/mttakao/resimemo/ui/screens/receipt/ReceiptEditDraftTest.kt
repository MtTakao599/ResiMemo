package com.mttakao.resimemo.ui.screens.receipt

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptEditDraftTest {

    private val baseState = ReceiptEditUiState(
        storeName = "オオゼキ",
        dateText = "2026-06-07",
        lineItems = listOf(
            EditableLineItem(name = "牛乳", amountText = "615", quantityText = "1", categoryId = null)
        )
    )

    @Test
    fun hasUnsavedChanges_falseWhenUnchanged() {
        val initial = ReceiptEditDraft.snapshotFrom(baseState)

        assertFalse(ReceiptEditDraft.hasUnsavedChanges(initial, baseState))
    }

    @Test
    fun hasUnsavedChanges_trueWhenStoreNameChanged() {
        val initial = ReceiptEditDraft.snapshotFrom(baseState)
        val changed = baseState.copy(storeName = "変更後")

        assertTrue(ReceiptEditDraft.hasUnsavedChanges(initial, changed))
    }

    @Test
    fun hasUnsavedChanges_trueWhenDateChanged() {
        val initial = ReceiptEditDraft.snapshotFrom(baseState)
        val changed = baseState.copy(dateText = "2026-06-08")

        assertTrue(ReceiptEditDraft.hasUnsavedChanges(initial, changed))
    }

    @Test
    fun hasUnsavedChanges_trueWhenLineItemNameChanged() {
        val initial = ReceiptEditDraft.snapshotFrom(baseState)
        val changed = baseState.copy(
            lineItems = listOf(
                EditableLineItem(name = "変更", amountText = "615", quantityText = "1", categoryId = null)
            )
        )

        assertTrue(ReceiptEditDraft.hasUnsavedChanges(initial, changed))
    }

    @Test
    fun hasUnsavedChanges_trueWhenLineItemAmountChanged() {
        val initial = ReceiptEditDraft.snapshotFrom(baseState)
        val changed = baseState.copy(
            lineItems = listOf(
                EditableLineItem(name = "牛乳", amountText = "700", quantityText = "1", categoryId = null)
            )
        )

        assertTrue(ReceiptEditDraft.hasUnsavedChanges(initial, changed))
    }

    @Test
    fun hasUnsavedChanges_trueWhenLineItemAdded() {
        val initial = ReceiptEditDraft.snapshotFrom(baseState)
        val changed = baseState.copy(
            lineItems = baseState.lineItems + EditableLineItem(name = "", amountText = "", quantityText = "1", categoryId = null)
        )

        assertTrue(ReceiptEditDraft.hasUnsavedChanges(initial, changed))
    }

    @Test
    fun hasUnsavedChanges_trueWhenLineItemRemoved() {
        val initial = ReceiptEditDraft.snapshotFrom(baseState)
        val changed = baseState.copy(lineItems = emptyList())

        assertTrue(ReceiptEditDraft.hasUnsavedChanges(initial, changed))
    }

    @Test
    fun hasUnsavedChanges_ignoresTotalAndTaxChanges() {
        val initial = ReceiptEditDraft.snapshotFrom(baseState)
        val changed = baseState.copy(
            totalAmountText = "9999",
            taxAmountText = "999",
            note = "メモ変更"
        )

        assertFalse(ReceiptEditDraft.hasUnsavedChanges(initial, changed))
    }
}
