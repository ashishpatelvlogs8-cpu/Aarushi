package com.example.update

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.data.local.ArushiDatabase
import com.example.data.local.UpdateAnnouncementDao
import com.example.data.local.UpdateAnnouncementEntity
import com.example.data.preferences.VoicePreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.net.HttpURLConnection
import java.net.URL

data class UpdateCheckSummary(
    val checkedAtMs: Long,
    val remoteSyncedCount: Int = 0,
    val remoteError: String? = null,
    val triggeredNotification: Boolean = false,
    val hasRemoteFeedConfigured: Boolean = false,
    val effectiveFeedUrl: String = "",
    val playProbeResult: PlayUpdateProbeResult = PlayUpdateProbeResult.UpToDate,
    val evaluation: UpdateEvaluationResult = UpdateEvaluationResult(),
)

class UpdateRepository(
    private val appContext: Context,
    private val dao: UpdateAnnouncementDao = ArushiDatabase.getInstance(appContext).updateAnnouncementDao(),
    private val prefsRepo: VoicePreferencesRepository = VoicePreferencesRepository(appContext),
) {
    val announcements: Flow<List<UpdateReleaseItem>> = dao.observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun getAnnouncementsOnce(): List<UpdateReleaseItem> =
        dao.getAllOnce().map { it.toDomain() }

    suspend fun publishAnnouncement(
        type: UpdateNotificationType,
        title: String,
        description: String,
        versionCode: Int,
        versionName: String,
        downloadUrl: String,
        isImportantSecurity: Boolean,
        publishedBy: String = UpdateReleaseItem.DEFAULT_DEVELOPER_NAME,
    ): Result<UpdateReleaseItem> = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim().take(UpdateEvaluationPolicy.MAX_TITLE_LENGTH)
        val cleanDescription = description.trim().take(UpdateEvaluationPolicy.MAX_DESCRIPTION_LENGTH)
        if (cleanTitle.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Title cannot be empty"))
        }

        val cleanUrl = downloadUrl.trim()
        if (cleanUrl.isNotEmpty() && !UpdateEvaluationPolicy.isValidSafeUpdateUrl(cleanUrl)) {
            return@withContext Result.failure(
                IllegalArgumentException("Download URL must start with https:// or market://"),
            )
        }

        val effectiveVersionCode = when (type) {
            UpdateNotificationType.APP_UPDATE -> versionCode.coerceAtLeast(BuildConfig.VERSION_CODE + 1)
            else -> versionCode.coerceAtLeast(0)
        }
        val effectiveVersionName = versionName.trim().ifBlank {
            if (type == UpdateNotificationType.APP_UPDATE) "${effectiveVersionCode}.0" else BuildConfig.VERSION_NAME
        }
        val finalUrl = if (cleanUrl.isNotEmpty()) {
            cleanUrl
        } else if (type == UpdateNotificationType.APP_UPDATE) {
            UpdateEvaluationPolicy.defaultStoreUrlForInstaller(appContext)
        } else {
            ""
        }

        val now = System.currentTimeMillis()
        val releaseId = "rel_${type.name.lowercase()}_v${effectiveVersionCode}_$now"
        val entity = UpdateAnnouncementEntity(
            releaseId = releaseId,
            type = type,
            title = cleanTitle,
            description = cleanDescription.ifBlank {
                UpdateEvaluationPolicy.defaultNotificationMessage(
                    type,
                    prefsRepo.preferences.first().appLanguage,
                )
            },
            versionCode = effectiveVersionCode,
            versionName = effectiveVersionName,
            downloadUrl = finalUrl,
            isImportantSecurity = isImportantSecurity || type == UpdateNotificationType.SECURITY_ANNOUNCEMENT,
            publishedBy = publishedBy.trim().ifBlank { UpdateReleaseItem.DEFAULT_DEVELOPER_NAME },
            publishedAtMs = now,
            source = UpdateSource.LOCAL_ADMIN,
        )

        val insertedId = dao.insert(entity)
        val savedItem = entity.copy(id = insertedId).toDomain()

        // New release overrides prior "Later" deferral/banner dismissal for older releases
        prefsRepo.clearUpdateSnoozeAndDismissal()
        val prefs = prefsRepo.preferences.first()
        if (UpdateEvaluationPolicy.isEnabledByPreferences(savedItem, prefs) &&
            UpdateEvaluationPolicy.isApplicableToInstalledVersion(savedItem, BuildConfig.VERSION_CODE)
        ) {
            val posted = UpdateNotificationManager.showNotification(appContext, savedItem, prefs.appLanguage)
            if (posted) {
                prefsRepo.markUpdateNotified(savedItem.releaseId, savedItem.versionCode)
            }
        }

        Result.success(savedItem)
    }

    suspend fun notifyAgain(item: UpdateReleaseItem): Boolean = withContext(Dispatchers.IO) {
        val prefs = prefsRepo.preferences.first()
        prefsRepo.clearUpdateSnoozeAndDismissal()
        val posted = UpdateNotificationManager.showNotification(appContext, item, prefs.appLanguage)
        if (posted) {
            prefsRepo.markUpdateNotified(item.releaseId, item.versionCode)
        }
        posted
    }

    suspend fun deleteAnnouncement(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteById(id)
    }

    suspend fun checkForUpdates(): UpdateCheckSummary = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val prefs = prefsRepo.preferences.first()
        var remoteSyncedCount = 0
        var remoteError: String? = null

        // 1. Sync bundled feature release notes shipped inside the current APK build once per releaseId.
        UpdateEvaluationPolicy.bundledFeatureReleases(
            installedVersionCode = BuildConfig.VERSION_CODE,
            language = prefs.appLanguage,
        ).forEach { bundled ->
            if (dao.getByReleaseId(bundled.releaseId) == null) {
                dao.insert(bundled.toEntity())
            }
        }

        // 2. Query official Google Play In-App Updates when installed via Play Store.
        val playProbe = PlayInAppUpdateChecker.probePlayStore(appContext)
        if (playProbe is PlayUpdateProbeResult.UpdateAvailable &&
            playProbe.availableVersionCode > BuildConfig.VERSION_CODE
        ) {
            val playRelease = PlayInAppUpdateChecker.toReleaseItem(
                context = appContext,
                available = playProbe,
                language = prefs.appLanguage,
            )
            if (dao.getByReleaseId(playRelease.releaseId) == null) {
                dao.insert(playRelease.toEntity())
                remoteSyncedCount++
            }
        }

        // 3. Query custom or build-time HTTPS JSON update manifest if configured.
        val savedRawUrl = prefs.updateFeedUrl.trim()
        val effectiveFeedUrl = UpdateEvaluationPolicy.resolveEffectiveFeedUrl(
            savedFeedUrl = savedRawUrl,
            buildDefaultFeedUrl = BuildConfig.DEFAULT_UPDATE_FEED_URL,
        )
        if (savedRawUrl.isNotEmpty() && !UpdateEvaluationPolicy.isValidRemoteFeedUrl(savedRawUrl)) {
            remoteError = "Feed URL must use https://"
        } else if (effectiveFeedUrl.isNotEmpty()) {
            val fetchResult = fetchRemoteManifest(effectiveFeedUrl)
            fetchResult.onSuccess { remoteItems ->
                remoteItems.forEach { remote ->
                    val existing = dao.getByReleaseId(remote.releaseId)
                    if (existing == null) {
                        dao.insert(remote.toEntity())
                        remoteSyncedCount++
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "Remote update check failed", err)
                remoteError = err.localizedMessage ?: "Unable to reach update feed"
            }
        }

        prefsRepo.recordUpdateChecked(now)
        val refreshedPrefs = prefsRepo.preferences.first()
        val allReleases = getAnnouncementsOnce()
        val evaluation = UpdateEvaluationPolicy.evaluate(
            releases = allReleases,
            installedVersionCode = BuildConfig.VERSION_CODE,
            prefs = refreshedPrefs,
            nowMs = now,
        )

        var triggered = false
        val candidate = evaluation.systemNotificationCandidate
        if (candidate != null) {
            triggered = UpdateNotificationManager.showNotification(
                context = appContext,
                item = candidate,
                language = refreshedPrefs.appLanguage,
            )
            if (triggered) {
                prefsRepo.markUpdateNotified(candidate.releaseId, candidate.versionCode)
            }
        }

        UpdateCheckSummary(
            checkedAtMs = now,
            remoteSyncedCount = remoteSyncedCount,
            remoteError = remoteError,
            triggeredNotification = triggered,
            hasRemoteFeedConfigured = effectiveFeedUrl.isNotEmpty(),
            effectiveFeedUrl = effectiveFeedUrl,
            playProbeResult = playProbe,
            evaluation = evaluation,
        )
    }

    suspend fun snoozeUpdate(item: UpdateReleaseItem) {
        if (item.versionCode > 0) {
            prefsRepo.snoozeUpdateVersion(
                versionCode = item.versionCode,
                releaseId = item.releaseId,
                untilMs = System.currentTimeMillis() + UpdateEvaluationPolicy.DEFAULT_SNOOZE_DURATION_MS,
            )
        } else {
            prefsRepo.dismissUpdateBanner(item.releaseId)
        }
        UpdateNotificationManager.cancelNotification(appContext, UpdateNotificationManager.NOTIFICATION_ID_UPDATE)
        UpdateNotificationManager.cancelNotification(appContext, UpdateNotificationManager.NOTIFICATION_ID_SECURITY)
    }

    suspend fun dismissBanner(item: UpdateReleaseItem) {
        prefsRepo.dismissUpdateBanner(item.releaseId)
    }

    suspend fun exportManifestJson(): String = withContext(Dispatchers.IO) {
        UpdateEvaluationPolicy.buildManifestJson(getAnnouncementsOnce())
    }

    private fun fetchRemoteManifest(feedUrl: String): Result<List<UpdateReleaseItem>> {
        var connection: HttpURLConnection? = null
        return runCatching {
            connection = (URL(feedUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
            }
            val code = connection!!.responseCode
            if (code !in 200..299) {
                error("HTTP $code from update feed")
            }
            val body = BufferedInputStream(connection!!.inputStream).use { stream ->
                val bytes = stream.readBytes()
                if (bytes.size > MAX_MANIFEST_BYTES) {
                    error("Update manifest too large")
                }
                bytes.toString(Charsets.UTF_8)
            }
            UpdateEvaluationPolicy.parseRemoteManifestJson(body, appContext.packageName)
        }.also {
            connection?.disconnect()
        }
    }

    private fun UpdateAnnouncementEntity.toDomain() = UpdateReleaseItem(
        id = id,
        releaseId = releaseId,
        type = type,
        title = title,
        description = description,
        versionCode = versionCode,
        versionName = versionName,
        downloadUrl = downloadUrl,
        isImportantSecurity = isImportantSecurity,
        publishedBy = publishedBy,
        publishedAtMs = publishedAtMs,
        source = source,
        sha256 = sha256,
    )

    private fun UpdateReleaseItem.toEntity() = UpdateAnnouncementEntity(
        id = id,
        releaseId = releaseId,
        type = type,
        title = title,
        description = description,
        versionCode = versionCode,
        versionName = versionName,
        downloadUrl = downloadUrl,
        isImportantSecurity = isImportantSecurity,
        publishedBy = publishedBy,
        publishedAtMs = publishedAtMs,
        source = source,
        sha256 = sha256,
    )

    companion object {
        private const val TAG = "UpdateRepository"
        private const val MAX_MANIFEST_BYTES = 262_144
    }
}
