package com.everest.box.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.everest.box.core.MirrorStatus
import com.everest.box.ui.theme.Everest

/** Big circular start/stop control with breathing rings while live. */
@Composable
fun StreamButton(status: MirrorStatus, onClick: () -> Unit, size: Dp = 168.dp) {
    val live = status is MirrorStatus.Live
    val busy = status is MirrorStatus.Starting
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2000, easing = LinearOutSlowInEasing), RepeatMode.Restart),
        label = "p",
    )
    val top by animateColorAsState(if (live) Color(0xFFFF6B5E) else Everest.Sky, label = "top")
    val bottom by animateColorAsState(if (live) Color(0xFFD7263D) else Everest.Blue, label = "bottom")

    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size * 1.4f)) {
        if (live || busy) {
            repeat(2) { i ->
                val p = (pulse + i * 0.5f) % 1f
                Box(
                    Modifier
                        .size(size)
                        .graphicsLayer {
                            scaleX = 1f + p * 0.38f; scaleY = 1f + p * 0.38f; alpha = (1f - p) * 0.45f
                        }
                        .background(top, CircleShape),
                )
            }
        }
        Box(
            Modifier
                .size(size)
                .bouncyClickable(pressedScale = 0.93f, onClick = onClick)
                .shadow(28.dp, CircleShape, ambientColor = bottom, spotColor = bottom)
                .background(Brush.linearGradient(listOf(top, bottom)), CircleShape)
                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = status::class,
                transitionSpec = { (scaleIn() + fadeIn()) togetherWith (scaleOut() + fadeOut()) },
                label = "icon",
            ) { kind ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = when (kind) {
                            MirrorStatus.Live::class -> Icons.Rounded.Stop
                            MirrorStatus.Starting::class -> Icons.Rounded.HourglassTop
                            else -> Icons.Rounded.CastConnected
                        },
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(size * 0.32f),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        when (kind) {
                            MirrorStatus.Live::class -> "Dừng"
                            MirrorStatus.Starting::class -> "Đang mở…"
                            else -> "Bắt đầu"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
fun StatusPill(text: String, color: Color, pulsing: Boolean = false, modifier: Modifier = Modifier) {
    val dotAlpha = if (pulsing) {
        val blink by rememberInfiniteTransition(label = "blink").animateFloat(
            initialValue = 1f, targetValue = 0.25f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "b",
        )
        blink
    } else 1f
    Row(
        modifier
            .background(color.copy(alpha = 0.16f), CircleShape)
            .border(1.dp, color.copy(alpha = 0.28f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(8.dp)
                .graphicsLayer { alpha = dotAlpha }
                .background(color, CircleShape),
        )
        Spacer(Modifier.width(7.dp))
        Text(text, color = color, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

/** Premium Apple iOS / CarPlay 3D squircle icon badge with specular glass rim & soft colored glow. */
@Composable
fun IconBadge(icon: ImageVector, tint: Color, size: Dp = 38.dp) {
    val shape = RoundedCornerShape(size * 0.30f)
    val hi = Color(
        red = (tint.red + 0.22f).coerceAtMost(1f),
        green = (tint.green + 0.22f).coerceAtMost(1f),
        blue = (tint.blue + 0.22f).coerceAtMost(1f),
        alpha = 1f,
    )
    val lo = Color(
        red = (tint.red * 0.62f).coerceAtLeast(0f),
        green = (tint.green * 0.62f).coerceAtLeast(0f),
        blue = (tint.blue * 0.68f).coerceAtLeast(0f),
        alpha = 1f,
    )
    Box(
        Modifier
            .size(size)
            .shadow(elevation = 8.dp, shape = shape, ambientColor = tint, spotColor = tint)
            .background(Brush.linearGradient(listOf(hi, tint, lo)), shape)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.48f), Color.White.copy(alpha = 0.08f)),
                ),
                shape = shape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.56f))
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = Everest.TextTertiary,
        modifier = modifier.padding(start = 6.dp, bottom = 8.dp),
    )
}

/** Permission / readiness widget. */
@Composable
fun PermissionTile(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(modifier = modifier, onClick = onClick, padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            IconBadge(icon, tint)
            Spacer(Modifier.weight(1f))
            AnimatedContent(targetState = granted, label = "granted") { ok ->
                if (ok) Icon(Icons.Rounded.CheckCircle, null, tint = Everest.Success, modifier = Modifier.size(24.dp))
                else Icon(Icons.Rounded.ChevronRight, null, tint = Everest.TextTertiary, modifier = Modifier.size(24.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = Everest.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Text(
            if (granted) "Đã sẵn sàng" else subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = if (granted) Everest.Success else Everest.TextSecondary,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Settings row: badge + texts + trailing control. */
@Composable
fun SettingRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    trailing: @Composable () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconBadge(icon, tint, size = 34.dp)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Everest.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Everest.TextSecondary)
        }
        trailing()
    }
}
