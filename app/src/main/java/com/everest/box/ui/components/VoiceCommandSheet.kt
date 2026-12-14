package com.everest.box.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.everest.box.ui.theme.Everest
import com.everest.box.voice.VoiceUiState

private val SAMPLE_COMMANDS = listOf(
    "Mở bài Sơn Tùng trên YouTube",
    "Chỉ đường cho tôi đến sân bay Nội Bài",
    "Tìm cây xăng gần đây",
    "Mở TikTok tìm review Ford Everest",
    "Xem bóng đá trên FPT Play",
    "Bài tiếp theo",
    "Tăng âm lượng",
    "Âm lượng 70%",
    "Chia đôi màn hình Bản đồ và YouTube",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VoiceCommandSheet(
    state: VoiceUiState,
    onToggleListen: () -> Unit,
    onRunSample: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listening = state is VoiceUiState.Listening
    val rms = (state as? VoiceUiState.Listening)?.rmsDb ?: 0f
    val orbScale by animateFloatAsState(
        targetValue = if (listening) 1f + (rms / 12f) * 0.24f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
        label = "orb",
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Everest.Navy,
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "Trợ lý giọng nói Everest",
                style = MaterialTheme.typography.headlineSmall,
                color = Everest.TextPrimary,
            )
            Text(
                "Nói tự nhiên như giao tiếp hằng ngày: mở nhạc/video, chỉ đường, gọi theo tên, chỉnh âm lượng, chia đôi màn hình",
                style = MaterialTheme.typography.bodySmall,
                color = Everest.TextSecondary,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(4.dp))

            // Animated Siri-style Everest blue mic orb
            Box(Modifier.size(136.dp), contentAlignment = Alignment.Center) {
                if (listening) {
                    Box(
                        Modifier
                            .size(116.dp)
                            .graphicsLayer {
                                scaleX = orbScale * 1.16f
                                scaleY = orbScale * 1.16f
                                alpha = 0.24f
                            }
                            .background(Everest.Sky, CircleShape),
                    )
                    Box(
                        Modifier
                            .size(104.dp)
                            .graphicsLayer {
                                scaleX = orbScale
                                scaleY = orbScale
                                alpha = 0.38f
                            }
                            .background(Everest.Blue, CircleShape),
                    )
                }
                Box(
                    Modifier
                        .size(88.dp)
                        .bouncyClickable(pressedScale = 0.92f, onClick = onToggleListen)
                        .shadow(22.dp, CircleShape, ambientColor = Everest.Sky, spotColor = Everest.Blue)
                        .background(
                            Brush.linearGradient(
                                if (listening) listOf(Color(0xFF4CC9FF), Everest.Blue)
                                else listOf(Everest.Sky, Everest.Blue),
                            ),
                            CircleShape,
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (listening) Icons.Rounded.GraphicEq else Icons.Rounded.Mic,
                        contentDescription = if (listening) "Đang nghe" else "Nói lệnh",
                        tint = Color.White,
                        modifier = Modifier.size(38.dp),
                    )
                }
            }

            // Live transcript / feedback card
            AnimatedContent(targetState = state, label = "voiceState") { st ->
                GlassCard(Modifier.fillMaxWidth()) {
                    when (st) {
                        VoiceUiState.Idle -> {
                            Text(
                                "Chạm biểu tượng Micro để bắt đầu nói",
                                style = MaterialTheme.typography.titleSmall,
                                color = Everest.TextPrimary,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "Ví dụ: \"Chỉ đường cho tôi đến Hồ Gươm\", \"Mở bài Sơn Tùng trên YouTube\", \"Gọi cho anh Nam\", \"Âm lượng 60%\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = Everest.TextSecondary,
                            )
                        }

                        is VoiceUiState.Listening -> {
                            Text(
                                if (st.partialText.isBlank()) "Đang lắng nghe…" else "\"${st.partialText}\"",
                                style = MaterialTheme.typography.titleMedium,
                                color = Everest.Sky,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "Nói rõ tên app + từ khóa cần tìm, sau đó dừng 1 giây",
                                style = MaterialTheme.typography.bodySmall,
                                color = Everest.TextSecondary,
                            )
                        }

                        is VoiceUiState.Done -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = if (st.success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (st.success) Everest.Success else Everest.Warning,
                                    modifier = Modifier.size(24.dp),
                                )
                                Column(Modifier.weight(1f)) {
                                    if (st.spokenText.isNotBlank()) {
                                        Text(
                                            "\"${st.spokenText}\"",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Everest.Sky,
                                        )
                                    }
                                    Text(
                                        st.feedback,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Everest.TextPrimary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column(Modifier.fillMaxWidth()) {
                SectionTitle("Lệnh mẫu (chạm để thử ngay)")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SAMPLE_COMMANDS.forEach { sample ->
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .bouncyClickable(onClick = { onRunSample(sample) })
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(1.dp, Everest.GlassStroke, RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(sample, style = MaterialTheme.typography.bodySmall, color = Everest.TextPrimary)
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}
