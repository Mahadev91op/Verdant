package com.example.data

import java.security.SecureRandom

/**
 * Generates cryptographically random, non-sequential 10-digit numeric Public UIDs
 * (e.g. "4829105736", range 1000000000..9999999999 so there are no confusing leading zeros).
 * Public UID is purely for profile lookup & sharing — NEVER used as an authentication credential.
 */
object PublicUidGenerator {
    private val secureRandom = SecureRandom()
    private val UID_REGEX = Regex("^[0-9]{10}$")

    fun generate10DigitUid(): String {
        val firstDigit = 1 + secureRandom.nextInt(9) // 1..9
        val sb = StringBuilder(10)
        sb.append(firstDigit)
        repeat(9) {
            sb.append(secureRandom.nextInt(10))
        }
        return sb.toString()
    }

    fun isValid10DigitUid(raw: String): Boolean = UID_REGEX.matches(raw.trim())

    fun sanitizeInput(raw: String): String = raw.filter { it.isDigit() }.take(10)
}
