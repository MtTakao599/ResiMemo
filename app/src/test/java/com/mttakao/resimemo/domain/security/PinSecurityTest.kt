package com.mttakao.resimemo.domain.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PinValidatorTest {

    @Test
    fun validateForSubmit_acceptsFourToSixDigits() {
        assertNull(PinValidator.validateForSubmit("1234"))
        assertNull(PinValidator.validateForSubmit("123456"))
    }

    @Test
    fun validateForSubmit_rejectsTooShort() {
        assertEquals("PINは4桁以上です", PinValidator.validateForSubmit("123"))
    }

    @Test
    fun validateForSubmit_rejectsTooLong() {
        assertEquals("PINは6桁以内です", PinValidator.validateForSubmit("1234567"))
    }

    @Test
    fun validateForSubmit_rejectsNonDigits() {
        assertEquals("PINは数字のみです", PinValidator.validateForSubmit("12a4"))
    }
}

class PinHasherTest {

    @Test
    fun hash_doesNotStorePlainPin() {
        val salt = PinHasher.generateSalt()
        val hash = PinHasher.hash("1234", salt)
        assertNotEquals("1234", hash)
        assertFalse(hash.contains("1234"))
    }

    @Test
    fun verify_acceptsMatchingPin() {
        val salt = PinHasher.generateSalt()
        val hash = PinHasher.hash("5678", salt)
        assertTrue(PinHasher.verify("5678", salt, hash))
        assertFalse(PinHasher.verify("5679", salt, hash))
    }

    @Test
    fun generateSalt_isUnique() {
        val salt1 = PinHasher.generateSalt()
        val salt2 = PinHasher.generateSalt()
        assertNotNull(salt1)
        assertNotEquals(salt1, salt2)
    }
}
