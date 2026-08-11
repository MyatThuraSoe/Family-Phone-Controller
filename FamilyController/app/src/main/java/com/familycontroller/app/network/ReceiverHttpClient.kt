package com.familycontroller.app.network

import com.familycontroller.app.data.model.CommandResponse
import com.familycontroller.app.data.model.PairingResponse
import com.google.gson.GsonBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * HTTP client for communicating with receiver devices
 */
class ReceiverHttpClient {
    
    private val gson = GsonBuilder().create()
    
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
    
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    
    /**
     * Send a pairing request to the receiver
     */
    suspend fun sendPairingRequest(
        ipAddress: String,
        port: Int,
        pairingCode: String,
        controllerName: String
    ): Result<PairingResponse> = withContext(Dispatchers.IO) {
        try {
            val requestBody = gson.toJson(
                mapOf(
                    "pairingCode" to pairingCode,
                    "controllerName" to controllerName,
                    "timestamp" to System.currentTimeMillis()
                )
            ).toRequestBody(jsonMediaType)
            
            val request = Request.Builder()
                .url("http://$ipAddress:$port/api/pair")
                .post(requestBody)
                .build()
            
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val responseBody = response.body?.string()
                    if (responseBody != null) {
                        val pairingResponse = gson.fromJson(responseBody, PairingResponse::class.java)
                        Result.success(pairingResponse)
                    } else {
                        Result.failure(IOException("Empty response from server"))
                    }
                } else {
                    Result.failure(IOException("Pairing failed: ${response.code}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * Send a command to the receiver
     */
    suspend fun sendCommand(
        ipAddress: String,
        port: Int,
        command: String,
        payload: Map<String, Any>? = null,
        authToken: String
    ): Result<CommandResponse> = withContext(Dispatchers.IO) {
        try {
            val requestBodyMap = mutableMapOf(
                "requestId" to java.util.UUID.randomUUID().toString(),
                "command" to command,
                "timestamp" to System.currentTimeMillis(),
                "authToken" to authToken
            )
            
            payload?.let { requestBodyMap["payload"] = it }
            
            val requestBody = gson.toJson(requestBodyMap).toRequestBody(jsonMediaType)
            
            val request = Request.Builder()
                .url("http://$ipAddress:$port/api/command")
                .post(requestBody)
                .build()
            
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val responseBody = response.body?.string()
                    if (responseBody != null) {
                        val commandResponse = gson.fromJson(responseBody, CommandResponse::class.java)
                        Result.success(commandResponse)
                    } else {
                        Result.failure(IOException("Empty response from server"))
                    }
                } else {
                    Result.failure(IOException("Command failed: ${response.code}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * Get initial device info (before pairing)
     */
    suspend fun getDeviceInfo(
        ipAddress: String,
        port: Int
    ): Result<Map<String, Any>> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("http://$ipAddress:$port/api/info")
                .get()
                .build()
            
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val responseBody = response.body?.string()
                    if (responseBody != null) {
                        @Suppress("UNCHECKED_CAST")
                        val info = gson.fromJson(responseBody, Map::class.java) as? Map<String, Any>
                        Result.success(info ?: emptyMap())
                    } else {
                        Result.failure(IOException("Empty response from server"))
                    }
                } else {
                    Result.failure(IOException("Info request failed: ${response.code}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * Test connectivity to a receiver
     */
    suspend fun testConnection(ipAddress: String, port: Int): Boolean = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("http://$ipAddress:$port/api/health")
                .get()
                .build()
            
            client.newCall(request).execute().use { response ->
                response.isSuccessful
            }
        } catch (e: Exception) {
            false
        }
    }
}
