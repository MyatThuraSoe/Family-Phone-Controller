package com.familyreceiver.app.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Network Service Discovery (NSD) for advertising the receiver on the local network
 */
class ReceiverDiscoveryService(private val context: Context) {

    companion object {
        private const val TAG = "ReceiverDiscovery"
        const val SERVICE_TYPE = "_familycontrol._tcp"
        const val DEFAULT_PORT = 54873
    }

    private val nsdManager: NsdManager by lazy {
        context.getSystemService(Context.NSD_SERVICE) as NsdManager
    }

    private var registrationListener: NsdManager.RegistrationListener? = null
    private var isRegistered = false
    private val _isAdvertising = MutableStateFlow(false)
    val isAdvertising: StateFlow<Boolean> = _isAdvertising

    /**
     * Start advertising this device on the local network
     */
    fun startAdvertising(deviceName: String, port: Int = DEFAULT_PORT) {
        if (isRegistered) {
            Log.w(TAG, "Already advertising, stopping first")
            stopAdvertising()
        }

        val serviceInfo = NsdServiceInfo().apply {
            serviceName = deviceName
            serviceType = SERVICE_TYPE
            port = port
        }

        registrationListener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {
                Log.i(TAG, "Service registered: ${serviceInfo.serviceName}")
                isRegistered = true
                _isAdvertising.value = true
            }

            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                Log.e(TAG, "Registration failed: error code $errorCode")
                isRegistered = false
                _isAdvertising.value = false
            }

            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {
                Log.i(TAG, "Service unregistered: ${serviceInfo.serviceName}")
                isRegistered = false
                _isAdvertising.value = false
            }

            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                Log.e(TAG, "Unregistration failed: error code $errorCode")
            }
        }

        try {
            nsdManager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, registrationListener)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register service", e)
            _isAdvertising.value = false
        }
    }

    /**
     * Stop advertising this device
     */
    fun stopAdvertising() {
        if (!isRegistered) return

        try {
            registrationListener?.let { listener ->
                nsdManager.unregisterService(listener)
            }
            Log.d(TAG, "Service unregistered")
        } catch (e: Exception) {
            Log.e(TAG, "Error unregistering service", e)
        } finally {
            isRegistered = false
            registrationListener = null
            _isAdvertising.value = false
        }
    }

    /**
     * Get the current advertising state
     */
    fun isCurrentlyAdvertising(): Boolean {
        return isRegistered && _isAdvertising.value
    }
}
