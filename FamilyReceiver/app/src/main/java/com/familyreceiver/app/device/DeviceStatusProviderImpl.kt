package com.familyreceiver.app.device

import android.content.Context
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.Settings
import android.util.Log
import com.familyreceiver.app.server.DeviceStatus
import com.familyreceiver.app.server.DeviceStatusProvider
import java.net.InetAddress
import java.net.NetworkInterface

/**
 * Provides current device status information from Android system APIs
 */
class DeviceStatusProviderImpl(
    private val context: Context,
    private val deviceId: String
) : DeviceStatusProvider {

    companion object {
        private const val TAG = "DeviceStatusProvider"
    }

    private val audioManager: AudioManager by lazy {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    private val connectivityManager: ConnectivityManager by lazy {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    }

    private val wifiManager: WifiManager by lazy {
        context.getSystemService(Context.WIFI_SERVICE) as WifiManager
    }

    private val batteryManager: BatteryManager by lazy {
        context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    }

    override fun getCurrentStatus(): DeviceStatus {
        return DeviceStatus(
            deviceId = deviceId,
            timestamp = System.currentTimeMillis() / 1000,
            batteryLevel = getBatteryLevel(),
            isCharging = isCharging(),
            wifiConnected = isWifiConnected(),
            wifiName = getWifiName(),
            ipAddress = getLocalIpAddress(),
            screenOn = isScreenOn(),
            mediaVolume = getMediaVolume(),
            ringVolume = getRingVolume(),
            notificationVolume = getNotificationVolume(),
            alarmVolume = getAlarmVolume(),
            isMuted = isMuted(),
            storageUsedBytes = getStorageUsedBytes(),
            storageTotalBytes = getStorageTotalBytes(),
            deviceModel = Build.MODEL,
            androidVersion = Build.VERSION.RELEASE,
            appVersion = getAppVersion()
        )
    }

    private fun getBatteryLevel(): Int {
        return try {
            val level = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            level.coerceIn(0, 100)
        } catch (e: Exception) {
            Log.w(TAG, "Error getting battery level", e)
            -1
        }
    }

    private fun isCharging(): Boolean {
        return try {
            val status = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_STATUS)
            status == BatteryManager.BATTERY_STATUS_CHARGING || 
                status == BatteryManager.BATTERY_STATUS_FULL
        } catch (e: Exception) {
            Log.w(TAG, "Error checking charging state", e)
            false
        }
    }

    private fun isWifiConnected(): Boolean {
        return try {
            val network = connectivityManager.activeNetwork
            val capabilities = connectivityManager.getNetworkCapabilities(network)
            capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ?: false
        } catch (e: Exception) {
            Log.w(TAG, "Error checking Wi-Fi state", e)
            false
        }
    }

    private fun getWifiName(): String? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // Android 12+ requires special permission for SSID
                null
            } else {
                wifiManager.connectionInfo?.ssid?.removeSurroundingQuotes()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error getting Wi-Fi name", e)
            null
        }
    }

    private fun getLocalIpAddress(): String? {
        return try {
            // Try to get IP from Wi-Fi first
            val wifiInfo = wifiManager.connectionInfo
            val ipInt = wifiInfo.ipAddress
            if (ipInt != 0) {
                return intToIp(ipInt)
            }

            // Fallback: enumerate network interfaces
            NetworkInterface.getNetworkInterfaces()?.toList()?.forEach { networkInterface ->
                networkInterface.inetAddresses?.toList()?.forEach { address ->
                    if (!address.isLoopbackAddress && address.hostAddress?.contains(":") != true) {
                        return address.hostAddress
                    }
                }
            }
            null
        } catch (e: Exception) {
            Log.w(TAG, "Error getting IP address", e)
            null
        }
    }

    private fun intToIp(ip: Int): String {
        return "${ip and 0xFF}.${(ip shr 8) and 0xFF}.${(ip shr 16) and 0xFF}.${(ip shr 24) and 0xFF}"
    }

    private fun isScreenOn(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT_WATCH) {
                // Requires display manager for accurate state
                val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as android.hardware.display.DisplayManager
                displayManager.displays.any { it.state == android.view.Display.STATE_ON }
            } else {
                @Suppress("DEPRECATION")
                val powerManager = context.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
                powerManager.isScreenOn
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error checking screen state", e)
            false
        }
    }

    private fun getMediaVolume(): Int {
        return try {
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        } catch (e: Exception) {
            Log.w(TAG, "Error getting media volume", e)
            0
        }
    }

    private fun getRingVolume(): Int {
        return try {
            audioManager.getStreamVolume(AudioManager.STREAM_RING)
        } catch (e: Exception) {
            Log.w(TAG, "Error getting ring volume", e)
            0
        }
    }

    private fun getNotificationVolume(): Int {
        return try {
            audioManager.getStreamVolume(AudioManager.STREAM_NOTIFICATION)
        } catch (e: Exception) {
            Log.w(TAG, "Error getting notification volume", e)
            0
        }
    }

    private fun getAlarmVolume(): Int {
        return try {
            audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
        } catch (e: Exception) {
            Log.w(TAG, "Error getting alarm volume", e)
            0
        }
    }

    private fun isMuted(): Boolean {
        return try {
            audioManager.ringerMode == AudioManager.RINGER_MODE_SILENT ||
                audioManager.ringerMode == AudioManager.RINGER_MODE_VIBRATE
        } catch (e: Exception) {
            Log.w(TAG, "Error checking mute state", e)
            false
        }
    }

    private fun getStorageUsedBytes(): Long {
        return try {
            val stat = StatFs(context.filesDir.path)
            val total = stat.totalBytes
            val free = stat.availableBytes
            total - free
        } catch (e: Exception) {
            Log.w(TAG, "Error getting storage used", e)
            0L
        }
    }

    private fun getStorageTotalBytes(): Long {
        return try {
            val stat = StatFs(context.filesDir.path)
            stat.totalBytes
        } catch (e: Exception) {
            Log.w(TAG, "Error getting storage total", e)
            0L
        }
    }

    private fun getAppVersion(): String {
        return try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            packageInfo.versionName ?: "1.0.0"
        } catch (e: Exception) {
            Log.w(TAG, "Error getting app version", e)
            "1.0.0"
        }
    }
}
