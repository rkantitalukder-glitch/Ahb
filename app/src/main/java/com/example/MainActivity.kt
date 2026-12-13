package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.sync.GateState
import com.example.model.AppTab
import com.example.model.EngineMode
import com.example.ui.OjanthaViewModel
import com.example.ui.components.DeepSpaceBackground
import com.example.ui.components.DockNavItem
import com.example.ui.components.FloatingGlassDock
import com.example.ui.screens.BotStudioScreen
import com.example.ui.screens.CookiesScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ForceUpdateGateScreen
import com.example.ui.screens.SecureAccessLockScreen
import com.example.ui.screens.TelegramScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.NeonYellow
import com.example.ui.theme.NeonYellowGlow
import com.example.ui.theme.OjanthaColors
import com.example.ui.theme.SpaceSurface

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                OjanthaApp()
            }
        }
    }
}

private val dockDestinations = listOf(
    DockNavItem(
        tab = AppTab.DASHBOARD,
        label = "Dashboard",
        selectedIcon = Icons.Rounded.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        gradientColors = listOf(NeonYellow, NeonGreen),
        testTag = "nav_dashboard"
    ),
    DockNavItem(
        tab = AppTab.COOKIES,
        label = "Cookies",
        selectedIcon = Icons.Rounded.Cookie,
        unselectedIcon = Icons.Outlined.Cookie,
        gradientColors = listOf(NeonYellow, NeonAmber),
        testTag = "nav_cookies"
    ),
    DockNavItem(
        tab = AppTab.BOT_STUDIO,
        label = "Bot Studio",
        selectedIcon = Icons.Rounded.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        gradientColors = listOf(NeonBlue, NeonViolet),
        testTag = "nav_bot_studio"
    ),
    DockNavItem(
        tab = AppTab.TELEGRAM,
        label = "Telegram",
        selectedIcon = Icons.AutoMirrored.Rounded.Send,
        unselectedIcon = Icons.AutoMirrored.Outlined.Send,
        gradientColors = listOf(NeonBlue, NeonGreen),
        testTag = "nav_telegram"
    )
)

@Composable
fun OjanthaApp(vm: OjanthaViewModel = viewModel()) {
    val gateState by vm.gateState.collectAsStateWithLifecycle()
    val selectedTab by vm.selectedTab.collectAsStateWithLifecycle()
    val selectedEngineMode by vm.selectedEngineMode.collectAsStateWithLifecycle()
    val config by vm.config.collectAsStateWithLifecycle()
    val botState by vm.botState.collectAsStateWithLifecycle()
    val checkerState by vm.checkerState.collectAsStateWithLifecycle()
    val profileChangerState by vm.profileChangerState.collectAsStateWithLifecycle()
    val cookieEntries by vm.cookieEntries.collectAsStateWithLifecycle()
    val telegramAuth by vm.telegramAuthState.collectAsStateWithLifecycle()
    val savedSessions by vm.savedSessions.collectAsStateWithLifecycle()

    var firstNameInput by rememberSaveable { mutableStateOf("") }
    var usernameInput by rememberSaveable { mutableStateOf("") }

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Multi-point Checkpoint: re-verify license & force-update on every ON_RESUME
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.refreshSecurityGate(showChecking = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        vm.toggleBotEngine()
    }

    LaunchedEffect(Unit) {
        vm.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    when (val currentGate = gateState) {
        is GateState.ForceUpdate -> {
            Box(modifier = Modifier.fillMaxSize()) {
                ForceUpdateGateScreen(
                    update = currentGate.update,
                    isChecking = false,
                    onCheckAgain = { vm.refreshSecurityGate(showChecking = true) }
                )
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(16.dp)
                )
            }
            return
        }

        is GateState.Checking, is GateState.Locked -> {
            Box(modifier = Modifier.fillMaxSize()) {
                SecureAccessLockScreen(
                    gateState = currentGate,
                    onVerifyClick = { vm.refreshSecurityGate(showChecking = true) },
                    onCopiedMessage = { msg -> vm.showToast(msg) }
                )
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(16.dp)
                )
            }
            return
        }

        is GateState.Approved -> Unit
    }

    if (selectedTab != AppTab.DASHBOARD) {
        BackHandler {
            vm.selectTab(AppTab.DASHBOARD)
        }
    }

    val handleToggleEngine: () -> Unit = {
        if (!botState.isRunning && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                vm.toggleBotEngine()
            }
        } else {
            vm.toggleBotEngine()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        DeepSpaceBackground()

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing.only(
                WindowInsetsSides.Top + WindowInsetsSides.Horizontal
            ),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = if (useNavRail) 12.dp else 94.dp)
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(16.dp),
                        containerColor = OjanthaColors.CardBgHigh,
                        contentColor = OjanthaColors.TextMain,
                        actionColor = NeonYellow
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavRail) {
                        NavigationRail(
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
                            containerColor = SpaceSurface.copy(alpha = 0.85f)
                        ) {
                            dockDestinations.forEach { dest ->
                                val selected = selectedTab == dest.tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { vm.selectTab(dest.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = NeonYellow,
                                        selectedTextColor = NeonYellow,
                                        indicatorColor = NeonYellowGlow,
                                        unselectedIconColor = OjanthaColors.TextSub,
                                        unselectedTextColor = OjanthaColors.TextSub
                                    ),
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(modifier = Modifier.widthIn(max = 760.dp)) {
                            when (selectedTab) {
                                AppTab.DASHBOARD -> DashboardScreen(
                                    selectedMode = selectedEngineMode,
                                    onSelectMode = vm::selectEngineMode,
                                    config = config,
                                    botState = botState,
                                    checkerState = checkerState,
                                    profileChangerState = profileChangerState,
                                    telegramState = telegramAuth,
                                    cookieEntries = cookieEntries,
                                    firstNameInput = firstNameInput,
                                    onFirstNameChange = { firstNameInput = it },
                                    usernameInput = usernameInput,
                                    onUsernameChange = { usernameInput = it },
                                    onToggleBotEngine = handleToggleEngine,
                                    onToggleLiveChecker = {
                                        if (checkerState.isChecking) vm.stopLiveChecker()
                                        else vm.startLiveChecker()
                                    },
                                    onToggleProfileChanger = {
                                        if (profileChangerState.isRunning) vm.stopProfileChanger()
                                        else vm.startProfileChanger(firstNameInput, usernameInput)
                                    },
                                    onSelectPreset = vm::selectPreset,
                                    onClearLogs = {
                                        when (selectedEngineMode) {
                                            EngineMode.BOT_PUSH -> vm.clearBotLogs()
                                            EngineMode.LIVE_CHECK -> vm.clearCheckerLogs()
                                            EngineMode.PROFILE_CHANGER -> vm.clearProfileChangerLogs()
                                        }
                                    },
                                    onOpenBotStudio = { vm.selectTab(AppTab.BOT_STUDIO) },
                                    onOpenTelegram = { vm.selectTab(AppTab.TELEGRAM) },
                                    onOpenCookies = { vm.selectTab(AppTab.COOKIES) }
                                )

                                AppTab.COOKIES -> CookiesScreen(
                                    entries = cookieEntries,
                                    checkerState = checkerState,
                                    onImportText = vm::importCookiesFromText,
                                    onImportUri = vm::importCookiesFromUri,
                                    onExportUri = vm::exportBucketToUri,
                                    onBackupQueue = vm::backupQueue,
                                    onPromoteLiveToQueue = vm::promoteLiveToQueue,
                                    onClearBucket = vm::clearBucket,
                                    onDeleteEntry = vm::deleteCookieEntry,
                                    onStartLiveCheck = vm::startLiveChecker,
                                    onStopLiveCheck = vm::stopLiveChecker
                                )

                                AppTab.BOT_STUDIO -> BotStudioScreen(
                                    config = config,
                                    onSelectPreset = vm::selectPreset,
                                    onUpsertPreset = vm::upsertPreset,
                                    onDeletePreset = vm::deletePreset,
                                    onResetPresets = vm::resetPresetsToDefault,
                                    onSaveBotSettings = vm::saveBotSettings
                                )

                                AppTab.TELEGRAM -> TelegramScreen(
                                    config = config,
                                    authState = telegramAuth,
                                    savedSessions = savedSessions,
                                    onSaveAndConnect = vm::saveAndConnectTelegram,
                                    onSwitchSavedSession = vm::switchToSavedSession,
                                    onDeleteSavedSession = vm::deleteSavedSession,
                                    onSubmitCode = vm::submitTelegramCode,
                                    onSubmitPassword = vm::submitTelegramPassword,
                                    onLogout = vm::logoutTelegram
                                )
                            }
                        }
                    }
                }

                if (!useNavRail) {
                    FloatingGlassDock(
                        items = dockDestinations,
                        selectedTab = selectedTab,
                        onSelectTab = vm::selectTab,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }
    }
}
