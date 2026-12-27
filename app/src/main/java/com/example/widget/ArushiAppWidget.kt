package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.R
import com.example.data.preferences.AppLanguage
import java.util.Locale

class ArushiAppWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ArushiAppWidget()
}

class ArushiAppWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetHardwareController.readSnapshot(context)
        val locale = Locale.forLanguageTag(snapshot.appLanguage.recognitionTag)
        val config = Configuration(context.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        val localizedContext = context.createConfigurationContext(config)
        provideContent {
            GlanceTheme {
                ArushiWidgetContent(
                    resContext = localizedContext,
                    snapshot = snapshot,
                )
            }
        }
    }

    override fun onCompositionError(
        context: Context,
        glanceId: GlanceId,
        appWidgetId: Int,
        throwable: Throwable,
    ) {
        val fallback = RemoteViews(context.packageName, android.R.layout.simple_list_item_1).apply {
            setTextViewText(android.R.id.text1, context.getString(R.string.widget_error_fallback))
        }
        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, fallback)
    }
}

@Composable
private fun ArushiWidgetContent(
    resContext: Context,
    snapshot: WidgetControlSnapshot,
) {
    val size = LocalSize.current
    val tier = WidgetOfflineLogic.resolveWidgetTier(
        widthDp = size.width.value,
        heightDp = size.height.value,
    )
    val palette = resolveWidgetPalette(
        reactorTheme = snapshot.reactorTheme,
        darkHud = snapshot.darkHud,
    )
    val isHindi = snapshot.appLanguage == AppLanguage.HINDI

    val voiceIntent = WidgetIntentContract.buildMainActivityIntent(
        context = resContext,
        action = WidgetIntentContract.ACTION_VOICE_ACTIVATE,
        uriSuffix = "voice",
    )
    val wakeToggleIntent = WidgetIntentContract.buildMainActivityIntent(
        context = resContext,
        action = WidgetIntentContract.ACTION_WAKE_TOGGLE,
        uriSuffix = "wake",
    )
    val wifiIntent = WidgetIntentContract.buildWifiPanelIntent()
    val bluetoothIntent = WidgetIntentContract.buildBluetoothSettingsIntent()

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(palette.background)
            .cornerRadius(R.dimen.widget_corner_radius)
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        WidgetHeaderBar(
            resContext = resContext,
            snapshot = snapshot,
            palette = palette,
            compact = tier == WidgetSizeTier.COMPACT,
        )

        Spacer(modifier = GlanceModifier.height(8.dp))

        when (tier) {
            WidgetSizeTier.COMPACT -> {
                CompactVoiceAndOfflineDock(
                    resContext = resContext,
                    snapshot = snapshot,
                    palette = palette,
                    voiceAction = actionStartActivity(voiceIntent),
                    wifiAction = actionStartActivity(wifiIntent),
                )
            }

            WidgetSizeTier.STANDARD -> {
                VoiceActivateHeroCard(
                    resContext = resContext,
                    snapshot = snapshot,
                    palette = palette,
                    voiceAction = actionStartActivity(voiceIntent),
                )
                Spacer(modifier = GlanceModifier.height(8.dp))
                OfflinePrimaryTogglesRow(
                    resContext = resContext,
                    snapshot = snapshot,
                    palette = palette,
                    isHindi = isHindi,
                    wifiAction = actionStartActivity(wifiIntent),
                )
            }

            WidgetSizeTier.EXPANDED -> {
                VoiceActivateHeroCard(
                    resContext = resContext,
                    snapshot = snapshot,
                    palette = palette,
                    voiceAction = actionStartActivity(voiceIntent),
                )
                Spacer(modifier = GlanceModifier.height(8.dp))
                OfflinePrimaryTogglesRow(
                    resContext = resContext,
                    snapshot = snapshot,
                    palette = palette,
                    isHindi = isHindi,
                    wifiAction = actionStartActivity(wifiIntent),
                )
                Spacer(modifier = GlanceModifier.height(8.dp))
                ExpandedOfflineUtilityRow(
                    resContext = resContext,
                    snapshot = snapshot,
                    palette = palette,
                    isHindi = isHindi,
                    wakeToggleAction = if (snapshot.wakeWordRunning) {
                        actionRunCallback<StopWakeWordWidgetAction>()
                    } else {
                        actionStartActivity(wakeToggleIntent)
                    },
                    bluetoothAction = actionStartActivity(bluetoothIntent),
                )
            }
        }
    }
}

@Composable
private fun WidgetHeaderBar(
    resContext: Context,
    snapshot: WidgetControlSnapshot,
    palette: ArushiWidgetPalette,
    compact: Boolean,
) {
    val statusText = WidgetOfflineLogic.formatTelemetryPill(
        isOffline = snapshot.isOffline,
        networkLabel = snapshot.networkLabel,
        batteryPercent = snapshot.batteryPercent,
        language = snapshot.appLanguage,
    )

    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = GlanceModifier
                .size(28.dp)
                .background(palette.tileActiveBg)
                .cornerRadius(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_core),
                contentDescription = resContext.getString(R.string.widget_core_desc),
                colorFilter = ColorFilter.tint(ColorProvider(palette.primary)),
                modifier = GlanceModifier.size(18.dp),
            )
        }

        Spacer(modifier = GlanceModifier.width(8.dp))

        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = resContext.getString(R.string.widget_title_upper),
                style = TextStyle(
                    color = ColorProvider(palette.textPrimary),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            if (!compact) {
                Text(
                    text = statusText,
                    style = TextStyle(
                        color = ColorProvider(
                            if (snapshot.isOffline) palette.offlineText else palette.textSecondary
                        ),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }
        }

        if (snapshot.isBiometricLocked) {
            StatusPillBadge(
                label = resContext.getString(R.string.widget_badge_locked),
                bgColor = palette.alertBg,
                textColor = palette.alertText,
                iconRes = R.drawable.ic_widget_lock,
            )
        } else if (snapshot.wakeWordRunning) {
            StatusPillBadge(
                label = resContext.getString(R.string.widget_badge_wake_on),
                bgColor = palette.onlineBg,
                textColor = palette.onlineText,
                iconRes = null,
            )
        } else if (snapshot.isOffline) {
            StatusPillBadge(
                label = resContext.getString(R.string.widget_badge_offline),
                bgColor = palette.offlineBg,
                textColor = palette.offlineText,
                iconRes = null,
            )
        }
    }
}

@Composable
private fun StatusPillBadge(
    label: String,
    bgColor: Color,
    textColor: Color,
    @DrawableRes iconRes: Int?,
) {
    Row(
        modifier = GlanceModifier
            .background(bgColor)
            .cornerRadius(10.dp)
            .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconRes != null) {
            Image(
                provider = ImageProvider(iconRes),
                contentDescription = null,
                colorFilter = ColorFilter.tint(ColorProvider(textColor)),
                modifier = GlanceModifier.size(11.dp),
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
        }
        Text(
            text = label,
            style = TextStyle(
                color = ColorProvider(textColor),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun CompactVoiceAndOfflineDock(
    resContext: Context,
    snapshot: WidgetControlSnapshot,
    palette: ArushiWidgetPalette,
    voiceAction: Action,
    wifiAction: Action,
) {
    Column(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(48.dp)
                .background(palette.primary)
                .cornerRadius(R.dimen.widget_inner_corner_radius)
                .clickable(voiceAction)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_mic),
                contentDescription = resContext.getString(R.string.widget_tap_speak),
                colorFilter = ColorFilter.tint(ColorProvider(palette.onPrimary)),
                modifier = GlanceModifier.size(20.dp),
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
            Text(
                text = resContext.getString(R.string.widget_tap_speak),
                style = TextStyle(
                    color = ColorProvider(palette.onPrimary),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        Row(modifier = GlanceModifier.fillMaxWidth()) {
            CompactIconTile(
                iconRes = R.drawable.ic_widget_flashlight,
                label = resContext.getString(R.string.widget_cmd_torch),
                active = snapshot.isFlashlightOn,
                palette = palette,
                onClick = actionRunCallback<ToggleFlashlightWidgetAction>(),
                modifier = GlanceModifier.defaultWeight(),
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            CompactIconTile(
                iconRes = if (snapshot.isMediaMuted) R.drawable.ic_widget_volume_mute else R.drawable.ic_widget_volume_on,
                label = resContext.getString(
                    if (snapshot.isMediaMuted) R.string.widget_cmd_unmute else R.string.widget_cmd_mute
                ),
                active = snapshot.isMediaMuted,
                palette = palette,
                onClick = actionRunCallback<ToggleMuteWidgetAction>(),
                modifier = GlanceModifier.defaultWeight(),
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            CompactIconTile(
                iconRes = R.drawable.ic_widget_wifi,
                label = resContext.getString(R.string.widget_cmd_wifi),
                active = snapshot.wifiEnabled == true,
                palette = palette,
                onClick = wifiAction,
                modifier = GlanceModifier.defaultWeight(),
            )
        }
    }
}

@Composable
private fun VoiceActivateHeroCard(
    resContext: Context,
    snapshot: WidgetControlSnapshot,
    palette: ArushiWidgetPalette,
    voiceAction: Action,
) {
    val subtitle = snapshot.lastFeedback ?: if (snapshot.isOffline) {
        resContext.getString(R.string.widget_subtitle_offline)
    } else {
        resContext.getString(R.string.widget_subtitle_wake, snapshot.wakeWordPhrase)
    }

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .height(58.dp)
            .background(palette.heroBg)
            .cornerRadius(R.dimen.widget_inner_corner_radius)
            .clickable(voiceAction)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = GlanceModifier
                .size(40.dp)
                .background(palette.primary)
                .cornerRadius(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_mic),
                contentDescription = resContext.getString(R.string.widget_tap_speak),
                colorFilter = ColorFilter.tint(ColorProvider(palette.onPrimary)),
                modifier = GlanceModifier.size(22.dp),
            )
        }

        Spacer(modifier = GlanceModifier.width(10.dp))

        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = resContext.getString(R.string.widget_tap_speak),
                style = TextStyle(
                    color = ColorProvider(palette.textPrimary),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Text(
                text = subtitle,
                style = TextStyle(
                    color = ColorProvider(palette.textSecondary),
                    fontSize = 11.sp,
                ),
                maxLines = 1,
            )
        }

        Box(
            modifier = GlanceModifier
                .background(palette.tileActiveBg)
                .cornerRadius(10.dp)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = resContext.getString(R.string.widget_cta_speak),
                style = TextStyle(
                    color = ColorProvider(palette.primary),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun OfflinePrimaryTogglesRow(
    resContext: Context,
    snapshot: WidgetControlSnapshot,
    palette: ArushiWidgetPalette,
    isHindi: Boolean,
    wifiAction: Action,
) {
    Row(modifier = GlanceModifier.fillMaxWidth()) {
        OfflineControlTile(
            iconRes = R.drawable.ic_widget_flashlight,
            label = resContext.getString(R.string.widget_cmd_torch),
            status = if (snapshot.isFlashlightOn) {
                resContext.getString(R.string.widget_state_on)
            } else {
                resContext.getString(R.string.widget_state_off)
            },
            active = snapshot.isFlashlightOn,
            palette = palette,
            onClick = actionRunCallback<ToggleFlashlightWidgetAction>(),
            modifier = GlanceModifier.defaultWeight(),
        )
        Spacer(modifier = GlanceModifier.width(6.dp))
        OfflineControlTile(
            iconRes = if (snapshot.isMediaMuted) R.drawable.ic_widget_volume_mute else R.drawable.ic_widget_volume_on,
            label = resContext.getString(
                if (snapshot.isMediaMuted) R.string.widget_cmd_unmute else R.string.widget_cmd_mute
            ),
            status = "${snapshot.mediaVolumePercent}%",
            active = snapshot.isMediaMuted,
            palette = palette,
            onClick = actionRunCallback<ToggleMuteWidgetAction>(),
            modifier = GlanceModifier.defaultWeight(),
        )
        Spacer(modifier = GlanceModifier.width(6.dp))
        OfflineControlTile(
            iconRes = R.drawable.ic_widget_volume_up,
            label = resContext.getString(R.string.widget_cmd_vol_up),
            status = if (isHindi) "+स्टैप" else "+Step",
            active = false,
            palette = palette,
            onClick = actionRunCallback<VolumeUpWidgetAction>(),
            modifier = GlanceModifier.defaultWeight(),
        )
        Spacer(modifier = GlanceModifier.width(6.dp))
        OfflineControlTile(
            iconRes = R.drawable.ic_widget_wifi,
            label = resContext.getString(R.string.widget_cmd_wifi),
            status = when (snapshot.wifiEnabled) {
                true -> resContext.getString(R.string.widget_state_on)
                false -> resContext.getString(R.string.widget_state_off)
                null -> resContext.getString(R.string.widget_state_panel)
            },
            active = snapshot.wifiEnabled == true,
            palette = palette,
            onClick = wifiAction,
            modifier = GlanceModifier.defaultWeight(),
        )
    }
}

@Composable
private fun ExpandedOfflineUtilityRow(
    resContext: Context,
    snapshot: WidgetControlSnapshot,
    palette: ArushiWidgetPalette,
    isHindi: Boolean,
    wakeToggleAction: Action,
    bluetoothAction: Action,
) {
    Row(modifier = GlanceModifier.fillMaxWidth()) {
        OfflineControlTile(
            iconRes = R.drawable.ic_widget_bluetooth,
            label = resContext.getString(R.string.widget_cmd_bluetooth),
            status = resContext.getString(R.string.widget_state_panel),
            active = false,
            palette = palette,
            onClick = bluetoothAction,
            modifier = GlanceModifier.defaultWeight(),
        )
        Spacer(modifier = GlanceModifier.width(6.dp))
        OfflineControlTile(
            iconRes = R.drawable.ic_widget_core,
            label = resContext.getString(R.string.widget_cmd_wake),
            status = if (snapshot.wakeWordRunning) {
                resContext.getString(R.string.widget_state_on)
            } else {
                resContext.getString(R.string.widget_state_off)
            },
            active = snapshot.wakeWordRunning,
            palette = palette,
            onClick = wakeToggleAction,
            modifier = GlanceModifier.defaultWeight(),
        )
        Spacer(modifier = GlanceModifier.width(6.dp))
        OfflineControlTile(
            iconRes = R.drawable.ic_widget_bolt,
            label = resContext.getString(R.string.widget_cmd_status),
            status = if (isHindi) "${snapshot.batteryPercent}% ⚡" else "${snapshot.batteryPercent}%",
            active = false,
            palette = palette,
            onClick = actionRunCallback<RefreshStatusWidgetAction>(),
            modifier = GlanceModifier.defaultWeight(),
        )
    }
}

@Composable
private fun OfflineControlTile(
    @DrawableRes iconRes: Int,
    label: String,
    status: String,
    active: Boolean,
    palette: ArushiWidgetPalette,
    onClick: Action,
    modifier: GlanceModifier = GlanceModifier,
) {
    val bgColor = if (active) palette.tileActiveBg else palette.tileBg
    val tintColor = if (active) palette.primary else palette.textPrimary
    val statusColor = if (active) palette.primary else palette.textSecondary

    Column(
        modifier = modifier
            .height(54.dp)
            .background(bgColor)
            .cornerRadius(14.dp)
            .clickable(onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            provider = ImageProvider(iconRes),
            contentDescription = label,
            colorFilter = ColorFilter.tint(ColorProvider(tintColor)),
            modifier = GlanceModifier.size(18.dp),
        )
        Spacer(modifier = GlanceModifier.height(2.dp))
        Text(
            text = label,
            style = TextStyle(
                color = ColorProvider(palette.textPrimary),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
        Text(
            text = status,
            style = TextStyle(
                color = ColorProvider(statusColor),
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun CompactIconTile(
    @DrawableRes iconRes: Int,
    label: String,
    active: Boolean,
    palette: ArushiWidgetPalette,
    onClick: Action,
    modifier: GlanceModifier = GlanceModifier,
) {
    val bgColor = if (active) palette.tileActiveBg else palette.tileBg
    val tintColor = if (active) palette.primary else palette.textPrimary
    Column(
        modifier = modifier
            .height(48.dp)
            .background(bgColor)
            .cornerRadius(12.dp)
            .clickable(onClick)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            provider = ImageProvider(iconRes),
            contentDescription = label,
            colorFilter = ColorFilter.tint(ColorProvider(tintColor)),
            modifier = GlanceModifier.size(18.dp),
        )
        Text(
            text = label,
            style = TextStyle(
                color = ColorProvider(tintColor),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
    }
}
