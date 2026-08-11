package com.familyreceiver.app.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SecureTokenManager(private val context: Context) {
    companion object {
        private const val PREFS_NAME = "family_secure_prefs"
        private const val KEY_ALIAS = "family_master_key"
        private const val TOKEN_KEY = "auth_token"
        private const val PAIRED_CONTROLLERS_KEY = "paired_controllers_json"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_LENGTH = 128
        private const val GCM_IV_LENGTH = 12
    }

    private val masterKey: MasterKey by lazy {
        MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
    }

    private val encryptedPrefs by lazy {
        EncryptedSharedPreferences.create(
            context,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private val keyStore: KeyStore by lazy {
        KeyStore.getInstance("AndroidKeyStore").apply {
            load(null)
        }
    }

    /**
     * Generate a new random token for pairing
     */
    fun generatePairingToken(): String {
        return UUID.randomUUID().toString()
    }

    /**
     * Store the paired controller's authentication token
     */
    fun storeAuthToken(controllerId: String, token: String) {
        val prefsKey = "${TOKEN_KEY}_$controllerId"
        encryptedPrefs.edit().putString(prefsKey, token).apply()
        
        // Also track paired controllers
        val currentControllers = getPairedControllerIds().toMutableSet()
        currentControllers.add(controllerId)
        savePairedControllerIds(currentControllers)
    }

    /**
     * Get stored auth token for a controller
     */
    fun getAuthToken(controllerId: String): String? {
        val prefsKey = "${TOKEN_KEY}_$controllerId"
        return encryptedPrefs.getString(prefsKey, null)
    }

    /**
     * Validate if a request token is authorized
     */
    fun isAuthorized(controllerId: String?, requestToken: String?): Boolean {
        if (controllerId == null || requestToken == null) return false
        val storedToken = getAuthToken(controllerId)
        return storedToken != null && storedToken == requestToken
    }

    /**
     * Remove a paired controller
     */
    fun removePairedController(controllerId: String) {
        val prefsKey = "${TOKEN_KEY}_$controllerId"
        encryptedPrefs.edit().remove(prefsKey).apply()
        
        val currentControllers = getPairedControllerIds().toMutableSet()
        currentControllers.remove(controllerId)
        savePairedControllerIds(currentControllers)
    }

    /**
     * Clear all paired controllers
     */
    fun clearAllPairedControllers() {
        val controllerIds = getPairedControllerIds()
        val editor = encryptedPrefs.edit()
        controllerIds.forEach { id ->
            editor.remove("${TOKEN_KEY}_$id")
        }
        editor.remove(PAIRED_CONTROLLERS_KEY)
        editor.apply()
    }

    /**
     * Get list of paired controller IDs
     */
    fun getPairedControllerIds(): Set<String> {
        val json = encryptedPrefs.getString(PAIRED_CONTROLLERS_KEY, null) ?: return emptySet()
        return try {
            json.split(",").filter { it.isNotBlank() }.toSet()
        } catch (e: Exception) {
            emptySet()
        }
    }

    private fun savePairedControllerIds(ids: Set<String>) {
        val json = ids.joinToString(",")
        encryptedPrefs.edit().putString(PAIRED_CONTROLLERS_KEY, json).apply()
    }

    /**
     * Generate a cryptographic signature for a request
     */
    fun signRequest(token: String, timestamp: Long, nonce: String): String {
        val data = "$token:$timestamp:$nonce"
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getSecretKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(data.toByteArray())
        
        // Combine IV and encrypted data
        return android.util.Base64.encodeToString(iv + encrypted, android.util.Base64.NO_WRAP)
    }

    /**
     * Verify a request signature
     */
    fun verifySignature(token: String, timestamp: Long, nonce: String, signature: String): Boolean {
        return try {
            val decoded = android.util.Base64.decode(signature, android.util.Base64.NO_WRAP)
            val iv = decoded.sliceArray(0 until GCM_IV_LENGTH)
            val encrypted = decoded.sliceArray(GCM_IV_LENGTH until decoded.size)
            
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val spec = GCMParameterSpec(GCM_TAG_LENGTH, iv)
            cipher.init(Cipher.DECRYPT_MODE, getSecretKey(), spec)
            
            val decrypted = String(cipher.doFinal(encrypted))
            val expectedData = "$token:$timestamp:$nonce"
            decrypted == expectedData
        } catch (e: Exception) {
            false
        }
    }

    private fun getSecretKey(): SecretKey {
        // Check if key exists
        if (!keyStore.containsAlias(KEY_ALIAS)) {
            // Generate new key
            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                "AndroidKeyStore"
            )
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            return keyGenerator.generateKey()
        }
        
        // Get existing key
        val entry = keyStore.getEntry(KEY_ALIAS, null) as KeyStore.SecretKeyEntry
        return entry.secretKey
    }
}
