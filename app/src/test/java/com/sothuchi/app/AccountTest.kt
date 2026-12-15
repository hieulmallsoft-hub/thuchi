package com.sothuchi.app

import com.sothuchi.app.domain.PasswordProblem
import com.sothuchi.app.domain.initialOf
import com.sothuchi.app.domain.passwordProblem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccountTest {
    @Test fun newPasswords() {
        assertEquals(PasswordProblem.TOO_SHORT, passwordProblem("12345", "12345"))
        assertEquals(PasswordProblem.MISMATCH, passwordProblem("123456", "123457"))
        assertNull(passwordProblem("123456", "123456"))
    }

    @Test fun initials() {
        assertEquals("H", initialOf("hiếu", "a@b.vn"))
        assertEquals("A", initialOf("  ", "a@b.vn"))
        assertEquals("Đ", initialOf("đức", ""))
        assertEquals("?", initialOf("", ""))
    }
}
