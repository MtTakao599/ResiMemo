package com.mttakao.resimemo.domain.receipt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptTaxIncludedResolverTest {

    @Test
    fun infer_internalTaxWhenItemSumEqualsTotal() {
        assertEquals(true, ReceiptTaxIncludedResolver.infer(1580, 117, 1580))
    }

    @Test
    fun infer_externalTaxWhenItemSumPlusTaxEqualsTotal() {
        assertEquals(false, ReceiptTaxIncludedResolver.infer(2235, 178, 2413))
    }

    @Test
    fun infer_nullWhenNeitherMatches() {
        assertNull(ReceiptTaxIncludedResolver.infer(1000, 100, 2000))
    }

    @Test
    fun resolve_overridesWrongExplicitTrueWithInferredExternal() {
        assertEquals(
            false,
            ReceiptTaxIncludedResolver.resolve(true, 2235, 178, 2413)
        )
    }

    @Test
    fun resolve_explicitMatchesInferred_returnsSame() {
        assertEquals(
            true,
            ReceiptTaxIncludedResolver.resolve(true, 1580, 117, 1580)
        )
    }

    @Test
    fun resolve_usesExplicitWhenAmountsAmbiguous() {
        assertEquals(
            false,
            ReceiptTaxIncludedResolver.resolve(false, 1000, 100, 2000)
        )
    }

    @Test
    fun totalsMatch_null_acceptsEitherPattern() {
        assertTrue(
            ReceiptTaxIncludedResolver.totalsMatch(
                itemSum = 1580,
                taxAmount = 117,
                totalAmount = 1580,
                taxIncluded = null
            )
        )
        assertTrue(
            ReceiptTaxIncludedResolver.totalsMatch(
                itemSum = 2235,
                taxAmount = 178,
                totalAmount = 2413,
                taxIncluded = null
            )
        )
    }

    @Test
    fun totalsMatch_true_doesNotAddTax() {
        assertTrue(
            ReceiptTaxIncludedResolver.totalsMatch(
                itemSum = 1580,
                taxAmount = 117,
                totalAmount = 1580,
                taxIncluded = true
            )
        )
        assertFalse(
            ReceiptTaxIncludedResolver.totalsMatch(
                itemSum = 1463,
                taxAmount = 117,
                totalAmount = 1580,
                taxIncluded = true
            )
        )
    }

    @Test
    fun totalsMatch_false_requiresItemSumPlusTax() {
        assertTrue(
            ReceiptTaxIncludedResolver.totalsMatch(
                itemSum = 2235,
                taxAmount = 178,
                totalAmount = 2413,
                taxIncluded = false
            )
        )
    }
}
