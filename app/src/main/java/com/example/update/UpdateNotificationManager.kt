package com.example.update

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.preferences.AppLanguage

object UpdateNotificationManager {
    const val CHANNEL_APP_UPDATES = "arushi_app_updates"
    const val CHANNEL_NEW_FEATURES = "arushi_new_features"
    const val CHANNEL_SECURITY_ALERTS = "arushi_security_alerts"

    const val NOTIFICATION_ID_UPDATE = 4201
    const val NOTIFICATION_ID_FEATURE = 4202
    const val NOTIFICATION_ID_SECURITY = 4203

    const val EXTRA_RELEASE_ID = "extra_release_id"
    const val EXTRA_VERSION_CODE = "extra_version_code"
    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val updatesChannel = NotificationChannel(
            CHANNEL_APP_UPDATES,
            context.getString(R.string.notif_channel_updates_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notif_channel_updates_desc)
        }

        val featuresChannel = NotificationChannel(
            CHANNEL_NEW_FEATURES,
            context.getString(R.string.notif_channel_features_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notif_channel_features_desc)
        }

        val securityChannel = NotificationChannel(
            CHANNEL_SECURITY_ALERTS,
            context.getString(R.string.notif_channel_security_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notif_channel_security_desc)
            enableVibration(true)
        }

        manager.createNotificationChannels(listOf(updatesChannel, featuresChannel, securityChannel))
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun showNotification(
        context: Context,
        item: UpdateReleaseItem,
        language: AppLanguage,
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)

        val notificationId = when {
            item.isImportantSecurity || item.type == UpdateNotificationType.SECURITY_ANNOUNCEMENT ->
                NOTIFICATION_ID_SECURITY
            item.type == UpdateNotificationType.NEW_FEATURE ->
                NOTIFICATION_ID_FEATURE
            else ->
                NOTIFICATION_ID_UPDATE
        }

        val channelId = when {
            item.isImportantSecurity || item.type == UpdateNotificationType.SECURITY_ANNOUNCEMENT ->
                CHANNEL_SECURITY_ALERTS
            item.type == UpdateNotificationType.NEW_FEATURE ->
                CHANNEL_NEW_FEATURES
            else ->
                CHANNEL_APP_UPDATES
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_RELEASE_ID, item.releaseId)
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val defaultSummary = UpdateEvaluationPolicy.defaultNotificationMessage(item.type, language)
        val versionBadge = item.versionName.takeIf { it.isNotBlank() }?.let { "v$it · " }.orEmpty()
        val contentTitle = buildString {
            append(context.getString(R.string.app_name))
            append(" · ")
            append(item.title)
        }
        val expandedBody = buildString {
            append(defaultSummary)
            if (item.description.isNotBlank() && item.description != defaultSummary) {
                append("\n\n")
                append(versionBadge)
                append(item.description)
            }
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(contentTitle)
            .setContentText(defaultSummary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedBody))
            .setContentIntent(openAppPendingIntent)
            .setAutoCancel(true)
            .setPriority(
                if (item.isImportantSecurity || item.type != UpdateNotificationType.NEW_FEATURE) {
                    NotificationCompat.PRIORITY_HIGH
                } else {
                    NotificationCompat.PRIORITY_DEFAULT
                },
            )

        if (item.type == UpdateNotificationType.APP_UPDATE ||
            item.isImportantSecurity ||
            item.downloadUrl.isNotBlank()
        ) {
            val safeUrl = UpdateEvaluationPolicy.sanitizeUpdateUrlOrFallback(
                item.downloadUrl,
                context.packageName,
            )
            val updateIntent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val updatePendingIntent = PendingIntent.getActivity(
                context,
                notificationId + 100,
                updateIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(
                R.mipmap.ic_launcher,
                context.getString(R.string.update_action_now),
                updatePendingIntent,
            )

            val laterIntent = Intent(context, UpdateActionReceiver::class.java).apply {
                action = UpdateActionReceiver.ACTION_SNOOZE_UPDATE
                putExtra(EXTRA_RELEASE_ID, item.releaseId)
                putExtra(EXTRA_VERSION_CODE, item.versionCode)
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            }
            val laterPendingIntent = PendingIntent.getBroadcast(
                context,
                notificationId + 200,
                laterIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(
                0,
                context.getString(R.string.update_action_later),
                laterPendingIntent,
            )
        }

        return runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            true
        }.getOrDefault(false)
    }

    fun cancelNotification(context: Context, notificationId: Int) {
        runCatching { NotificationManagerCompat.from(context).cancel(notificationId) }
    }
}
