package com.mttakao.resimemo.domain.aiassist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ResiMemoAiJsonValidatorTest {

    private val categoryPaths = listOf("食費 > 外食 > カフェ")

    private fun baseDocument(
        total: Int = 1000,
        tax: Int = 100,
        taxIncluded: Boolean? = true,
        purchasedAt: String? = "2026-06-01 10:00",
        items: List<ResiMemoAiImportItem> = listOf(
            ResiMemoAiImportItem(name = "商品A", amount = 1000)
        )
    ) = ResiMemoAiImportDocument(
        schemaVersion = 1,
        storeName = "店舗",
        purchasedAt = purchasedAt,
        subtotal = total,
        tax = tax,
        total = total,
        taxIncluded = taxIncluded,
        items = items
    )

    @Test
    fun validate_matchingTaxIncluded_ok() {
        val report = ResiMemoAiJsonValidator.validate(baseDocument(), categoryPaths)
        assertTrue(report.isImportable)
        assertTrue(report.errors.isEmpty())
    }

    @Test
    fun validate_taxExcluded_itemSumPlusTaxEqualsTotal_ok() {
        val doc = baseDocument(
            total = 1100,
            tax = 100,
            taxIncluded = false,
            items = listOf(ResiMemoAiImportItem(name = "商品A", amount = 1000))
        )
        val report = ResiMemoAiJsonValidator.validate(doc, categoryPaths)
        assertTrue(report.isImportable)
        assertFalse(report.warnings.any { it.contains("一致しません") })
    }

    @Test
    fun validate_totalMismatch_warns() {
        val doc = baseDocument(
            total = 2000,
            items = listOf(ResiMemoAiImportItem(name = "商品A", amount = 1000))
        )
        val report = ResiMemoAiJsonValidator.validate(doc, categoryPaths)
        assertTrue(report.warnings.any { it.contains("一致しません") })
    }

    @Test
    fun validate_emptyItems_notImportable() {
        val doc = baseDocument(items = emptyList())
        val report = ResiMemoAiJsonValidator.validate(doc, categoryPaths)
        assertFalse(report.isImportable)
    }

    @Test
    fun validate_unknownCategory_warns() {
        val doc = baseDocument(
            items = listOf(
                ResiMemoAiImportItem(
                    name = "商品A",
                    amount = 1000,
                    categoryLarge = "不明カテゴリ"
                )
            )
        )
        val report = ResiMemoAiJsonValidator.validate(doc, categoryPaths)
        assertTrue(report.warnings.any { it.contains("既存カテゴリと一致しません") })
    }

    @Test
    fun validate_negativeDiscount_doesNotWarnAsUnexpectedNegative() {
        val doc = baseDocument(
            total = 900,
            items = listOf(
                ResiMemoAiImportItem(name = "商品", amount = 1000),
                ResiMemoAiImportItem(name = "部門割引", amount = -100)
            )
        )
        val report = ResiMemoAiJsonValidator.validate(doc, categoryPaths)
        assertFalse(report.warnings.any { it.contains("マイナス金額") })
    }

    @Test
    fun validate_negativeAmount_warnsWhenNotDiscount() {
        val doc = baseDocument(
            items = listOf(ResiMemoAiImportItem(name = "不明項目", amount = -100))
        )
        val report = ResiMemoAiJsonValidator.validate(doc, categoryPaths)
        assertTrue(report.warnings.any { it.contains("マイナス金額") })
    }

    @Test
    fun validate_missingTotal_notImportable() {
        val doc = baseDocument(total = 1000).copy(total = null)
        val report = ResiMemoAiJsonValidator.validate(doc, categoryPaths)
        assertFalse(report.isImportable)
        assertTrue(report.errors.any { it.contains("合計金額") })
    }

    @Test
    fun validate_futurePurchasedAt_usesStandardWarning() {
        val doc = baseDocument(purchasedAt = "2030-06-14 11:35")
        val report = ResiMemoAiJsonValidator.validate(doc, categoryPaths)
        assertTrue(report.warnings.any { it.contains(ResiMemoAiJsonValidator.FUTURE_DATE_WARNING) })
    }

    @Test
    fun validate_paymentAmountMismatch_warns() {
        val doc = baseDocument(
            total = 1000,
            items = listOf(ResiMemoAiImportItem(name = "商品A", amount = 1000))
        ).copy(
            payments = listOf(
                ResiMemoAiImportPayment(method = "クレジット", amount = 900)
            )
        )
        val report = ResiMemoAiJsonValidator.validate(doc, categoryPaths)
        assertTrue(report.warnings.any { it.contains("支払い金額") && it.contains("一致しません") })
    }

    @Test
    fun validate_nullPurchasedAt_warnsButImportable() {
        val doc = baseDocument().copy(purchasedAt = null)
        val report = ResiMemoAiJsonValidator.validate(doc, categoryPaths)
        assertTrue(report.isImportable)
        assertTrue(report.warnings.any { it.contains("購入日時が空です") })
    }

    @Test
    fun validate_nullTaxIncluded_acceptsExternalTaxPattern() {
        val doc = baseDocument(
            total = 2413,
            tax = 178,
            taxIncluded = null,
            items = listOf(ResiMemoAiImportItem(name = "商品", amount = 2235))
        )
        val report = ResiMemoAiJsonValidator.validate(doc, categoryPaths)
        assertTrue(report.isImportable)
        assertFalse(report.warnings.any { it.contains("一致しません") })
    }

    @Test
    fun validate_taxIncluded_doesNotAddTaxToItemSum() {
        val doc = baseDocument(
            total = 4500,
            tax = 409,
            taxIncluded = true,
            items = listOf(
                ResiMemoAiImportItem(name = "チケット", amount = 4500)
            )
        )
        val report = ResiMemoAiJsonValidator.validate(doc, categoryPaths)
        assertFalse(report.warnings.any { it.contains("一致しません") })
    }
}
