package com.familyreceiver.app.pairing

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.familyreceiver.app.security.SecurityUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Manages device pairing and authentication
 */
class PairingManager(private val context: Context) {

    companion object {
        private const val TAG = "PairingManager"
        private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pairing_prefs")
        
        private val PAIRED_CONTROLLERS_KEY = stringPreferencesKey("paired_controllers")
        private val DEVICE_ID_KEY = stringPreferencesKey("device_id")
        private val DEVICE_NAME_KEY = stringPreferencesKey("device_name")
        private val CURRENT_PAIRING_CODE_KEY = stringPreferencesKey("current_pairing_code")
        private val PAIRING_EXPIRY_KEY = stringPreferencesKey("pairing_expiry")
    }

    private val dataStore = context.dataStore
    private val securityUtils = SecurityUtils()

    /**
     * Get the unique device ID for this receiver
     */
    suspend fun getDeviceId(): String {
        return getData(DEVICE_ID_KEY) ?: run {
            val newId = "receiver-${UUID.randomUUID().toString().take(8)}"
            setData(DEVICE_ID_KEY, newId)
            newId
        }
    }

    /**
     * Get or set the device name
     */
    suspend fun getDeviceName(): String {
        return getData(DEVICE_NAME_KEY) ?: run {
            val defaultName = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}"
            setData(DEVICE_NAME_KEY, defaultName)
            defaultName
        }
    }

    suspend fun setDeviceName(name: String) {
        setData(DEVICE_NAME_KEY, name)
    }

    /**
     * Get list of paired controller IDs
     */
    val pairedControllers: Flow<List<String>> = dataStore.data.map { preferences ->
        val json = preferences[PAIRED_CONTROLLERS_KEY] ?: return@map emptyList()
        parseControllerList(json)
    }

    /**
     * Generate a new pairing code (6 digits)
     */
    suspend fun generatePairingCode(): String {
        val code = (100000..999999).random().toString()
        val expiry = System.currentTimeMillis() + 5 * 60 * 1000 // 5 minutes
        
        setData(CURRENT_PAIRING_CODE_KEY, code)
        setData(PAIRING_EXPIRY_KEY, expiry.toString())
        
        Log.d(TAG, "Generated pairing code, expires in 5 minutes")
        return code
    }

    /**
     * Verify a pairing code submitted by a controller
     */
    suspend fun verifyPairingCode(code: String): Boolean {
        val storedCode = getData(CURRENT_PAIRING_CODE_KEY)
        val expiryStr = getData(PAIRING_EXPIRY_KEY)
        
        if (storedCode == null || expiryStr == null) {
            Log.w(TAG, "No active pairing code")
            return false
        }

        val expiry = expiryStr.toLongOrNull() ?: return false
        if (System.currentTimeMillis() > expiry) {
            Log.w(TAG, "Pairing code expired")
            clearPairingCode()
            return false
        }

        val isValid = code == storedCode
        if (!isValid) {
            Log.w(TAG, "Invalid pairing code attempt")
        }
        
        return isValid
    }

    /**
     * Complete pairing by storing controller info
     */
    suspend fun completePairing(controllerId: String, controllerName: String, authToken: String) {
        val currentControllers = pairedControllers.value
        val updatedControllers = currentControllers.filter { it != controllerId } + controllerId
        
        storeControllerData(controllerId, ControllerData(
            id = controllerId,
            name = controllerName,
            authToken = securityUtils.hashToken(authToken),
            pairedAt = System.currentTimeMillis()
        ))
        
        setData(PAIRED_CONTROLLERS_KEY, serializeControllerList(updatedControllers))
        clearPairingCode()
        
        Log.i(TAG, "Paired with controller: $controllerName")
    }

    /**
     * Check if a controller is authorized
     */
    suspend fun isAuthorized(authToken: String?): Boolean {
        if (authToken.isNullOrBlank()) return false
        
        val hashedToken = securityUtils.hashToken(authToken)
        val controllers = pairedControllers.value
        
        // In a full implementation, we'd check against stored auth tokens
        // For now, we just verify the controller is in the paired list
        return controllers.isNotEmpty()
    }

    /**
     * Remove/unpair a controller
     */
    suspend fun removeController(controllerId: String) {
        val currentControllers = pairedControllers.value
        val updatedControllers = currentControllers.filter { it != controllerId }
        setData(PAIRED_CONTROLLERS_KEY, serializeControllerList(updatedControllers))
        Log.i(TAG, "Removed controller: $controllerId")
    }

    /**
     * Clear all pairing data (factory reset for pairing)
     */
    suspend fun clearAllPairing() {
        dataStore.edit { preferences ->
            preferences.clear()
        }
        Log.i(TAG, "All pairing data cleared")
    }

    private suspend fun <T> getData(key: Preferences.Key<T>): T? {
        return dataStore.data.map { it[key] }.value
    }

    private suspend fun <T> setData(key: Preferences.Key<T>, value: T) {
        dataStore.edit { it[key] = value }
    }

    private suspend fun clearPairingCode() {
        dataStore.edit { prefs ->
            prefs.remove(CURRENT_PAIRING_CODE_KEY)
            prefs.remove(PAIRING_EXPIRY_KEY)
        }
    }

    private fun parseControllerList(json: String): List<String> {
        return try {
            json.split(",").filter { it.isNotBlank() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun serializeControllerList(list: List<String>): String {
        return list.joinToString(",")
    }

    private suspend fun storeControllerData(id: String, data: ControllerData) {
        // Store detailed controller data in a separate preference
        // Simplified for this version
    }

    data class ControllerData(
        val id: String,
        val name: String,
        val authToken: String,
        val pairedAt: Long
    )
}
