package com.example.device

import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import java.util.Locale

private const val LAUNCHER_TAG = "AndroidAppLauncher"

/**
 * Result of a real native Android app/intent launch attempt.
 * Strictly distinguishes native installed app launch from web fallbacks,
 * missing apps, and permission/security/background-start failures so
 * Arushi never claims false success.
 */
sealed interface AppLaunchOutcome {
    val appLabel: String

    data class LaunchedNative(
        override val appLabel: String,
        val packageName: String,
        val intentAction: String,
    ) : AppLaunchOutcome

    data class LaunchedSystemAction(
        override val appLabel: String,
        val intentAction: String,
        val resolvedPackage: String?,
    ) : AppLaunchOutcome

    data class OpenedWebFallback(
        override val appLabel: String,
        val url: String,
    ) : AppLaunchOutcome

    data class NotInstalled(
        override val appLabel: String,
        val checkedPackages: List<String>,
        val detail: String,
    ) : AppLaunchOutcome

    data class PermissionOrSecurityError(
        override val appLabel: String,
        val packageName: String?,
        val errorMessage: String,
    ) : AppLaunchOutcome

    data class LaunchFailed(
        override val appLabel: String,
        val packageName: String?,
        val errorMessage: String,
        val lastIntent: Intent? = null,
    ) : AppLaunchOutcome

    val succeeded: Boolean
        get() = this is LaunchedNative || this is LaunchedSystemAction || this is OpenedWebFallback
}

data class InstalledAppMatch(
    val label: String,
    val packageName: String,
    val score: Int,
)

class AndroidAppLauncher(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager

    fun isPackageInstalled(packageName: String): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)
    }

    fun getLaunchIntentFor(packageName: String): Intent? {
        val direct = runCatching { packageManager.getLaunchIntentForPackage(packageName) }.getOrNull()
        if (direct != null) {
            return direct.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            }
        }
        // Fallback: explicitly scan MAIN/LAUNCHER activities for this package
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            setPackage(packageName)
        }
        val resolveInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.queryIntentActivities(
                    mainIntent,
                    PackageManager.ResolveInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.queryIntentActivities(mainIntent, 0)
            }
        }.getOrNull()?.firstOrNull() ?: return null

        return Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            setClassName(resolveInfo.activityInfo.packageName, resolveInfo.activityInfo.name)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        }
    }

    fun listInstalledLaunchableApps(): List<Pair<String, String>> {
        val mainLauncherIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val activities = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.queryIntentActivities(
                    mainLauncherIntent,
                    PackageManager.ResolveInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.queryIntentActivities(mainLauncherIntent, 0)
            }
        }.getOrElse { err ->
            Log.e(LAUNCHER_TAG, "Failed to query launchable apps", err)
            emptyList()
        }
        return activities.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val label = runCatching { info.loadLabel(packageManager).toString().trim() }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            label to pkg
        }.distinctBy { it.second }
    }

    fun launchKnownPackages(
        appLabel: String,
        packages: List<String>,
        searchOrFallbackIntents: List<Intent> = emptyList(),
        allowWebFallbackIntent: Intent? = null,
        onActivityLaunchAttempt: ((Intent) -> Unit)? = null,
    ): AppLaunchOutcome {
        Log.d(LAUNCHER_TAG, "launchKnownPackages label='$appLabel' packages=$packages")

        // 1. Try explicit search/deep-link intents targeting installed packages first
        for (intent in searchOrFallbackIntents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolved = resolveComponentSafely(intent)
            if (resolved != null) {
                val targetPkg = intent.`package` ?: resolved
                val attempt = tryStartIntent(
                    intent = intent,
                    appLabel = appLabel,
                    packageName = targetPkg,
                    isSystemAction = intent.`package` == null && intent.action != Intent.ACTION_VIEW,
                    onActivityLaunchAttempt = onActivityLaunchAttempt,
                )
                if (attempt != null) {
                    return attempt
                }
            } else {
                Log.d(LAUNCHER_TAG, "Intent did not resolve: action=${intent.action} pkg=${intent.`package`} data=${intent.data}")
            }
        }

        // 2. Try each known native package via PackageManager launch intent
        var lastErrorOutcome: AppLaunchOutcome? = null
        for (pkg in packages) {
            val launchIntent = getLaunchIntentFor(pkg)
            if (launchIntent == null) {
                val installed = isPackageInstalled(pkg)
                Log.w(LAUNCHER_TAG, "Package '$pkg' launchIntent=null (installed=$installed)")
                continue
            }
            val outcome = tryStartIntent(
                intent = launchIntent,
                appLabel = appLabel,
                packageName = pkg,
                isSystemAction = false,
                onActivityLaunchAttempt = onActivityLaunchAttempt,
            )
            if (outcome != null && outcome.succeeded) {
                return outcome
            }
            if (outcome != null) {
                lastErrorOutcome = outcome
            }
        }

        // 3. Only if explicitly allowed (e.g. browser/web-only service like Groq)
        if (allowWebFallbackIntent != null) {
            allowWebFallbackIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolvedPkg = resolveComponentSafely(allowWebFallbackIntent)
            if (resolvedPkg != null) {
                val started = runCatching {
                    onActivityLaunchAttempt?.invoke(allowWebFallbackIntent)
                    context.startActivity(allowWebFallbackIntent)
                    true
                }.getOrElse { err ->
                    Log.e(LAUNCHER_TAG, "Web fallback failed for '$appLabel': ${err.javaClass.simpleName}: ${err.message}")
                    false
                }
                if (started) {
                    val url = allowWebFallbackIntent.data?.toString().orEmpty()
                    Log.i(LAUNCHER_TAG, "Opened web fallback for '$appLabel' -> $url (pkg=$resolvedPkg)")
                    return AppLaunchOutcome.OpenedWebFallback(appLabel = appLabel, url = url)
                }
            }
        }

        if (lastErrorOutcome != null) {
            return lastErrorOutcome
        }

        val installedButNoLauncher = packages.firstOrNull { isPackageInstalled(it) }
        val detail = if (installedButNoLauncher != null) {
            "Package $installedButNoLauncher is installed but exposes no launchable activity."
        } else {
            "None of packages $packages are installed on this device."
        }
        Log.w(LAUNCHER_TAG, "NotInstalled for '$appLabel': $detail")
        return AppLaunchOutcome.NotInstalled(
            appLabel = appLabel,
            checkedPackages = packages,
            detail = detail,
        )
    }

    fun launchSystemIntents(
        appLabel: String,
        intents: List<Intent>,
        fallbackPackages: List<String> = emptyList(),
        onActivityLaunchAttempt: ((Intent) -> Unit)? = null,
    ): AppLaunchOutcome {
        Log.d(LAUNCHER_TAG, "launchSystemIntents label='$appLabel' count=${intents.size} fallbackPkgs=$fallbackPackages")
        var lastError: AppLaunchOutcome? = null

        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolvedPkg = resolveComponentSafely(intent)
            if (resolvedPkg == null) {
                Log.d(LAUNCHER_TAG, "System intent unresolved: action=${intent.action} cats=${intent.categories}")
                continue
            }
            val outcome = tryStartIntent(
                intent = intent,
                appLabel = appLabel,
                packageName = resolvedPkg,
                isSystemAction = true,
                onActivityLaunchAttempt = onActivityLaunchAttempt,
            )
            if (outcome != null && outcome.succeeded) return outcome
            if (outcome != null) lastError = outcome
        }

        // Fall back to known OEM package launch intents if system action/category didn't resolve
        if (fallbackPackages.isNotEmpty()) {
            return launchKnownPackages(
                appLabel = appLabel,
                packages = fallbackPackages,
                onActivityLaunchAttempt = onActivityLaunchAttempt,
            )
        }

        return lastError ?: AppLaunchOutcome.NotInstalled(
            appLabel = appLabel,
            checkedPackages = fallbackPackages,
            detail = "No compatible system activity resolved for $appLabel.",
        )
    }

    fun launchBySpokenName(
        spokenAppName: String,
        onActivityLaunchAttempt: ((Intent) -> Unit)? = null,
    ): AppLaunchOutcome {
        val raw = spokenAppName.trim()
        val apps = listInstalledLaunchableApps()
        val best = findBestInstalledMatch(raw, apps)
        if (best == null) {
            Log.w(LAUNCHER_TAG, "No installed launcher app matched spoken name='$raw' (scanned ${apps.size} apps)")
            return AppLaunchOutcome.NotInstalled(
                appLabel = raw,
                checkedPackages = emptyList(),
                detail = "No installed app matched \"$raw\" among ${apps.size} visible launcher apps.",
            )
        }

        Log.d(LAUNCHER_TAG, "Matched spoken '$raw' -> '${best.label}' (${best.packageName}, score=${best.score})")
        val launchIntent = getLaunchIntentFor(best.packageName)
            ?: return AppLaunchOutcome.LaunchFailed(
                appLabel = best.label,
                packageName = best.packageName,
                errorMessage = "PackageManager returned null launch intent for ${best.packageName}.",
            )

        return tryStartIntent(
            intent = launchIntent,
            appLabel = best.label,
            packageName = best.packageName,
            isSystemAction = false,
            onActivityLaunchAttempt = onActivityLaunchAttempt,
        ) ?: AppLaunchOutcome.LaunchFailed(
            appLabel = best.label,
            packageName = best.packageName,
            errorMessage = "Unable to launch ${best.label}.",
            lastIntent = launchIntent,
        )
    }

    fun resolveComponentSafely(intent: Intent): String? {
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.resolveActivity(intent, 0)
            }
            info?.activityInfo?.packageName
        }.onFailure { err ->
            Log.w(LAUNCHER_TAG, "resolveActivity error for action=${intent.action}: ${err.message}")
        }.getOrNull()
    }

    private fun tryStartIntent(
        intent: Intent,
        appLabel: String,
        packageName: String?,
        isSystemAction: Boolean,
        onActivityLaunchAttempt: ((Intent) -> Unit)?,
    ): AppLaunchOutcome? {
        return try {
            onActivityLaunchAttempt?.invoke(intent)
            context.startActivity(intent)
            val action = intent.action ?: Intent.ACTION_MAIN
            Log.i(LAUNCHER_TAG, "Successfully started '$appLabel' (pkg=$packageName, action=$action)")
            if (isSystemAction) {
                AppLaunchOutcome.LaunchedSystemAction(
                    appLabel = appLabel,
                    intentAction = action,
                    resolvedPackage = packageName,
                )
            } else {
                AppLaunchOutcome.LaunchedNative(
                    appLabel = appLabel,
                    packageName = packageName.orEmpty(),
                    intentAction = action,
                )
            }
        } catch (e: ActivityNotFoundException) {
            Log.e(LAUNCHER_TAG, "ActivityNotFoundException for '$appLabel' (pkg=$packageName): ${e.message}", e)
            null
        } catch (e: SecurityException) {
            Log.e(LAUNCHER_TAG, "SecurityException for '$appLabel' (pkg=$packageName): ${e.message}", e)
            AppLaunchOutcome.PermissionOrSecurityError(
                appLabel = appLabel,
                packageName = packageName,
                errorMessage = e.localizedMessage ?: "Permission denied by Android system.",
            )
        } catch (e: Exception) {
            Log.e(LAUNCHER_TAG, "Launch failed for '$appLabel' (pkg=$packageName): ${e.javaClass.simpleName}: ${e.message}", e)
            AppLaunchOutcome.LaunchFailed(
                appLabel = appLabel,
                packageName = packageName,
                errorMessage = e.localizedMessage ?: e.javaClass.simpleName,
                lastIntent = intent,
            )
        }
    }

    companion object {
        fun isIgnoringBatteryOptimizations(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
            return runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }
                .getOrDefault(false)
        }

        fun isVivoFamilyDevice(
            manufacturer: String = Build.MANUFACTURER.orEmpty(),
            brand: String = Build.BRAND.orEmpty(),
        ): Boolean {
            val combined = "${manufacturer.lowercase(Locale.ROOT)} ${brand.lowercase(Locale.ROOT)}"
            return combined.contains("vivo") || combined.contains("iqoo")
        }

        fun buildBatteryOptimizationSettingsIntent(context: Context): Intent {
            val ignoreIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (ignoreIntent.resolveActivity(context.packageManager) != null) {
                return ignoreIntent
            }
            return Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        /**
         * Ordered background power / autostart settings candidates tailored for Vivo Y21 5G
         * (Funtouch OS / OriginOS) with safe fallbacks to standard Android battery and app info screens.
         */
        fun buildOemBackgroundSettingsIntents(
            context: Context,
            isVivo: Boolean = isVivoFamilyDevice(),
        ): List<Intent> {
            val intents = mutableListOf<Intent>()
            if (isVivo) {
                val vivoComponents = listOf(
                    "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
                    "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager",
                    "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
                )
                vivoComponents.forEach { (pkg, cls) ->
                    intents += Intent().apply {
                        setClassName(pkg, cls)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
            }
            intents += Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            intents += Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return intents
        }

        fun openOemBackgroundSettings(context: Context): Boolean {
            buildOemBackgroundSettingsIntents(context).forEach { candidate ->
                val opened = runCatching {
                    context.startActivity(candidate)
                    true
                }.getOrDefault(false)
                if (opened) return true
            }
            return false
        }

        fun isAppInForeground(context: Context): Boolean {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
            val myPkg = context.packageName
            return runCatching {
                am.runningAppProcesses?.any { proc ->
                    proc.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND &&
                        proc.processName == myPkg
                } == true
            }.getOrDefault(false)
        }

        /**
         * Pure scoring matcher suitable for unit testing without Android framework mocks.
         */
        fun findBestInstalledMatch(
            spokenQuery: String,
            installedApps: List<Pair<String, String>>,
        ): InstalledAppMatch? {
            val normalizedQuery = normalizeAppName(spokenQuery)
            if (normalizedQuery.length < 2) return null
            val queryTokens = normalizedQuery.split(' ').filter { it.isNotBlank() }

            return installedApps.mapNotNull { (label, pkg) ->
                val normalizedLabel = normalizeAppName(label)
                if (normalizedLabel.isBlank()) return@mapNotNull null
                val score = when {
                    normalizedLabel == normalizedQuery -> 100
                    normalizedLabel.replace(" ", "") == normalizedQuery.replace(" ", "") -> 95
                    normalizedLabel.startsWith(normalizedQuery) -> 85
                    normalizedQuery.startsWith(normalizedLabel) && normalizedLabel.length >= 3 -> 78
                    Regex("(^|\\s)${Regex.escape(normalizedQuery)}(\\s|$)").containsMatchIn(normalizedLabel) -> 75
                    queryTokens.isNotEmpty() && queryTokens.all { tok -> normalizedLabel.contains(tok) } -> 68
                    normalizedLabel.contains(normalizedQuery) && normalizedQuery.length >= 4 -> 58
                    normalizedQuery.contains(normalizedLabel) && normalizedLabel.length >= 4 -> 52
                    else -> 0
                }
                if (score > 0) InstalledAppMatch(label = label, packageName = pkg, score = score) else null
            }.maxWithOrNull(compareBy<InstalledAppMatch> { it.score }.thenBy { it.label.length })
        }

        private fun normalizeAppName(raw: String): String {
            return raw.trim()
                .lowercase(Locale.ROOT)
                .replace(Regex("[^\\p{L}\\p{N}\\s]+"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        fun buildCameraIntents(): List<Intent> = listOf(
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE),
            Intent(MediaStore.ACTION_IMAGE_CAPTURE),
        )

        fun buildSettingsIntent(): List<Intent> = listOf(
            Intent(Settings.ACTION_SETTINGS),
        )

        fun buildClockIntents(): List<Intent> = listOf(
            Intent(AlarmClock.ACTION_SHOW_ALARMS),
        )
    }
}
