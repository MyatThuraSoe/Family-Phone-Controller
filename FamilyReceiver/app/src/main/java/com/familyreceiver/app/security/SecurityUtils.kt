package com.familyreceiver.app.security

import java.security.MessageDigest

/**
 * Security utilities for hashing and token generation
 */
class SecurityUtils {

    /**
     * Hash a token using SHA-256
     */
    fun hashToken(token: String): String {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            val hashBytes = digest.digest(token.toByteArray())
            hashBytes.joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            // Fallback if SHA-256 is not available (should never happen)
            token.hashCode().toString()
        }
    }

    /**
     * Generate a secure random token
     */
    fun generateSecureToken(): String {
        return try {
            val secureRandom = java.security.SecureRandom()
            val bytes = ByteArray(32)
            secureRandom.nextBytes(bytes)
            bytes.joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            System.currentTimeMillis().toString() + Math.random().toString()
        }
    }

    /**
     * Validate that a token is not empty or obviously invalid
     */
    fun isValidToken(token: String?): Boolean {
        return !token.isNullOrBlank() && token.length >= 8
    }
}
