package com.familyreceiver.app.server

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.familyreceiver.app.MainActivity
import com.familyreceiver.app.device.DeviceCommandHandler
import com.familyreceiver.app.device.DeviceStatusProviderImpl
import com.familyreceiver.app.pairing.PairingManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Foreground service that runs the receiver server in the background
 */
class ReceiverService : Service() {

    companion object {
        private const val TAG = "ReceiverService"
        private const val NOTIFICATION_ID = 54873
        private const val CHANNEL_ID = "family_receiver_service"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    private var receiverServer: ReceiverServer? = null
    private var discoveryService: discovery.ReceiverDiscoveryService? = null
    private var pairingManager: PairingManager? = null

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "Service created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.i(TAG, "Service started")
        
        // Start as foreground service with notification
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, createNotification())

        // Initialize components
        serviceScope.launch {
            try {
                initializeServer()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize server", e)
            }
        }

        return START_STICKY
    }

    private suspend fun initializeServer() {
        pairingManager = PairingManager(this@ReceiverService)
        
        val deviceId = pairingManager!!.getDeviceId()
        val deviceName = pairingManager!!.getDeviceName()
        
        Log.i(TAG, "Initializing server for device: $deviceName ($deviceId)")

        // Create status provider and command handler
        val statusProvider = DeviceStatusProviderImpl(this@ReceiverService, deviceId)
        val commandHandler = DeviceCommandHandler(this@ReceiverService, pairingManager!!)

        // Create and start server
        receiverServer = ReceiverServer(commandHandler, statusProvider)
        receiverServer!!.start(ReceiverServer.DEFAULT_PORT)

        // Start NSD advertising
        discoveryService = discovery.ReceiverDiscoveryService(this@ReceiverService)
        discoveryService!!.startAdvertising(deviceName, ReceiverServer.DEFAULT_PORT)

        Log.i(TAG, "Server and discovery service started successfully")
    }

    override fun onDestroy() {
        Log.i(TAG, "Service destroying")
        
        serviceScope.launch {
            try {
                receiverServer?.stop()
                discoveryService?.stopAdvertising()
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping services", e)
            }
        }

        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    /**
     * Create notification channel for Android O+
     */
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Family Receiver Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps Family Receiver running in background"
                setShowBadge(false)
            }

            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    /**
     * Create foreground service notification
     */
    private fun createNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Family Receiver Active")
            .setContentText("Listening for family devices on local network")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }
}
