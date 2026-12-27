package com.example

import com.example.data.preferences.AppLanguage
import com.example.data.preferences.VoicePreferences
import com.example.update.UpdateEvaluationPolicy
import com.example.update.UpdateNotificationType
import com.example.update.UpdateReleaseItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpdateEvaluationPolicyTest {

    @Test
    fun ignoresInstalledOrOlderAppVersionUpdates() {
        val olderOrEqual = UpdateReleaseItem(
            releaseId = "rel_v1",
            type = UpdateNotificationType.APP_UPDATE,
            title = "v1.0",
            description = "Current release",
            versionCode = 1,
            versionName = "1.0",
            publishedAtMs = 1_000L,
        )
        val result = UpdateEvaluationPolicy.evaluate(
            releases = listOf(olderOrEqual),
            installedVersionCode = 1,
            prefs = VoicePreferences(),
            nowMs = 5_000L,
        )
        assertNull(result.systemNotificationCandidate)
        assertNull(result.activeVersionUpdate)
    }

    @Test
    fun deduplicatesAlreadyNotifiedReleaseIdAndVersion() {
        val v2 = UpdateReleaseItem(
            releaseId = "rel_v2",
            type = UpdateNotificationType.APP_UPDATE,
            title = "Aarushi v2.0",
            description = "Faster voice",
            versionCode = 2,
            versionName = "2.0",
            downloadUrl = "https://play.google.com/store/apps/details?id=com.aistudio.arushivoice.krmxvp",
            publishedAtMs = 2_000L,
        )
        val prefsAlreadyNotified = VoicePreferences(
            lastNotifiedUpdateId = "rel_v2",
            lastNotifiedVersionCode = 2,
        )
        val result = UpdateEvaluationPolicy.evaluate(
            releases = listOf(v2),
            installedVersionCode = 1,
            prefs = prefsAlreadyNotified,
            nowMs = 5_000L,
        )
        assertNull(result.systemNotificationCandidate)
        // Dialog still shows if not snoozed/dismissed, until user acts
        assertNotNull(result.activeVersionUpdate)
    }

    @Test
    fun laterSnoozeSuppressesUpdateDuringSnoozeWindowAndResumesAfter() {
        val v2 = UpdateReleaseItem(
            releaseId = "rel_v2",
            type = UpdateNotificationType.APP_UPDATE,
            title = "Aarushi v2.0",
            description = "Update notes",
            versionCode = 2,
            versionName = "2.0",
            publishedAtMs = 2_000L,
        )
        val snoozedPrefs = VoicePreferences(
            deferredUpdateVersionCode = 2,
            deferredUntilTimestampMs = 100_000L,
        )

        val duringSnooze = UpdateEvaluationPolicy.evaluate(
            releases = listOf(v2),
            installedVersionCode = 1,
            prefs = snoozedPrefs,
            nowMs = 50_000L,
        )
        assertNull(duringSnooze.systemNotificationCandidate)
        assertNull(duringSnooze.activeVersionUpdate)

        val afterSnooze = UpdateEvaluationPolicy.evaluate(
            releases = listOf(v2),
            installedVersionCode = 1,
            prefs = snoozedPrefs,
            nowMs = 150_000L,
        )
        assertNotNull(afterSnooze.systemNotificationCandidate)
        assertNotNull(afterSnooze.activeVersionUpdate)
    }

    @Test
    fun respectsPerCategoryNotificationSettings() {
        val feature = UpdateReleaseItem(
            releaseId = "feat_1",
            type = UpdateNotificationType.NEW_FEATURE,
            title = "New Shayari Pack",
            description = "Fresh lines",
            publishedAtMs = 3_000L,
        )
        val appUpdate = UpdateReleaseItem(
            releaseId = "upd_2",
            type = UpdateNotificationType.APP_UPDATE,
            title = "v2.0",
            description = "Update",
            versionCode = 2,
            versionName = "2.0",
            publishedAtMs = 2_000L,
        )
        val security = UpdateReleaseItem(
            releaseId = "sec_1",
            type = UpdateNotificationType.SECURITY_ANNOUNCEMENT,
            title = "Security Fix",
            description = "Critical patch",
            isImportantSecurity = true,
            publishedAtMs = 4_000L,
        )

        val disabledAll = VoicePreferences(
            newFeatureNotificationsEnabled = false,
            appUpdateNotificationsEnabled = false,
            importantAnnouncementsEnabled = false,
        )
        val none = UpdateEvaluationPolicy.evaluate(
            releases = listOf(feature, appUpdate, security),
            installedVersionCode = 1,
            prefs = disabledAll,
        )
        assertNull(none.activeNewFeatureBanner)
        assertNull(none.activeVersionUpdate)
        assertNull(none.activeSecurityBanner)
        assertNull(none.systemNotificationCandidate)

        val securityOnly = VoicePreferences(
            newFeatureNotificationsEnabled = false,
            appUpdateNotificationsEnabled = false,
            importantAnnouncementsEnabled = true,
        )
        val onlySec = UpdateEvaluationPolicy.evaluate(
            releases = listOf(feature, appUpdate, security),
            installedVersionCode = 1,
            prefs = securityOnly,
        )
        assertNull(onlySec.activeNewFeatureBanner)
        assertNull(onlySec.activeVersionUpdate)
        assertEquals("sec_1", onlySec.activeSecurityBanner?.releaseId)
        assertEquals("sec_1", onlySec.systemNotificationCandidate?.releaseId)
    }

    @Test
    fun validatesSafeUpdateAndFeedUrls() {
        assertTrue(UpdateEvaluationPolicy.isValidSafeUpdateUrl("https://play.google.com/store/apps/details?id=com.example"))
        assertTrue(UpdateEvaluationPolicy.isValidSafeUpdateUrl("market://details?id=com.example"))
        assertFalse(UpdateEvaluationPolicy.isValidSafeUpdateUrl("http://insecure.example.com/app.apk"))
        assertFalse(UpdateEvaluationPolicy.isValidSafeUpdateUrl("javascript:alert(1)"))
        assertFalse(UpdateEvaluationPolicy.isValidSafeUpdateUrl("file:///sdcard/update.apk"))

        assertEquals(
            "https://cdn.example.com/updates.json",
            UpdateEvaluationPolicy.normalizeHttpsFeedUrl("  cdn.example.com/updates.json  "),
        )
        assertEquals(
            "http://cdn.example.com/updates.json",
            UpdateEvaluationPolicy.normalizeHttpsFeedUrl("http://cdn.example.com/updates.json"),
        )
        assertEquals("", UpdateEvaluationPolicy.normalizeHttpsFeedUrl("   "))

        assertTrue(UpdateEvaluationPolicy.isValidRemoteFeedUrl("https://cdn.example.com/updates.json"))
        assertFalse(UpdateEvaluationPolicy.isValidRemoteFeedUrl("market://details?id=com.example"))
        assertFalse(UpdateEvaluationPolicy.isValidRemoteFeedUrl("http://cdn.example.com/updates.json"))
    }

    @Test
    fun buildsAndParsesManifestJsonRoundTrip() {
        val original = listOf(
            UpdateReleaseItem(
                releaseId = "rel_101",
                type = UpdateNotificationType.APP_UPDATE,
                title = "Aarushi v1.1",
                description = "Added smart update notifications",
                versionCode = 2,
                versionName = "1.1",
                downloadUrl = "https://play.google.com/store/apps/details?id=com.aistudio.arushivoice.krmxvp",
                isImportantSecurity = false,
                publishedAtMs = 1_700_000_000_000L,
            ),
            UpdateReleaseItem(
                releaseId = "sec_102",
                type = UpdateNotificationType.SECURITY_ANNOUNCEMENT,
                title = "Security Alert",
                description = "Please update",
                versionCode = 2,
                versionName = "1.1",
                downloadUrl = "https://play.google.com/store/apps/details?id=com.aistudio.arushivoice.krmxvp",
                isImportantSecurity = true,
                publishedAtMs = 1_700_000_100_000L,
            ),
        )

        val json = UpdateEvaluationPolicy.buildManifestJson(original)
        val parsed = UpdateEvaluationPolicy.parseRemoteManifestJson(json, "com.aistudio.arushivoice.krmxvp")
        assertEquals(2, parsed.size)
        assertEquals("sec_102", parsed[0].releaseId)
        assertTrue(parsed[0].isImportantSecurity)
        assertEquals("rel_101", parsed[1].releaseId)
        assertEquals(2, parsed[1].versionCode)
        assertTrue(
            UpdateEvaluationPolicy.defaultNotificationMessage(
                UpdateNotificationType.NEW_FEATURE,
                AppLanguage.HINDI,
            ).contains("नया फीचर"),
        )
    }

    @Test
    fun resolvesEffectiveFeedUrlWithSafeFallback() {
        assertEquals(
            "https://user.example.com/feed.json",
            UpdateEvaluationPolicy.resolveEffectiveFeedUrl(
                savedFeedUrl = "https://user.example.com/feed.json",
                buildDefaultFeedUrl = "https://default.example.com/feed.json",
            ),
        )
        assertEquals(
            "https://default.example.com/feed.json",
            UpdateEvaluationPolicy.resolveEffectiveFeedUrl(
                savedFeedUrl = "",
                buildDefaultFeedUrl = "https://default.example.com/feed.json",
            ),
        )
        assertEquals(
            "",
            UpdateEvaluationPolicy.resolveEffectiveFeedUrl(
                savedFeedUrl = "http://insecure.example.com/feed.json",
                buildDefaultFeedUrl = "http://insecure2.example.com/feed.json",
            ),
        )
    }

    @Test
    fun evaluatesResumeAutoCheckCooldownCorrectly() {
        assertTrue(UpdateEvaluationPolicy.shouldAutoCheckOnResume(0L, nowMs = 1_000L))
        assertFalse(
            UpdateEvaluationPolicy.shouldAutoCheckOnResume(
                lastCheckedAtMs = 1_000_000L,
                nowMs = 1_000_000L + 5L * 60L * 1000L,
            ),
        )
        assertTrue(
            UpdateEvaluationPolicy.shouldAutoCheckOnResume(
                lastCheckedAtMs = 1_000_000L,
                nowMs = 1_000_000L + UpdateEvaluationPolicy.AUTO_RESUME_CHECK_COOLDOWN_MS,
            ),
        )
    }

    @Test
    fun bundledFeatureReleasesNotifyOnceWithoutFalseAppUpdateDialog() {
        assertTrue(UpdateEvaluationPolicy.bundledFeatureReleases(1, AppLanguage.HINDI).isEmpty())

        val bundled = UpdateEvaluationPolicy.bundledFeatureReleases(2, AppLanguage.HINDI)
        assertEquals(1, bundled.size)

        val firstLaunchEval = UpdateEvaluationPolicy.evaluate(
            releases = bundled,
            installedVersionCode = 2,
            prefs = VoicePreferences(),
            nowMs = 2_000_000_000_000L,
        )
        assertNull(firstLaunchEval.activeVersionUpdate)
        assertNotNull(firstLaunchEval.activeNewFeatureBanner)
        assertEquals(bundled[0].releaseId, firstLaunchEval.systemNotificationCandidate?.releaseId)

        val afterNotifiedEval = UpdateEvaluationPolicy.evaluate(
            releases = bundled,
            installedVersionCode = 2,
            prefs = VoicePreferences(
                lastNotifiedUpdateId = bundled[0].releaseId,
                dismissedBannerReleaseId = bundled[0].releaseId,
            ),
            nowMs = 2_000_000_000_000L,
        )
        assertNull(afterNotifiedEval.systemNotificationCandidate)
        assertNull(afterNotifiedEval.activeNewFeatureBanner)
    }

    @Test
    fun resolvesApkPureStoreUrlForSideloadedAndApkPureInstalls() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val apkPureUrl = UpdateEvaluationPolicy.defaultApkPureUrl("com.aistudio.arushivoice.krmxvp")
        assertEquals("https://apkpure.com/p/com.aistudio.arushivoice.krmxvp", apkPureUrl)
        assertTrue(UpdateEvaluationPolicy.isValidSafeUpdateUrl(apkPureUrl))

        assertFalse(UpdateEvaluationPolicy.isInstalledFromPlayStore(context))
        assertEquals(
            "https://apkpure.com/p/${context.packageName}",
            UpdateEvaluationPolicy.defaultStoreUrlForInstaller(context),
        )
        assertEquals(
            apkPureUrl,
            UpdateEvaluationPolicy.sanitizeUpdateUrlOrFallback(
                rawUrl = "",
                packageName = "com.aistudio.arushivoice.krmxvp",
                fallbackUrl = apkPureUrl,
            ),
        )
    }

    @Test
    fun bypassesPlayStoreAndResolvesVerifiedExternalUpdateUrl() {
        val pkg = "com.aistudio.arushivoice.krmxvp"
        val expectedApkPure = UpdateEvaluationPolicy.defaultApkPureUrl(pkg)

        assertTrue(UpdateEvaluationPolicy.isPlayStoreUrl("https://play.google.com/store/apps/details?id=$pkg"))
        assertTrue(UpdateEvaluationPolicy.isPlayStoreUrl("market://details?id=$pkg"))
        assertFalse(UpdateEvaluationPolicy.isPlayStoreUrl(expectedApkPure))

        val playRelease = UpdateReleaseItem(
            releaseId = "play_1",
            type = UpdateNotificationType.APP_UPDATE,
            title = "Update v2.0",
            description = "Play link",
            versionCode = 3,
            downloadUrl = "https://play.google.com/store/apps/details?id=$pkg",
        )
        assertEquals(expectedApkPure, UpdateEvaluationPolicy.resolveExternalUpdateUrl(playRelease, pkg))

        val directRelease = playRelease.copy(
            releaseId = "cdn_1",
            downloadUrl = "https://cdn.example.com/aarushi-v2.apk",
        )
        assertEquals(
            "https://cdn.example.com/aarushi-v2.apk",
            UpdateEvaluationPolicy.resolveExternalUpdateUrl(directRelease, pkg),
        )

        val insecureRelease = playRelease.copy(
            releaseId = "http_1",
            downloadUrl = "http://cdn.example.com/aarushi-v2.apk",
        )
        assertEquals(expectedApkPure, UpdateEvaluationPolicy.resolveExternalUpdateUrl(insecureRelease, pkg))
    }

    @Test
    fun verifiesHttpsVersionPublisherSha256AndOwnerBeforeExternalUpdate() {
        val validSha = "a".repeat(64)
        assertTrue(UpdateEvaluationPolicy.isValidSha256OrEmpty(""))
        assertTrue(UpdateEvaluationPolicy.isValidSha256OrEmpty(validSha))
        assertFalse(UpdateEvaluationPolicy.isValidSha256OrEmpty("short_sha"))
        assertFalse(UpdateEvaluationPolicy.isValidSha256OrEmpty("g".repeat(64)))

        val release = UpdateReleaseItem(
            releaseId = "ext_v3",
            type = UpdateNotificationType.APP_UPDATE,
            title = "Aarushi v3.0",
            description = "External verified build",
            versionCode = 3,
            versionName = "3.0",
            downloadUrl = "https://releases.example.com/aarushi-v3.apk",
            publishedBy = "Ashish Patel",
            sha256 = validSha,
        )

        val okReport = UpdateEvaluationPolicy.verifyUpdateRelease(
            item = release,
            installedVersionCode = 2,
            targetUrl = release.downloadUrl,
            requiresOwnerVerification = true,
            isOwnerVerified = true,
        )
        assertTrue(okReport.canProceed)
        assertTrue(okReport.isHttpsVerified)
        assertTrue(okReport.isNonPlayStoreExternal)
        assertEquals("releases.example.com", okReport.hostName)

        val downgradeReport = UpdateEvaluationPolicy.verifyUpdateRelease(
            item = release.copy(versionCode = 1),
            installedVersionCode = 2,
            targetUrl = release.downloadUrl,
            requiresOwnerVerification = false,
            isOwnerVerified = true,
        )
        assertFalse(downgradeReport.isVersionUpgradeValid)
        assertFalse(downgradeReport.canProceed)

        val httpReport = UpdateEvaluationPolicy.verifyUpdateRelease(
            item = release,
            installedVersionCode = 2,
            targetUrl = "http://releases.example.com/aarushi-v3.apk",
            requiresOwnerVerification = false,
            isOwnerVerified = true,
        )
        assertFalse(httpReport.isHttpsVerified)
        assertFalse(httpReport.canProceed)

        val unverifiedOwnerReport = UpdateEvaluationPolicy.verifyUpdateRelease(
            item = release,
            installedVersionCode = 2,
            targetUrl = release.downloadUrl,
            requiresOwnerVerification = true,
            isOwnerVerified = false,
        )
        assertFalse(unverifiedOwnerReport.canProceed)

        val json = UpdateEvaluationPolicy.buildManifestJson(listOf(release))
        val roundTrip = UpdateEvaluationPolicy.parseRemoteManifestJson(json, "com.aistudio.arushivoice.krmxvp")
        assertEquals(1, roundTrip.size)
        assertEquals(validSha, roundTrip[0].sha256)
    }
}

