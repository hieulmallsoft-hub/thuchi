package com.sothuchi.app.data

import java.security.MessageDigest
import java.util.UUID

/**
 * The app's own lock code. Only a salted hash is kept. It guards against someone picking up an unlocked phone,
 * not against someone who can read the app's private storage.
 */
object Pin {
    const val LENGTH = 4

    fun hash(pin: String, salt: String = UUID.randomUUID().toString()): String =
        "$salt:" + MessageDigest.getInstance("SHA-256").digest((salt + pin).toByteArray()).joinToString("") { "%02x".format(it) }

    fun matches(pin: String, stored: String): Boolean = stored.isNotEmpty() && hash(pin, stored.substringBefore(':')) == stored
}
