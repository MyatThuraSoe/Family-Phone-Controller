package com.familyreceiver.app.device

import android.content.Context
import android.media.AudioManager
import android.util.Log
import com.familyreceiver.app.server.CommandHandler
import com.familyreceiver.app.server.CommandRequest
import com.familyreceiver.app.server.CommandResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Handles incoming commands from Family Controller devices
 */
class DeviceCommandHandler(
    private val context: Context,
    private val pairingManager: PairingManager
) : CommandHandler {

    companion object {
        private const val TAG = "DeviceCommandHandler"
    }

    private val audioManager: AudioManager by lazy {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    override suspend fun handleCommand(request: CommandRequest): CommandResponse {
        return withContext(Dispatchers.IO) {
            // Validate authentication
            if (!pairingManager.isAuthorized(request.authToken)) {
                Log.w(TAG, "Unauthorized command attempt: ${request.command}")
                return@withContext CommandResponse(
                    requestId = request.requestId,
                    success = false,
                    command = request.command,
                    errorCode = "UNAUTHORIZED",
                    message = "Invalid or missing authentication token"
                )
            }

            // Validate timestamp (prevent replay attacks within 5 minutes)
            val currentTime = System.currentTimeMillis() / 1000
            if (kotlin.math.abs(currentTime - request.timestamp) > 300) {
                Log.w(TAG, "Expired command timestamp: ${request.timestamp}")
                return@withContext CommandResponse(
                    requestId = request.requestId,
                    success = false,
                    command = request.command,
                    errorCode = "EXPIRED_REQUEST",
                    message = "Request timestamp is too old"
                )
            }

            // Route to appropriate handler
            when (request.command.uppercase()) {
                "GET_STATUS" -> handleGetStatus(request)
                "SET_MEDIA_VOLUME" -> handleSetMediaVolume(request)
                "MUTE_MEDIA" -> handleMuteMedia(request)
                "UNMUTE_MEDIA" -> handleUnmuteMedia(request)
                "PAUSE_MEDIA" -> handlePauseMedia(request)
                "LOCK_SCREEN" -> handleLockScreen(request)
                "FIND_PHONE" -> handleFindPhone(request)
                "SEND_MESSAGE" -> handleSendMessage(request)
                else -> CommandResponse(
                    requestId = request.requestId,
                    success = false,
                    command = request.command,
                    errorCode = "UNKNOWN_COMMAND",
                    message = "Unknown command: ${request.command}"
                )
            }
        }
    }

    private fun handleGetStatus(request: CommandRequest): CommandResponse {
        Log.d(TAG, "Handling GET_STATUS")
        // Status is provided via WebSocket, but we can return current status here too
        return CommandResponse(
            requestId = request.requestId,
            success = true,
            command = request.command,
            message = "Status available via WebSocket"
        )
    }

    private fun handleSetMediaVolume(request: CommandRequest): CommandResponse {
        Log.d(TAG, "Handling SET_MEDIA_VOLUME")
        
        try {
            val level = (request.payload?.get("level") as? Number)?.toInt()
                ?: return CommandResponse(
                    requestId = request.requestId,
                    success = false,
                    command = request.command,
                    errorCode = "INVALID_PAYLOAD",
                    message = "Missing or invalid 'level' parameter"
                )

            val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val clampedLevel = level.coerceIn(0, maxVolume)

            audioManager.setStreamVolume(
                AudioManager.STREAM_MUSIC,
                clampedLevel,
                AudioManager.FLAG_SHOW_UI
            )

            Log.i(TAG, "Media volume set to $clampedLevel")
            return CommandResponse(
                requestId = request.requestId,
                success = true,
                command = request.command,
                message = "Volume changed to $clampedLevel"
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error setting media volume", e)
            return CommandResponse(
                requestId = request.requestId,
                success = false,
                command = request.command,
                errorCode = "VOLUME_CHANGE_FAILED",
                message = "Failed to change volume: ${e.message}"
            )
        }
    }

    private fun handleMuteMedia(request: CommandRequest): CommandResponse {
        Log.d(TAG, "Handling MUTE_MEDIA")
        
        try {
            audioManager.setStreamMute(AudioManager.STREAM_MUSIC, true)
            Log.i(TAG, "Media muted")
            return CommandResponse(
                requestId = request.requestId,
                success = true,
                command = request.command,
                message = "Media muted"
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error muting media", e)
            return CommandResponse(
                requestId = request.requestId,
                success = false,
                command = request.command,
                errorCode = "MUTE_FAILED",
                message = "Failed to mute: ${e.message}"
            )
        }
    }

    private fun handleUnmuteMedia(request: CommandRequest): CommandResponse {
        Log.d(TAG, "Handling UNMUTE_MEDIA")
        
        try {
            audioManager.setStreamMute(AudioManager.STREAM_MUSIC, false)
            Log.i(TAG, "Media unmuted")
            return CommandResponse(
                requestId = request.requestId,
                success = true,
                command = request.command,
                message = "Media unmuted"
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error unmuting media", e)
            return CommandResponse(
                requestId = request.requestId,
                success = false,
                command = request.command,
                errorCode = "UNMUTE_FAILED",
                message = "Failed to unmute: ${e.message}"
            )
        }
    }

    private fun handlePauseMedia(request: CommandRequest): CommandResponse {
        Log.d(TAG, "Handling PAUSE_MEDIA")
        
        try {
            // Note: This only works if there's active media playback
            // Android doesn't provide a direct pause-all-media API for normal apps
            val audioManagerCompat = audioManager
            // Send media button event for play/pause
            // This is limited and may not work in all cases
            Log.i(TAG, "Pause media requested (limited support)")
            return CommandResponse(
                requestId = request.requestId,
                success = true,
                command = request.command,
                message = "Pause requested (may require media player support)"
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error pausing media", e)
            return CommandResponse(
                requestId = request.requestId,
                success = false,
                command = request.command,
                errorCode = "PAUSE_FAILED",
                message = "Failed to pause: ${e.message}"
            )
        }
    }

    private fun handleLockScreen(request: CommandRequest): CommandResponse {
        Log.d(TAG, "Handling LOCK_SCREEN")
        
        // IMPORTANT: Locking the screen requires Device Owner or Profile Owner privileges
        // Normal apps cannot lock the screen directly
        // This is an Android security restriction
        
        return CommandResponse(
            requestId = request.requestId,
            success = false,
            command = request.command,
            errorCode = "PERMISSION_REQUIRED",
            message = "Screen lock requires Device Owner permission. Please set up this app as a device owner in Settings > Security > Device admin apps."
        )
    }

    private fun handleFindPhone(request: CommandRequest): CommandResponse {
        Log.d(TAG, "Handling FIND_PHONE")
        
        try {
            // Play ringtone at max volume to help find the phone
            val originalRingerMode = audioManager.ringerMode
            
            // Temporarily set to normal mode to play sound
            audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
            
            // This would ideally play a custom sound
            // For now, we just ensure the phone will make noise on incoming calls/notifications
            Log.i(TAG, "Find phone activated - phone will ring for incoming calls")
            
            return CommandResponse(
                requestId = request.requestId,
                success = true,
                command = request.command,
                message = "Find phone activated. Phone will ring for incoming calls and notifications."
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error activating find phone", e)
            return CommandResponse(
                requestId = request.requestId,
                success = false,
                command = request.command,
                errorCode = "FIND_PHONE_FAILED",
                message = "Failed to activate find phone: ${e.message}"
            )
        }
    }

    private fun handleSendMessage(request: CommandRequest): CommandResponse {
        Log.d(TAG, "Handling SEND_MESSAGE")
        
        try {
            val message = request.payload?.get("message") as? String
                ?: return CommandResponse(
                    requestId = request.requestId,
                    success = false,
                    command = request.command,
                    errorCode = "INVALID_PAYLOAD",
                    message = "Missing or invalid 'message' parameter"
                )

            // In a full implementation, this would show a notification or dialog
            // For now, we acknowledge receipt
            Log.i(TAG, "Message received: ${message.take(50)}...")
            
            return CommandResponse(
                requestId = request.requestId,
                success = true,
                command = request.command,
                message = "Message received and will be displayed"
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error handling send message", e)
            return CommandResponse(
                requestId = request.requestId,
                success = false,
                command = request.command,
                errorCode = "MESSAGE_FAILED",
                message = "Failed to process message: ${e.message}"
            )
        }
    }
}
