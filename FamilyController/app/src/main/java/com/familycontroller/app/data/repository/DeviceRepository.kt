package com.familycontroller.app.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.familycontroller.app.data.model.FamilyDevice
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Repository for managing paired family devices using DataStore
 */
class DeviceRepository(context: Context) {
    
    companion object {
        private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "family_devices")
        private val DEVICES_KEY = stringPreferencesKey("paired_devices")
        private val gson = GsonBuilder().create()
    }
    
    /**
     * Get all paired devices as a Flow
     */
    val devices: Flow<List<FamilyDevice>> = context.dataStore.data.map { preferences ->
        val json = preferences[DEVICES_KEY] ?: return@map emptyList()
        try {
            val type = object : TypeToken<List<FamilyDevice>>() {}.type
            gson.fromJson(json, type)
        } catch (e: Exception) {
            emptyList()
        }
    }
    
    /**
     * Add or update a device
     */
    suspend fun saveDevice(device: FamilyDevice) {
        context.dataStore.edit { preferences ->
            val currentDevices = devices.value.firstOrNull() ?: emptyList()
            val updatedDevices = currentDevices.filter { it.deviceId != device.deviceId } + device
            val json = gson.toJson(updatedDevices)
            preferences[DEVICES_KEY] = json
        }
    }
    
    /**
     * Remove a device by ID
     */
    suspend fun removeDevice(deviceId: String) {
        context.dataStore.edit { preferences ->
            val currentDevices = devices.value.firstOrNull() ?: emptyList()
            val updatedDevices = currentDevices.filter { it.deviceId != deviceId }
            if (updatedDevices.isEmpty()) {
                preferences.remove(DEVICES_KEY)
            } else {
                val json = gson.toJson(updatedDevices)
                preferences[DEVICES_KEY] = json
            }
        }
    }
    
    /**
     * Get a specific device by ID
     */
    suspend fun getDevice(deviceId: String): FamilyDevice? {
        return devices.value.firstOrNull()?.find { it.deviceId == deviceId }
    }
    
    /**
     * Update device online status
     */
    suspend fun updateDeviceStatus(
        deviceId: String,
        online: Boolean,
        lastSeen: Long = System.currentTimeMillis()
    ) {
        context.dataStore.edit { preferences ->
            val currentDevices = devices.value.firstOrNull() ?: return@edit
            val updatedDevices = currentDevices.map { device ->
                if (device.deviceId == deviceId) {
                    device.copy(
                        online = online,
                        lastSeen = lastSeen,
                        connectionState = when {
                            online -> FamilyDevice.ConnectionState.ONLINE
                            else -> FamilyDevice.ConnectionState.OFFLINE
                        }
                    )
                } else {
                    device
                }
            }
            val json = gson.toJson(updatedDevices)
            preferences[DEVICES_KEY] = json
        }
    }
    
    /**
     * Update device status from heartbeat
     */
    suspend fun updateDeviceFromStatus(deviceId: String, status: com.familycontroller.app.data.model.DeviceStatus) {
        context.dataStore.edit { preferences ->
            val currentDevices = devices.value.firstOrNull() ?: return@edit
            val updatedDevices = currentDevices.map { device ->
                if (device.deviceId == deviceId) {
                    device.copy(
                        batteryLevel = status.battery,
                        isCharging = status.charging,
                        wifiConnected = status.wifiConnected,
                        wifiSignalStrength = status.wifiSignalStrength,
                        screenOn = status.screenOn,
                        mediaVolume = status.mediaVolume,
                        totalStorage = status.totalStorage ?: device.totalStorage,
                        usedStorage = status.usedStorage ?: device.usedStorage,
                        deviceModel = status.deviceModel ?: device.deviceModel,
                        online = true,
                        lastSeen = status.timestamp,
                        connectionState = FamilyDevice.ConnectionState.ONLINE
                    )
                } else {
                    device
                }
            }
            val json = gson.toJson(updatedDevices)
            preferences[DEVICES_KEY] = json
        }
    }
    
    /**
     * Check if a device exists
     */
    suspend fun deviceExists(deviceId: String): Boolean {
        return devices.value.firstOrNull()?.any { it.deviceId == deviceId } == true
    }
    
    /**
     * Get device count
     */
    suspend fun getDeviceCount(): Int {
        return devices.value.firstOrNull()?.size ?: 0
    }
}
