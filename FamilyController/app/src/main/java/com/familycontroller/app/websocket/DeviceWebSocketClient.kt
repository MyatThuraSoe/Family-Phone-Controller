package com.familycontroller.app.websocket

import android.util.Log
import com.familycontroller.app.data.model.DeviceStatus
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import okhttp3.*
import java.util.concurrent.TimeUnit

data class WebSocketMessage(
    val type: String,
    @SerializedName("status") val status: DeviceStatus? = null,
    @SerializedName("alert") val alert: AlertMessage? = null
) {
    data class AlertMessage(
        val type: String,
        val batteryLevel: Int? = null,
        val isCharging: Boolean? = null
    )
}

class DeviceWebSocketClient(
    private val authToken: String,
    private val deviceId: String
) {
    companion object {
        private const val TAG = "WebSocketClient"
        private const val HEARTBEAT_TIMEOUT_MS = 15_000L
    }

    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(5, TimeUnit.SECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private var isConnected = false
    private var lastHeartbeatTime = 0L

    private val _connectionState = kotlinx.coroutines.flow.MutableStateFlow(false)
    val connectionState: kotlinx.coroutines.flow.StateFlow<Boolean> = _connectionState.asStateFlow()

    private val _deviceStatus = kotlinx.coroutines.flow.MutableStateFlow<DeviceStatus?>(null)
    val deviceStatus: kotlinx.coroutines.flow.StateFlow<DeviceStatus?> = _deviceStatus.asStateFlow()

    private val gson = Gson()
    private var statusCallback: ((DeviceStatus) -> Unit)? = null
    private var alertCallback: ((WebSocketMessage.AlertMessage) -> Unit)? = null
    private var connectionCallback: ((Boolean) -> Unit)? = null

    fun connect(ipAddress: String, port: Int = 54873) {
        if (isConnected) {
            Log.w(TAG, "Already connected, ignoring connect request")
            return
        }

        val url = "ws://$ipAddress:$port/ws/status?deviceId=$deviceId&token=$authToken"
        
        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $authToken")
            .build()

        Log.d(TAG, "Connecting to WebSocket: $url")
        
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Log.i(TAG, "WebSocket connected")
                isConnected = true
                lastHeartbeatTime = System.currentTimeMillis()
                _connectionState.value = true
                connectionCallback?.invoke(true)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    Log.d(TAG, "Received message: $text")
                    val message = gson.fromJson(text, WebSocketMessage::class.java)
                    
                    when (message.type) {
                        "HEARTBEAT" -> {
                            lastHeartbeatTime = System.currentTimeMillis()
                            message.status?.let { status ->
                                _deviceStatus.value = status
                                statusCallback?.invoke(status)
                            }
                        }
                        "STATUS_UPDATE" -> {
                            message.status?.let { status ->
                                _deviceStatus.value = status
                                statusCallback?.invoke(status)
                            }
                        }
                        "ALERT" -> {
                            message.alert?.let { alert ->
                                alertCallback?.invoke(alert)
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing message", e)
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                Log.w(TAG, "WebSocket closing: $code / $reason")
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                Log.i(TAG, "WebSocket closed: $code / $reason")
                isConnected = false
                _connectionState.value = false
                connectionCallback?.invoke(false)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.e(TAG, "WebSocket error: ${t.message}", t)
                isConnected = false
                _connectionState.value = false
                connectionCallback?.invoke(false)
                
                // Attempt reconnection after delay
                reconnect(ipAddress, port)
            }
        })
    }

    fun disconnect() {
        Log.d(TAG, "Disconnecting WebSocket")
        webSocket?.close(1000, "Client disconnect")
        webSocket = null
        isConnected = false
        _connectionState.value = false
    }

    private fun reconnect(ipAddress: String, port: Int, delayMs: Long = 3000) {
        Log.d(TAG, "Scheduling reconnection in ${delayMs}ms")
        kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            kotlinx.coroutines.delay(delayMs)
            if (!isConnected) {
                connect(ipAddress, port)
            }
        }
    }

    fun setStatusCallback(callback: (DeviceStatus) -> Unit) {
        statusCallback = callback
    }

    fun setAlertCallback(callback: (WebSocketMessage.AlertMessage) -> Unit) {
        alertCallback = callback
    }

    fun setConnectionCallback(callback: (Boolean) -> Unit) {
        connectionCallback = callback
    }

    fun isConnectionHealthy(): Boolean {
        if (!isConnected) return false
        val timeSinceLastHeartbeat = System.currentTimeMillis() - lastHeartbeatTime
        return timeSinceLastHeartbeat < HEARTBEAT_TIMEOUT_MS
    }
}
