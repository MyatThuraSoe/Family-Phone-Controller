package com.familycontroller.app.security

import java.security.SecureRandom
import java.util.UUID

/**
 * Security utilities for authentication and secure communication
 */
object SecurityUtils {
    
    private const val TOKEN_LENGTH = 32
    private const val PAIRING_CODE_LENGTH = 6
    
    /**
     * Generate a cryptographically secure random token for authentication
     */
    fun generateAuthToken(): String {
        val random = SecureRandom()
        val bytes = ByteArray(TOKEN_LENGTH)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }
    
    /**
     * Generate a random pairing code (6 digits)
     */
    fun generatePairingCode(): String {
        val random = SecureRandom()
        return (100000 + random.nextInt(900000)).toString()
    }
    
    /**
     * Generate a unique request ID for command tracking
     */
    fun generateRequestId(): String {
        return UUID.randomUUID().toString()
    }
    
    /**
     * Create a timestamp with nonce for replay protection
     */
    fun createTimestampWithNonce(): Pair<Long, String> {
        val timestamp = System.currentTimeMillis()
        val nonce = generateRequestId()
        return Pair(timestamp, nonce)
    }
    
    /**
     * Validate that a timestamp is recent (within 5 minutes)
     */
    fun isTimestampValid(timestamp: Long, maxAgeMs: Long = 300000): Boolean {
        val currentTime = System.currentTimeMillis()
        return (currentTime - timestamp) < maxAgeMs && timestamp <= currentTime
    }
    
    /**
     * Hash a string using SHA-256 (for non-sensitive data)
     */
    fun hashString(input: String): String {
        try {
            val md = java.security.MessageDigest.getInstance("SHA-256")
            val digest = md.digest(input.toByteArray())
            return digest.joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            return input.hashCode().toString()
        }
    }
}
