package com.sothuchi.app.domain

/** Firebase's own minimum. */
const val MIN_PASSWORD = 6

enum class PasswordProblem { TOO_SHORT, MISMATCH }

/** What is wrong with a new password typed twice, or null when it is fine. Checked before asking the server. */
fun passwordProblem(password: String, again: String): PasswordProblem? = when {
    password.length < MIN_PASSWORD -> PasswordProblem.TOO_SHORT
    password != again -> PasswordProblem.MISMATCH
    else -> null
}

/** The letter shown in the account's round picture: the first letter of the name, else of the email. */
fun initialOf(name: String, email: String): String =
    (name.ifBlank { email }).firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"
