package com.familycontroller.app.domain.usecase

import com.familycontroller.app.data.model.FamilyDevice
import com.familycontroller.app.data.repository.DeviceRepository
import com.familycontroller.app.network.ReceiverHttpClient
import com.familycontroller.app.pairing.PairingManager
import com.familycontroller.app.pairing.PairingResult

/**
 * Use case for pairing with a Family Receiver device
 */
class PairWithDeviceUseCase(
    private val pairingManager: PairingManager,
    private val deviceRepository: DeviceRepository,
    private val httpClient: ReceiverHttpClient
) {
    /**
     * Execute pairing flow with a device
     */
    suspend operator fun invoke(device: FamilyDevice, pairingCode: String): PairingFlowResult {
        // Step 1: Get device info to verify connectivity
        val infoResult = httpClient.getDeviceInfo("http://${device.ipAddress}:54873")
        if (infoResult == null) {
            return PairingFlowResult.Error("Cannot connect to device. Make sure it's on the same Wi-Fi network.")
        }

        // Step 2: Attempt pairing
        val pairingResult = pairingManager.initiatePairing(device, pairingCode)
        
        return if (pairingResult.success && pairingResult.authToken != null) {
            // Step 3: Save paired device to repository
            val pairedDevice = device.copy(
                displayName = pairingResult.deviceName ?: device.displayName,
                authToken = pairingResult.authToken,
                clientId = pairingResult.clientId ?: "",
                pairedAt = System.currentTimeMillis(),
                lastSeen = System.currentTimeMillis(),
                online = true
            )
            
            deviceRepository.saveDevice(pairedDevice)
            PairingFlowResult.Success(pairedDevice)
        } else {
            PairingFlowResult.Error(pairingResult.errorMessage ?: "Pairing failed")
        }
    }
}

/**
 * Result of a pairing flow operation
 */
sealed class PairingFlowResult {
    data class Success(val device: FamilyDevice) : PairingFlowResult()
    data class Error(val message: String) : PairingFlowResult()
}
