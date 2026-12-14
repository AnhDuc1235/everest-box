package com.everest.box.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.everest.box.ui.theme.Everest
import kotlinx.coroutines.delay

/** Customizable iOS Liquid-Glass widget box style shared across every dashboard card. */
data class WidgetBoxStyle(
    val tintColor: Color = Color.White,
    val opacity: Float = 0.14f,
)

val LocalWidgetBoxStyle = compositionLocalOf { WidgetBoxStyle() }

/** Smooth iOS spring entrance animation (subtle lift + scale + fade, staggered by [delayMs]). */
@Composable
fun Modifier.iosEntrance(delayMs: Long = 0L): Modifier {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (delayMs > 0L) delay(delayMs)
        visible = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow),
        label = "inAlpha",
    )
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.94f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 320f),
        label = "inScale",
    )
    val offsetY by animateFloatAsState(
        targetValue = if (visible) 0f else 28f,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 320f),
        label = "inY",
    )
    return this.graphicsLayer {
        this.alpha = alpha
        this.scaleX = scale
        this.scaleY = scale
        this.translationY = offsetY
    }
}

/** Authentic iOS spring press physics: elastic scale-down + light haptic tick, no Material ripple. */
@Composable
fun Modifier.bouncyClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.95f,
    onClick: () -> Unit,
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = 480f),
        label = "press",
    )
    val haptics = LocalHapticFeedback.current
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = interaction, indication = null, enabled = enabled) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        }
}

/**
 * Apple iOS / visionOS Liquid-Glass rounded widget card.
 * Automatically animates to the user's chosen widget box color & translucency from [LocalWidgetBoxStyle].
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val boxStyle = LocalWidgetBoxStyle.current
    val op = boxStyle.opacity.coerceIn(0f, 1f)
    val baseTop by animateColorAsState(
        targetValue = boxStyle.tintColor.copy(alpha = op),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "cardTop",
    )
    val baseBottom by animateColorAsState(
        targetValue = boxStyle.tintColor.copy(alpha = (op * if (op > 0.7f) 0.92f else 0.65f).coerceIn(0f, 1f)),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "cardBot",
    )
    // Border fades smoothly to 0 when user sets 0% transparent so widgets blend straight onto wallpaper!
    val borderFactor = (op * 4f).coerceIn(0f, 1f)
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier = modifier
            .then(if (onClick != null) Modifier.bouncyClickable(onClick = onClick) else Modifier)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(baseTop, baseBottom)))
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.24f * borderFactor),
                        Color.White.copy(alpha = 0.06f * borderFactor),
                    ),
                ),
                shape = shape,
            )
            .padding(padding),
        content = content,
    )
}

/**
 * Razor-thin iOS scrubber / volume slider with pixel-accurate tap-to-seek and drag-to-seek.
 * Uses exact track bounds (matching [basePad]) and [rememberUpdatedState] so taps always land
 * on the exact touched position without stale closure bugs.
 */
@Composable
fun IosThinSlider(
    value: Float,
    enabled: Boolean,
    activeColor: Color,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (Float) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val clamped = value.coerceIn(0f, 1f)
    var dragging by remember { mutableStateOf(false) }
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)
    val thumbScale by animateFloatAsState(
        targetValue = if (dragging) 1.32f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "thumbScale",
    )

    Box(
        modifier = modifier
            .height(34.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                val basePadPx = 8.dp.toPx()
                fun xToFrac(x: Float): Float {
                    val usableW = (size.width - basePadPx * 2f).coerceAtLeast(1f)
                    return ((x - basePadPx) / usableW).coerceIn(0f, 1f)
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    dragging = true
                    var lastFrac = xToFrac(down.position.x)
                    latestOnChange(lastFrac)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        change.consume()
                        val f = xToFrac(change.position.x)
                        if (kotlin.math.abs(f - lastFrac) > 0.001f) {
                            lastFrac = f
                            latestOnChange(f)
                        }
                    }
                    dragging = false
                    latestOnFinished(lastFrac)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val trackH = (if (dragging) 5.5f else 4f).dp.toPx()
            val thumbR = 6.2.dp.toPx() * thumbScale
            val basePad = 8.dp.toPx()
            val cy = size.height / 2f
            val usableW = (size.width - basePad * 2f).coerceAtLeast(1f)
            val thumbX = basePad + clamped * usableW

            drawRoundRect(
                color = Color.White.copy(alpha = 0.22f),
                topLeft = Offset(basePad, cy - trackH / 2f),
                size = Size(usableW, trackH),
                cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
            )
            drawRoundRect(
                color = activeColor.copy(alpha = if (enabled) 1f else 0.45f),
                topLeft = Offset(basePad, cy - trackH / 2f),
                size = Size((thumbX - basePad).coerceAtLeast(0f), trackH),
                cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
            )
            drawCircle(
                color = Color.White.copy(alpha = if (enabled) 1f else 0.7f),
                radius = thumbR,
                center = Offset(thumbX, cy),
            )
        }
    }
}

/** Pixel-faithful iOS switch with the "stretchy" thumb. */
@Composable
fun IosSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val track by animateColorAsState(
        if (checked) Everest.Success else Color.White.copy(alpha = 0.18f), label = "track",
    )
    val thumbWidth by animateDpAsState(
        if (pressed) 33.dp else 27.dp, spring(stiffness = Spring.StiffnessMedium), label = "stretch",
    )
    val travel by animateDpAsState(
        if (checked) 20.dp else 0.dp, spring(dampingRatio = 0.62f, stiffness = 520f), label = "thumb",
    )
    Box(
        modifier
            .size(51.dp, 31.dp)
            .clip(CircleShape)
            .background(track)
            .clickable(interactionSource = interaction, indication = null) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onCheckedChange(!checked)
            }
            .padding(2.dp),
    ) {
        val x = if (checked) travel - (thumbWidth - 27.dp) else travel
        Box(
            Modifier
                .offset(x = x)
                .size(thumbWidth, 27.dp)
                .shadow(3.dp, CircleShape)
                .background(Color.White, CircleShape),
        )
    }
}

/** iOS segmented control with a sliding, springy selection pill. */
@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(3.dp),
    ) {
        val segment = maxWidth / options.size
        val x by animateDpAsState(
            segment * selectedIndex, spring(dampingRatio = 0.75f, stiffness = 420f), label = "seg",
        )
        Box(
            Modifier
                .offset(x = x)
                .width(segment)
                .fillMaxHeight()
                .shadow(4.dp, RoundedCornerShape(9.dp))
                .background(Everest.Blue, RoundedCornerShape(9.dp)),
        )
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, label ->
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            if (i != selectedIndex) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(i)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (i == selectedIndex) Color.White else Everest.TextSecondary,
                    )
                }
            }
        }
    }
}
