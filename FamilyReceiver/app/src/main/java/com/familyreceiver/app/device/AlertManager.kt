package com.familyreceiver.app.device

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.os.BatteryManager
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Monitors battery and connection states to trigger alerts
 */
class AlertManager(private val context: Context) {
    companion object {
        private const val TAG = "AlertManager"
        const val LOW_BATTERY_THRESHOLD = 20
        const val HIGH_BATTERY_THRESHOLD = 100
    }

    private val _batteryAlerts = MutableStateFlow<BatteryAlert?>(null)
    val batteryAlerts: StateFlow<BatteryAlert?> = _batteryAlerts.asStateFlow()

    private val _connectionAlerts = MutableStateFlow<ConnectionAlert?>(null)
    val connectionAlerts: StateFlow<ConnectionAlert?> = _connectionAlerts.asStateFlow()

    private var lastBatteryLevel = -1
    private var lastChargingState = false
    private var lastWifiConnected = true

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    handleBatteryChange(intent)
                }
            }
        }
    }

    private val connectivityCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            handleWifiChange(true)
        }

        override fun onLost(network: Network) {
            handleWifiChange(false)
        }
    }

    /**
     * Start monitoring for alerts
     */
    fun startMonitoring() {
        // Register battery receiver
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        context.registerReceiver(batteryReceiver, filter)

        // Register connectivity callback
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        connectivityManager.registerDefaultNetworkCallback(connectivityCallback)

        Log.i(TAG, "Started alert monitoring")
    }

    /**
     * Stop monitoring for alerts
     */
    fun stopMonitoring() {
        try {
            context.unregisterReceiver(batteryReceiver)
            val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            connectivityManager.unregisterNetworkCallback(connectivityCallback)
            Log.i(TAG, "Stopped alert monitoring")
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping monitoring", e)
        }
    }

    private fun handleBatteryChange(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        
        if (level < 0 || scale <= 0) return
        
        val batteryPercent = (level.toFloat() / scale.toFloat() * 100).toInt()
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || 
                        status == BatteryManager.BATTERY_STATUS_FULL

        // Check for low battery alert
        if (batteryPercent <= LOW_BATTERY_THRESHOLD && lastBatteryLevel > LOW_BATTERY_THRESHOLD) {
            _batteryAlerts.value = BatteryAlert.LowBattery(batteryPercent)
            Log.w(TAG, "Low battery alert: $batteryPercent%")
        }

        // Check for full battery alert
        if (batteryPercent >= HIGH_BATTERY_THRESHOLD && lastBatteryLevel < HIGH_BATTERY_THRESHOLD) {
            _batteryAlerts.value = BatteryAlert.FullBattery(batteryPercent)
            Log.i(TAG, "Full battery alert: $batteryPercent%")
        }

        // Check for charging state change
        if (isCharging != lastChargingState) {
            _batteryAlerts.value = if (isCharging) {
                BatteryAlert.ChargingStarted(batteryPercent)
            } else {
                BatteryAlert.ChargingStopped(batteryPercent)
            }
            Log.d(TAG, "Charging state changed: $isCharging")
        }

        lastBatteryLevel = batteryPercent
        lastChargingState = isCharging
    }

    private fun handleWifiChange(connected: Boolean) {
        if (connected != lastWifiConnected) {
            _connectionAlerts.value = if (connected) {
                ConnectionAlert.Online
            } else {
                ConnectionAlert.Offline
            }
            Log.d(TAG, "WiFi connection changed: $connected")
        }
        lastWifiConnected = connected
    }

    /**
     * Clear current alerts
     */
    fun clearAlerts() {
        _batteryAlerts.value = null
        _connectionAlerts.value = null
    }
}

/**
 * Battery alert types
 */
sealed class BatteryAlert {
    data class LowBattery(val level: Int) : BatteryAlert()
    data class FullBattery(val level: Int) : BatteryAlert()
    data class ChargingStarted(val level: Int) : BatteryAlert()
    data class ChargingStopped(val level: Int) : BatteryAlert()
}

/**
 * Connection alert types
 */
sealed class ConnectionAlert {
    object Online : ConnectionAlert()
    object Offline : ConnectionAlert()
}
