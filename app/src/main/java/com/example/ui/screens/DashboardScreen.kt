package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppConfig
import com.example.model.BotEngineState
import com.example.model.CheckerState
import com.example.model.CookieBucket
import com.example.model.CookieEntry
import com.example.model.EngineMode
import com.example.model.ProfileChangerState
import com.example.model.TelegramAuthState
import com.example.ui.components.GlassCard
import com.example.ui.components.IosBrandLogo
import com.example.ui.components.IosGlossyIcon
import com.example.ui.components.NeonRippleButton
import com.example.ui.components.StatusPill
import com.example.ui.components.TypewriterTerminalLogRow
import com.example.ui.components.iosSpringPress
import com.example.ui.theme.GlassStroke
import com.example.ui.theme.GlassTint
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.NeonYellow
import com.example.ui.theme.OjanthaColors
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun DashboardScreen(
    selectedMode: EngineMode,
    onSelectMode: (EngineMode) -> Unit,
    config: AppConfig,
    botState: BotEngineState,
    checkerState: CheckerState,
    profileChangerState: ProfileChangerState,
    telegramState: TelegramAuthState,
    cookieEntries: List<CookieEntry>,
    firstNameInput: String,
    onFirstNameChange: (String) -> Unit,
    usernameInput: String,
    onUsernameChange: (String) -> Unit,
    onToggleBotEngine: () -> Unit,
    onToggleLiveChecker: () -> Unit,
    onToggleProfileChanger: () -> Unit,
    onSelectPreset: (String) -> Unit,
    onClearLogs: () -> Unit,
    onOpenBotStudio: () -> Unit,
    onOpenTelegram: () -> Unit,
    onOpenCookies: () -> Unit,
    modifier: Modifier = Modifier
) {
    val queueCount = cookieEntries.count { it.bucket == CookieBucket.QUEUE }
    val activePreset = config.activePreset
    val estEarnings = botState.okCount * activePreset.rateUsd

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(botState.isRunning, botState.startTimeMs) {
        while (botState.isRunning && botState.startTimeMs > 0L) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val uptimeFormatted = remember(botState.isRunning, botState.startTimeMs, nowMs) {
        if (!botState.isRunning || botState.startTimeMs == 0L) "00:00:00"
        else {
            val sec = ((nowMs - botState.startTimeMs).coerceAtLeast(0L) / 1000L).toInt()
            String.format(Locale.US, "%02d:%02d:%02d", sec / 3600, (sec % 3600) / 60, sec % 60)
        }
    }

    val activeLogs = when (selectedMode) {
        EngineMode.BOT_PUSH -> botState.logs
        EngineMode.LIVE_CHECK -> checkerState.results
        EngineMode.PROFILE_CHANGER -> profileChangerState.logs
    }

    val logListState = rememberLazyListState()
    LaunchedEffect(selectedMode, activeLogs.size) {
        if (activeLogs.isNotEmpty()) {
            logListState.animateScrollToItem(activeLogs.lastIndex)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 14.dp, top = 8.dp, end = 14.dp, bottom = 86.dp)
    ) {
        val compactVerticalFallback = maxHeight < 520.dp
        val rootModifier = if (compactVerticalFallback) {
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        } else {
            Modifier.fillMaxSize()
        }

        Column(
            modifier = rootModifier,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Compact Top Header: Aesthetic Logo + "OJANTHA NEXUS" + TG Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    IosBrandLogo(size = 38.dp)
                    Column {
                        Text(
                            text = "OJANTHA NEXUS",
                            style = MaterialTheme.typography.titleLarge.merge(
                                TextStyle(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(NeonYellow, NeonGreen, NeonBlue)
                                    )
                                )
                            ),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Glass Suite • 3-in-1 Engine",
                            style = MaterialTheme.typography.labelSmall,
                            color = OjanthaColors.TextSub,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                val (tgLabel, tgColor) = when (telegramState) {
                    is TelegramAuthState.Ready -> "TG: ${telegramState.displayName}" to NeonGreen
                    is TelegramAuthState.Initializing -> "TG: Syncing" to NeonBlue
                    is TelegramAuthState.WaitCode -> "TG: OTP" to NeonYellow
                    is TelegramAuthState.WaitPassword -> "TG: 2FA" to NeonViolet
                    is TelegramAuthState.Error -> "TG: Error" to NeonCrimson
                    else -> "TG: Offline" to NeonAmber
                }

                StatusPill(
                    label = tgLabel,
                    color = tgColor,
                    pulseDot = telegramState is TelegramAuthState.Ready || telegramState is TelegramAuthState.Initializing,
                    modifier = Modifier
                        .iosSpringPress(onClick = onOpenTelegram)
                        .testTag("dashboard_tg_pill")
                )
            }

            // 2. 3-Option Segmented Glass Mode Switcher (Bot Push | Live Check | Name & User)
            ThreeModeGlassSwitcher(
                selectedMode = selectedMode,
                botRunning = botState.isRunning,
                checkerRunning = checkerState.isChecking,
                profileRunning = profileChangerState.isRunning,
                onSelectMode = onSelectMode
            )

            // 3. Mode-Specific Control Panel & Compact Stats Grid
            when (selectedMode) {
                EngineMode.BOT_PUSH -> {
                    BotPushControlAndStats(
                        config = config,
                        botState = botState,
                        queueCount = queueCount,
                        estEarnings = estEarnings,
                        uptimeFormatted = uptimeFormatted,
                        onToggleEngine = onToggleBotEngine,
                        onSelectPreset = onSelectPreset,
                        onOpenBotStudio = onOpenBotStudio,
                        onOpenCookies = onOpenCookies
                    )
                }

                EngineMode.LIVE_CHECK -> {
                    LiveCheckControlAndStats(
                        checkerState = checkerState,
                        queueCount = queueCount,
                        onToggleLiveChecker = onToggleLiveChecker,
                        onOpenCookies = onOpenCookies
                    )
                }

                EngineMode.PROFILE_CHANGER -> {
                    ProfileChangerControlAndStats(
                        profileState = profileChangerState,
                        queueCount = queueCount,
                        firstNameInput = firstNameInput,
                        onFirstNameChange = onFirstNameChange,
                        usernameInput = usernameInput,
                        onUsernameChange = onUsernameChange,
                        onToggleProfileChanger = onToggleProfileChanger,
                        onOpenCookies = onOpenCookies
                    )
                }
            }

            // 4. LIVE ACTIVITY — Fills all remaining screen space with ZERO scrolling needed
            val activityModifier = if (compactVerticalFallback) {
                Modifier
                    .fillMaxWidth()
                    .height(210.dp)
            } else {
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
            }

            GlassCard(
                modifier = activityModifier,
                borderColor = NeonBlue.copy(alpha = 0.42f),
                glowColor = NeonBlue,
                contentPadding = 12.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IosGlossyIcon(
                            icon = Icons.Rounded.Terminal,
                            contentDescription = "Live Activity Logs",
                            gradientColors = listOf(NeonBlue, NeonGreen),
                            iconTint = Color(0xFF090B10),
                            size = 28.dp,
                            iconSize = 16.dp
                        )
                        Text(
                            text = "LIVE ACTIVITY • ${selectedMode.label.uppercase(Locale.US)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = NeonBlue,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = onClearLogs,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("clear_logs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "Clear Logs",
                            tint = OjanthaColors.TextSub,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = OjanthaColors.TerminalBg,
                    border = BorderStroke(1.dp, GlassStroke)
                ) {
                    if (activeLogs.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Awaiting live activity...",
                                style = MaterialTheme.typography.bodySmall,
                                color = OjanthaColors.TextDim
                            )
                        }
                    } else {
                        LazyColumn(
                            state = logListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            itemsIndexed(activeLogs, key = { _, log -> log.id }) { index, log ->
                                TypewriterTerminalLogRow(
                                    entry = log,
                                    animateTypewriter = index == activeLogs.lastIndex
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThreeModeGlassSwitcher(
    selectedMode: EngineMode,
    botRunning: Boolean,
    checkerRunning: Boolean,
    profileRunning: Boolean,
    onSelectMode: (EngineMode) -> Unit
) {
    val containerShape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(containerShape)
            .background(GlassTint.copy(alpha = 0.65f))
            .border(1.dp, GlassStroke, containerShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        EngineMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            val isModeRunning = when (mode) {
                EngineMode.BOT_PUSH -> botRunning
                EngineMode.LIVE_CHECK -> checkerRunning
                EngineMode.PROFILE_CHANGER -> profileRunning
            }
            val (accent, icon) = when (mode) {
                EngineMode.BOT_PUSH -> NeonYellow to Icons.Rounded.SmartToy
                EngineMode.LIVE_CHECK -> NeonGreen to Icons.Rounded.VerifiedUser
                EngineMode.PROFILE_CHANGER -> NeonBlue to Icons.Rounded.EditNote
            }
            val pillShape = RoundedCornerShape(14.dp)

            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp)
                    .iosSpringPress(pressedScale = 0.94f) { onSelectMode(mode) }
                    .clip(pillShape)
                    .background(
                        if (selected) {
                            Brush.horizontalGradient(
                                listOf(accent.copy(alpha = 0.25f), accent.copy(alpha = 0.12f))
                            )
                        } else {
                            Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                        }
                    )
                    .border(
                        width = if (selected) 1.2.dp else 0.dp,
                        color = if (selected) accent.copy(alpha = 0.8f) else Color.Transparent,
                        shape = pillShape
                    )
                    .testTag("engine_mode_${mode.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = mode.label,
                        tint = if (selected) accent else OjanthaColors.TextSub,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) accent else OjanthaColors.TextSub,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isModeRunning) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(NeonGreen)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BotPushControlAndStats(
    config: AppConfig,
    botState: BotEngineState,
    queueCount: Int,
    estEarnings: Double,
    uptimeFormatted: String,
    onToggleEngine: () -> Unit,
    onSelectPreset: (String) -> Unit,
    onOpenBotStudio: () -> Unit,
    onOpenCookies: () -> Unit
) {
    val activePreset = config.activePreset
    val borderCol by animateColorAsState(
        targetValue = if (botState.isRunning) NeonGreen.copy(alpha = 0.72f) else NeonBlue.copy(alpha = 0.36f),
        label = "hero_border"
    )
    val pulse = rememberInfiniteTransition(label = "pulse")
    val dotScale by pulse.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.32f,
        animationSpec = infiniteRepeatable(tween(780), RepeatMode.Reverse),
        label = "dot_scale"
    )

    GlassCard(
        borderColor = borderCol,
        accentGradient = true,
        glowColor = if (botState.isRunning) NeonGreen else NeonBlue,
        contentPadding = 12.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                IosGlossyIcon(
                    icon = Icons.Rounded.SmartToy,
                    contentDescription = "Target Bot",
                    gradientColors = listOf(NeonBlue, Color(0xFF2563EB)),
                    iconTint = Color.White,
                    size = 38.dp,
                    iconSize = 20.dp
                )
                Column {
                    Text(
                        text = config.targetBotUsername,
                        style = MaterialTheme.typography.titleSmall,
                        color = OjanthaColors.TextMain,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .scale(if (botState.isRunning) dotScale else 1f)
                                .clip(CircleShape)
                                .background(if (botState.isRunning) NeonGreen else OjanthaColors.TextDim)
                        )
                        Text(
                            text = if (botState.cooldownRemainingSec > 0) {
                                val m = botState.cooldownRemainingSec / 60
                                val s = botState.cooldownRemainingSec % 60
                                "${botState.currentAction} (${m}m ${s}s)"
                            } else {
                                "${botState.currentAction} • $uptimeFormatted"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (botState.isRunning) NeonGreen else OjanthaColors.TextSub,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                StatusPill(
                    label = if (queueCount == 0) "Queue: 0 +" else "Queue: $queueCount",
                    color = if (queueCount == 0) NeonYellow else NeonGreen,
                    showDot = queueCount > 0,
                    pulseDot = queueCount > 0,
                    modifier = Modifier
                        .iosSpringPress(onClick = onOpenCookies)
                        .testTag("dashboard_paste_cookies_pill")
                )

                IconButton(
                    onClick = onOpenBotStudio,
                    modifier = Modifier
                        .size(38.dp)
                        .testTag("dashboard_edit_bot_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Configure Bot & Rates",
                        tint = NeonBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        NeonRippleButton(
            text = if (botState.isRunning) "STOP AUTO ENGINE" else "START AUTO ENGINE",
            icon = if (botState.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
            isRunning = botState.isRunning,
            onClick = onToggleEngine,
            minHeight = 48.dp,
            modifier = Modifier.testTag("start_stop_engine_button")
        )
    }

    // Active Task Rate Chips (Horizontal Single Row)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        config.ratePresets.forEach { preset ->
            val selected = preset.id == activePreset.id
            val chipShape = RoundedCornerShape(14.dp)
            val chipBorderBrush = if (selected) {
                Brush.horizontalGradient(listOf(NeonYellow, NeonGreen, NeonBlue))
            } else {
                Brush.horizontalGradient(listOf(GlassStroke, GlassStroke))
            }

            Box(
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .then(
                        if (selected) {
                            Modifier.shadow(
                                elevation = 8.dp,
                                shape = chipShape,
                                ambientColor = NeonYellow.copy(alpha = 0.4f),
                                spotColor = NeonBlue.copy(alpha = 0.4f)
                            )
                        } else Modifier
                    )
                    .iosSpringPress(pressedScale = 0.94f) { onSelectPreset(preset.id) }
                    .clip(chipShape)
                    .background(
                        if (selected) {
                            Brush.linearGradient(
                                listOf(NeonYellow.copy(alpha = 0.22f), NeonBlue.copy(alpha = 0.14f))
                            )
                        } else {
                            Brush.linearGradient(
                                listOf(GlassTint.copy(alpha = 0.58f), GlassTint.copy(alpha = 0.42f))
                            )
                        }
                    )
                    .border(1.2.dp, chipBorderBrush, chipShape)
                    .testTag("rate_preset_chip_${preset.id}"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = preset.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) NeonYellow else OjanthaColors.TextMain,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                    if (!preset.requiresTwoFa) {
                        Text(
                            text = "NO 2FA",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonGreen,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    // Compact 2x2 Stats Grid + Integrated Win Rate Bar
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompactStatTile(
                title = "Success",
                value = "${botState.okCount}/${config.batchLimit}",
                accent = NeonGreen,
                iconGradient = listOf(NeonGreen, Color(0xFF059669)),
                icon = Icons.Rounded.CheckCircle,
                modifier = Modifier.weight(1f)
            )
            CompactStatTile(
                title = "Est. Earnings",
                value = String.format(Locale.US, "$%.4f", estEarnings),
                accent = NeonYellow,
                iconGradient = listOf(NeonYellow, NeonAmber),
                icon = Icons.Rounded.AutoAwesome,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompactStatTile(
                title = "Failed",
                value = "${botState.failCount}",
                accent = NeonCrimson,
                iconGradient = listOf(NeonCrimson, Color(0xFFBE123C)),
                icon = Icons.Rounded.ErrorOutline,
                modifier = Modifier.weight(1f)
            )
            CompactStatTile(
                title = "Login ✘",
                value = "${botState.loginFailCount}",
                accent = NeonBlue,
                iconGradient = listOf(NeonBlue, NeonViolet),
                icon = Icons.Rounded.Timer,
                modifier = Modifier.weight(1f)
            )
        }

        // Ultra-slim neon Win Rate bar
        val pct = botState.winRatePercent
        val animatedProgress by animateFloatAsState(
            targetValue = (pct / 100f).coerceIn(0f, 1f),
            animationSpec = tween(500),
            label = "win_rate"
        )
        val barColors = when {
            pct >= 70 -> listOf(NeonGreen, NeonBlue)
            pct >= 40 -> listOf(NeonYellow, NeonAmber)
            else -> listOf(NeonCrimson, NeonAmber)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Win Rate $pct%",
                style = MaterialTheme.typography.labelSmall,
                color = barColors.first(),
                fontWeight = FontWeight.Bold
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress.coerceAtLeast(0.02f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(barColors))
                )
            }
        }
    }
}

@Composable
private fun LiveCheckControlAndStats(
    checkerState: CheckerState,
    queueCount: Int,
    onToggleLiveChecker: () -> Unit,
    onOpenCookies: () -> Unit
) {
    GlassCard(
        borderColor = if (checkerState.isChecking) NeonGreen.copy(alpha = 0.65f) else NeonGreen.copy(alpha = 0.35f),
        accentGradient = true,
        glowColor = NeonGreen,
        contentPadding = 12.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                IosGlossyIcon(
                    icon = Icons.Rounded.VerifiedUser,
                    contentDescription = "Live Cookie Checker",
                    gradientColors = listOf(NeonGreen, NeonBlue),
                    iconTint = Color(0xFF090B10),
                    size = 38.dp,
                    iconSize = 20.dp
                )
                Column {
                    Text(
                        text = "Instagram Live Checker",
                        style = MaterialTheme.typography.titleSmall,
                        color = OjanthaColors.TextMain,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (checkerState.total > 0) {
                            "Checked ${checkerState.checked}/${checkerState.total} • Dead auto-removed"
                        } else {
                            "Verifies Queue cookies • Keeps Live for Bot"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = OjanthaColors.TextSub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            StatusPill(
                label = if (queueCount == 0) "Paste +" else "Queue: $queueCount",
                color = if (queueCount == 0) NeonYellow else NeonGreen,
                pulseDot = checkerState.isChecking,
                modifier = Modifier
                    .iosSpringPress(onClick = onOpenCookies)
                    .testTag("live_check_queue_pill")
            )
        }

        if (checkerState.total > 0) {
            Spacer(modifier = Modifier.height(8.dp))
            val pct = (checkerState.checked.toFloat() / checkerState.total).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(pct.coerceAtLeast(0.02f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(NeonGreen, NeonBlue)))
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        NeonRippleButton(
            text = if (checkerState.isChecking) "STOP LIVE CHECKER" else "RUN LIVE CHECKER ($queueCount)",
            icon = if (checkerState.isChecking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
            isRunning = checkerState.isChecking,
            onClick = onToggleLiveChecker,
            minHeight = 48.dp,
            idleColors = listOf(NeonGreen, NeonBlue, Color(0xFF00E676)),
            idleGlow = NeonGreen,
            modifier = Modifier.testTag("dashboard_live_check_button")
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompactStatTile(
                title = "Live ✔",
                value = "${checkerState.liveCount}",
                accent = NeonGreen,
                iconGradient = listOf(NeonGreen, Color(0xFF059669)),
                icon = Icons.Rounded.CheckCircle,
                modifier = Modifier.weight(1f)
            )
            CompactStatTile(
                title = "Queue Ready",
                value = "$queueCount",
                accent = NeonYellow,
                iconGradient = listOf(NeonYellow, NeonAmber),
                icon = Icons.Rounded.AutoAwesome,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompactStatTile(
                title = "Dead ✘",
                value = "${checkerState.deadCount}",
                accent = NeonCrimson,
                iconGradient = listOf(NeonCrimson, Color(0xFFBE123C)),
                icon = Icons.Rounded.ErrorOutline,
                modifier = Modifier.weight(1f)
            )
            CompactStatTile(
                title = "Net Errors",
                value = "${checkerState.errorCount}",
                accent = NeonAmber,
                iconGradient = listOf(NeonAmber, NeonYellow),
                icon = Icons.Rounded.Timer,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ProfileChangerControlAndStats(
    profileState: ProfileChangerState,
    queueCount: Int,
    firstNameInput: String,
    onFirstNameChange: (String) -> Unit,
    usernameInput: String,
    onUsernameChange: (String) -> Unit,
    onToggleProfileChanger: () -> Unit,
    onOpenCookies: () -> Unit
) {
    GlassCard(
        borderColor = if (profileState.isRunning) NeonGreen.copy(alpha = 0.7f) else NeonBlue.copy(alpha = 0.48f),
        accentGradient = true,
        glowColor = NeonBlue,
        contentPadding = 12.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                IosGlossyIcon(
                    icon = Icons.Rounded.EditNote,
                    contentDescription = "Name & Username Changer",
                    gradientColors = listOf(NeonBlue, NeonViolet),
                    iconTint = Color.White,
                    size = 36.dp,
                    iconSize = 20.dp
                )
                Column {
                    Text(
                        text = "Name & Username (No Push)",
                        style = MaterialTheme.typography.titleSmall,
                        color = OjanthaColors.TextMain,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (profileState.isRunning) profileState.currentAction
                        else "Changes IG via cookies • 1 per line or single",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (profileState.isRunning) NeonGreen else OjanthaColors.TextSub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            StatusPill(
                label = if (queueCount == 0) "Queue: 0 +" else "Queue: $queueCount",
                color = if (queueCount == 0) NeonYellow else NeonGreen,
                pulseDot = profileState.isRunning,
                modifier = Modifier
                    .iosSpringPress(onClick = onOpenCookies)
                    .testTag("profile_changer_queue_pill")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = NeonBlue,
            unfocusedBorderColor = GlassStroke,
            focusedLabelColor = NeonBlue,
            unfocusedLabelColor = OjanthaColors.TextSub,
            focusedTextColor = OjanthaColors.TextMain,
            unfocusedTextColor = OjanthaColors.TextMain,
            cursorColor = NeonYellow
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = firstNameInput,
                onValueChange = onFirstNameChange,
                label = { Text("First Name(s)", maxLines = 1) },
                placeholder = { Text("Rahul Das") },
                maxLines = 2,
                textStyle = MaterialTheme.typography.bodySmall,
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("profile_first_name_input")
            )

            OutlinedTextField(
                value = usernameInput,
                onValueChange = onUsernameChange,
                label = { Text("Username(s)", maxLines = 1) },
                placeholder = { Text("rahul_99") },
                maxLines = 2,
                textStyle = MaterialTheme.typography.bodySmall,
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("profile_username_input")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        NeonRippleButton(
            text = if (profileState.isRunning) "STOP NAME & USER CHANGER" else "CHANGE NAME & USERNAME",
            icon = if (profileState.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
            isRunning = profileState.isRunning,
            onClick = onToggleProfileChanger,
            minHeight = 48.dp,
            idleColors = listOf(NeonBlue, NeonGreen, NeonYellow),
            idleGlow = NeonBlue,
            modifier = Modifier.testTag("start_profile_changer_button")
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompactStatTile(
                title = "Updated ✔",
                value = "${profileState.updatedCount}",
                accent = NeonGreen,
                iconGradient = listOf(NeonGreen, Color(0xFF059669)),
                icon = Icons.Rounded.CheckCircle,
                modifier = Modifier.weight(1f)
            )
            CompactStatTile(
                title = "Skipped",
                value = "${profileState.skippedCount}",
                accent = NeonYellow,
                iconGradient = listOf(NeonYellow, NeonAmber),
                icon = Icons.Rounded.AutoAwesome,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompactStatTile(
                title = "Failed",
                value = "${profileState.failedCount}",
                accent = NeonCrimson,
                iconGradient = listOf(NeonCrimson, Color(0xFFBE123C)),
                icon = Icons.Rounded.ErrorOutline,
                modifier = Modifier.weight(1f)
            )
            CompactStatTile(
                title = "Processed",
                value = "${profileState.processedCount}/${profileState.totalTargets}",
                accent = NeonBlue,
                iconGradient = listOf(NeonBlue, NeonViolet),
                icon = Icons.Rounded.Timer,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CompactStatTile(
    title: String,
    value: String,
    accent: Color,
    iconGradient: List<Color>,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.iosSpringPress(pressedScale = 0.96f) {},
        borderColor = accent.copy(alpha = 0.38f),
        glowColor = accent,
        cornerRadius = 18.dp,
        contentPadding = 10.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = OjanthaColors.TextSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IosGlossyIcon(
                icon = icon,
                contentDescription = title,
                gradientColors = iconGradient,
                iconTint = Color(0xFF090B10),
                size = 30.dp,
                iconSize = 16.dp
            )
        }
    }
}
