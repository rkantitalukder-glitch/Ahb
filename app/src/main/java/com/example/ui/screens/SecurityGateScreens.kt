package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.sync.GateState
import com.example.core.sync.UpdateMetadata
import com.example.core.telemetry.NodePathC
import com.example.ui.components.iosSpringPress

private val GateBg = Color(0xFF050817)
private val GateViolet = Color(0xFF8B35FF)
private val GateCyan = Color(0xFF00D9FF)
private val GateMuted = Color(0xFF9BA8CA)
private val GateWhite = Color(0xFFF5F7FF)
private val GateGreen = Color(0xFF00E58A)
private val GateCrimson = Color(0xFFFF3B5C)

@Composable
fun SecureAccessLockScreen(
    gateState: GateState,
    onVerifyClick: () -> Unit,
    onCopiedMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = true) {
        // Non-dismissible lock gate
    }

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val isChecking = gateState is GateState.Checking
    val isTamper = (gateState as? GateState.Locked)?.isTamper == true
    val telegramUrl = (gateState as? GateState.Locked)?.telegramChannelUrl
        ?: NodePathC.resolveTelegramChannelUrl()

    val statusText = when {
        isChecking -> "CHECKING"
        isTamper -> "TAMPER"
        else -> "READY"
    }
    val statusColor = when {
        isChecking -> GateCyan
        isTamper -> GateCrimson
        else -> Color(0xFF67F5C0)
    }
    val noticeText = when (gateState) {
        is GateState.Checking -> "Verifying device license and update policy with server..."
        is GateState.Locked -> gateState.reason
        else -> "License activation required. Send your device ID to the administrator to request access."
    }

    val infinite = rememberInfiniteTransition(label = "hud_spin")
    val hudAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "hud_angle"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GateBg)
    ) {
        GateBackdropGlow()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 20.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier.widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Brand Header + SECURE CHECK pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .shadow(
                                    elevation = 16.dp,
                                    shape = RoundedCornerShape(16.dp),
                                    ambientColor = Color(0xFF663DFF),
                                    spotColor = Color(0xFF663DFF)
                                )
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF05C9FF), Color(0xFF6736FF), Color(0xFFA42CFF))
                                    )
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "ON",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 19.sp
                            )
                        }
                        Column {
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(color = GateWhite)) { append("OJANTHA ") }
                                    withStyle(SpanStyle(color = Color(0xFFA66BFF))) { append("NEXUS") }
                                },
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "PREMIUM AUTOMATION SUITE",
                                color = Color(0xFF9CA8CA),
                                fontSize = 9.sp,
                                letterSpacing = 1.8.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        shape = RoundedCornerShape(30.dp),
                        color = Color(0x88071C1B),
                        border = BorderStroke(1.dp, Color(0x5500D98A))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .shadow(8.dp, CircleShape, ambientColor = GateGreen, spotColor = GateGreen)
                                    .clip(CircleShape)
                                    .background(GateGreen)
                            )
                            Text(
                                text = "SECURE CHECK",
                                color = Color(0xFFC8D8E9),
                                fontSize = 9.sp,
                                letterSpacing = 0.9.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                // Rotating Conic HUD Ring + Shield Hexagon
                Box(
                    modifier = Modifier.size(134.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .rotate(hudAngle)
                    ) {
                        drawCircle(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    GateCyan,
                                    Color.Transparent,
                                    GateViolet,
                                    Color.Transparent
                                )
                            ),
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawCircle(
                            color = Color(0x667183D8),
                            radius = size.minDimension / 2f - 8.dp.toPx(),
                            style = Stroke(
                                width = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                            )
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(102.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(
                                Brush.linearGradient(listOf(Color(0xFF17264B), Color(0xFF10172F)))
                            )
                            .border(1.dp, Color(0x558296FF), RoundedCornerShape(28.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "⬡",
                            color = Color(0xFF64EAFF),
                            fontSize = 46.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = "DEVICE AUTHENTICATION",
                    color = Color(0xFF65DFFF),
                    fontSize = 11.sp,
                    letterSpacing = 3.5.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Verify ",
                        color = GateWhite,
                        fontSize = 29.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "your device",
                        style = TextStyle(
                            brush = Brush.horizontalGradient(listOf(Color(0xFFC26AFF), Color(0xFF35CFFF))),
                            fontSize = 29.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Confirm your device to continue securely.",
                    color = GateMuted,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                // Main Glass Panel
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 24.dp,
                            shape = RoundedCornerShape(26.dp),
                            ambientColor = Color.Black,
                            spotColor = Color.Black
                        )
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xE8161F3E), Color(0xE80D1227))
                            )
                        )
                        .border(1.dp, Color(0x3D8292D1), RoundedCornerShape(26.dp))
                        .padding(18.dp)
                ) {
                    Column {
                        // 3-Step Horizontal Stepper
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.68f)
                                    .height(2.dp)
                                    .align(Alignment.TopCenter)
                                    .padding(top = 0.dp)
                                    .offsetY(17.dp)
                                    .background(Color(0xFF354063))
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                StepNode(
                                    symbol = "✓",
                                    label = "CONNECTED",
                                    bgColor = Color(0xFF07533E),
                                    borderColor = Color(0xFF00DF9A),
                                    textColor = Color(0xFF8DFFCE),
                                    modifier = Modifier.weight(1f)
                                )
                                StepNode(
                                    symbol = "●",
                                    label = "DEVICE READ",
                                    bgColor = Color(0xFF3920A2),
                                    borderColor = Color(0xFF9B75FF),
                                    textColor = Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                                StepNode(
                                    symbol = if (isTamper) "!" else "▣",
                                    label = "LICENSE",
                                    bgColor = if (isTamper) Color(0xFF531222) else Color(0xFF222C59),
                                    borderColor = if (isTamper) GateCrimson else Color(0xFF766BFF),
                                    textColor = if (isTamper) Color(0xFFFFB4C0) else Color(0xFFB8C5FF),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Inner Device Card
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF19264B), Color(0xFF17183D))
                                    )
                                )
                                .border(1.dp, Color(0x776865D4), RoundedCornerShape(20.dp))
                                .padding(16.dp)
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "YOUR DEVICE ID",
                                        color = Color(0xFFAAB8DA),
                                        fontSize = 10.sp,
                                        letterSpacing = 1.8.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = statusColor.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f))
                                    ) {
                                        Text(
                                            text = statusText,
                                            color = statusColor,
                                            fontSize = 9.sp,
                                            letterSpacing = 1.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                Text(
                                    text = gateState.hwid,
                                    color = GateWhite,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("lock_device_hwid_text")
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                // COPY DEVICE ID button
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .minimumInteractiveComponentSize()
                                        .iosSpringPress(pressedScale = 0.97f) {
                                            clipboard.setText(AnnotatedString(gateState.hwid))
                                            onCopiedMessage("Device ID copied: ${gateState.hwid}")
                                        }
                                        .testTag("lock_copy_hwid_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0x0DFFFFFF),
                                    border = BorderStroke(1.dp, Color(0xFF59658D))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "Copy Device ID",
                                            tint = Color(0xFFF3F5FF),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "COPY DEVICE ID",
                                            color = Color(0xFFF3F5FF),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.8.sp
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Notice row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(25.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isTamper) Color(0xFF4F1323) else Color(0xFF1C3261)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isTamper) "!" else "i",
                                    color = if (isTamper) Color(0xFFFF9AAD) else Color(0xFF8BDFFF),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp
                                )
                            }
                            Text(
                                text = noticeText,
                                color = if (isTamper) Color(0xFFFFB0BE) else Color(0xFFA8B3D0),
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // VERIFY ACCESS Primary Gradient CTA
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .minimumInteractiveComponentSize()
                        .shadow(
                            elevation = 18.dp,
                            shape = RoundedCornerShape(18.dp),
                            ambientColor = Color(0x66642DFF),
                            spotColor = Color(0x66642DFF)
                        )
                        .iosSpringPress(enabled = !isChecking, pressedScale = 0.97f) {
                            onVerifyClick()
                        }
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF8528F5), Color(0xFF4936E8), Color(0xFF00AEEA))
                            )
                        )
                        .border(1.dp, Color(0x889B8AFF), RoundedCornerShape(18.dp))
                        .testTag("lock_verify_access_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (isChecking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "VERIFYING ACCESS...",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = "Verify Access",
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "VERIFY ACCESS",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Contact Admin (Telegram) Button
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .minimumInteractiveComponentSize()
                        .iosSpringPress(pressedScale = 0.97f) {
                            openExternalUrl(context, telegramUrl)
                        }
                        .testTag("lock_contact_admin_button"),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0x1400D9FF),
                    border = BorderStroke(1.dp, Color(0x6600D9FF))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Contact Admin on Telegram",
                            tint = GateCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "CONTACT ADMIN (TELEGRAM)",
                            color = GateCyan,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = Color(0xFF7381A5))) {
                            append("Protected access for ")
                        }
                        withStyle(SpanStyle(color = Color(0xFFB98AFF), fontWeight = FontWeight.Bold)) {
                            append("OJANTHA NEXUS")
                        }
                        withStyle(SpanStyle(color = Color(0xFF7381A5))) {
                            append("\nLicense status must be verified securely by the app server.")
                        }
                    },
                    fontSize = 11.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun ForceUpdateGateScreen(
    update: UpdateMetadata,
    isChecking: Boolean,
    onCheckAgain: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = true) {
        // Unskippable until admin disables mandatory update gate on server
    }

    val context = LocalContext.current
    val joinUrl = update.telegramChannelUrl.ifBlank { NodePathC.resolveTelegramChannelUrl() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GateBg)
    ) {
        GateBackdropGlow()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.linearGradient(listOf(Color(0xE8161F3E), Color(0xE80D1227)))
                    )
                    .border(1.dp, Color(0x6600D9FF), RoundedCornerShape(28.dp))
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF00D9FF), Color(0xFF8B35FF)))
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = "Required Update",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = GateCyan.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, GateCyan.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "REQUIRED UPDATE • v${update.version}",
                        color = GateCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = update.title,
                    color = GateWhite,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = update.message,
                    color = GateMuted,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    textAlign = TextAlign.Center
                )

                if (update.updatedAt.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Updated: ${update.updatedAt}",
                        color = Color(0xFF7381A5),
                        fontSize = 11.sp
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Join Telegram Group CTA
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .minimumInteractiveComponentSize()
                        .iosSpringPress(pressedScale = 0.97f) {
                            openExternalUrl(context, joinUrl)
                        }
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF8528F5), Color(0xFF4936E8), Color(0xFF00AEEA))
                            )
                        )
                        .border(1.dp, Color(0x889B8AFF), RoundedCornerShape(18.dp))
                        .testTag("force_update_join_telegram_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Join Telegram Group",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "JOIN TELEGRAM GROUP",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Check Again button
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .minimumInteractiveComponentSize()
                        .iosSpringPress(enabled = !isChecking, pressedScale = 0.97f) {
                            onCheckAgain()
                        }
                        .testTag("force_update_check_again_button"),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0x12FFFFFF),
                    border = BorderStroke(1.dp, Color(0xFF59658D))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (isChecking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = GateCyan,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "CHECKING SERVER...",
                                color = GateCyan,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Check Again",
                                tint = GateWhite,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "CHECK AGAIN",
                                color = GateWhite,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepNode(
    symbol: String,
    label: String,
    bgColor: Color,
    borderColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(35.dp)
                .clip(CircleShape)
                .background(bgColor)
                .border(1.4.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = symbol,
                color = textColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(7.dp))
        Text(
            text = label,
            color = Color(0xFFAEB9D7),
            fontSize = 10.sp,
            letterSpacing = 0.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun GateBackdropGlow() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x33512ABF), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.30f),
                radius = w * 0.65f
            ),
            center = Offset(w * 0.5f, h * 0.30f),
            radius = w * 0.65f
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x1F00AEFF), Color.Transparent),
                center = Offset(w * 0.95f, h * 0.62f),
                radius = w * 0.60f
            ),
            center = Offset(w * 0.95f, h * 0.62f),
            radius = w * 0.60f
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x226F1DFF), Color.Transparent),
                center = Offset(0f, h * 0.88f),
                radius = w * 0.55f
            ),
            center = Offset(0f, h * 0.88f),
            radius = w * 0.55f
        )
    }
}

private fun Modifier.offsetY(dp: androidx.compose.ui.unit.Dp): Modifier =
    this.padding(top = dp)

private fun openExternalUrl(context: android.content.Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
