package com.familyreceiver.app.scheduler

import android.content.Context
import android.util.Log
import androidx.work.*
import com.familyreceiver.app.device.DeviceCommandHandler
import java.util.concurrent.TimeUnit

/**
 * Manages scheduled sleep mode operations using WorkManager
 */
class SleepModeScheduler(private val context: Context) {
    companion object {
        private const val TAG = "SleepModeScheduler"
        private const val SLEEP_MODE_WORK_TAG = "sleep_mode_work"
    }

    private val workManager = WorkManager.getInstance(context)

    /**
     * Schedule a sleep mode operation for a specific time
     * @param hour Hour of day (0-23)
     * @param minute Minute of hour (0-59)
     * @param daysOfWeek Days to repeat (empty for one-time)
     */
    fun scheduleSleepMode(
        hour: Int,
        minute: Int,
        daysOfWeek: Set<Int> = emptySet(),
        volumeLevel: Int = 10,
        lockScreen: Boolean = true
    ) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
            .build()

        val data = Data.Builder()
            .putInt("volumeLevel", volumeLevel)
            .putBoolean("lockScreen", lockScreen)
            .build()

        val workRequest = if (daysOfWeek.isEmpty()) {
            // One-time execution
            OneTimeWorkRequestBuilder<SleepModeWorker>()
                .setInitialDelay(calculateDelay(hour, minute), TimeUnit.MILLISECONDS)
                .setInputData(data)
                .setConstraints(constraints)
                .addTag(SLEEP_MODE_WORK_TAG)
                .build()
        } else {
            // Repeating execution on specified days
            PeriodicWorkRequestBuilder<SleepModeWorker>(7, TimeUnit.DAYS)
                .setInitialDelay(calculateDelay(hour, minute), TimeUnit.MILLISECONDS)
                .setInputData(data)
                .setConstraints(constraints)
                .addTag(SLEEP_MODE_WORK_TAG)
                .build()
        }

        workManager.enqueueUniqueWork(
            "sleep_mode_${hour}_${minute}",
            ExistingWorkPolicy.REPLACE,
            workRequest
        )

        Log.i(TAG, "Scheduled sleep mode for $hour:$minute on days $daysOfWeek")
    }

    /**
     * Cancel all scheduled sleep mode operations
     */
    fun cancelAllSchedules() {
        workManager.cancelAllWorkByTag(SLEEP_MODE_WORK_TAG)
        Log.i(TAG, "Cancelled all sleep mode schedules")
    }

    /**
     * Calculate delay until next occurrence of the specified time
     */
    private fun calculateDelay(hour: Int, minute: Int): Long {
        val now = System.currentTimeMillis()
        val calendar = java.util.Calendar.getInstance().apply {
            timeInMillis = now
            set(java.util.Calendar.HOUR_OF_DAY, hour)
            set(java.util.Calendar.MINUTE, minute)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }

        var targetTime = calendar.timeInMillis
        if (targetTime <= now) {
            // Target time has passed today, schedule for tomorrow
            calendar.add(java.util.Calendar.DAY_OF_YEAR, 1)
            targetTime = calendar.timeInMillis
        }

        return targetTime - now
    }
}
