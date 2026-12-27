package com.example.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.preferences.VoicePreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class UpdateActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SNOOZE_UPDATE) return
        val releaseId = intent.getStringExtra(UpdateNotificationManager.EXTRA_RELEASE_ID).orEmpty()
        val versionCode = intent.getIntExtra(UpdateNotificationManager.EXTRA_VERSION_CODE, 0)
        val notificationId = intent.getIntExtra(
            UpdateNotificationManager.EXTRA_NOTIFICATION_ID,
            UpdateNotificationManager.NOTIFICATION_ID_UPDATE,
        )

        UpdateNotificationManager.cancelNotification(context, notificationId)
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefsRepo = VoicePreferencesRepository(appContext)
                if (versionCode > 0) {
                    prefsRepo.snoozeUpdateVersion(
                        versionCode = versionCode,
                        releaseId = releaseId,
                        untilMs = System.currentTimeMillis() + UpdateEvaluationPolicy.DEFAULT_SNOOZE_DURATION_MS,
                    )
                } else if (releaseId.isNotBlank()) {
                    prefsRepo.dismissUpdateBanner(releaseId)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_SNOOZE_UPDATE = "com.example.update.ACTION_SNOOZE_UPDATE"
    }
}
