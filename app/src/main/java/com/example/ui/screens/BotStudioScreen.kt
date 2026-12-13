package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppConfig
import com.example.model.TaskRatePreset
import com.example.ui.components.GlassCard
import com.example.ui.components.IosGlossyIcon
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.iosSpringPress
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonYellow
import com.example.ui.theme.OjanthaColors
import java.util.Locale
import java.util.UUID

@Composable
fun BotStudioScreen(
    config: AppConfig,
    onSelectPreset: (String) -> Unit,
    onUpsertPreset: (TaskRatePreset) -> Unit,
    onDeletePreset: (String) -> Unit,
    onResetPresets: () -> Unit,
    onSaveBotSettings: (
        targetBotUsername: String,
        startCommand: String,
        tasksMenuButton: String,
        startTaskButton: String,
        confirmRegisteredButton: String,
        taskTwoFaKey: String,
        batchLimit: Int,
        batchCooldownMinutes: Int,
        hourlyZeroCooldownMinutes: Int,
        checkerDelayMs: Long
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    var targetBot by remember(config.targetBotUsername) { mutableStateOf(config.targetBotUsername) }
    var startCmd by remember(config.startCommand) { mutableStateOf(config.startCommand) }
    var tasksBtn by remember(config.tasksMenuButton) { mutableStateOf(config.tasksMenuButton) }
    var startBtn by remember(config.startTaskButton) { mutableStateOf(config.startTaskButton) }
    var confirmBtn by remember(config.confirmRegisteredButton) { mutableStateOf(config.confirmRegisteredButton) }
    var twoFaKey by remember(config.taskTwoFaKey) { mutableStateOf(config.taskTwoFaKey) }
    var batchLimit by remember(config.batchLimit) { mutableStateOf(config.batchLimit.toString()) }
    var batchCooldown by remember(config.batchCooldownMinutes) { mutableStateOf(config.batchCooldownMinutes.toString()) }
    var hourlyCooldown by remember(config.hourlyZeroCooldownMinutes) { mutableStateOf(config.hourlyZeroCooldownMinutes.toString()) }
    var checkerDelay by remember(config.checkerDelayMs) { mutableStateOf(config.checkerDelayMs.toString()) }

    var editingPreset by remember { mutableStateOf<TaskRatePreset?>(null) }
    var showPresetDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Target Bot Username & Navigation Commands
        item {
            GlassCard(
                accentGradient = true,
                borderColor = NeonBlue.copy(alpha = 0.45f),
                glowColor = NeonBlue
            ) {
                SectionHeader(
                    title = "Target Bot & Commands",
                    subtitle = "1-tap bot switch or enter any custom bot",
                    trailing = {
                        IosGlossyIcon(
                            icon = Icons.Rounded.SmartToy,
                            contentDescription = "Bot Studio",
                            gradientColors = listOf(NeonYellow, NeonGreen),
                            iconTint = Color(0xFF090B10),
                            size = 38.dp,
                            iconSize = 20.dp
                        )
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            targetBot = "@taskazk_bot"
                            startCmd = "/start"
                            tasksBtn = "Tasks"
                            startBtn = "Start task"
                            confirmBtn = ""
                            onSelectPreset(AppConfig.DEFAULT_PRESET_NO_2FA_ID)
                            onSaveBotSettings(
                                "@taskazk_bot",
                                "/start",
                                "Tasks",
                                "Start task",
                                "",
                                twoFaKey,
                                batchLimit.toIntOrNull() ?: 20,
                                batchCooldown.toIntOrNull() ?: 5,
                                hourlyCooldown.toIntOrNull() ?: 10,
                                checkerDelay.toLongOrNull() ?: 1200L
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("quick_profile_taskcool"),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (targetBot.equals("@taskazk_bot", ignoreCase = true)) OjanthaColors.Gold
                            else OjanthaColors.CardBorder
                        )
                    ) {
                        Text(
                            text = "TaskCool\n@taskazk_bot",
                            color = if (targetBot.equals("@taskazk_bot", ignoreCase = true)) OjanthaColors.Gold
                            else OjanthaColors.TextSub,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            targetBot = "@Taskl1_bot"
                            startCmd = "/start"
                            tasksBtn = "Tasks"
                            startBtn = "Start"
                            confirmBtn = "Account registered"
                            onSelectPreset(AppConfig.DEFAULT_PRESET_CREATE_030_ID)
                            onSaveBotSettings(
                                "@Taskl1_bot",
                                "/start",
                                "Tasks",
                                "Start",
                                "Account registered",
                                twoFaKey,
                                batchLimit.toIntOrNull() ?: 20,
                                batchCooldown.toIntOrNull() ?: 5,
                                hourlyCooldown.toIntOrNull() ?: 10,
                                checkerDelay.toLongOrNull() ?: 1200L
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("quick_profile_taksly"),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (targetBot.equals("@Taskl1_bot", ignoreCase = true)) OjanthaColors.Gold
                            else OjanthaColors.CardBorder
                        )
                    ) {
                        Text(
                            text = "Taksly\n@Taskl1_bot",
                            color = if (targetBot.equals("@Taskl1_bot", ignoreCase = true)) OjanthaColors.Gold
                            else OjanthaColors.TextSub,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            targetBot = "@inboxdeal_bot"
                            startCmd = "/start"
                            tasksBtn = "Tasks"
                            startBtn = "Single account"
                            confirmBtn = ""
                            onSelectPreset(AppConfig.DEFAULT_PRESET_INBOXDEAL_IG_ID)
                            onSaveBotSettings(
                                "@inboxdeal_bot",
                                "/start",
                                "Tasks",
                                "Single account",
                                "",
                                twoFaKey,
                                batchLimit.toIntOrNull() ?: 20,
                                batchCooldown.toIntOrNull() ?: 5,
                                hourlyCooldown.toIntOrNull() ?: 10,
                                checkerDelay.toLongOrNull() ?: 1200L
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("quick_profile_inboxdeal"),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (targetBot.equals("@inboxdeal_bot", ignoreCase = true)) OjanthaColors.Gold
                            else OjanthaColors.CardBorder
                        )
                    ) {
                        Text(
                            text = "InboxDeal\n@inboxdeal_bot",
                            color = if (targetBot.equals("@inboxdeal_bot", ignoreCase = true)) OjanthaColors.Gold
                            else OjanthaColors.TextSub,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = targetBot,
                    onValueChange = { targetBot = it },
                    label = { Text("Target Bot Username (e.g. @taskazk_bot)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("target_bot_username_input")
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = startCmd,
                        onValueChange = { startCmd = it },
                        label = { Text("Start Cmd") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("start_command_input")
                    )
                    OutlinedTextField(
                        value = tasksBtn,
                        onValueChange = { tasksBtn = it },
                        label = { Text("Tasks Menu") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tasks_menu_input")
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = startBtn,
                        onValueChange = { startBtn = it },
                        label = { Text("Start Task Btn") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("start_task_btn_input")
                    )
                    OutlinedTextField(
                        value = confirmBtn,
                        onValueChange = { confirmBtn = it },
                        label = { Text("Confirm Btn") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("confirm_btn_input")
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = twoFaKey,
                    onValueChange = { twoFaKey = it },
                    label = { Text("Task 2FA Key (sent to bot when 2FA is required)") },
                    placeholder = { Text("e.g. 6L5I LJTD OPUG MAFB") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_2fa_key_input")
                )
            }
        }

        // 2. Bot Rate & Task Button Presets
        item {
            GlassCard {
                SectionHeader(
                    title = "Bot Task Rates & Buttons",
                    subtitle = "Select, edit, or add bot rate buttons",
                    trailing = {
                        IconButton(
                            onClick = onResetPresets,
                            modifier = Modifier.testTag("reset_presets_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = "Reset Default Presets",
                                tint = OjanthaColors.TextSub
                            )
                        }
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    config.ratePresets.forEach { preset ->
                        val isSelected = preset.id == config.selectedPresetId
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .iosSpringPress(pressedScale = 0.97f) { onSelectPreset(preset.id) }
                                .testTag("studio_preset_${preset.id}"),
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) OjanthaColors.GoldGlow else OjanthaColors.TerminalBg,
                            border = BorderStroke(
                                1.3.dp,
                                if (isSelected) OjanthaColors.Gold else OjanthaColors.CardBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { onSelectPreset(preset.id) },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = OjanthaColors.Gold,
                                        unselectedColor = OjanthaColors.TextDim
                                    )
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isSelected) OjanthaColors.Gold else OjanthaColors.TextMain,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = "${preset.categoryButton} → ${preset.taskButton}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = OjanthaColors.TextSub
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(
                                            label = String.format(Locale.US, "$%.4f", preset.rateUsd),
                                            color = OjanthaColors.Gold,
                                            showDot = false
                                        )
                                        StatusPill(
                                            label = if (preset.requiresTwoFa) "2FA Key" else "No 2FA",
                                            color = if (preset.requiresTwoFa) OjanthaColors.Violet else OjanthaColors.Emerald,
                                            showDot = false
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        editingPreset = preset
                                        showPresetDialog = true
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit Preset",
                                        tint = OjanthaColors.Sky
                                    )
                                }

                                if (config.ratePresets.size > 1) {
                                    IconButton(
                                        onClick = { onDeletePreset(preset.id) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Delete Preset",
                                            tint = OjanthaColors.Crimson
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = {
                        editingPreset = null
                        showPresetDialog = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("add_rate_preset_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, OjanthaColors.Gold)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add Custom Rate",
                        tint = OjanthaColors.Gold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ADD CUSTOM RATE PRESET", color = OjanthaColors.Gold, fontWeight = FontWeight.Bold)
                }
            }
        }

        // 3. Automation Timings & Cooldowns
        item {
            GlassCard {
                SectionHeader(
                    title = "Engine Limits & Timings",
                    subtitle = "Batch limits, cooldowns, and checker delay"
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = batchLimit,
                        onValueChange = { batchLimit = it.filter(Char::isDigit) },
                        label = { Text("Batch Limit") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("batch_limit_input")
                    )
                    OutlinedTextField(
                        value = batchCooldown,
                        onValueChange = { batchCooldown = it.filter(Char::isDigit) },
                        label = { Text("Cooldown (min)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("batch_cooldown_input")
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = hourlyCooldown,
                        onValueChange = { hourlyCooldown = it.filter(Char::isDigit) },
                        label = { Text("Hourly 0 Sleep (m)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hourly_cooldown_input")
                    )
                    OutlinedTextField(
                        value = checkerDelay,
                        onValueChange = { checkerDelay = it.filter(Char::isDigit) },
                        label = { Text("Checker Delay (ms)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("checker_delay_input")
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        onSaveBotSettings(
                            targetBot,
                            startCmd,
                            tasksBtn,
                            startBtn,
                            confirmBtn,
                            twoFaKey,
                            batchLimit.toIntOrNull() ?: 20,
                            batchCooldown.toIntOrNull() ?: 5,
                            hourlyCooldown.toIntOrNull() ?: 10,
                            checkerDelay.toLongOrNull() ?: 1200L
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("save_bot_config_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OjanthaColors.Gold,
                        contentColor = Color(0xFF1A1200)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Save,
                        contentDescription = "Save Bot Configuration"
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("SAVE BOT CONFIGURATION", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showPresetDialog) {
        PresetEditorDialog(
            initial = editingPreset,
            onDismiss = { showPresetDialog = false },
            onSave = { preset ->
                onUpsertPreset(preset)
                showPresetDialog = false
            }
        )
    }
}

@Composable
private fun PresetEditorDialog(
    initial: TaskRatePreset?,
    onDismiss: () -> Unit,
    onSave: (TaskRatePreset) -> Unit
) {
    var label by remember { mutableStateOf(initial?.label ?: "") }
    var categoryBtn by remember { mutableStateOf(initial?.categoryButton ?: "Insta") }
    var taskBtn by remember { mutableStateOf(initial?.taskButton ?: "") }
    var rateText by remember {
        mutableStateOf(
            if (initial != null) String.format(Locale.US, "%.4f", initial.rateUsd) else "0.0380"
        )
    }
    var requiresTwoFa by remember { mutableStateOf(initial?.requiresTwoFa ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OjanthaColors.CardBg,
        title = {
            Text(
                text = if (initial == null) "Add Task Rate Preset" else "Edit Task Rate Preset",
                color = OjanthaColors.TextMain
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Display Label (e.g. Create Inst (No 2FA) ($0.038))") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preset_label_input")
                )
                OutlinedTextField(
                    value = categoryBtn,
                    onValueChange = { categoryBtn = it },
                    label = { Text("Bot Category Button (e.g. Insta or 🍪 (\$0.0350))") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preset_category_input")
                )
                OutlinedTextField(
                    value = taskBtn,
                    onValueChange = { taskBtn = it },
                    label = { Text("Exact Task Button Text in Bot") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preset_task_btn_input")
                )
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it },
                    label = { Text("Rate in USD (e.g. 0.038)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preset_rate_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Requires 2FA Key",
                        style = MaterialTheme.typography.bodyLarge,
                        color = OjanthaColors.TextMain
                    )
                    Switch(
                        checked = requiresTwoFa,
                        onCheckedChange = { requiresTwoFa = it },
                        modifier = Modifier.testTag("preset_2fa_switch")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeTaskBtn = taskBtn.trim().ifEmpty { label.trim() }
                    val safeLabel = label.trim().ifEmpty { safeTaskBtn }
                    val parsedRate = rateText.trim().toDoubleOrNull() ?: 0.0
                    onSave(
                        TaskRatePreset(
                            id = initial?.id ?: UUID.randomUUID().toString(),
                            label = safeLabel,
                            categoryButton = categoryBtn.trim(),
                            taskButton = safeTaskBtn,
                            rateUsd = parsedRate,
                            requiresTwoFa = requiresTwoFa
                        )
                    )
                },
                modifier = Modifier.testTag("save_preset_dialog_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OjanthaColors.Gold,
                    contentColor = Color(0xFF1A1200)
                )
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = OjanthaColors.TextSub)
            }
        }
    )
}
