package com.familycontroller.app.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.net.InetAddress

/**
 * Network Service Discovery (NSD) for finding Family Receiver devices on the local network
 */
class DeviceDiscoveryService(private val context: Context) {
    
    companion object {
        private const val TAG = "DeviceDiscovery"
        const val SERVICE_TYPE = "_familycontrol._tcp"
        const val SERVICE_NAME = "Family Receiver"
    }
    
    private val nsdManager: NsdManager by lazy {
        context.getSystemService(Context.NSD_SERVICE) as NsdManager
    }
    
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var isDiscovering = false
    
    /**
     * Start discovering receiver devices on the local network
     * Returns a Flow of discovered device info
     */
    fun startDiscovery(): Flow<DiscoveredDevice> = callbackFlow {
        Log.d(TAG, "Starting NSD discovery")
        
        discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {
                Log.d(TAG, "Discovery started: $serviceType")
            }
            
            override fun onDiscoveryStopped(serviceType: String) {
                Log.d(TAG, "Discovery stopped: $serviceType")
            }
            
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                Log.d(TAG, "Service found: ${serviceInfo.serviceName}")
                
                if (serviceInfo.serviceType == SERVICE_TYPE) {
                    // Resolve the service to get IP address and port
                    resolveService(serviceInfo) { resolvedService ->
                        resolvedService?.let {
                            val device = DiscoveredDevice(
                                name = it.serviceName,
                                ipAddress = it.host?.hostAddress ?: "",
                                port = it.port
                            )
                            trySend(device)
                        }
                    }
                }
            }
            
            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                Log.d(TAG, "Service lost: ${serviceInfo.serviceName}")
                trySend(DiscoveredDevice(name = serviceInfo.serviceName, isLost = true))
            }
            
            override fun onDiscoveryFailed(serviceType: String, errorCode: Int) {
                Log.e(TAG, "Discovery failed: $serviceType, error code: $errorCode")
                trySend(DiscoveredDevice(name = "", error = "Discovery failed"))
            }
        }
        
        try {
            nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
            isDiscovering = true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start discovery", e)
            trySend(DiscoveredDevice(name = "", error = e.message ?: "Unknown error"))
        }
        
        awaitClose {
            stopDiscovery()
        }
    }
    
    /**
     * Stop service discovery
     */
    fun stopDiscovery() {
        if (isDiscovering) {
            try {
                nsdManager.stopServiceDiscovery(discoveryListener)
                Log.d(TAG, "Discovery stopped")
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping discovery", e)
            } finally {
                isDiscovering = false
                discoveryListener = null
            }
        }
    }
    
    /**
     * Resolve a discovered service to get its IP and port
     */
    private fun resolveService(
        serviceInfo: NsdServiceInfo,
        callback: (NsdServiceInfo?) -> Unit
    ) {
        var resolveListener: NsdManager.ResolveListener? = null
        
        resolveListener = object : NsdManager.ResolveListener {
            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                Log.e(TAG, "Resolve failed: $errorCode")
                callback(null)
            }
            
            override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                Log.d(TAG, "Service resolved: ${serviceInfo.serviceName} at ${serviceInfo.host?.hostAddress}:${serviceInfo.port}")
                callback(serviceInfo)
            }
        }
        
        try {
            nsdManager.resolveService(serviceInfo, resolveListener)
        } catch (e: Exception) {
            Log.e(TAG, "Error resolving service", e)
            callback(null)
        }
    }
}

/**
 * Represents a discovered device on the network
 */
data class DiscoveredDevice(
    val name: String,
    val ipAddress: String = "",
    val port: Int = 54873,
    val isLost: Boolean = false,
    val error: String? = null
) {
    val isValid: Boolean 
        get() = ipAddress.isNotEmpty() && port > 0 && !isLost && error == null
}
