package com.example.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppTab
import com.example.model.LogEntry
import com.example.model.LogLevel
import com.example.ui.theme.GlassStroke
import com.example.ui.theme.GlassTint
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.NeonYellow
import com.example.ui.theme.OjanthaColors
import com.example.ui.theme.SpaceDark
import com.example.ui.theme.SpaceVoid
import kotlinx.coroutines.delay

/**
 * Apple iOS-style spring scale-down press modifier (60fps GPU-accelerated).
 */
fun Modifier.iosSpringPress(
    enabled: Boolean = true,
    pressedScale: Float = 0.95f,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.58f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "ios_spring_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Deep Space Dark (#090B10) background with subtle multi-layered neon nebula glows
 * so translucent glass cards refract rich color depth behind them.
 */
@Composable
fun DeepSpaceBackground(
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(SpaceVoid, SpaceDark, SpaceVoid)
                )
            )
    ) {
        val w = size.width
        val h = size.height

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(NeonBlue.copy(alpha = 0.14f), Color.Transparent),
                center = Offset(w * 0.88f, h * 0.10f),
                radius = w * 0.68f
            ),
            center = Offset(w * 0.88f, h * 0.10f),
            radius = w * 0.68f
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(NeonGreen.copy(alpha = 0.11f), Color.Transparent),
                center = Offset(w * 0.12f, h * 0.34f),
                radius = w * 0.62f
            ),
            center = Offset(w * 0.12f, h * 0.34f),
            radius = w * 0.62f
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(NeonViolet.copy(alpha = 0.12f), Color.Transparent),
                center = Offset(w * 0.82f, h * 0.68f),
                radius = w * 0.70f
            ),
            center = Offset(w * 0.82f, h * 0.68f),
            radius = w * 0.70f
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(NeonYellow.copy(alpha = 0.08f), Color.Transparent),
                center = Offset(w * 0.25f, h * 0.90f),
                radius = w * 0.58f
            ),
            center = Offset(w * 0.25f, h * 0.90f),
            radius = w * 0.58f
        )
    }
}

/**
 * iOS-style frosted Glassmorphism card with translucent backdrop, background-only blur,
 * specular sheen, 1.dp luminous gradient border, and optional spring press interaction.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = GlassStroke,
    accentGradient: Boolean = false,
    glowColor: Color? = null,
    cornerRadius: Dp = 22.dp,
    contentPadding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            borderColor.copy(alpha = (borderColor.alpha * 1.45f).coerceAtMost(0.9f)),
            Color.White.copy(alpha = 0.14f),
            borderColor.copy(alpha = (borderColor.alpha * 0.55f).coerceAtLeast(0.12f))
        )
    )

    val interactiveModifier = if (onClick != null) {
        modifier
            .fillMaxWidth()
            .iosSpringPress(onClick = onClick)
    } else {
        modifier.fillMaxWidth()
    }

    val shadowModifier = if (glowColor != null) {
        interactiveModifier.shadow(
            elevation = 16.dp,
            shape = shape,
            ambientColor = glowColor.copy(alpha = 0.45f),
            spotColor = glowColor.copy(alpha = 0.55f)
        )
    } else {
        interactiveModifier
    }

    Box(
        modifier = shadowModifier
            .clip(shape)
            .border(1.dp, borderBrush, shape)
    ) {
        // Dedicated background layer so blur never blurs foreground text/icons
        val blurMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Modifier.blur(18.dp)
        } else {
            Modifier
        }

        Box(
            modifier = Modifier
                .matchParentSize()
                .then(blurMod)
                .background(
                    if (accentGradient) {
                        Brush.linearGradient(
                            colors = listOf(
                                GlassTint.copy(alpha = 0.72f),
                                Color(0xFF0E1420).copy(alpha = 0.62f)
                            )
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(
                                GlassTint.copy(alpha = 0.58f),
                                Color(0xFF0C1019).copy(alpha = 0.50f)
                            )
                        )
                    }
                )
        )

        // Subtle glass specular highlight sheen on top-left corner
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.11f),
                            Color.Transparent,
                            Color.White.copy(alpha = 0.03f)
                        ),
                        start = Offset.Zero,
                        end = Offset(600f, 600f)
                    )
                )
        )

        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

/**
 * Aesthetic OJANTHA NEXUS brand logo rendered inside a glossy iOS squircle frame.
 */
@Composable
fun IosBrandLogo(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    val shape = RoundedCornerShape((size.value * 0.28f).dp)
    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = NeonYellow.copy(alpha = 0.45f),
                spotColor = NeonBlue.copy(alpha = 0.55f)
            )
            .clip(shape)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        NeonYellow.copy(alpha = 0.7f),
                        NeonGreen.copy(alpha = 0.55f),
                        NeonBlue.copy(alpha = 0.7f)
                    )
                ),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.nexus_app_icon_1797124235603),
            contentDescription = "Ojantha Nexus Logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Apple iOS-style glossy 3D squircle icon badge with neon gradient & inner specular highlight.
 */
@Composable
fun IosGlossyIcon(
    icon: ImageVector,
    contentDescription: String?,
    gradientColors: List<Color>,
    modifier: Modifier = Modifier,
    iconTint: Color = Color.White,
    size: Dp = 46.dp,
    iconSize: Dp = 24.dp
) {
    val corner = (size.value * 0.28f).dp
    val shape = RoundedCornerShape(corner)
    val primaryGlow = gradientColors.firstOrNull() ?: NeonBlue

    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = primaryGlow.copy(alpha = 0.55f),
                spotColor = primaryGlow.copy(alpha = 0.7f)
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = gradientColors,
                    start = Offset(0f, 0f),
                    end = Offset(120f, 120f)
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.55f),
                        Color.White.copy(alpha = 0.10f)
                    )
                ),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        // iOS top-half glossy glass reflection overlay
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = 0.34f),
                        0.48f to Color.White.copy(alpha = 0.08f),
                        0.52f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.18f)
                    )
                )
        )

        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Bright Neon Yellow / Crimson gradient CTA button with iOS spring press,
 * breathing outer aura, and expanding Canvas ripple/wave animation on tap.
 */
@Composable
fun NeonRippleButton(
    text: String,
    icon: ImageVector,
    isRunning: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 52.dp,
    idleColors: List<Color> = listOf(NeonYellow, Color(0xFFFFC400), Color(0xFFFFEA59)),
    idleGlow: Color = NeonYellow
) {
    var tapTrigger by remember { mutableIntStateOf(0) }
    val rippleProgress = remember { Animatable(1f) }

    LaunchedEffect(tapTrigger) {
        if (tapTrigger > 0) {
            rippleProgress.snapTo(0f)
            rippleProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
            )
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "cta_aura")
    val auraAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.78f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_alpha"
    )

    val gradientColors = if (isRunning) {
        listOf(NeonCrimson, Color(0xFFFF1A47), Color(0xFFD90429))
    } else {
        idleColors
    }
    val auraColor = if (isRunning) NeonCrimson else idleGlow
    val contentColor = if (isRunning) Color.White else Color(0xFF0A1014)
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .minimumInteractiveComponentSize()
            .shadow(
                elevation = 18.dp,
                shape = shape,
                ambientColor = auraColor.copy(alpha = auraAlpha),
                spotColor = auraColor.copy(alpha = auraAlpha)
            )
            .iosSpringPress(pressedScale = 0.96f) {
                tapTrigger += 1
                onClick()
            }
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = gradientColors
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.65f),
                        Color.White.copy(alpha = 0.12f)
                    )
                ),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        // Glossy top sheen
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = 0.28f),
                        0.45f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.12f)
                    )
                )
        )

        // Expanding dual wave ripple animation on click
        val progress = rippleProgress.value
        if (progress < 0.99f) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val maxR = size.width * 0.72f
                val wave1Alpha = (1f - progress) * 0.55f
                drawCircle(
                    color = Color.White.copy(alpha = wave1Alpha),
                    radius = maxR * progress,
                    center = center,
                    style = Stroke(width = 6f * (1f - progress) + 1f)
                )
                val secondProgress = ((progress - 0.16f) / 0.84f).coerceIn(0f, 1f)
                if (secondProgress > 0f) {
                    drawCircle(
                        color = Color.White.copy(alpha = (1f - secondProgress) * 0.4f),
                        radius = maxR * secondProgress,
                        center = center,
                        style = Stroke(width = 4f * (1f - secondProgress) + 1f)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    showDot: Boolean = true,
    pulseDot: Boolean = false
) {
    val pulse = rememberInfiniteTransition(label = "pill_pulse")
    val dotScale by pulse.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pill_dot_scale"
    )

    Surface(
        modifier = modifier.shadow(
            elevation = 6.dp,
            shape = RoundedCornerShape(50),
            ambientColor = color.copy(alpha = 0.35f),
            spotColor = color.copy(alpha = 0.45f)
        ),
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .graphicsLayer {
                            if (pulseDot) {
                                scaleX = dotScale
                                scaleY = dotScale
                            }
                        }
                        .clip(CircleShape)
                        .background(color)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = color,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = OjanthaColors.TextMain,
                fontWeight = FontWeight.Bold
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = OjanthaColors.TextSub
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

/**
 * Typewriter terminal log row for LIVE ACTIVITY.
 * When [animateTypewriter] is true, characters stream smoothly with a blinking neon cursor.
 */
@Composable
fun TypewriterTerminalLogRow(
    entry: LogEntry,
    animateTypewriter: Boolean = false
) {
    val (color, icon) = when (entry.level) {
        LogLevel.OK -> NeonGreen to "✔"
        LogLevel.ERR -> NeonCrimson to "✘"
        LogLevel.INFO -> NeonBlue to "◉"
        LogLevel.WARN -> NeonAmber to "⚠"
    }

    var visibleCount by remember(entry.id, entry.message) {
        mutableIntStateOf(if (animateTypewriter) 0 else entry.message.length)
    }

    LaunchedEffect(entry.id, entry.message, animateTypewriter) {
        if (!animateTypewriter) {
            visibleCount = entry.message.length
            return@LaunchedEffect
        }
        visibleCount = 0
        val total = entry.message.length
        while (visibleCount < total) {
            visibleCount += 1
            delay(18L)
        }
    }

    val cursorTransition = rememberInfiniteTransition(label = "cursor_blink")
    val cursorAlpha by cursorTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(480),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursor_alpha"
    )

    val displayedText = entry.message.take(visibleCount.coerceIn(0, entry.message.length))
    val showCursor = animateTypewriter

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = entry.timestamp,
            style = MaterialTheme.typography.bodySmall,
            color = OjanthaColors.TextDim
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = icon,
            style = MaterialTheme.typography.bodySmall,
            color = color,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.width(8.dp))
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = displayedText + if (showCursor && visibleCount < entry.message.length) "▌" else "",
                style = MaterialTheme.typography.bodySmall,
                color = if (animateTypewriter) color.copy(alpha = 0.95f) else OjanthaColors.TextMain.copy(alpha = 0.92f)
            )
            if (showCursor && visibleCount >= entry.message.length) {
                Text(
                    text = " ▌",
                    style = MaterialTheme.typography.bodySmall,
                    color = NeonGreen.copy(alpha = cursorAlpha)
                )
            }
        }
    }
}

@Composable
fun TerminalLogRow(entry: LogEntry) {
    TypewriterTerminalLogRow(entry = entry, animateTypewriter = false)
}

data class DockNavItem(
    val tab: AppTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val gradientColors: List<Color>,
    val testTag: String
)

/**
 * Floating iOS Glassmorphism Bottom Navigation Dock.
 * Selected icon floats upward with a spring animation and displays a neon gradient line underneath.
 */
@Composable
fun FloatingGlassDock(
    items: List<DockNavItem>,
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val dockShape = RoundedCornerShape(30.dp)
    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(22.dp)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 24.dp,
                    shape = dockShape,
                    ambientColor = NeonBlue.copy(alpha = 0.25f),
                    spotColor = NeonGreen.copy(alpha = 0.22f)
                )
                .clip(dockShape)
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.30f),
                            NeonBlue.copy(alpha = 0.28f),
                            NeonGreen.copy(alpha = 0.24f),
                            Color.White.copy(alpha = 0.14f)
                        )
                    ),
                    shape = dockShape
                )
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .then(blurModifier)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF141B29).copy(alpha = 0.84f),
                                Color(0xFF0B0E17).copy(alpha = 0.90f)
                            )
                        )
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    val selected = item.tab == selectedTab
                    val floatOffsetY by animateDpAsState(
                        targetValue = if (selected) (-5).dp else 0.dp,
                        animationSpec = spring(
                            dampingRatio = 0.58f,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "dock_float_${item.testTag}"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.08f else 0.95f,
                        animationSpec = spring(
                            dampingRatio = 0.62f,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "dock_scale_${item.testTag}"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .iosSpringPress(pressedScale = 0.90f) {
                                onSelectTab(item.tab)
                            }
                            .padding(vertical = 2.dp)
                            .testTag(item.testTag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .offset(y = floatOffsetY)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                IosGlossyIcon(
                                    icon = item.selectedIcon,
                                    contentDescription = item.label,
                                    gradientColors = item.gradientColors,
                                    iconTint = Color(0xFF090B10),
                                    size = 36.dp,
                                    iconSize = 20.dp
                                )
                            } else {
                                Box(
                                    modifier = Modifier.size(36.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = item.unselectedIcon,
                                        contentDescription = item.label,
                                        tint = OjanthaColors.TextSub,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) NeonYellow else OjanthaColors.TextSub,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        AnimatedVisibility(
                            visible = selected,
                            enter = fadeIn() + scaleIn(),
                            exit = fadeOut() + scaleOut()
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(26.dp)
                                    .height(3.dp)
                                    .shadow(
                                        elevation = 6.dp,
                                        shape = CircleShape,
                                        ambientColor = NeonYellow,
                                        spotColor = NeonGreen
                                    )
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(NeonYellow, NeonGreen, NeonBlue)
                                        )
                                    )
                            )
                        }
                        if (!selected) {
                            Spacer(modifier = Modifier.height(3.dp))
                        }
                    }
                }
            }
        }
    }
}
