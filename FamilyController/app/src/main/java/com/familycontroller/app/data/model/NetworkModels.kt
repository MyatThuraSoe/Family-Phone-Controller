package com.familycontroller.app.data.model

import com.google.gson.annotations.SerializedName

/**
 * Device status received from the receiver via WebSocket
 */
data class DeviceStatus(
    @SerializedName("deviceId") val deviceId: String,
    @SerializedName("timestamp") val timestamp: Long,
    @SerializedName("battery") val battery: Int,
    @SerializedName("charging") val charging: Boolean,
    @SerializedName("wifiConnected") val wifiConnected: Boolean,
    @SerializedName("screenOn") val screenOn: Boolean,
    @SerializedName("mediaVolume") val mediaVolume: Int,
    @SerializedName("wifiSignalStrength") val wifiSignalStrength: String? = null,
    @SerializedName("totalStorage") val totalStorage: Long? = null,
    @SerializedName("usedStorage") val usedStorage: Long? = null,
    @SerializedName("deviceModel") val deviceModel: String? = null
)

/**
 * Command request sent to the receiver
 */
data class CommandRequest(
    @SerializedName("requestId") val requestId: String,
    @SerializedName("command") val command: String,
    @SerializedName("timestamp") val timestamp: Long,
    @SerializedName("payload") val payload: Map<String, Any>? = null,
    @SerializedName("authToken") val authToken: String
)

/**
 * Command response from the receiver
 */
data class CommandResponse(
    @SerializedName("requestId") val requestId: String,
    @SerializedName("success") val success: Boolean,
    @SerializedName("command") val command: String,
    @SerializedName("message") val message: String?,
    @SerializedName("errorCode") val errorCode: String? = null,
    @SerializedName("data") val data: Map<String, Any>? = null
)

/**
 * Pairing request
 */
data class PairingRequest(
    @SerializedName("pairingCode") val pairingCode: String,
    @SerializedName("controllerName") val controllerName: String,
    @SerializedName("timestamp") val timestamp: Long
)

/**
 * Pairing response
 */
data class PairingResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("deviceId") val deviceId: String? = null,
    @SerializedName("authToken") val authToken: String? = null,
    @SerializedName("message") val message: String? = null
)

/**
 * Available commands that can be sent to the receiver
 */
object Commands {
    const val GET_STATUS = "GET_STATUS"
    const val SET_MEDIA_VOLUME = "SET_MEDIA_VOLUME"
    const val MUTE_MEDIA = "MUTE_MEDIA"
    const val UNMUTE_MEDIA = "UNMUTE_MEDIA"
    const val PAUSE_MEDIA = "PAUSE_MEDIA"
    const val LOCK_SCREEN = "LOCK_SCREEN"
    const val SLEEP_MODE = "SLEEP_MODE"
    const val FIND_PHONE = "FIND_PHONE"
    const val SEND_MESSAGE = "SEND_MESSAGE"
    const val SET_BRIGHTNESS = "SET_BRIGHTNESS"
}

/**
 * Error codes returned by the receiver
 */
object ErrorCodes {
    const val PERMISSION_REQUIRED = "PERMISSION_REQUIRED"
    const val AUTH_FAILED = "AUTH_FAILED"
    const val UNKNOWN_DEVICE = "UNKNOWN_DEVICE"
    const val INVALID_REQUEST = "INVALID_REQUEST"
    const val COMMAND_NOT_SUPPORTED = "COMMAND_NOT_SUPPORTED"
    const val DEVICE_UNAVAILABLE = "DEVICE_UNAVAILABLE"
    const val RATE_LIMIT_EXCEEDED = "RATE_LIMIT_EXCEEDED"
}
