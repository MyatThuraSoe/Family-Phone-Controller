package com.familycontroller.app.websocket

import com.familycontroller.app.data.model.DeviceStatus
import com.google.gson.GsonBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

/**
 * WebSocket client for receiving live status updates from the receiver
 */
class StatusWebSocketClient {
    
    private val gson = GsonBuilder().create()
    
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .pingInterval(15, TimeUnit.SECONDS) // Keep connection alive
        .build()
    
    private var webSocket: WebSocket? = null
    
    /**
     * Connect to the receiver's WebSocket and receive status updates as a Flow
     */
    fun connectToStatusStream(
        ipAddress: String,
        port: Int,
        authToken: String
    ): Flow<StatusUpdate> = callbackFlow {
        val url = "ws://$ipAddress:$port/ws/status?token=$authToken"
        
        val request = Request.Builder()
            .url(url)
            .build()
        
        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                // Connection established
            }
            
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val status = gson.fromJson(text, DeviceStatus::class.java)
                    trySend(StatusUpdate.Success(status))
                } catch (e: Exception) {
                    trySend(StatusUpdate.Error("Failed to parse status: ${e.message}"))
                }
            }
            
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                trySend(StatusUpdate.ConnectionClosed(code, reason))
            }
            
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                trySend(StatusUpdate.Error(t.message ?: "WebSocket failure"))
            }
        }
        
        webSocket = client.newWebSocket(request, listener)
        
        awaitClose {
            webSocket?.close(1000, "Client closing")
            webSocket = null
        }
    }
    
    /**
     * Disconnect from the WebSocket
     */
    fun disconnect() {
        webSocket?.close(1000, "Client requested disconnect")
        webSocket = null
    }
}

/**
 * Status update sealed class representing different WebSocket states
 */
sealed class StatusUpdate {
    data class Success(val status: DeviceStatus) : StatusUpdate()
    data class Error(val message: String) : StatusUpdate()
    data class ConnectionClosed(val code: Int, val reason: String) : StatusUpdate()
    object Connecting : StatusUpdate()
}
