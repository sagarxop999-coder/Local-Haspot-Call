package com.securecall.offline

import com.securecall.offline.data.repository.SecureCallRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun phoneNumberValidation_handlesValidAndInvalidFormats() {
        assertTrue(SecureCallRepository.isValidPhoneNumber("+977-9812345678"))
        assertTrue(SecureCallRepository.isValidPhoneNumber("9812345678"))
        assertTrue(SecureCallRepository.isValidPhoneNumber("1234567"))
        assertFalse(SecureCallRepository.isValidPhoneNumber(""))
        assertFalse(SecureCallRepository.isValidPhoneNumber("123"))
        assertFalse(SecureCallRepository.isValidPhoneNumber("abc12345"))
    }
}
