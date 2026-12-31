package com.example.voice

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.device.AndroidAppLauncher

class WakeWordKeepAliveReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val appContext = context.applicationContext
        val config = WakeWordKeepAliveStore.loadConfig(appContext)
        if (!config.enabled) return

        val hasMic = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) return

        when (action) {
            ACTION_KEEPALIVE_REVIVE -> {
                if (WakeWordServiceCoordinator.serviceState.value.isServiceRunning) return
                val canStartInBg = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                    AndroidAppLauncher.isIgnoringBatteryOptimizations(appContext)
                val started = if (canStartInBg) {
                    tryStartForegroundWakeService(appContext, config)
                } else {
                    false
                }
                if (!started) {
                    postTapToResumeNotification(appContext, config.wakePhrase)
                }
            }

            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    // Android 14+ restricts starting microphone FGS directly from BOOT_COMPLETED;
                    // show a one-tap notification to re-arm Arushi cleanly on Vivo / Funtouch OS.
                    postTapToResumeNotification(appContext, config.wakePhrase)
                } else {
                    val started = tryStartForegroundWakeService(appContext, config)
                    if (!started) {
                        postTapToResumeNotification(appContext, config.wakePhrase)
                    }
                }
            }
        }
    }

    private fun tryStartForegroundWakeService(
        context: Context,
        config: KeepAliveConfig,
    ): Boolean {
        val serviceIntent = Intent(context, WakeWordForegroundService::class.java).apply {
            action = WakeWordForegroundService.ACTION_START
            putExtra(WakeWordForegroundService.EXTRA_WAKE_PHRASE, config.wakePhrase)
            putExtra(WakeWordForegroundService.EXTRA_LANGUAGE_TAG, config.languageTag)
            putExtra(WakeWordForegroundService.EXTRA_OFFLINE_MODE, config.offlineMode.name)
        }
        return runCatching {
            ContextCompat.startForegroundService(context, serviceIntent)
            true
        }.getOrDefault(false)
    }

    private fun postTapToResumeNotification(
        context: Context,
        wakePhrase: String,
    ) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val channel = NotificationChannel(
                    RESUME_CHANNEL_ID,
                    context.getString(R.string.wake_resume_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = context.getString(R.string.wake_resume_channel_desc)
                }
                nm.createNotificationChannel(channel)
            }
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            4103,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, RESUME_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.wake_resume_notif_title))
            .setContentText(context.getString(R.string.wake_resume_notif_body, wakePhrase))
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        runCatching { nm.notify(RESUME_NOTIFICATION_ID, notification) }
    }

    companion object {
        const val ACTION_KEEPALIVE_REVIVE = "com.example.voice.action.KEEPALIVE_REVIVE"
        private const val RESUME_CHANNEL_ID = "arushi_background_resume_channel"
        private const val RESUME_NOTIFICATION_ID = 4103
    }
}
