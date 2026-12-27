package com.example.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.example.R
import com.example.voice.WakeWordServiceCoordinator

class ToggleFlashlightWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        WidgetHardwareController.toggleFlashlightOffline(context)
        ArushiWidgetUpdater.updateImmediately(context)
    }
}

class ToggleMuteWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        WidgetHardwareController.toggleMuteOffline(context)
        ArushiWidgetUpdater.updateImmediately(context)
    }
}

class VolumeUpWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        WidgetHardwareController.stepVolumeUpOffline(context)
        ArushiWidgetUpdater.updateImmediately(context)
    }
}

class RefreshStatusWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        WidgetHardwareController.refreshStatusSnapshot(context)
        ArushiWidgetUpdater.updateImmediately(context)
    }
}

class StopWakeWordWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        WakeWordServiceCoordinator.stop(context)
        WidgetStateStore.setLastFeedback(
            context,
            context.getString(R.string.widget_feedback_wake_stopped),
        )
        ArushiWidgetUpdater.updateImmediately(context)
    }
}
