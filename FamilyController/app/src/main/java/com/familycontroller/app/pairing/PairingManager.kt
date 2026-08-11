package com.familycontroller.app.pairing

import android.util.Log
import com.familycontroller.app.data.model.FamilyDevice
import com.familycontroller.app.network.ReceiverHttpClient
import com.familycontroller.app.security.SecurityUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Manages pairing process with Family Receiver devices
 */
class PairingManager(
    private val httpClient: ReceiverHttpClient,
    private val securityUtils: SecurityUtils
) {
    companion object {
        private const val TAG = "ControllerPairing"
    }

    /**
     * Initiate pairing with a receiver device
     * @param device The device to pair with
     * @param pairingCode The 6-digit code displayed on the receiver
     * @return PairingResult with success status and token
     */
    suspend fun initiatePairing(
        device: FamilyDevice,
        pairingCode: String
    ): PairingResult = withContext(Dispatchers.IO) {
        try {
            // Validate pairing code format
            if (!pairingCode.matches(Regex("^\\d{6}$"))) {
                return@withContext PairingResult(
                    success = false,
                    errorMessage = "Invalid pairing code format. Must be 6 digits."
                )
            }

            // Generate our client ID and public key info
            val clientId = UUID.randomUUID().toString()
            val timestamp = System.currentTimeMillis() / 1000

            // Send pairing request
            val response = httpClient.postCommand(
                baseUrl = "http://${device.ipAddress}:54873",
                endpoint = "/api/pair",
                payload = mapOf(
                    "clientId" to clientId,
                    "clientName" to "Family Controller",
                    "pairingCode" to pairingCode,
                    "timestamp" to timestamp
                ),
                authToken = null // No auth token needed for pairing
            )

            if (response["success"] as? Boolean == true) {
                val authToken = response["authToken"] as? String ?: ""
                val deviceName = response["deviceName"] as? String ?: device.displayName

                if (authToken.isNotBlank()) {
                    Log.i(TAG, "Successfully paired with ${device.ipAddress}")
                    PairingResult(
                        success = true,
                        authToken = authToken,
                        clientId = clientId,
                        deviceName = deviceName
                    )
                } else {
                    PairingResult(
                        success = false,
                        errorMessage = "Server did not return authentication token"
                    )
                }
            } else {
                val errorMsg = response["message"] as? String ?: "Pairing failed"
                Log.w(TAG, "Pairing failed: $errorMsg")
                PairingResult(
                    success = false,
                    errorMessage = errorMsg
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error during pairing", e)
            PairingResult(
                success = false,
                errorMessage = "Network error: ${e.message}"
            )
        }
    }

    /**
     * Verify pairing code validity before attempting full pairing
     */
    suspend fun verifyPairingCode(
        device: FamilyDevice,
        pairingCode: String
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val response = httpClient.postCommand(
                baseUrl = "http://${device.ipAddress}:54873",
                endpoint = "/api/pair/verify",
                payload = mapOf("pairingCode" to pairingCode),
                authToken = null
            )
            response["valid"] as? Boolean == true
        } catch (e: Exception) {
            Log.e(TAG, "Error verifying pairing code", e)
            false
        }
    }
}

/**
 * Result of a pairing operation
 */
data class PairingResult(
    val success: Boolean,
    val authToken: String? = null,
    val clientId: String? = null,
    val deviceName: String? = null,
    val errorMessage: String? = null
)
