package com.familyreceiver.app.server

import android.util.Log
import io.ktor.http.*
import io.ktor.serialization.gson.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.Instant

/**
 * Main HTTP and WebSocket server for the Family Receiver app.
 * Listens on port 54873 for local network communication.
 */
class ReceiverServer(
    private val commandHandler: CommandHandler,
    private val statusProvider: DeviceStatusProvider
) {
    companion object {
        private const val TAG = "ReceiverServer"
        const val DEFAULT_PORT = 54873
    }

    private var server: ApplicationEngine? = null
    private val _connectedControllers = MutableStateFlow(0)
    val connectedControllers: StateFlow<Int> = _connectedControllers

    /**
     * Start the embedded Ktor server
     */
    fun start(port: Int = DEFAULT_PORT) {
        try {
            server = embeddedServer(Netty, port = port) {
                install(ContentNegotiation) {
                    gson()
                }

                install(WebSockets) {
                    pingPeriod = 10000L
                    timeout = 60000L
                    maxFrameSize = Long.MAX_VALUE
                }

                routing {
                    // Health check endpoint
                    get("/health") {
                        call.respondText("OK")
                    }

                    // Device info endpoint (before pairing)
                    get("/api/info") {
                        val status = statusProvider.getCurrentStatus()
                        call.respond(mapOf(
                            "deviceId" to status.deviceId,
                            "deviceName" to "Family Receiver",
                            "deviceModel" to status.deviceModel,
                            "port" to DEFAULT_PORT
                        ))
                    }

                    // Pairing endpoint
                    post("/api/pair") {
                        handlePairingRequest(call)
                    }

                    // HTTP command endpoint
                    post("/api/command") {
                        handleCommand(call)
                    }

                    // WebSocket endpoint for live status updates
                    webSocket("/status") {
                        handleWebSocketConnection()
                    }
                }
            }.start(wait = false)

            Log.i(TAG, "Server started on port $port")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start server", e)
            throw e
        }
    }

    /**
     * Stop the server
     */
    fun stop() {
        try {
            server?.stop(1000, 5000)
            Log.i(TAG, "Server stopped")
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping server", e)
        }
    }

    /**
     * Handle incoming HTTP commands
     */
    private suspend fun handleCommand(call: ApplicationCall) {
        try {
            val request = call.receive<CommandRequest>()
            Log.d(TAG, "Received command: ${request.command}")

            val response = commandHandler.handleCommand(request)

            call.respond(HttpStatusCode.OK, response)
        } catch (e: Exception) {
            Log.e(TAG, "Error handling command", e)
            call.respond(HttpStatusCode.BadRequest, CommandResponse(
                requestId = "unknown",
                success = false,
                command = "UNKNOWN",
                errorCode = "INVALID_REQUEST",
                message = e.message ?: "Invalid request"
            ))
        }
    }

    /**
     * Handle pairing requests
     */
    private suspend fun handlePairingRequest(call: ApplicationCall) {
        // This would be implemented with the PairingManager
        // For now, return a simple response
        call.respond(HttpStatusCode.OK, mapOf(
            "success" to true,
            "message" to "Pairing endpoint ready"
        ))
    }

    /**
     * Handle WebSocket connections for live status streaming
     */
    private suspend fun handleWebSocketConnection() {
        _connectedControllers.value++
        Log.d(TAG, "WebSocket connected. Total controllers: ${_connectedControllers.value}")

        try {
            // Send initial status
            val initialStatus = statusProvider.getCurrentStatus()
            sendSerialized(StatusUpdate(
                type = "STATUS_UPDATE",
                timestamp = Instant.now().epochSecond,
                status = initialStatus
            ))

            // Listen for incoming messages (ping/pong or requests)
            for (frame in incoming) {
                frame as? Frame.Text ?: continue
                val text = frame.readText()
                Log.d(TAG, "WebSocket received: $text")
                
                // Could handle specific WebSocket commands here if needed
            }
        } catch (e: Exception) {
            Log.e(TAG, "WebSocket error", e)
        } finally {
            _connectedControllers.value--
            Log.d(TAG, "WebSocket disconnected. Total controllers: ${_connectedControllers.value}")
        }
    }

    /**
     * Broadcast status update to all connected WebSocket clients
     */
    suspend fun broadcastStatus(status: DeviceStatus) {
        // This would need access to active sessions - simplified for now
        Log.d(TAG, "Broadcasting status update")
    }
}

/**
 * Provides current device status information
 */
interface DeviceStatusProvider {
    fun getCurrentStatus(): DeviceStatus
}

/**
 * Handles incoming commands from controllers
 */
interface CommandHandler {
    suspend fun handleCommand(request: CommandRequest): CommandResponse
}

// Data models for communication

data class CommandRequest(
    val requestId: String,
    val command: String,
    val timestamp: Long,
    val payload: Map<String, Any>? = null,
    val authToken: String? = null
)

data class CommandResponse(
    val requestId: String,
    val success: Boolean,
    val command: String,
    val message: String? = null,
    val errorCode: String? = null,
    val data: Map<String, Any>? = null
)

data class DeviceStatus(
    val deviceId: String,
    val timestamp: Long,
    val batteryLevel: Int,
    val isCharging: Boolean,
    val wifiConnected: Boolean,
    val wifiName: String?,
    val ipAddress: String?,
    val screenOn: Boolean,
    val mediaVolume: Int,
    val ringVolume: Int,
    val notificationVolume: Int,
    val alarmVolume: Int,
    val isMuted: Boolean,
    val storageUsedBytes: Long,
    val storageTotalBytes: Long,
    val deviceModel: String,
    val androidVersion: String,
    val appVersion: String
)

data class StatusUpdate(
    val type: String,
    val timestamp: Long,
    val status: DeviceStatus? = null,
    val heartbeat: HeartbeatData? = null
)

data class HeartbeatData(
    val deviceId: String,
    val timestamp: Long,
    val battery: Int,
    val charging: Boolean,
    val wifiConnected: Boolean,
    val screenOn: Boolean,
    val mediaVolume: Int
)
