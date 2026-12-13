package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CheckerState
import com.example.model.CookieBucket
import com.example.model.CookieEntry
import com.example.ui.components.GlassCard
import com.example.ui.components.IosGlossyIcon
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TerminalLogRow
import com.example.ui.components.iosSpringPress
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonYellow
import com.example.ui.theme.OjanthaColors

@Composable
fun CookiesScreen(
    entries: List<CookieEntry>,
    checkerState: CheckerState,
    onImportText: (String) -> Unit,
    onImportUri: (Uri) -> Unit,
    onExportUri: (Uri, CookieBucket) -> Unit,
    onBackupQueue: () -> Unit,
    onPromoteLiveToQueue: () -> Unit,
    onClearBucket: (CookieBucket) -> Unit,
    onDeleteEntry: (CookieEntry) -> Unit,
    onStartLiveCheck: () -> Unit,
    onStopLiveCheck: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedBucket by remember { mutableStateOf(CookieBucket.QUEUE) }
    var bulkPasteText by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    val detectedCount = remember(bulkPasteText) {
        if (bulkPasteText.isBlank()) 0
        else bulkPasteText.lineSequence()
            .map { it.trim() }
            .filter { it.contains("sessionid=") }
            .distinct()
            .count()
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportUri(uri)
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) onExportUri(uri, selectedBucket)
    }

    val filtered = remember(entries, selectedBucket) {
        entries.filter { it.bucket == selectedBucket }
    }
    val queueCount = remember(entries) { entries.count { it.bucket == CookieBucket.QUEUE } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Inline Bulk Cookie Paste Box (Always visible — used by BOTH Auto Bot & Live Checker)
        item {
            GlassCard(
                accentGradient = true,
                borderColor = NeonYellow.copy(alpha = 0.45f),
                glowColor = NeonYellow
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IosGlossyIcon(
                        icon = Icons.Rounded.Cookie,
                        contentDescription = "Cookies Vault",
                        gradientColors = listOf(NeonYellow, NeonGreen),
                        iconTint = Color(0xFF090B10),
                        size = 40.dp,
                        iconSize = 22.dp
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        SectionHeader(
                            title = "Paste Bulk Cookies",
                            subtitle = "Queue: $queueCount ready",
                            trailing = {
                                StatusPill(
                                    label = if (detectedCount > 0) "$detectedCount detected" else "Queue: $queueCount",
                                    color = if (detectedCount > 0) NeonYellow else NeonGreen,
                                    pulseDot = queueCount > 0
                                )
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = bulkPasteText,
                    onValueChange = { bulkPasteText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 128.dp, max = 210.dp)
                        .testTag("bulk_paste_cookies_input"),
                    label = { Text("Paste many cookies here (one per line)") },
                    placeholder = { Text("datr=...; sessionid=...;\ndatr=...; sessionid=...;") },
                    textStyle = MaterialTheme.typography.bodySmall,
                    trailingIcon = if (bulkPasteText.isNotEmpty()) {
                        {
                            IconButton(onClick = { bulkPasteText = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = "Clear Paste Box",
                                    tint = OjanthaColors.TextSub
                                )
                            }
                        }
                    } else null
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val clip = clipboard.getText()?.text.orEmpty()
                            if (clip.isNotBlank()) {
                                bulkPasteText = if (bulkPasteText.isBlank()) clip
                                else "$bulkPasteText\n$clip"
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("paste_clipboard_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, OjanthaColors.Violet)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = "Paste from Clipboard",
                            tint = OjanthaColors.Violet,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Paste Clipboard", color = OjanthaColors.Violet, maxLines = 1)
                    }

                    Button(
                        onClick = {
                            if (bulkPasteText.isNotBlank()) {
                                onImportText(bulkPasteText)
                                bulkPasteText = ""
                                selectedBucket = CookieBucket.QUEUE
                            }
                        },
                        enabled = detectedCount > 0,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("save_bulk_cookies_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OjanthaColors.Gold,
                            contentColor = Color(0xFF1A1200),
                            disabledContainerColor = OjanthaColors.CardBgHigh,
                            disabledContentColor = OjanthaColors.TextDim
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = "Save to Queue",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (detectedCount > 0) "Add ($detectedCount)" else "Add to Queue",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("text/plain", "*/*")) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("import_cookies_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, OjanthaColors.CardBorder)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileUpload,
                            contentDescription = "Import .txt",
                            tint = OjanthaColors.Sky,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Import .txt", color = OjanthaColors.Sky, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = { exportLauncher.launch(selectedBucket.fileName) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("export_cookies_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, OjanthaColors.CardBorder)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileDownload,
                            contentDescription = "Export Bucket",
                            tint = OjanthaColors.TextSub,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Export", color = OjanthaColors.TextSub, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = onBackupQueue,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("backup_cookies_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, OjanthaColors.CardBorder)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Backup,
                            contentDescription = "Backup Queue",
                            tint = OjanthaColors.TextSub,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // 2. Live Cookie Checker Card
        item {
            GlassCard(
                borderColor = if (checkerState.isChecking) OjanthaColors.Emerald.copy(alpha = 0.5f)
                else OjanthaColors.CardBorder
            ) {
                SectionHeader(
                    title = "Instagram 100% Live Checker",
                    subtitle = "Checks Queue ($queueCount) • Dead removed, Live kept for Bot",
                    trailing = {
                        StatusPill(
                            label = if (checkerState.isChecking) "Scanning" else "Ready",
                            color = if (checkerState.isChecking) OjanthaColors.Emerald else OjanthaColors.Sky
                        )
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MiniBadge("LIVE", "${checkerState.liveCount}", OjanthaColors.Emerald, Modifier.weight(1f))
                    MiniBadge("DEAD", "${checkerState.deadCount}", OjanthaColors.Crimson, Modifier.weight(1f))
                    MiniBadge("ERR", "${checkerState.errorCount}", OjanthaColors.Amber, Modifier.weight(1f))
                }

                if (checkerState.total > 0) {
                    Spacer(modifier = Modifier.height(12.dp))
                    val progress = (checkerState.checked.toFloat() / checkerState.total).coerceIn(0f, 1f)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Progress",
                            style = MaterialTheme.typography.labelMedium,
                            color = OjanthaColors.TextSub
                        )
                        Text(
                            text = "${checkerState.checked} / ${checkerState.total}",
                            style = MaterialTheme.typography.labelMedium,
                            color = OjanthaColors.Emerald
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50)),
                        color = OjanthaColors.Emerald,
                        trackColor = OjanthaColors.CardBorder
                    )
                }

                if (checkerState.results.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 140.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = OjanthaColors.TerminalBg,
                        border = BorderStroke(1.dp, OjanthaColors.CardBorder)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            checkerState.results.takeLast(5).forEach { res ->
                                TerminalLogRow(res)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        if (checkerState.isChecking) onStopLiveCheck() else onStartLiveCheck()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("run_live_check_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (checkerState.isChecking) OjanthaColors.Crimson else OjanthaColors.Emerald,
                        contentColor = if (checkerState.isChecking) OjanthaColors.TextMain else Color(0xFF041F15)
                    )
                ) {
                    Icon(
                        imageVector = if (checkerState.isChecking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = if (checkerState.isChecking) "Stop Live Check" else "Run Live Check"
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (checkerState.isChecking) "STOP CHECKER" else "RUN LIVE CHECKER ($queueCount)",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 3. Bucket Filter Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CookieBucket.entries.forEach { bucket ->
                        val count = entries.count { it.bucket == bucket }
                        val active = bucket == selectedBucket
                        val chipColor = when (bucket) {
                            CookieBucket.QUEUE -> OjanthaColors.Gold
                            CookieBucket.LIVE -> OjanthaColors.Emerald
                            CookieBucket.USED -> OjanthaColors.Sky
                            CookieBucket.LOGIN_FAILED -> OjanthaColors.Amber
                            CookieBucket.DEAD -> OjanthaColors.Crimson
                        }
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .iosSpringPress(pressedScale = 0.94f) { selectedBucket = bucket }
                                .testTag("bucket_tab_${bucket.name.lowercase()}"),
                            shape = RoundedCornerShape(16.dp),
                            color = if (active) chipColor.copy(alpha = 0.18f) else OjanthaColors.CardBg.copy(alpha = 0.55f),
                            border = BorderStroke(
                                1.3.dp,
                                if (active) chipColor else OjanthaColors.CardBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${bucket.displayName} ($count)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) chipColor else OjanthaColors.TextSub,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // Quick actions for current bucket
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selectedBucket.fileName} • ${filtered.size} items",
                        style = MaterialTheme.typography.labelMedium,
                        color = OjanthaColors.TextDim
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (selectedBucket == CookieBucket.LIVE && filtered.isNotEmpty()) {
                            TextButton(
                                onClick = onPromoteLiveToQueue,
                                modifier = Modifier.testTag("promote_live_to_queue_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = "Move Live to Queue",
                                    tint = OjanthaColors.Emerald,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Move → Queue", color = OjanthaColors.Emerald)
                            }
                        }

                        if (filtered.isNotEmpty()) {
                            IconButton(
                                onClick = { onClearBucket(selectedBucket) },
                                modifier = Modifier.testTag("clear_bucket_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = "Clear Bucket",
                                    tint = OjanthaColors.Crimson
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Cookie Items
        if (filtered.isEmpty()) {
            item {
                GlassCard {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Empty Bucket",
                                tint = OjanthaColors.TextDim,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No cookies in ${selectedBucket.displayName}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = OjanthaColors.TextSub
                            )
                            Text(
                                text = "Paste cookies above or import a .txt file",
                                style = MaterialTheme.typography.bodyMedium,
                                color = OjanthaColors.TextDim
                            )
                        }
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { entry ->
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (!entry.username.isNullOrBlank()) "@${entry.username}"
                                    else "UID ${entry.userId.ifBlank { "unknown" }}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = OjanthaColors.TextMain,
                                    fontWeight = FontWeight.Bold
                                )
                                if (!entry.note.isNullOrBlank()) {
                                    StatusPill(
                                        label = entry.note,
                                        color = OjanthaColors.Emerald,
                                        showDot = false
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = entry.rawCookie,
                                style = MaterialTheme.typography.bodySmall,
                                color = OjanthaColors.TextDim,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row {
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(entry.rawCookie))
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy Cookie",
                                    tint = OjanthaColors.Sky
                                )
                            }
                            IconButton(
                                onClick = { onDeleteEntry(entry) }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Delete Cookie",
                                    tint = OjanthaColors.Crimson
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
private fun MiniBadge(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = value, style = MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.Bold)
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = color.copy(alpha = 0.85f))
        }
    }
}
