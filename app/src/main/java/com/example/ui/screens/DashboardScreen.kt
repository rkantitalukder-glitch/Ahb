package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppConfig
import com.example.model.BotEngineState
import com.example.model.CookieBucket
import com.example.model.CookieEntry
import com.example.model.TelegramAuthState
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TerminalLogRow
import com.example.ui.theme.OjanthaColors
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun DashboardScreen(
    config: AppConfig,
    botState: BotEngineState,
    telegramState: TelegramAuthState,
    cookieEntries: List<CookieEntry>,
    onToggleEngine: () -> Unit,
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

    val listState = rememberLazyListState()
    LaunchedEffect(botState.logs.size) {
        if (botState.logs.isNotEmpty()) {
            listState.animateScrollToItem(botState.logs.lastIndex)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Brand Header + Connection Status
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "Ojantha Brand",
                            tint = OjanthaColors.Gold,
                            modifier = Modifier.size(26.dp)
                        )
                        Text(
                            text = "OJANTHA",
                            style = MaterialTheme.typography.headlineMedium,
                            color = OjanthaColors.TextMain,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Automation Suite • v3.1",
                        style = MaterialTheme.typography.labelMedium,
                        color = OjanthaColors.Violet
                    )
                }

                val (tgLabel, tgColor) = when (telegramState) {
                    is TelegramAuthState.Ready -> "TG: ${telegramState.displayName}" to OjanthaColors.Emerald
                    is TelegramAuthState.Initializing -> "TG: Connecting" to OjanthaColors.Sky
                    is TelegramAuthState.WaitCode -> "TG: Enter OTP" to OjanthaColors.Gold
                    is TelegramAuthState.WaitPassword -> "TG: Enter 2FA" to OjanthaColors.Gold
                    is TelegramAuthState.Error -> "TG: Error" to OjanthaColors.Crimson
                    else -> "TG: Offline" to OjanthaColors.Amber
                }

                StatusPill(
                    label = tgLabel,
                    color = tgColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onOpenTelegram() }
                        .testTag("dashboard_tg_pill")
                )
            }
        }

        // 2. Hero Engine Command Card
        item {
            val borderCol by animateColorAsState(
                targetValue = if (botState.isRunning) OjanthaColors.Emerald.copy(alpha = 0.6f)
                else OjanthaColors.CardBorder,
                label = "hero_border"
            )
            val pulse = rememberInfiniteTransition(label = "pulse")
            val dotScale by pulse.animateFloat(
                initialValue = 0.85f,
                targetValue = 1.25f,
                animationSpec = infiniteRepeatable(
                    animation = tween(800),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dot_scale"
            )

            GlassCard(
                borderColor = borderCol,
                accentGradient = true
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
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(OjanthaColors.VioletGlow, OjanthaColors.GoldGlow)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SmartToy,
                                contentDescription = "Target Bot",
                                tint = OjanthaColors.Gold,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column {
                            Text(
                                text = config.targetBotUsername,
                                style = MaterialTheme.typography.titleMedium,
                                color = OjanthaColors.TextMain,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Task: ${botState.currentTask} • Queue: $queueCount",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (queueCount == 0) OjanthaColors.Amber else OjanthaColors.TextSub,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onOpenCookies() }
                                    .testTag("dashboard_queue_link")
                            )
                        }
                    }

                    StatusPill(
                        label = if (queueCount == 0) "+ Paste Cookies" else "Queue: $queueCount",
                        color = if (queueCount == 0) OjanthaColors.Gold else OjanthaColors.Emerald,
                        showDot = false,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onOpenCookies() }
                            .testTag("dashboard_paste_cookies_pill")
                    )

                    IconButton(
                        onClick = onOpenBotStudio,
                        modifier = Modifier.testTag("dashboard_edit_bot_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Configure Bot & Rates",
                            tint = OjanthaColors.Violet
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Current status bar
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = OjanthaColors.TerminalBg,
                    border = BorderStroke(1.dp, OjanthaColors.CardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .scale(if (botState.isRunning) dotScale else 1f)
                                    .clip(CircleShape)
                                    .background(
                                        if (botState.isRunning) OjanthaColors.Emerald
                                        else OjanthaColors.TextDim
                                    )
                            )
                            Text(
                                text = if (botState.cooldownRemainingSec > 0) {
                                    val m = botState.cooldownRemainingSec / 60
                                    val s = botState.cooldownRemainingSec % 60
                                    "${botState.currentAction} (${m}m ${s}s)"
                                } else {
                                    botState.currentAction
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (botState.isRunning) OjanthaColors.Emerald else OjanthaColors.TextSub
                            )
                        }

                        Text(
                            text = uptimeFormatted,
                            style = MaterialTheme.typography.labelMedium,
                            color = OjanthaColors.Violet
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Primary Start / Stop CTA
                Button(
                    onClick = onToggleEngine,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("start_stop_engine_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (botState.isRunning) OjanthaColors.Crimson else OjanthaColors.Gold,
                        contentColor = if (botState.isRunning) OjanthaColors.TextMain else Color(0xFF1A1200)
                    )
                ) {
                    Icon(
                        imageVector = if (botState.isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = if (botState.isRunning) "Stop Engine" else "Start Engine",
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (botState.isRunning) "STOP AUTO ENGINE" else "START AUTO ENGINE",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 3. Quick Rate Preset Selector Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(
                    title = "Active Task Rate",
                    subtitle = "Tap to switch bot rate preset",
                    trailing = {
                        Text(
                            text = "Edit Rates",
                            style = MaterialTheme.typography.labelLarge,
                            color = OjanthaColors.Gold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onOpenBotStudio() }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("dashboard_edit_rates_link")
                        )
                    }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    config.ratePresets.forEach { preset ->
                        val selected = preset.id == activePreset.id
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectPreset(preset.id) }
                                .testTag("rate_preset_chip_${preset.id}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) OjanthaColors.GoldGlow else OjanthaColors.CardBg,
                            border = BorderStroke(
                                1.2.dp,
                                if (selected) OjanthaColors.Gold else OjanthaColors.CardBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) OjanthaColors.Gold else OjanthaColors.TextMain,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                                if (!preset.requiresTwoFa) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = OjanthaColors.EmeraldGlow
                                    ) {
                                        Text(
                                            text = "NO 2FA",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = OjanthaColors.Emerald,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Telemetry Bento Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelemetryTile(
                        title = "Success",
                        value = "${botState.okCount} / ${config.batchLimit}",
                        accent = OjanthaColors.Emerald,
                        icon = Icons.Rounded.CheckCircle,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryTile(
                        title = "Est. Earnings",
                        value = String.format(Locale.US, "$%.4f", estEarnings),
                        accent = OjanthaColors.Gold,
                        icon = Icons.Rounded.AutoAwesome,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelemetryTile(
                        title = "Failed",
                        value = "${botState.failCount}",
                        accent = OjanthaColors.Crimson,
                        icon = Icons.Rounded.ErrorOutline,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryTile(
                        title = "Login ✘",
                        value = "${botState.loginFailCount}",
                        accent = OjanthaColors.Amber,
                        icon = Icons.Rounded.Timer,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Win rate progress bar card
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Win Rate",
                            style = MaterialTheme.typography.labelLarge,
                            color = OjanthaColors.TextSub
                        )
                        val pct = botState.winRatePercent
                        val rateColor = when {
                            pct >= 70 -> OjanthaColors.Emerald
                            pct >= 40 -> OjanthaColors.Amber
                            else -> OjanthaColors.Crimson
                        }
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.titleMedium,
                            color = rateColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    val pct = botState.winRatePercent
                    val barColor = when {
                        pct >= 70 -> OjanthaColors.Emerald
                        pct >= 40 -> OjanthaColors.Amber
                        else -> OjanthaColors.Crimson
                    }
                    LinearProgressIndicator(
                        progress = { pct / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50)),
                        color = barColor,
                        trackColor = OjanthaColors.CardBorder
                    )
                }
            }
        }

        // 5. Live Activity Terminal
        item {
            GlassCard(borderColor = OjanthaColors.Sky.copy(alpha = 0.35f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Terminal,
                            contentDescription = "Live Activity Logs",
                            tint = OjanthaColors.Sky,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "LIVE ACTIVITY",
                            style = MaterialTheme.typography.titleSmall,
                            color = OjanthaColors.Sky,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    IconButton(
                        onClick = onClearLogs,
                        modifier = Modifier.testTag("clear_logs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "Clear Logs",
                            tint = OjanthaColors.TextSub
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = OjanthaColors.TerminalBg,
                    border = BorderStroke(1.dp, OjanthaColors.CardBorder)
                ) {
                    if (botState.logs.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Awaiting engine activity...",
                                style = MaterialTheme.typography.bodySmall,
                                color = OjanthaColors.TextDim
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(botState.logs, key = { it.id }) { log ->
                                TerminalLogRow(log)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryTile(
    title: String,
    value: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = OjanthaColors.TextSub
            )
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = accent,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
