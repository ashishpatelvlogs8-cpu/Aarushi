package com.example.ui

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.util.Locale
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.WidgetLaunchRequest
import com.example.ui.components.OwnerLockdownOverlay
import com.example.ui.components.PinSetupBottomSheet
import com.example.ui.components.PlayUpdateReadyBanner
import com.example.ui.components.UpdateAvailableDialog
import com.example.ui.components.VoiceBiometricEnrollSheet
import com.example.ui.components.VoiceBiometricVerifySheet
import com.example.ui.screens.AccountProfileScreen
import com.example.ui.screens.AdminUpdateScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AssistantSettingsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CreativeStudioScreen
import com.example.ui.screens.HelpSupportScreen
import com.example.ui.screens.HudScreen
import com.example.ui.screens.LogsScreen
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.RoutinesScreen
import com.example.ui.screens.SecuritySettingsScreen
import com.example.BuildConfig
import com.example.ui.screens.SystemsScreen
import com.example.ui.screens.VoiceRoomsScreen
import com.example.ui.theme.ArushiTheme
import com.example.ui.theme.LocalHudAccents
import com.example.ui.components.VerifiedUpdateChooserDialog
import com.example.update.PlayInAppUpdateChecker
import com.example.update.UpdateEvaluationPolicy
import com.example.update.UpdateNotificationManager
import com.example.update.UpdateNotificationType
import com.example.update.UpdateReleaseItem
import com.example.update.UpdateSource
import com.example.widget.WidgetIntentContract
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus

const val ROUTE_HUD = "hud"
const val ROUTE_CREATIVE = "creative"
const val ROUTE_ROUTINES = "routines"
const val ROUTE_LOGS = "logs"
const val ROUTE_ANALYTICS = "analytics"
const val ROUTE_SYSTEMS = "systems"
const val ROUTE_SECURITY = "security"
const val ROUTE_PRIVACY = "privacy"
const val ROUTE_HELP = "help"
const val ROUTE_ADMIN_UPDATES = "admin_updates"
const val ROUTE_ASSISTANT_SETTINGS = "assistant_settings"
const val ROUTE_ACCOUNT = "account"
const val ROUTE_VOICE_ROOMS = "voice_rooms"

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val ArushiNavTabs = listOf(
    NavTab(
        route = ROUTE_HUD,
        labelRes = R.string.nav_hud,
        selectedIcon = Icons.Filled.GraphicEq,
        unselectedIcon = Icons.Outlined.GraphicEq,
        testTag = "nav_tab_hud",
    ),
    NavTab(
        route = ROUTE_CREATIVE,
        labelRes = R.string.nav_creative,
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_tab_creative",
    ),
    NavTab(
        route = ROUTE_ROUTINES,
        labelRes = R.string.nav_routines,
        selectedIcon = Icons.Filled.PlaylistPlay,
        unselectedIcon = Icons.Outlined.PlaylistPlay,
        testTag = "nav_tab_routines",
    ),
    NavTab(
        route = ROUTE_LOGS,
        labelRes = R.string.nav_logs,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_tab_logs",
    ),
    NavTab(
        route = ROUTE_ANALYTICS,
        labelRes = R.string.nav_analytics,
        selectedIcon = Icons.Filled.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
        testTag = "nav_tab_analytics",
    ),
    NavTab(
        route = ROUTE_SYSTEMS,
        labelRes = R.string.nav_systems,
        selectedIcon = Icons.Filled.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        testTag = "nav_tab_systems",
    ),
)

@Composable
fun ArushiApp(
    widgetLaunchRequest: WidgetLaunchRequest? = null,
    onConsumeWidgetRequest: () -> Unit = {},
    viewModel: ArushiViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val creativeState by viewModel.creativeUiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasContactsPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_CONTACTS,
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasPhoneStatePermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_PHONE_STATE,
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasCallScreeningRole by remember {
        mutableStateOf(hasCallScreeningRoleHeld(context))
    }
    var hasNotificationPermission by remember {
        mutableStateOf(UpdateNotificationManager.hasNotificationPermission(context))
    }
    var micPermissionDeniedOnce by remember { mutableStateOf(false) }
    var pendingVerifiedUpdateItem by remember { mutableStateOf<UpdateReleaseItem?>(null) }

    val appUpdateManager = remember(context) {
        AppUpdateManagerFactory.create(context.applicationContext)
    }

    val playUpdateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) {
        viewModel.refreshPlayUpdateState()
    }

    DisposableEffect(appUpdateManager) {
        val listener = InstallStateUpdatedListener { installState ->
            if (installState.installStatus() == InstallStatus.DOWNLOADED) {
                viewModel.refreshPlayUpdateState()
            }
        }
        runCatching { appUpdateManager.registerListener(listener) }
        onDispose {
            runCatching { appUpdateManager.unregisterListener(listener) }
        }
    }

    LaunchedEffect(uiState.updateSnapshot.playInProgressInfo) {
        val inProgress = uiState.updateSnapshot.playInProgressInfo ?: return@LaunchedEffect
        PlayInAppUpdateChecker.launchUpdateFlow(
            manager = appUpdateManager,
            info = inProgress,
            launcher = playUpdateLauncher,
            preferredType = AppUpdateType.IMMEDIATE,
        )
    }

    val triggerUpdateNow: (UpdateReleaseItem) -> Unit = { release ->
        pendingVerifiedUpdateItem = release
    }

    LaunchedEffect(hasMicPermission) {
        val isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        viewModel.updateVoiceEnvironment(inForeground = isResumed, hasMicPermission = hasMicPermission)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                    hasMicPermission = granted
                    hasContactsPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_CONTACTS,
                    ) == PackageManager.PERMISSION_GRANTED
                    hasPhoneStatePermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_PHONE_STATE,
                    ) == PackageManager.PERMISSION_GRANTED
                    hasCallScreeningRole = hasCallScreeningRoleHeld(context)
                    hasNotificationPermission = UpdateNotificationManager.hasNotificationPermission(context)
                    if (granted) micPermissionDeniedOnce = false
                    viewModel.updateVoiceEnvironment(inForeground = true, hasMicPermission = granted)
                    viewModel.checkForUpdatesIfStale()
                }

                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.updateVoiceEnvironment(inForeground = false, hasMicPermission = hasMicPermission)
                }

                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotificationPermission = granted || UpdateNotificationManager.hasNotificationPermission(context)
    }

    val requestNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMicPermission = granted
        micPermissionDeniedOnce = !granted
        viewModel.updateVoiceEnvironment(inForeground = true, hasMicPermission = granted)
        if (granted) {
            viewModel.startListeningIfPermitted()
        }
    }

    val requestMicPermission: () -> Unit = {
        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    val wakeWordPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val micGranted = results[Manifest.permission.RECORD_AUDIO]
            ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
        hasMicPermission = micGranted
        micPermissionDeniedOnce = !micGranted
        viewModel.updateVoiceEnvironment(inForeground = true, hasMicPermission = micGranted)
        if (micGranted) {
            viewModel.setWakeWordEnabled(
                enabled = true,
                hasMicPermission = true,
                requestWakeWordPermissions = {},
            )
        }
    }

    val requestWakeWordPermissions: () -> Unit = {
        val perms = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        wakeWordPermissionsLauncher.launch(perms)
    }

    val contactsCallPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val contactsGranted = results[Manifest.permission.READ_CONTACTS]
            ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED)
        val phoneGranted = results[Manifest.permission.READ_PHONE_STATE]
            ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED)
        hasContactsPermission = contactsGranted
        hasPhoneStatePermission = phoneGranted
        viewModel.onContactsPermissionResult(contactsGranted)
    }

    val requestContactsCallPermissions: () -> Unit = {
        contactsCallPermissionsLauncher.launch(
            arrayOf(
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.CALL_PHONE,
            ),
        )
    }

    val requestPhoneAndContactsPermissions: () -> Unit = {
        contactsCallPermissionsLauncher.launch(
            arrayOf(
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.CALL_PHONE,
            ),
        )
    }

    val callScreeningRoleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        hasCallScreeningRole = hasCallScreeningRoleHeld(context)
    }

    val requestCallScreeningRole: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) &&
                !roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
            ) {
                runCatching {
                    callScreeningRoleLauncher.launch(
                        roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING),
                    )
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.contactsPermissionRequests.collect {
            requestContactsCallPermissions()
        }
    }

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        viewModel.refreshDeviceAdminStatus()
    }

    val launchDeviceAdminSetup: () -> Unit = {
        runCatching {
            deviceAdminLauncher.launch(viewModel.buildEnableDeviceAdminIntent())
        }
    }

    val openAppSettings: () -> Unit = {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(widgetLaunchRequest?.requestId) {
        val req = widgetLaunchRequest ?: return@LaunchedEffect
        navigateToTab(ROUTE_HUD)
        when (req.action) {
            WidgetIntentContract.ACTION_VOICE_ACTIVATE -> {
                viewModel.activateVoiceFromWidget(
                    hasMicPermission = hasMicPermission,
                    requestMicPermission = requestMicPermission,
                )
            }

            WidgetIntentContract.ACTION_WAKE_TOGGLE -> {
                viewModel.toggleWakeWordMode(
                    hasMicPermission = hasMicPermission,
                    requestWakeWordPermissions = requestWakeWordPermissions,
                )
            }
        }
        onConsumeWidgetRequest()
    }

    val baseConfiguration = LocalConfiguration.current
    val targetLocale = remember(uiState.preferences.appLanguage) {
        Locale.forLanguageTag(uiState.preferences.appLanguage.recognitionTag)
    }
    val localizedContext = remember(context, baseConfiguration, targetLocale) {
        val config = Configuration(baseConfiguration).apply {
            setLocale(targetLocale)
            setLayoutDirection(targetLocale)
        }
        context.createConfigurationContext(config)
    }
    val localizedConfiguration = localizedContext.resources.configuration

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var showPreAuthPrivacy by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfiguration,
    ) {
        ArushiTheme(
            darkTheme = uiState.preferences.darkHudTheme,
            hudTheme = uiState.preferences.hudTheme,
        ) {
            if (currentUser == null) {
                if (showPreAuthPrivacy) {
                    PrivacyPolicyScreen(
                        appLanguage = uiState.preferences.appLanguage,
                        onBack = { showPreAuthPrivacy = false },
                        onOpenHelpSupport = { showPreAuthPrivacy = false },
                    )
                } else {
                    AuthScreen(
                        onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                        onOpenPrivacyPolicy = { showPreAuthPrivacy = true },
                    )
                }
            } else {
            val signedInUid = currentUser!!.uid
            androidx.compose.runtime.key(signedInUid) {
            val cloudViewModel: CloudAccountViewModel = viewModel(
                key = signedInUid,
                factory = viewModelFactory {
                    initializer { CloudAccountViewModel.create(context.applicationContext, signedInUid) }
                },
            )
            val cloudProfileState by cloudViewModel.profileState.collectAsStateWithLifecycle()
            val openRoomsState by cloudViewModel.openRoomsState.collectAsStateWithLifecycle()
            val participantsState by cloudViewModel.activeParticipantsState.collectAsStateWithLifecycle()
            val cloudActionState by cloudViewModel.actionState.collectAsStateWithLifecycle()

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 840.dp
            val showNavChrome = currentDestination?.route !in setOf(
                ROUTE_SECURITY,
                ROUTE_PRIVACY,
                ROUTE_HELP,
                ROUTE_ADMIN_UPDATES,
                ROUTE_ASSISTANT_SETTINGS,
                ROUTE_ACCOUNT,
                ROUTE_VOICE_ROOMS,
            )

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (showNavChrome && !useNavigationRail) {
                        NavigationBar(
                            containerColor = LocalHudAccents.current.navBarContainer,
                        ) {
                            ArushiNavTabs.forEach { tab ->
                                val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(tab.labelRes),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    modifier = Modifier.testTag(tab.testTag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (showNavChrome && useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            ArushiNavTabs.forEach { tab ->
                                val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(tab.labelRes),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    modifier = Modifier.testTag(tab.testTag),
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_HUD,
                        modifier = Modifier.weight(1f),
                    ) {
                        composable(ROUTE_HUD) {
                            HudScreen(
                                state = uiState,
                                hasMicPermission = hasMicPermission,
                                showOpenSettings = micPermissionDeniedOnce && !hasMicPermission,
                                onRequestMicPermission = requestMicPermission,
                                onOpenAppSettings = openAppSettings,
                                onCoreTapped = {
                                    viewModel.onCoreTapped(
                                        hasMicPermission = hasMicPermission,
                                        requestMicPermission = requestMicPermission,
                                    )
                                },
                                onToggleHandsFree = {
                                    viewModel.toggleHandsFreeMode(
                                        hasMicPermission = hasMicPermission,
                                        requestMicPermission = requestMicPermission,
                                    )
                                },
                                onToggleContinuousConversation = viewModel::toggleContinuousConversationMode,
                                onEndFollowUpConversation = viewModel::endFollowUpConversation,
                                onToggleWakeWord = {
                                    viewModel.toggleWakeWordMode(
                                        hasMicPermission = hasMicPermission,
                                        requestWakeWordPermissions = requestWakeWordPermissions,
                                    )
                                },
                                onSubmitCommand = { viewModel.submitCommand(it) },
                                onToggleFlashlight = viewModel::toggleFlashlightQuick,
                                onToggleAutoSpeak = viewModel::toggleAutoSpeak,
                                onToggleLanguage = viewModel::toggleAppLanguage,
                                onSetAppLanguage = viewModel::setAppLanguage,
                                onSetSpeechRate = viewModel::setSpeechRate,
                                onSetVoicePitch = viewModel::setVoicePitch,
                                onSetVoiceVolume = viewModel::setVoiceVolume,
                                onSetPreferFemaleVoice = viewModel::setPreferFemaleVoice,
                                onSetPreferredVoice = viewModel::setPreferredVoice,
                                onSetWakeWordPhrase = viewModel::setWakeWordPhrase,
                                onSetReactorTheme = viewModel::setReactorTheme,
                                onSetHudTheme = viewModel::setHudTheme,
                                onSetSyncReactorWithHudTheme = viewModel::setSyncReactorWithHudTheme,
                                onSetDarkHudTheme = viewModel::setDarkHudTheme,
                                onRefreshVoices = viewModel::refreshAvailableVoices,
                                onResetVoiceSettings = viewModel::resetVoiceSettings,
                                onTestVoice = viewModel::testVoice,
                                onReplayVoice = viewModel::speakMessage,
                                onStopSpeaking = viewModel::stopSpeaking,
                                onDismissVoiceError = viewModel::dismissVoiceError,
                                onAddShortcut = viewModel::addShortcut,
                                onUpdateShortcut = viewModel::updateShortcut,
                                onDeleteShortcut = viewModel::deleteShortcut,
                                onMoveShortcut = viewModel::moveShortcut,
                                onResetShortcuts = viewModel::resetDefaultShortcuts,
                                onSecurityBadgeTapped = viewModel::onHudSecurityBadgeTapped,
                                onOpenSecuritySettings = {
                                    navController.navigate(ROUTE_SECURITY) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenAssistantSettings = {
                                    navController.navigate(ROUTE_ASSISTANT_SETTINGS) {
                                        launchSingleTop = true
                                    }
                                },
                                onCancelRoutine = viewModel::cancelRunningRoutine,
                                onOpenRoutines = { navigateToTab(ROUTE_ROUTINES) },
                                onToggleMute = {
                                    viewModel.toggleMuteListening(
                                        hasMicPermission = hasMicPermission,
                                        requestWakeWordPermissions = requestWakeWordPermissions,
                                    )
                                },
                                onEndOrStartSession = {
                                    viewModel.endOrStartVoiceSession(
                                        hasMicPermission = hasMicPermission,
                                        requestWakeWordPermissions = requestWakeWordPermissions,
                                    )
                                },
                                onMinimizeApp = {
                                    viewModel.ensureBackgroundArmedBeforeMinimize(
                                        hasMicPermission = hasMicPermission,
                                        requestWakeWordPermissions = requestWakeWordPermissions,
                                        onReadyToMinimize = {
                                            context.findActivity()?.moveTaskToBack(true)
                                        },
                                    )
                                },
                                onUpdateNowClicked = triggerUpdateNow,
                                onDismissUpdateBanner = viewModel::dismissUpdateBanner,
                                onSelectVoiceAssistantMode = viewModel::setVoiceAssistantMode,
                                onDeleteMessage = viewModel::deleteMessage,
                                onClearHistory = viewModel::clearHistory,
                            )
                        }

                        composable(ROUTE_CREATIVE) {
                            CreativeStudioScreen(
                                studioState = creativeState,
                                voiceState = uiState.voiceState,
                                onSelectKind = viewModel::selectCreativeKind,
                                onSelectCategory = viewModel::selectCreativeCategory,
                                onSelectContentLanguage = viewModel::setCreativeLanguage,
                                onCustomTopicChange = viewModel::updateCreativeCustomTopic,
                                onGenerateWithAi = viewModel::generateCreativeWithAi,
                                onNextPreloaded = viewModel::nextPreloadedCreativeEntry,
                                onSelectEntry = viewModel::selectPreloadedCreativeEntry,
                                onSpeakText = viewModel::speakMessage,
                                onStopSpeaking = viewModel::stopSpeaking,
                                onToggleAutoSpeak = viewModel::toggleCreativeAutoSpeak,
                                onSaveEntryToNotes = viewModel::saveCreativeEntryToNotes,
                                onDismissNotice = viewModel::dismissCreativeNotice,
                            )
                        }

                        composable(ROUTE_ROUTINES) {
                            RoutinesScreen(
                                state = uiState,
                                onRunRoutine = { routineId ->
                                    viewModel.runRoutine(routineId)
                                    navigateToTab(ROUTE_HUD)
                                },
                                onCancelRunningRoutine = viewModel::cancelRunningRoutine,
                                onToggleRoutineEnabled = viewModel::toggleRoutineEnabled,
                                onSaveRoutine = viewModel::saveRoutine,
                                onDeleteRoutine = viewModel::deleteRoutine,
                                onResetDefaultRoutines = viewModel::resetDefaultRoutines,
                                onSaveReminder = viewModel::saveReminder,
                                onToggleReminderCompleted = viewModel::toggleReminderCompleted,
                                onToggleReminderEnabled = viewModel::toggleReminderEnabled,
                                onDeleteReminder = viewModel::deleteReminder,
                                onResetDailyPlanDay = viewModel::resetDailyPlanDay,
                                onAskAiPlanDay = { prompt ->
                                    viewModel.submitCommand(prompt)
                                    navigateToTab(ROUTE_HUD)
                                },
                            )
                        }

                        composable(ROUTE_LOGS) {
                            LogsScreen(
                                state = uiState,
                                onSearchQueryChange = viewModel::setHistorySearchQuery,
                                onFilterTypeSelected = viewModel::setHistoryFilterType,
                                onTimeRangeSelected = viewModel::setHistoryTimeRange,
                                onToggleSortOrder = viewModel::toggleHistorySortOrder,
                                onResetFilters = viewModel::resetHistoryFilters,
                                onReplayVoice = viewModel::speakMessage,
                                onRerunCommand = { commandText ->
                                    viewModel.submitCommand(commandText)
                                    navigateToTab(ROUTE_HUD)
                                },
                                onDeleteMessage = viewModel::deleteMessage,
                                onClearHistory = viewModel::clearHistory,
                                onSaveNote = viewModel::saveManualNote,
                                onDeleteNote = viewModel::deleteNote,
                            )
                        }

                        composable(ROUTE_ANALYTICS) {
                            AnalyticsScreen(
                                state = uiState,
                                onRunCommand = { commandText ->
                                    viewModel.submitCommand(commandText)
                                    navigateToTab(ROUTE_HUD)
                                },
                            )
                        }

                        composable(ROUTE_SYSTEMS) {
                            SystemsScreen(
                                state = uiState,
                                hasContactsPermission = hasContactsPermission,
                                hasPhoneStatePermission = hasPhoneStatePermission,
                                hasCallScreeningRole = hasCallScreeningRole,
                                onRequestContactsPermission = requestContactsCallPermissions,
                                onRequestPhonePermissions = requestPhoneAndContactsPermissions,
                                onRequestCallScreeningRole = requestCallScreeningRole,
                                onRefreshTelemetry = viewModel::refreshTelemetry,
                                onToggleFlashlight = viewModel::toggleFlashlightQuick,
                                onToggleAutoSpeak = viewModel::toggleAutoSpeak,
                                onSetIncomingCallAnnouncement = viewModel::setIncomingCallAnnouncementEnabled,
                                onSetCallAnnouncementTiming = viewModel::setCallAnnouncementTiming,
                                onSetAppLaunchAnnouncement = viewModel::setAppLaunchAnnouncementEnabled,
                                onSetBeepSoundEnabled = viewModel::setBeepSoundEnabled,
                                onSetShayariModeEnabled = viewModel::setShayariModeEnabled,
                                onSetStoryModeEnabled = viewModel::setStoryModeEnabled,
                                onSetJokeModeEnabled = viewModel::setJokeModeEnabled,
                                onSetPreferFemaleVoice = viewModel::setPreferFemaleVoice,
                                onSetVoiceVolume = viewModel::setVoiceVolume,
                                onSetAppLanguage = viewModel::setAppLanguage,
                                onSetHandsFreeMode = { enabled ->
                                    viewModel.setHandsFreeMode(
                                        enabled = enabled,
                                        hasMicPermission = hasMicPermission,
                                        requestMicPermission = requestMicPermission,
                                    )
                                },
                                onSetContinuousConversationMode = viewModel::setContinuousConversationMode,
                                onSetWakeWordEnabled = { enabled ->
                                    viewModel.setWakeWordEnabled(
                                        enabled = enabled,
                                        hasMicPermission = hasMicPermission,
                                        requestWakeWordPermissions = requestWakeWordPermissions,
                                    )
                                },
                                onSetWakeWordPhrase = viewModel::setWakeWordPhrase,
                                onSetWakeWordOfflineMode = viewModel::setWakeWordOfflineMode,
                                onRefreshOfflineWakeSupport = viewModel::refreshOfflineWakeSupport,
                                onDownloadOfflineWakeModel = viewModel::downloadOfflineWakeModel,
                                onSetSpeechRate = viewModel::setSpeechRate,
                                onSetVoicePitch = viewModel::setVoicePitch,
                                onSetPreferredVoice = viewModel::setPreferredVoice,
                                onRefreshVoices = viewModel::refreshAvailableVoices,
                                onResetVoiceSettings = viewModel::resetVoiceSettings,
                                onSetPersonaStyle = viewModel::setPersonaStyle,
                                onSetReactorTheme = viewModel::setReactorTheme,
                                onSetHudTheme = viewModel::setHudTheme,
                                onSetSyncReactorWithHudTheme = viewModel::setSyncReactorWithHudTheme,
                                onSetHapticFeedback = viewModel::setHapticFeedback,
                                onSetDarkHudTheme = viewModel::setDarkHudTheme,
                                onTestVoice = viewModel::testVoice,
                                onToggleBiometricLock = viewModel::setBiometricLockEnabled,
                                onToggleOwnerOnlyMode = viewModel::setOwnerOnlyModeEnabled,
                                onEnableDeviceAdmin = launchDeviceAdminSetup,
                                onOpenPinSetup = viewModel::openPinSetupSheet,
                                onRemovePin = viewModel::removeFallbackPin,
                                onOpenBiometricEnrollment = viewModel::openBiometricEnrollment,
                                onTestBiometricVerify = viewModel::openBiometricVerifyForTest,
                                onLockBiometricSession = viewModel::lockBiometricSession,
                                onDeleteVoiceprint = viewModel::deleteVoiceprint,
                                onSelectBiometricSensitivity = viewModel::setBiometricSensitivity,
                                onSelectBiometricTimeout = viewModel::setBiometricTimeout,
                                onOpenSecuritySettings = {
                                    navController.navigate(ROUTE_SECURITY) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenAssistantSettings = {
                                    navController.navigate(ROUTE_ASSISTANT_SETTINGS) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenAccountProfile = {
                                    navController.navigate(ROUTE_ACCOUNT) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenVoiceRooms = {
                                    navController.navigate(ROUTE_VOICE_ROOMS) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenPrivacyPolicy = {
                                    navController.navigate(ROUTE_PRIVACY) {
                                        launchSingleTop = true
                                    }
                                },
                                onOpenHelpSupport = {
                                    navController.navigate(ROUTE_HELP) {
                                        launchSingleTop = true
                                    }
                                },
                                onRunExampleCommand = { phrase ->
                                    viewModel.submitCommand(phrase)
                                    navigateToTab(ROUTE_HUD)
                                },
                                hasNotificationPermission = hasNotificationPermission,
                                onRequestNotificationPermission = requestNotificationPermission,
                                onSetNewFeatureNotifications = viewModel::setNewFeatureNotificationsEnabled,
                                onSetAppUpdateNotifications = viewModel::setAppUpdateNotificationsEnabled,
                                onSetImportantAnnouncements = viewModel::setImportantAnnouncementsEnabled,
                                onCheckForUpdatesNow = viewModel::checkForUpdatesNow,
                                onOpenAdminUpdates = {
                                    navController.navigate(ROUTE_ADMIN_UPDATES) {
                                        launchSingleTop = true
                                    }
                                },
                                onSaveUpdateFeedConfig = viewModel::saveUpdateFeedConfig,
                                onOpenAnyAppUpdate = {
                                    val candidate = uiState.updateSnapshot.activeVersionUpdate
                                        ?: uiState.updateSnapshot.activeSecurityBanner
                                        ?: UpdateReleaseItem(
                                            releaseId = "manual_external_update",
                                            type = UpdateNotificationType.APP_UPDATE,
                                            title = context.getString(R.string.update_verify_dialog_title),
                                            description = "",
                                            versionCode = 0,
                                            versionName = BuildConfig.VERSION_NAME,
                                            downloadUrl = UpdateEvaluationPolicy.defaultApkPureUrl(context.packageName),
                                            source = UpdateSource.LOCAL_ADMIN,
                                        )
                                    pendingVerifiedUpdateItem = candidate
                                },
                                onSelectVoiceAssistantMode = viewModel::setVoiceAssistantMode,
                            )
                        }

                        composable(ROUTE_SECURITY) {
                            SecuritySettingsScreen(
                                state = uiState,
                                onBack = { navController.popBackStack() },
                                onToggleBiometricLock = viewModel::setBiometricLockEnabled,
                                onToggleOwnerOnlyMode = viewModel::setOwnerOnlyModeEnabled,
                                onEnableDeviceAdmin = launchDeviceAdminSetup,
                                onOpenEnrollment = viewModel::openBiometricEnrollment,
                                onTestVerify = viewModel::openBiometricVerifyForTest,
                                onLockNow = viewModel::lockBiometricSession,
                                onDeleteVoiceprint = viewModel::deleteVoiceprint,
                                onSelectSensitivity = viewModel::setBiometricSensitivity,
                                onSetMatchThreshold = viewModel::setBiometricMatchThreshold,
                                onSelectTimeout = viewModel::setBiometricTimeout,
                                onOpenPinSetup = viewModel::openPinSetupSheet,
                                onRecoverPinViaVoiceprint = viewModel::recoverPinViaVoiceprint,
                                onRemovePin = viewModel::removeFallbackPin,
                                onSetAllowPinOnVoiceFail = viewModel::setAllowPinOnVoiceFail,
                                onSetAllowPinWhenOffline = viewModel::setAllowPinWhenOffline,
                                onSetStrangerWarningLimit = viewModel::setStrangerWarningLimit,
                                onResetUnauthorizedStrikes = viewModel::resetUnauthorizedStrikes,
                            )
                        }

                        composable(ROUTE_PRIVACY) {
                            PrivacyPolicyScreen(
                                appLanguage = uiState.preferences.appLanguage,
                                onBack = { navController.popBackStack() },
                                onOpenHelpSupport = {
                                    navController.navigate(ROUTE_HELP) {
                                        launchSingleTop = true
                                    }
                                },
                            )
                        }

                        composable(ROUTE_HELP) {
                            HelpSupportScreen(
                                onBack = { navController.popBackStack() },
                                onAskArushi = { queryText ->
                                    viewModel.submitCommand(queryText)
                                    navigateToTab(ROUTE_HUD)
                                },
                                onOpenPrivacyPolicy = {
                                    navController.navigate(ROUTE_PRIVACY) {
                                        launchSingleTop = true
                                    }
                                },
                            )
                        }

                        composable(ROUTE_ADMIN_UPDATES) {
                            AdminUpdateScreen(
                                state = uiState,
                                onBack = { navController.popBackStack() },
                                onPublishUpdate = viewModel::publishAdminUpdate,
                                onSaveFeedConfig = viewModel::saveUpdateFeedConfig,
                                onNotifyAgain = viewModel::notifyAnnouncementAgain,
                                onDeleteAnnouncement = viewModel::deleteAnnouncement,
                                onExportManifestJson = viewModel::exportUpdateManifestJson,
                            )
                        }

                        composable(ROUTE_ASSISTANT_SETTINGS) {
                            AssistantSettingsScreen(
                                state = uiState,
                                onBack = { navController.popBackStack() },
                                onSetAssistantName = viewModel::setAssistantName,
                                onSetWakeWordPhrase = viewModel::setWakeWordPhrase,
                                onSetPersonaStyle = viewModel::setPersonaStyle,
                                onSetPersonalityPrompt = viewModel::setPersonalityPrompt,
                                onResetAssistantProfile = viewModel::resetAssistantProfileDefaults,
                                onSetAppLanguage = viewModel::setAppLanguage,
                                onSelectVoiceAssistantMode = viewModel::setVoiceAssistantMode,
                                onSetSpeechRate = viewModel::setSpeechRate,
                                onSetVoicePitch = viewModel::setVoicePitch,
                                onSetVoiceVolume = viewModel::setVoiceVolume,
                                onSetPreferFemaleVoice = viewModel::setPreferFemaleVoice,
                                onSetPreferredVoice = viewModel::setPreferredVoice,
                                onRefreshVoices = viewModel::refreshAvailableVoices,
                                onResetVoiceSettings = viewModel::resetVoiceSettings,
                                onTestVoice = viewModel::testVoice,
                            )
                        }

                        composable(ROUTE_ACCOUNT) {
                            AccountProfileScreen(
                                profileState = cloudProfileState,
                                actionState = cloudActionState,
                                onSaveProfile = cloudViewModel::updateProfile,
                                onVerifyAccessKey = cloudViewModel::verifyAccessKey,
                                onOpenVoiceRooms = {
                                    navController.navigate(ROUTE_VOICE_ROOMS) {
                                        launchSingleTop = true
                                    }
                                },
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(ROUTE_VOICE_ROOMS) {
                            VoiceRoomsScreen(
                                currentUserId = signedInUid,
                                openRoomsState = openRoomsState,
                                participantsState = participantsState,
                                actionState = cloudActionState,
                                onCreateRoom = cloudViewModel::createRoom,
                                onJoinRoom = cloudViewModel::joinRoom,
                                onJoinByCode = cloudViewModel::joinRoomByCode,
                                onSetMicMuted = cloudViewModel::setMicMuted,
                                onLeaveRoom = cloudViewModel::leaveActiveRoom,
                                onCloseRoom = cloudViewModel::closeActiveRoom,
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }
                }
            }

            if (uiState.updateSnapshot.isPlayUpdateDownloaded && !uiState.isScreenLockdownActive) {
                PlayUpdateReadyBanner(
                    onRestartToInstall = {
                        runCatching { appUpdateManager.completeUpdate() }
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }

            val activeVersionUpdate = uiState.updateSnapshot.activeVersionUpdate
            if (pendingVerifiedUpdateItem == null &&
                activeVersionUpdate != null &&
                !uiState.isScreenLockdownActive &&
                currentDestination?.route != ROUTE_ADMIN_UPDATES
            ) {
                UpdateAvailableDialog(
                    item = activeVersionUpdate,
                    language = uiState.preferences.appLanguage,
                    onUpdateNow = { release ->
                        triggerUpdateNow(release)
                    },
                    onLater = viewModel::snoozeUpdatePrompt,
                )
            }

            pendingVerifiedUpdateItem?.let { verifyRelease ->
                if (!uiState.isScreenLockdownActive) {
                    val needsOwnerChallenge = (
                        uiState.biometricProfile.isEnrolled ||
                            uiState.biometricProfile.hasFallbackPin
                        ) && !uiState.isBiometricSessionUnlocked
                    VerifiedUpdateChooserDialog(
                        item = verifyRelease,
                        requiresOwnerChallenge = needsOwnerChallenge,
                        onDismiss = { pendingVerifiedUpdateItem = null },
                        onConfirmVerifiedLaunch = { release, verifiedUrl ->
                            pendingVerifiedUpdateItem = null
                            if (release.releaseId != "manual_external_update") {
                                viewModel.dismissUpdateBanner(release)
                            }
                            viewModel.launchVerifiedExternalUpdate(
                                item = release,
                                customUrl = verifiedUrl,
                            )
                        },
                    )
                }
            }

            if (uiState.isScreenLockdownActive) {
                OwnerLockdownOverlay(
                    lockdownMessage = uiState.lockdownMessage,
                    passphraseHint = uiState.biometricProfile.passphrase,
                    hasFallbackPin = uiState.biometricProfile.hasFallbackPin,
                    isDeviceAdminActive = uiState.isDeviceAdminActive,
                    onVerifyOwner = { viewModel.openVerifySheetFromLockdown(startInPinMode = false) },
                    onUnlockWithPin = { viewModel.openVerifySheetFromLockdown(startInPinMode = true) },
                    onEnableDeviceAdmin = launchDeviceAdminSetup,
                )
            }

            if (uiState.enrollUiState.isVisible) {
                VoiceBiometricEnrollSheet(
                    state = uiState.enrollUiState,
                    appLanguage = uiState.preferences.appLanguage,
                    onPassphraseChange = viewModel::updateBiometricPassphrase,
                    onOptionalPinChange = viewModel::updateBiometricOptionalPin,
                    onCaptureSample = {
                        viewModel.captureBiometricEnrollSample(
                            hasMicPermission = hasMicPermission,
                            requestMicPermission = requestMicPermission,
                        )
                    },
                    onDismiss = viewModel::dismissBiometricEnrollment,
                )
            }

            if (uiState.pinSetupUiState.isVisible) {
                PinSetupBottomSheet(
                    state = uiState.pinSetupUiState,
                    onPinChange = viewModel::updatePinSetupInput,
                    onConfirmChange = viewModel::updatePinSetupConfirm,
                    onSave = viewModel::saveFallbackPinFromSheet,
                    onRemove = viewModel::removeFallbackPin,
                    onDismiss = viewModel::dismissPinSetupSheet,
                )
            }

            if (uiState.verifyUiState.isVisible) {
                VoiceBiometricVerifySheet(
                    state = uiState.verifyUiState,
                    matchThreshold = uiState.biometricProfile.matchThreshold,
                    onScanVoice = {
                        viewModel.scanVoiceForVerification(
                            hasMicPermission = hasMicPermission,
                            requestMicPermission = requestMicPermission,
                        )
                    },
                    onSwitchVerifyMode = viewModel::setVerifyPinEntryMode,
                    onPinDigitPressed = viewModel::onVerifyPinDigitPressed,
                    onPinBackspace = viewModel::onVerifyPinBackspace,
                    onPinClear = viewModel::onVerifyPinClear,
                    onSubmitPin = viewModel::submitVerifyPin,
                    onDismiss = viewModel::dismissBiometricVerify,
                )
            }
        }
            }
            }
    }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun hasCallScreeningRoleHeld(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return true
    val roleManager = context.getSystemService(RoleManager::class.java) ?: return false
    return runCatching { roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) }.getOrDefault(false)
}

