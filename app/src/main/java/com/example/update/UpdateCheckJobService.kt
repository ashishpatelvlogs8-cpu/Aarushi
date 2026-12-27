package com.example.update

import android.annotation.SuppressLint
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@SuppressLint("SpecifyJobSchedulerIdRange")
class UpdateCheckJobService : JobService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        activeJob?.cancel()
        activeJob = serviceScope.launch {
            var needsReschedule = false
            try {
                UpdateRepository(applicationContext).checkForUpdates()
            } catch (e: Exception) {
                Log.w(TAG, "Background update check failed", e)
                needsReschedule = true
            } finally {
                jobFinished(params, needsReschedule)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        activeJob?.cancel()
        return true
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    companion object {
        private const val TAG = "UpdateCheckJobService"
    }
}

object UpdateCheckScheduler {
    private const val UPDATE_CHECK_JOB_ID = 7102

    fun schedulePeriodicChecks(context: Context, intervalHours: Int = 12) {
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
        val clampedHours = intervalHours.coerceIn(1, 72)
        val intervalMs = clampedHours * 60L * 60L * 1000L

        val component = ComponentName(context, UpdateCheckJobService::class.java)
        val builder = JobInfo.Builder(UPDATE_CHECK_JOB_ID, component)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPersisted(true)
            .setPeriodic(intervalMs)

        runCatching {
            scheduler.schedule(builder.build())
        }
    }
}
