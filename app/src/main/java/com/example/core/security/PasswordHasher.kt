package com.example.core.security

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Local credential hashing & validation utilities for TRAINING Gmail + Password accounts.
 *
 * Security guarantees:
 * - Uses PBKDF2WithHmacSHA256 with 120,000 iterations and a unique 16-byte SecureRandom salt per account.
 * - Verifies hashes using constant-time MessageDigest.isEqual to prevent timing side-channels.
 * - Never logs or retains plaintext passwords; zeroes intermediate key specs immediately.
 */
object PasswordHasher {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val MIN_PASSWORD_LENGTH = 8
    private const val MAX_PASSWORD_LENGTH = 128
    private const val MAX_EMAIL_LENGTH = 120

    private val GMAIL_REGEX = Regex("^[a-zA-Z0-9._%+-]+@gmail\\.com$", RegexOption.IGNORE_CASE)

    data class HashedPassword(
        val hashBase64: String,
        val saltBase64: String,
    )

    fun normalizeGmail(rawEmail: String): String = rawEmail.trim().lowercase()

    fun validateGmail(rawEmail: String): String? {
        val normalized = normalizeGmail(rawEmail)
        if (normalized.isEmpty()) return "Enter your Gmail address."
        if (normalized.length > MAX_EMAIL_LENGTH) return "Gmail address is too long."
        if (!GMAIL_REGEX.matches(normalized)) {
            return "Please use a valid @gmail.com address."
        }
        return null
    }

    fun validatePassword(password: String): String? {
        if (password.length < MIN_PASSWORD_LENGTH) {
            return "Password must be at least $MIN_PASSWORD_LENGTH characters."
        }
        if (password.length > MAX_PASSWORD_LENGTH) {
            return "Password must be under $MAX_PASSWORD_LENGTH characters."
        }
        val hasLetter = password.any { it.isLetter() }
        val hasDigit = password.any { it.isDigit() }
        if (!hasLetter || !hasDigit) {
            return "Include at least one letter and one number."
        }
        return null
    }

    fun hashPassword(password: String): HashedPassword {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        val derived = deriveKey(password, salt)
        return HashedPassword(
            hashBase64 = Base64.encodeToString(derived, Base64.NO_WRAP),
            saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
        )
    }

    fun verifyPassword(
        password: String,
        expectedHashBase64: String,
        saltBase64: String,
    ): Boolean {
        val salt = runCatching { Base64.decode(saltBase64, Base64.NO_WRAP) }.getOrNull() ?: return false
        val expectedHash = runCatching { Base64.decode(expectedHashBase64, Base64.NO_WRAP) }.getOrNull() ?: return false
        val actualHash = deriveKey(password, salt)
        return MessageDigest.isEqual(actualHash, expectedHash)
    }

    private fun deriveKey(password: String, salt: ByteArray): ByteArray {
        val chars = password.toCharArray()
        val spec = PBEKeySpec(chars, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }
}
