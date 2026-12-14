package com.everest.box.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.SpeakerPhone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.everest.box.core.CallPhase
import com.everest.box.core.CallUiState
import com.everest.box.core.CarAudioRouter
import com.everest.box.ui.theme.Everest
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Apple CarPlay / iOS Dynamic Island-style in-app Car Call Bar.
 * Shows caller info, live timer, Mute, Speakerphone, Call Volume slider, and End Call
 * without leaving Everest Box.
 */
@Composable
fun ActiveCallBar(
    callState: CallUiState,
    onEndCall: () -> Unit,
    onAnswerCall: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    AnimatedVisibility(
        visible = callState is CallUiState.InCall,
        enter = expandVertically(
            animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow),
        ) + fadeIn(tween(240)),
        exit = shrinkVertically(
            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
        ) + fadeOut(tween(180)),
        modifier = modifier.fillMaxWidth(),
    ) {
        val active = callState as? CallUiState.InCall ?: return@AnimatedVisibility
        var elapsedSec by remember(active.startedAtMs, active.phase) { mutableLongStateOf(0L) }
        val callVol by CarAudioRouter.callVolume.collectAsStateWithLifecycle()

        LaunchedEffect(active.startedAtMs, active.phase) {
            while (true) {
                elapsedSec = ((System.currentTimeMillis() - active.startedAtMs) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
        }

        val pulse by rememberInfiniteTransition(label = "callPulse").animateFloat(
            initialValue = 0.4f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
            label = "p",
        )

        val shape = RoundedCornerShape(24.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .shadow(16.dp, shape, ambientColor = Everest.Success, spotColor = Color.Black)
                .clip(shape)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xF00B2218), Color(0xF00D2B24), Color(0xF00A1E36)),
                    ),
                )
                .border(
                    1.dp,
                    Brush.verticalGradient(
                        listOf(Everest.Success.copy(alpha = 0.55f), Color.White.copy(alpha = 0.14f)),
                    ),
                    shape,
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Pulsing green phone badge
                Box(
                    Modifier
                        .size(44.dp)
                        .background(Everest.Success.copy(alpha = 0.22f), CircleShape)
                        .border(1.dp, Everest.Success.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.PhoneInTalk,
                        contentDescription = null,
                        tint = Everest.Success,
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer { alpha = pulse },
                    )
                }

                Column(Modifier.weight(1f)) {
                    Text(
                        active.displayName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = when (active.phase) {
                        CallPhase.DIALING -> "Đang kết nối cuộc gọi… ${active.phoneNumber}"
                        CallPhase.RINGING -> "Cuộc gọi đến…"
                        CallPhase.ACTIVE -> {
                            val t = "%02d:%02d".format(elapsedSec / 60, elapsedSec % 60)
                            if (active.phoneNumber.isNotBlank() && active.phoneNumber != active.displayName) {
                                "$t • ${active.phoneNumber}"
                            } else "Đang đàm thoại • $t"
                        }
                    }
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Everest.Success,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Mute button
                Box(
                    Modifier
                        .size(40.dp)
                        .bouncyClickable(onClick = onToggleMute)
                        .background(
                            if (active.muted) Color.White else Color.White.copy(alpha = 0.12f),
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (active.muted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = "Tắt mic",
                        tint = if (active.muted) Color(0xFF0A1426) else Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }

                // Speakerphone button
                Box(
                    Modifier
                        .size(40.dp)
                        .bouncyClickable(onClick = onToggleSpeaker)
                        .background(
                            if (active.speakerOn) Everest.Sky else Color.White.copy(alpha = 0.12f),
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.SpeakerPhone,
                        contentDescription = "Loa ngoài",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }

                // Green Answer button (only while ringing)
                if (active.phase == CallPhase.RINGING) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .bouncyClickable(pressedScale = 0.9f, onClick = onAnswerCall)
                            .shadow(8.dp, CircleShape, ambientColor = Everest.Success, spotColor = Everest.Success)
                            .background(Everest.Success, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = "Nghe máy", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }

                // Crisp iOS Red End Call pill button
                Row(
                    Modifier
                        .height(42.dp)
                        .bouncyClickable(pressedScale = 0.9f, onClick = onEndCall)
                        .shadow(10.dp, CircleShape, ambientColor = Everest.Danger, spotColor = Everest.Danger)
                        .clip(CircleShape)
                        .background(Color(0xFFFF3B30))
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.CallEnd, contentDescription = "Kết thúc", tint = Color.White, modifier = Modifier.size(20.dp))
                    Text("Kết thúc", style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
            }

            // Call volume control bar right inside the Call Bar
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "Âm lượng cuộc gọi",
                    tint = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier.size(18.dp),
                )
                Text("Âm lượng gọi", style = MaterialTheme.typography.labelMedium, color = Everest.TextSecondary)
                IosThinSlider(
                    value = callVol,
                    enabled = true,
                    activeColor = Everest.Success,
                    onValueChange = { frac ->
                        CarAudioRouter.setCallVolumeFraction(context, frac)
                    },
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    "${(callVol * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier.width(36.dp),
                )
            }
        }
    }
}
