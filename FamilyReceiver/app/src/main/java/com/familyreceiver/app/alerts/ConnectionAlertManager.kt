package com.familyreceiver.app.alerts

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.*

/**
 * Manages connection state alerts to notify controllers when device goes offline/online
 */
class ConnectionAlertManager(
    private val alertCallback: (ConnectionAlert) -> Unit
) {
    data class ConnectionAlert(
        val type: AlertType,
        val timestamp: Long = System.currentTimeMillis(),
        val lastSeen: Long? = null
    ) {
        enum class AlertType {
            DEVICE_OFFLINE,  // Device went offline
            DEVICE_ONLINE    // Device came back online
        }
    }

    companion object {
        private const val OFFLINE_TIMEOUT_MS = 15_000L // 15 seconds without heartbeat
    }

    private val _alertEnabled = MutableStateFlow(false)
    val alertEnabled: StateFlow<Boolean> = _alertEnabled.asStateFlow()

    private var isCurrentlyOnline = false
    private var lastHeartbeatTime = 0L
    private var hasAlertedOffline = false

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var monitoringJob: Job? = null

    fun enableAlerts() {
        _alertEnabled.value = true
        startMonitoring()
    }

    fun disableAlerts() {
        _alertEnabled.value = false
        stopMonitoring()
        hasAlertedOffline = false
    }

    /**
     * Called when a heartbeat is received from the controller
     */
    fun onHeartbeatReceived() {
        val wasOffline = !isCurrentlyOnline || hasAlertedOffline
        
        isCurrentlyOnline = true
        lastHeartbeatTime = System.currentTimeMillis()
        
        // If we were offline and now we're receiving heartbeats, alert that we're back online
        if (wasOffline && _alertEnabled.value) {
            alertCallback(ConnectionAlert(
                type = ConnectionAlert.AlertType.DEVICE_ONLINE,
                timestamp = lastHeartbeatTime
            ))
            hasAlertedOffline = false
        }
    }

    /**
     * Set the current online status manually
     */
    fun setOnlineStatus(online: Boolean) {
        if (online && !isCurrentlyOnline) {
            isCurrentlyOnline = true
            lastHeartbeatTime = System.currentTimeMillis()
            
            if (_alertEnabled.value) {
                alertCallback(ConnectionAlert(
                    type = ConnectionAlert.AlertType.DEVICE_ONLINE,
                    timestamp = lastHeartbeatTime
                ))
            }
            hasAlertedOffline = false
        } else if (!online && isCurrentlyOnline && !hasAlertedOffline) {
            isCurrentlyOnline = false
            
            if (_alertEnabled.value) {
                alertCallback(ConnectionAlert(
                    type = ConnectionAlert.AlertType.DEVICE_OFFLINE,
                    timestamp = System.currentTimeMillis(),
                    lastSeen = lastHeartbeatTime
                ))
                hasAlertedOffline = true
            }
        }
    }

    private fun startMonitoring() {
        if (monitoringJob != null && monitoringJob!!.isActive) return
        
        monitoringJob = scope.launch {
            while (isActive && _alertEnabled.value) {
                checkConnectionStatus()
                delay(2000) // Check every 2 seconds
            }
        }
    }

    private fun stopMonitoring() {
        monitoringJob?.cancel()
        monitoringJob = null
    }

    private fun checkConnectionStatus() {
        if (!_alertEnabled.value || !isCurrentlyOnline) return

        val timeSinceLastHeartbeat = System.currentTimeMillis() - lastHeartbeatTime
        
        // If no heartbeat for timeout period and haven't alerted yet
        if (timeSinceLastHeartbeat > OFFLINE_TIMEOUT_MS && !hasAlertedOffline) {
            isCurrentlyOnline = false
            alertCallback(ConnectionAlert(
                type = ConnectionAlert.AlertType.DEVICE_OFFLINE,
                timestamp = System.currentTimeMillis(),
                lastSeen = lastHeartbeatTime
            ))
            hasAlertedOffline = true
        }
    }

    fun cleanup() {
        stopMonitoring()
        scope.cancel()
    }
}
