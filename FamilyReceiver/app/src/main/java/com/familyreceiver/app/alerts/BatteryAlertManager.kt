package com.familyreceiver.app.alerts

import android.content.Context
import com.familyreceiver.app.device.DeviceStatusProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.*

/**
 * Manages battery level alerts and notifications to paired controllers
 */
class BatteryAlertManager(
    private val context: Context,
    private val statusProvider: DeviceStatusProvider,
    private val alertCallback: (BatteryAlert) -> Unit
) {
    data class BatteryAlert(
        val type: AlertType,
        val batteryLevel: Int,
        val isCharging: Boolean,
        val timestamp: Long = System.currentTimeMillis()
    ) {
        enum class AlertType {
            LOW_BATTERY,      // Below threshold (e.g., 20%)
            FULL_BATTERY,     // Reached 100%
            CHARGING_STOPPED, // Was charging, now not
            CHARGING_STARTED  // Was not charging, now is
        }
    }

    companion object {
        private const val DEFAULT_LOW_THRESHOLD = 20
        private const val CHECK_INTERVAL_MS = 60_000L // 1 minute
    }

    private val _alertEnabled = MutableStateFlow(false)
    val alertEnabled: StateFlow<Boolean> = _alertEnabled.asStateFlow()

    private var lowThreshold = DEFAULT_LOW_THRESHOLD
    private var lastBatteryLevel = -1
    private var lastChargingState = false
    private var hasAlertedLow = false
    private var hasAlertedFull = false

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var monitoringJob: Job? = null

    fun enableAlerts(lowThreshold: Int = DEFAULT_LOW_THRESHOLD) {
        this.lowThreshold = lowThreshold
        _alertEnabled.value = true
        startMonitoring()
    }

    fun disableAlerts() {
        _alertEnabled.value = false
        stopMonitoring()
        hasAlertedLow = false
        hasAlertedFull = false
    }

    private fun startMonitoring() {
        if (monitoringJob != null && monitoringJob!!.isActive) return
        
        monitoringJob = scope.launch {
            while (isActive && _alertEnabled.value) {
                checkBatteryState()
                delay(CHECK_INTERVAL_MS)
            }
        }
    }

    private fun stopMonitoring() {
        monitoringJob?.cancel()
        monitoringJob = null
    }

    private fun checkBatteryState() {
        if (!_alertEnabled.value) return

        val currentStatus = statusProvider.getCurrentStatus()
        val currentLevel = currentStatus.batteryLevel
        val isCharging = currentStatus.charging

        // Check for low battery
        if (currentLevel <= lowThreshold && !hasAlertedLow) {
            alertCallback(BatteryAlert(
                type = BatteryAlert.AlertType.LOW_BATTERY,
                batteryLevel = currentLevel,
                isCharging = isCharging
            ))
            hasAlertedLow = true
            hasAlertedFull = false // Reset full battery alert
        }

        // Reset low battery alert when charging or above threshold
        if (currentLevel > lowThreshold || isCharging) {
            hasAlertedLow = false
        }

        // Check for full battery
        if (currentLevel >= 100 && !hasAlertedFull && !isCharging) {
            alertCallback(BatteryAlert(
                type = BatteryAlert.AlertType.FULL_BATTERY,
                batteryLevel = currentLevel,
                isCharging = isCharging
            ))
            hasAlertedFull = true
        }

        // Reset full battery alert when below 100% or charging
        if (currentLevel < 100 || isCharging) {
            hasAlertedFull = false
        }

        // Check for charging state changes
        if (isCharging != lastChargingState) {
            val alertType = if (isCharging) {
                BatteryAlert.AlertType.CHARGING_STARTED
            } else {
                BatteryAlert.AlertType.CHARGING_STOPPED
            }
            
            alertCallback(BatteryAlert(
                type = alertType,
                batteryLevel = currentLevel,
                isCharging = isCharging
            ))
        }

        lastBatteryLevel = currentLevel
        lastChargingState = isCharging
    }

    fun cleanup() {
        stopMonitoring()
        scope.cancel()
    }
}
