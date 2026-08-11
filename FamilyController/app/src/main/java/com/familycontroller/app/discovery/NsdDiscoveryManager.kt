package com.familycontroller.app.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DiscoveredDevice(
    val serviceName: String,
    val host: String?,
    val port: Int
)

class NsdDiscoveryManager(private val context: Context) {
    private val _discoveredDevices = MutableStateFlow<List<DiscoveredDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<DiscoveredDevice>> = _discoveredDevices.asStateFlow()

    private var nsdManager: NsdManager? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var isDiscovering = false

    private val resolveListener = object : NsdManager.ResolveListener {
        override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
            Log.e("NSD", "Resolve failed: $errorCode")
        }

        override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
            Log.i("NSD", "Service resolved: ${serviceInfo.serviceName} at ${serviceInfo.host?.hostAddress}:${serviceInfo.port}")
            
            val device = DiscoveredDevice(
                serviceName = serviceInfo.serviceName,
                host = serviceInfo.host?.hostAddress,
                port = serviceInfo.port
            )
            
            val currentList = _discoveredDevices.value.toMutableList()
            // Remove existing entry with same name if exists
            currentList.removeAll { it.serviceName == device.serviceName }
            currentList.add(device)
            _discoveredDevices.value = currentList
        }
    }

    fun startDiscovery() {
        if (isDiscovering) return
        
        nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager
        
        discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {
                Log.i("NSD", "Discovery started for $serviceType")
                isDiscovering = true
            }

            override fun onDiscoveryStopped(serviceType: String) {
                Log.i("NSD", "Discovery stopped")
                isDiscovering = false
            }

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                Log.i("NSD", "Service found: ${serviceInfo.serviceName}")
                if (serviceInfo.serviceType == "_familycontrol._tcp") {
                    nsdManager?.resolveService(serviceInfo, resolveListener)
                }
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                Log.i("NSD", "Service lost: ${serviceInfo.serviceName}")
                val currentList = _discoveredDevices.value.toMutableList()
                currentList.removeAll { it.serviceName == serviceInfo.serviceName }
                _discoveredDevices.value = currentList
            }

            override fun onDiscoveryStartFailed(serviceType: String, errorCode: Int) {
                Log.e("NSD", "Discovery start failed: $errorCode")
                isDiscovering = false
            }

            override fun onDiscoveryStopFailed(serviceType: String, errorCode: Int) {
                Log.e("NSD", "Discovery stop failed: $errorCode")
            }
        }

        try {
            nsdManager?.discoverServices("_familycontrol._tcp", NsdManager.PROTOCOL_DNS_SD, discoveryListener)
        } catch (e: Exception) {
            Log.e("NSD", "Error starting discovery", e)
        }
    }

    fun stopDiscovery() {
        if (!isDiscovering) return
        
        try {
            nsdManager?.stopServiceDiscovery(discoveryListener)
        } catch (e: Exception) {
            Log.e("NSD", "Error stopping discovery", e)
        }
        isDiscovering = false
    }

    fun clearDevices() {
        _discoveredDevices.value = emptyList()
    }
}
