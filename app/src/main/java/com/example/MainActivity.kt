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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AppTab
import com.example.ui.OjanthaViewModel
import com.example.ui.screens.BotStudioScreen
import com.example.ui.screens.CookiesScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.TelegramScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OjanthaColors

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

private data class NavDestination(
    val tab: AppTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val destinations = listOf(
    NavDestination(
        tab = AppTab.DASHBOARD,
        label = "Dashboard",
        selectedIcon = Icons.Rounded.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_dashboard"
    ),
    NavDestination(
        tab = AppTab.COOKIES,
        label = "Cookies",
        selectedIcon = Icons.Rounded.Cookie,
        unselectedIcon = Icons.Outlined.Cookie,
        testTag = "nav_cookies"
    ),
    NavDestination(
        tab = AppTab.BOT_STUDIO,
        label = "Bot Studio",
        selectedIcon = Icons.Rounded.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        testTag = "nav_bot_studio"
    ),
    NavDestination(
        tab = AppTab.TELEGRAM,
        label = "Telegram",
        selectedIcon = Icons.Rounded.Send,
        unselectedIcon = Icons.Outlined.Send,
        testTag = "nav_telegram"
    )
)

@Composable
fun OjanthaApp(vm: OjanthaViewModel = viewModel()) {
    val selectedTab by vm.selectedTab.collectAsStateWithLifecycle()
    val config by vm.config.collectAsStateWithLifecycle()
    val botState by vm.botState.collectAsStateWithLifecycle()
    val checkerState by vm.checkerState.collectAsStateWithLifecycle()
    val cookieEntries by vm.cookieEntries.collectAsStateWithLifecycle()
    val telegramAuth by vm.telegramAuthState.collectAsStateWithLifecycle()
    val savedSessions by vm.savedSessions.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ObsidianVoid, ObsidianSurface, ObsidianVoid)
                )
            )
    ) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = OjanthaColors.CardBgHigh,
                        contentColor = OjanthaColors.TextMain,
                        actionColor = OjanthaColors.Gold
                    )
                }
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = ObsidianSurface.copy(alpha = 0.96f),
                        tonalElevation = 8.dp
                    ) {
                        destinations.forEach { dest ->
                            val selected = selectedTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { vm.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = OjanthaColors.Gold,
                                    selectedTextColor = OjanthaColors.Gold,
                                    indicatorColor = OjanthaColors.GoldGlow,
                                    unselectedIconColor = OjanthaColors.TextSub,
                                    unselectedTextColor = OjanthaColors.TextSub
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = ObsidianSurface
                    ) {
                        destinations.forEach { dest ->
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
                                    selectedIconColor = OjanthaColors.Gold,
                                    selectedTextColor = OjanthaColors.Gold,
                                    indicatorColor = OjanthaColors.GoldGlow,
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
                                config = config,
                                botState = botState,
                                telegramState = telegramAuth,
                                cookieEntries = cookieEntries,
                                onToggleEngine = handleToggleEngine,
                                onSelectPreset = vm::selectPreset,
                                onClearLogs = vm::clearBotLogs,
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
        }
    }
}
