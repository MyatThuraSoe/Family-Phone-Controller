package com.familyreceiver.app.scheduler

import android.content.Context
import android.media.AudioManager
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.familyreceiver.app.device.DeviceCommandHandler

/**
 * Worker that executes sleep mode operations at scheduled times
 */
class SleepModeWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        private const val TAG = "SleepModeWorker"
    }

    override suspend fun doWork(): Result {
        return try {
            Log.i(TAG, "Executing scheduled sleep mode")

            val targetVolumePercent = inputData.getInt("target_volume_percent", 10)
            val lockScreen = inputData.getBoolean("lock_screen", true)
            
            val audioManager = applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val targetVolume = (maxVolume * targetVolumePercent / 100).coerceIn(0, maxVolume)
            
            // Step 1: Set media volume to target level
            audioManager.setStreamVolume(
                AudioManager.STREAM_MUSIC,
                targetVolume,
                0
            )
            Log.d(TAG, "Volume set to $targetVolume ($targetVolumePercent%)")
            
            // Step 2: Lock screen if authorized
            if (lockScreen) {
                Log.d(TAG, "Attempting to lock screen")
                val deviceCommandHandler = DeviceCommandHandler(applicationContext)
                try {
                    deviceCommandHandler.executeLockScreen()
                    Log.i(TAG, "Screen locked successfully")
                } catch (e: SecurityException) {
                    Log.w(TAG, "Screen lock not authorized - Device Admin permission required")
                } catch (e: Exception) {
                    Log.w(TAG, "Screen lock failed: ${e.message}")
                }
            }
            
            Log.i(TAG, "Sleep mode executed successfully: volume=$targetVolumePercent%, lock=$lockScreen")
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Error executing sleep mode", e)
            Result.retry()
        }
    }
}
