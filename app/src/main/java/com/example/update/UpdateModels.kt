package com.example.update

import com.example.data.preferences.AppLanguage
import com.example.data.preferences.VoicePreferences
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

enum class UpdateNotificationType {
    APP_UPDATE,
    NEW_FEATURE,
    SECURITY_ANNOUNCEMENT,
}

enum class UpdateSource {
    LOCAL_ADMIN,
    REMOTE_FEED,
    BUNDLED_RELEASE,
}

data class UpdateReleaseItem(
    val id: Long = 0L,
    val releaseId: String,
    val type: UpdateNotificationType,
    val title: String,
    val description: String,
    val versionCode: Int = 0,
    val versionName: String = "",
    val downloadUrl: String = "",
    val isImportantSecurity: Boolean = false,
    val publishedBy: String = DEFAULT_DEVELOPER_NAME,
    val publishedAtMs: Long = System.currentTimeMillis(),
    val source: UpdateSource = UpdateSource.LOCAL_ADMIN,
    val sha256: String = "",
) {
    companion object {
        const val DEFAULT_DEVELOPER_NAME = "Ashish Patel"
    }
}

data class UpdateVerificationReport(
    val resolvedUrl: String,
    val hostName: String,
    val isHttpsVerified: Boolean,
    val isNonPlayStoreExternal: Boolean,
    val isVersionUpgradeValid: Boolean,
    val isPublisherVerified: Boolean,
    val isSha256ValidFormat: Boolean,
    val sha256Fingerprint: String,
    val publisherName: String,
    val requiresOwnerVerification: Boolean,
    val isOwnerVerified: Boolean,
) {
    val canProceed: Boolean
        get() = isHttpsVerified &&
            isVersionUpgradeValid &&
            isPublisherVerified &&
            isSha256ValidFormat &&
            (!requiresOwnerVerification || isOwnerVerified)
}

data class UpdateEvaluationResult(
    val systemNotificationCandidate: UpdateReleaseItem? = null,
    val activeVersionUpdate: UpdateReleaseItem? = null,
    val activeSecurityBanner: UpdateReleaseItem? = null,
    val activeNewFeatureBanner: UpdateReleaseItem? = null,
)

object UpdateEvaluationPolicy {
    const val DEFAULT_SNOOZE_DURATION_MS: Long = 24L * 60L * 60L * 1000L
    const val AUTO_RESUME_CHECK_COOLDOWN_MS: Long = 15L * 60L * 1000L
    const val DEFAULT_CHECK_INTERVAL_HOURS: Int = 12
    const val MAX_TITLE_LENGTH = 120
    const val MAX_DESCRIPTION_LENGTH = 1000
    const val MAX_URL_LENGTH = 512

    fun resolveEffectiveFeedUrl(savedFeedUrl: String, buildDefaultFeedUrl: String): String {
        val userUrl = savedFeedUrl.trim()
        if (isValidRemoteFeedUrl(userUrl)) return userUrl
        val builtInUrl = buildDefaultFeedUrl.trim()
        if (isValidRemoteFeedUrl(builtInUrl)) return builtInUrl
        return ""
    }

    fun shouldAutoCheckOnResume(
        lastCheckedAtMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        cooldownMs: Long = AUTO_RESUME_CHECK_COOLDOWN_MS,
    ): Boolean {
        if (lastCheckedAtMs <= 0L) return true
        return (nowMs - lastCheckedAtMs) >= cooldownMs
    }

    fun bundledFeatureReleases(
        installedVersionCode: Int,
        language: AppLanguage,
    ): List<UpdateReleaseItem> {
        if (installedVersionCode < 2) return emptyList()
        val isHindi = language == AppLanguage.HINDI
        return listOf(
            UpdateReleaseItem(
                releaseId = "bundled_feat_v2_creative_support_updates",
                type = UpdateNotificationType.NEW_FEATURE,
                title = if (isHindi) {
                    "नया फीमेल वॉइस असिस्टेंट, क्रिएटिव स्टूडियो व अपडेट्स"
                } else {
                    "Dual Voice Assistant, Creative Studio & Auto Updates"
                },
                description = if (isHindi) {
                    "🎉 आरुशी में नए फीचर आ गए हैं! Settings में पुराना या नया फीमेल वॉइस असिस्टेंट चुनें, हिंदी/अंग्रेज़ी शायरी, कहानियाँ व जोक्स सुनें और WhatsApp/Email सपोर्ट पाएं।"
                } else {
                    "🎉 New features have arrived in Aarushi! Switch between Old and New Female Voice Assistant in Settings, enjoy Hindi & English Shayari, Stories & Jokes, and WhatsApp/Email support."
                },
                versionCode = 2,
                versionName = "1.1.0",
                downloadUrl = "",
                isImportantSecurity = false,
                publishedBy = UpdateReleaseItem.DEFAULT_DEVELOPER_NAME,
                publishedAtMs = 1_765_590_000_000L,
                source = UpdateSource.BUNDLED_RELEASE,
            ),
        )
    }

    fun defaultPlayStoreUrl(packageName: String): String {
        val cleanPkg = packageName.trim().ifBlank { "com.aistudio.arushivoice.krmxvp" }
        return "https://play.google.com/store/apps/details?id=$cleanPkg"
    }

    fun defaultApkPureUrl(packageName: String): String {
        val cleanPkg = packageName.trim().ifBlank { "com.aistudio.arushivoice.krmxvp" }
        return "https://apkpure.com/p/$cleanPkg"
    }

    fun isInstalledFromPlayStore(context: android.content.Context): Boolean {
        val installer = runCatching {
            val pm = context.packageManager
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(context.packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(context.packageName)
            }
        }.getOrNull()
        return installer == "com.android.vending"
    }

    fun defaultStoreUrlForInstaller(context: android.content.Context): String {
        return if (isInstalledFromPlayStore(context)) {
            defaultPlayStoreUrl(context.packageName)
        } else {
            defaultApkPureUrl(context.packageName)
        }
    }

    fun isValidSafeUpdateUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.length > MAX_URL_LENGTH) return false
        val lower = trimmed.lowercase()
        if (!lower.startsWith("https://") && !lower.startsWith("market://")) {
            return false
        }
        return runCatching {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase()
            if (scheme == "https") {
                !uri.host.isNullOrBlank()
            } else if (scheme == "market") {
                !uri.host.isNullOrBlank()
            } else {
                false
            }
        }.getOrDefault(false)
    }

    fun sanitizeUpdateUrlOrFallback(
        rawUrl: String,
        packageName: String,
        fallbackUrl: String = defaultPlayStoreUrl(packageName),
    ): String {
        val trimmed = rawUrl.trim()
        return if (isValidSafeUpdateUrl(trimmed)) trimmed else fallbackUrl
    }

    fun normalizeHttpsFeedUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.contains("://")) return trimmed
        return if (trimmed.contains('.')) "https://$trimmed" else trimmed
    }

    fun isPlayStoreUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim().lowercase()
        return trimmed.startsWith("market://") ||
            trimmed.startsWith("https://play.google.com/") ||
            trimmed.startsWith("http://play.google.com/")
    }

    fun resolveExternalUpdateUrl(item: UpdateReleaseItem, packageName: String): String {
        val raw = normalizeHttpsFeedUrl(item.downloadUrl)
        if (raw.isNotEmpty() && isValidRemoteFeedUrl(raw) && !isPlayStoreUrl(raw)) {
            return raw
        }
        return defaultApkPureUrl(packageName)
    }

    fun isValidSha256OrEmpty(rawSha: String): Boolean {
        val trimmed = rawSha.trim()
        if (trimmed.isEmpty()) return true
        return trimmed.length == 64 && trimmed.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    }

    fun verifyUpdateRelease(
        item: UpdateReleaseItem,
        installedVersionCode: Int,
        targetUrl: String,
        requiresOwnerVerification: Boolean,
        isOwnerVerified: Boolean,
    ): UpdateVerificationReport {
        val normalizedUrl = normalizeHttpsFeedUrl(targetUrl)
        val httpsOk = isValidRemoteFeedUrl(normalizedUrl)
        val host = if (httpsOk) {
            runCatching { URI(normalizedUrl).host.orEmpty() }.getOrDefault("")
        } else {
            ""
        }
        val cleanSha = item.sha256.trim()
        val versionValid = when (item.type) {
            UpdateNotificationType.APP_UPDATE -> item.versionCode <= 0 || item.versionCode > installedVersionCode
            UpdateNotificationType.NEW_FEATURE,
            UpdateNotificationType.SECURITY_ANNOUNCEMENT -> true
        }
        return UpdateVerificationReport(
            resolvedUrl = normalizedUrl,
            hostName = host,
            isHttpsVerified = httpsOk,
            isNonPlayStoreExternal = httpsOk && !isPlayStoreUrl(normalizedUrl),
            isVersionUpgradeValid = versionValid,
            isPublisherVerified = item.publishedBy.isNotBlank(),
            isSha256ValidFormat = isValidSha256OrEmpty(cleanSha),
            sha256Fingerprint = cleanSha,
            publisherName = item.publishedBy.ifBlank { UpdateReleaseItem.DEFAULT_DEVELOPER_NAME },
            requiresOwnerVerification = requiresOwnerVerification,
            isOwnerVerified = isOwnerVerified,
        )
    }

    fun isValidRemoteFeedUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_URL_LENGTH) return false
        if (!trimmed.lowercase().startsWith("https://")) return false
        return runCatching {
            val uri = URI(trimmed)
            uri.scheme?.equals("https", ignoreCase = true) == true && !uri.host.isNullOrBlank()
        }.getOrDefault(false)
    }

    fun isEnabledByPreferences(item: UpdateReleaseItem, prefs: VoicePreferences): Boolean {
        if (item.isImportantSecurity || item.type == UpdateNotificationType.SECURITY_ANNOUNCEMENT) {
            return prefs.importantAnnouncementsEnabled
        }
        return when (item.type) {
            UpdateNotificationType.APP_UPDATE -> prefs.appUpdateNotificationsEnabled
            UpdateNotificationType.NEW_FEATURE -> prefs.newFeatureNotificationsEnabled
            UpdateNotificationType.SECURITY_ANNOUNCEMENT -> prefs.importantAnnouncementsEnabled
        }
    }

    fun isApplicableToInstalledVersion(item: UpdateReleaseItem, installedVersionCode: Int): Boolean {
        return when (item.type) {
            UpdateNotificationType.APP_UPDATE -> item.versionCode > installedVersionCode
            UpdateNotificationType.NEW_FEATURE,
            UpdateNotificationType.SECURITY_ANNOUNCEMENT -> {
                item.versionCode <= 0 || item.versionCode >= installedVersionCode
            }
        }
    }

    fun isSnoozed(item: UpdateReleaseItem, prefs: VoicePreferences, nowMs: Long): Boolean {
        if (item.type != UpdateNotificationType.APP_UPDATE || item.versionCode <= 0) return false
        return prefs.deferredUpdateVersionCode == item.versionCode &&
            nowMs < prefs.deferredUntilTimestampMs
    }

    fun evaluate(
        releases: List<UpdateReleaseItem>,
        installedVersionCode: Int,
        prefs: VoicePreferences,
        nowMs: Long = System.currentTimeMillis(),
    ): UpdateEvaluationResult {
        val ordered = releases.sortedByDescending { it.publishedAtMs }

        val eligible = ordered.filter { item ->
            isEnabledByPreferences(item, prefs) &&
                isApplicableToInstalledVersion(item, installedVersionCode)
        }

        val activeSecurityBanner = eligible.firstOrNull { item ->
            (item.isImportantSecurity || item.type == UpdateNotificationType.SECURITY_ANNOUNCEMENT) &&
                item.releaseId != prefs.dismissedBannerReleaseId &&
                !isSnoozed(item, prefs, nowMs)
        }

        val activeVersionUpdate = eligible.firstOrNull { item ->
            item.type == UpdateNotificationType.APP_UPDATE &&
                item.releaseId != prefs.dismissedBannerReleaseId &&
                !isSnoozed(item, prefs, nowMs)
        }

        val activeNewFeatureBanner = eligible.firstOrNull { item ->
            item.type == UpdateNotificationType.NEW_FEATURE &&
                item.releaseId != prefs.dismissedBannerReleaseId
        }

        val systemCandidate = eligible.firstOrNull { item ->
            val notYetNotified = item.releaseId != prefs.lastNotifiedUpdateId
            val newerVersionIfUpdate = item.type != UpdateNotificationType.APP_UPDATE ||
                item.versionCode > prefs.lastNotifiedVersionCode
            notYetNotified && newerVersionIfUpdate && !isSnoozed(item, prefs, nowMs)
        }

        return UpdateEvaluationResult(
            systemNotificationCandidate = systemCandidate,
            activeVersionUpdate = activeVersionUpdate,
            activeSecurityBanner = activeSecurityBanner,
            activeNewFeatureBanner = activeNewFeatureBanner,
        )
    }

    fun defaultNotificationMessage(type: UpdateNotificationType, language: AppLanguage): String {
        return when (type) {
            UpdateNotificationType.NEW_FEATURE -> {
                if (language == AppLanguage.HINDI) {
                    "🎉 आरुशी में नया फीचर आ गया है! नए फीचर्स का आनंद लेने के लिए ऐप खोलें।"
                } else {
                    "🎉 New features have arrived in Aarushi! Open the app to explore them."
                }
            }
            UpdateNotificationType.APP_UPDATE -> {
                if (language == AppLanguage.HINDI) {
                    "आरुशी का नया अपडेट उपलब्ध है। बेहतर अनुभव के लिए अभी अपडेट करें।"
                } else {
                    "A new Aarushi update is available. Update now for a better experience."
                }
            }
            UpdateNotificationType.SECURITY_ANNOUNCEMENT -> {
                if (language == AppLanguage.HINDI) {
                    "🛡️ महत्वपूर्ण सुरक्षा अपडेट उपलब्ध है। कृपया तुरंत जांचें और अपडेट करें।"
                } else {
                    "🛡️ Important security announcement available. Please review and update."
                }
            }
        }
    }

    fun parseRemoteManifestJson(jsonString: String, packageName: String): List<UpdateReleaseItem> {
        val trimmed = jsonString.trim()
        if (trimmed.isEmpty()) return emptyList()
        return runCatching {
            val array = if (trimmed.startsWith("[")) {
                JSONArray(trimmed)
            } else {
                val root = JSONObject(trimmed)
                when {
                    root.has("releases") -> root.getJSONArray("releases")
                    root.has("updates") -> root.getJSONArray("updates")
                    else -> JSONArray().put(root)
                }
            }
            buildList {
                val limit = minOf(array.length(), 25)
                for (i in 0 until limit) {
                    val obj = array.optJSONObject(i) ?: continue
                    val rawReleaseId = obj.optString("releaseId", "").trim()
                    val title = obj.optString("title", "").trim().take(MAX_TITLE_LENGTH)
                    val description = obj.optString("description", "").trim().take(MAX_DESCRIPTION_LENGTH)
                    if (rawReleaseId.isEmpty() || title.isEmpty()) continue
                    val typeRaw = obj.optString("type", UpdateNotificationType.APP_UPDATE.name).trim()
                    val type = UpdateNotificationType.entries.firstOrNull {
                        it.name.equals(typeRaw, ignoreCase = true)
                    } ?: UpdateNotificationType.APP_UPDATE
                    val versionCode = obj.optInt("versionCode", 0).coerceAtLeast(0)
                    val versionName = obj.optString("versionName", "").trim().take(32)
                    val rawUrl = obj.optString("downloadUrl", "").trim()
                    val downloadUrl = if (rawUrl.isNotEmpty() && isValidSafeUpdateUrl(rawUrl)) {
                        rawUrl
                    } else if (type == UpdateNotificationType.APP_UPDATE) {
                        defaultPlayStoreUrl(packageName)
                    } else {
                        ""
                    }
                    val isSecurity = obj.optBoolean(
                        "isImportantSecurity",
                        type == UpdateNotificationType.SECURITY_ANNOUNCEMENT,
                    )
                    val publishedBy = obj.optString("publishedBy", UpdateReleaseItem.DEFAULT_DEVELOPER_NAME)
                        .trim()
                        .ifBlank { UpdateReleaseItem.DEFAULT_DEVELOPER_NAME }
                    val publishedAtMs = obj.optLong("publishedAtMs", System.currentTimeMillis())
                        .takeIf { it > 0L } ?: System.currentTimeMillis()
                    val sha256 = obj.optString("sha256", "").trim().take(64)
                        .takeIf { isValidSha256OrEmpty(it) }.orEmpty()
                    add(
                        UpdateReleaseItem(
                            releaseId = rawReleaseId.take(96),
                            type = type,
                            title = title,
                            description = description.ifBlank {
                                defaultNotificationMessage(type, AppLanguage.HINDI)
                            },
                            versionCode = versionCode,
                            versionName = versionName,
                            downloadUrl = downloadUrl,
                            isImportantSecurity = isSecurity,
                            publishedBy = publishedBy,
                            publishedAtMs = publishedAtMs,
                            source = UpdateSource.REMOTE_FEED,
                            sha256 = sha256,
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun buildManifestJson(items: List<UpdateReleaseItem>): String {
        val array = JSONArray()
        items.sortedByDescending { it.publishedAtMs }.forEach { item ->
            val obj = JSONObject().apply {
                put("releaseId", item.releaseId)
                put("type", item.type.name)
                put("title", item.title)
                put("description", item.description)
                put("versionCode", item.versionCode)
                put("versionName", item.versionName)
                put("downloadUrl", item.downloadUrl)
                put("isImportantSecurity", item.isImportantSecurity)
                put("publishedBy", item.publishedBy)
                put("publishedAtMs", item.publishedAtMs)
                if (item.sha256.isNotBlank()) {
                    put("sha256", item.sha256)
                }
            }
            array.put(obj)
        }
        return JSONObject().apply {
            put("appName", "आरुशी (AARUSHI)")
            put("developer", UpdateReleaseItem.DEFAULT_DEVELOPER_NAME)
            put("releases", array)
        }.toString(2)
    }
}
