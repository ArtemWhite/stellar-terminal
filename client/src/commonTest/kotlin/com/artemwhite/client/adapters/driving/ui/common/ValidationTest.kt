package com.artemwhite.client.adapters.driving.ui.common

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ValidationTest {

    @Test
    fun validEmailsPass() {
        assertTrue(isValidEmail("neo@example.com"))
        assertTrue(isValidEmail("first.last+tag@sub.domain.org"))
        assertTrue(isValidEmail("user@mail.co"))
        // Ввод обрезается по краям перед проверкой.
        assertTrue(isValidEmail("  neo@example.com  "))
    }

    @Test
    fun invalidEmailsFail() {
        assertFalse(isValidEmail(""))
        assertFalse(isValidEmail("   "))
        assertFalse(isValidEmail("plainaddress"))
        assertFalse(isValidEmail("@missing-user.com"))
        assertFalse(isValidEmail("missing@"))
        assertFalse(isValidEmail("missing@.com"))
        assertFalse(isValidEmail("missing@domain"))
        assertFalse(isValidEmail("missing@domain.c"))
        assertFalse(isValidEmail("with space@example.com"))
        assertFalse(isValidEmail("missing@example.com."))
    }

    @Test
    fun lengthConstantsMatchUiContract() {
        assertEquals(6, MIN_PASSWORD_LENGTH)
        assertEquals(3, MIN_NICKNAME_LENGTH)
    }
}
