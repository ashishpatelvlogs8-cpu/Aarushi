package com.example.update

import android.content.Context
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.example.R
import com.example.data.preferences.AppLanguage
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

sealed interface PlayUpdateProbeResult {
    data class UpdateAvailable(
        val availableVersionCode: Int,
        val updatePriority: Int,
        val stalenessDays: Int,
        val isFlexibleAllowed: Boolean,
        val isImmediateAllowed: Boolean,
        val appUpdateInfo: AppUpdateInfo,
    ) : PlayUpdateProbeResult

    data object UpdateDownloadedReadyToInstall : PlayUpdateProbeResult

    data class UpdateInProgress(
        val appUpdateInfo: AppUpdateInfo,
        val preferredType: Int,
    ) : PlayUpdateProbeResult

    data object UpToDate : PlayUpdateProbeResult

    data class Unavailable(val reason: String) : PlayUpdateProbeResult
}

object PlayInAppUpdateChecker {
    private const val PLAY_PROBE_TIMEOUT_MS = 4_000L

    suspend fun probePlayStore(context: Context): PlayUpdateProbeResult {
        return withTimeoutOrNull(PLAY_PROBE_TIMEOUT_MS) {
            suspendCancellableCoroutine { continuation ->
                runCatching {
                    val manager = AppUpdateManagerFactory.create(context.applicationContext)
                    manager.appUpdateInfo
                        .addOnSuccessListener { info ->
                            if (!continuation.isActive) return@addOnSuccessListener
                            val result = when {
                                info.installStatus() == InstallStatus.DOWNLOADED -> {
                                    PlayUpdateProbeResult.UpdateDownloadedReadyToInstall
                                }

                                info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> {
                                    val preferred = if (info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)) {
                                        AppUpdateType.IMMEDIATE
                                    } else {
                                        AppUpdateType.FLEXIBLE
                                    }
                                    PlayUpdateProbeResult.UpdateInProgress(
                                        appUpdateInfo = info,
                                        preferredType = preferred,
                                    )
                                }

                                info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE -> {
                                    PlayUpdateProbeResult.UpdateAvailable(
                                        availableVersionCode = info.availableVersionCode(),
                                        updatePriority = info.updatePriority(),
                                        stalenessDays = info.clientVersionStalenessDays() ?: 0,
                                        isFlexibleAllowed = info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE),
                                        isImmediateAllowed = info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE),
                                        appUpdateInfo = info,
                                    )
                                }

                                else -> PlayUpdateProbeResult.UpToDate
                            }
                            continuation.resume(result)
                        }
                        .addOnFailureListener { error ->
                            if (!continuation.isActive) return@addOnFailureListener
                            continuation.resume(
                                PlayUpdateProbeResult.Unavailable(
                                    error.localizedMessage ?: "Google Play update check unavailable",
                                ),
                            )
                        }
                }.onFailure { error ->
                    if (continuation.isActive) {
                        continuation.resume(
                            PlayUpdateProbeResult.Unavailable(
                                error.localizedMessage ?: "Google Play services unavailable",
                            ),
                        )
                    }
                }
            }
        } ?: PlayUpdateProbeResult.Unavailable("Google Play check timed out")
    }

    fun toReleaseItem(
        context: Context,
        available: PlayUpdateProbeResult.UpdateAvailable,
        language: AppLanguage,
    ): UpdateReleaseItem {
        val isSecurity = available.updatePriority >= 4
        val title = context.getString(R.string.update_play_available_title)
        val desc = if (isSecurity) {
            UpdateEvaluationPolicy.defaultNotificationMessage(
                UpdateNotificationType.SECURITY_ANNOUNCEMENT,
                language,
            )
        } else {
            UpdateEvaluationPolicy.defaultNotificationMessage(
                UpdateNotificationType.APP_UPDATE,
                language,
            )
        }
        return UpdateReleaseItem(
            releaseId = "play_store_v${available.availableVersionCode}",
            type = if (isSecurity) {
                UpdateNotificationType.SECURITY_ANNOUNCEMENT
            } else {
                UpdateNotificationType.APP_UPDATE
            },
            title = title,
            description = desc,
            versionCode = available.availableVersionCode,
            versionName = "Build ${available.availableVersionCode}",
            downloadUrl = UpdateEvaluationPolicy.defaultPlayStoreUrl(context.packageName),
            isImportantSecurity = isSecurity,
            publishedBy = UpdateReleaseItem.DEFAULT_DEVELOPER_NAME,
            publishedAtMs = System.currentTimeMillis(),
            source = UpdateSource.REMOTE_FEED,
        )
    }

    fun launchUpdateFlow(
        manager: AppUpdateManager,
        info: AppUpdateInfo,
        launcher: ActivityResultLauncher<IntentSenderRequest>,
        preferredType: Int,
    ): Boolean {
        val chosenType = when {
            preferredType == AppUpdateType.IMMEDIATE && info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) ->
                AppUpdateType.IMMEDIATE
            preferredType == AppUpdateType.FLEXIBLE && info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) ->
                AppUpdateType.FLEXIBLE
            info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> AppUpdateType.FLEXIBLE
            info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
            else -> return false
        }
        return runCatching {
            manager.startUpdateFlowForResult(
                info,
                launcher,
                AppUpdateOptions.newBuilder(chosenType).build(),
            )
        }.getOrDefault(false)
    }
}
