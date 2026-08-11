package com.familyreceiver.app.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.util.Log

class NsdAdvertiser(
    private val context: Context,
    private val port: Int,
    private val deviceName: String
) {
    private var nsdManager: NsdManager? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var isAdvertising = false

    fun startAdvertising() {
        if (isAdvertising) return
        
        nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager
        
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = deviceName
            serviceType = "_familycontrol._tcp"
            port = this@NsdAdvertiser.port
        }

        registrationListener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {
                Log.i("NSD", "Service registered: ${serviceInfo.serviceName}")
                isAdvertising = true
            }

            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                Log.e("NSD", "Registration failed: $errorCode")
                isAdvertising = false
            }

            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {
                Log.i("NSD", "Service unregistered")
                isAdvertising = false
            }

            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                Log.e("NSD", "Unregistration failed: $errorCode")
            }
        }

        try {
            nsdManager?.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, registrationListener)
        } catch (e: Exception) {
            Log.e("NSD", "Error starting advertisement", e)
        }
    }

    fun stopAdvertising() {
        if (!isAdvertising) return
        try {
            nsdManager?.unregisterService(registrationListener)
        } catch (e: Exception) {
            Log.e("NSD", "Error stopping advertisement", e)
        }
        isAdvertising = false
    }
}
