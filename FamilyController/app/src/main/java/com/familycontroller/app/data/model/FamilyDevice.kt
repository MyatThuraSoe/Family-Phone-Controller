package com.familycontroller.app.data.model

import java.util.UUID

/**
 * Represents a paired family device (receiver)
 */
data class FamilyDevice(
    val deviceId: String = UUID.randomUUID().toString(),
    val displayName: String,
    val deviceModel: String? = null,
    val ipAddress: String? = null,
    val port: Int = 54873,
    val pairedAt: Long = System.currentTimeMillis(),
    var lastSeen: Long? = null,
    var online: Boolean = false,
    
    // Status information
    var batteryLevel: Int = -1,
    var isCharging: Boolean = false,
    var wifiConnected: Boolean = false,
    var wifiSignalStrength: String? = null,
    var screenOn: Boolean = false,
    var mediaVolume: Int = -1,
    var totalStorage: Long = 0L,
    var usedStorage: Long = 0L,
    
    // Connection state
    var connectionState: ConnectionState = ConnectionState.OFFLINE,
    
    // Authentication
    val authToken: String? = null
) {
    enum class ConnectionState {
        ONLINE,
        OFFLINE,
        CONNECTING
    }
    
    fun getBatteryPercentage(): Int = batteryLevel.coerceIn(0, 100)
    
    fun getStoragePercentage(): Int {
        return if (totalStorage > 0) {
            ((usedStorage.toFloat() / totalStorage) * 100).toInt().coerceIn(0, 100)
        } else 0
    }
    
    fun getLastSeenText(): String {
        val lastSeen = this.lastSeen ?: return "Never"
        val secondsAgo = (System.currentTimeMillis() - lastSeen) / 1000
        
        return when {
            secondsAgo < 60 -> "$secondsAgo seconds ago"
            secondsAgo < 3600 -> "${secondsAgo / 60} minutes ago"
            else -> "${secondsAgo / 3600} hours ago"
        }
    }
    
    companion object {
        const val DEFAULT_PORT = 54873
        const val HEARTBEAT_TIMEOUT_MS = 30000L // 30 seconds
    }
}
