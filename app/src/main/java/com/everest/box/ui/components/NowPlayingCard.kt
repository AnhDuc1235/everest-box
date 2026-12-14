package com.everest.box.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.everest.box.core.CarAudioRouter
import com.everest.box.media.MediaHub
import com.everest.box.media.NowPlayingState
import com.everest.box.ui.theme.Everest
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Apple iOS / CarPlay Now Playing Media Widget:
 *  - When no song is active: ultra-clean minimal glass card showing ONLY "Chưa có bài nào được bật".
 *  - When a track is playing/loaded: morphs smoothly with iOS spring animation into the full
 *    player with album art + mini app icon, animated equalizer, Prev / Play-Pause / Next,
 *    razor-thin iOS scrubber, and integrated real Media Volume slider.
 */
@Composable
fun NowPlayingCard(
    media: NowPlayingState,
    hasMediaListenerPermission: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onOpenMediaApp: () -> Unit,
    onRequestMediaListener: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 320.dp,
) {
    val context = LocalContext.current
    val volumeFrac by CarAudioRouter.musicVolume.collectAsStateWithLifecycle()
    val audioOutput by CarAudioRouter.output.collectAsStateWithLifecycle()
    var lastNonZeroVol by remember { mutableFloatStateOf(volumeFrac.coerceAtLeast(0.3f)) }
    var draggingSeek by remember { mutableStateOf(false) }
    var positionMs by remember(media) { mutableLongStateOf(media.currentPositionMs()) }

    LaunchedEffect(volumeFrac) {
        if (volumeFrac > 0.01f) lastNonZeroVol = volumeFrac
    }

    // Power-friendly ticker: ONLY runs while playing; auto-polls when track nears completion
    // or every ~3s so SoundCloud/Spotify track transitions NEVER freeze the Music Box!
    LaunchedEffect(media.isPlaying, media.durationMs, media.positionMs, media.lastUpdateRealtime, media.title) {
        if (!draggingSeek) positionMs = media.currentPositionMs()
        if (!media.isPlaying) return@LaunchedEffect
        var ticks = 0
        while (true) {
            delay(500L)
            ticks++
            if (!draggingSeek) {
                positionMs = media.currentPositionMs()
            }
            val nearEnd = media.durationMs > 0L && positionMs >= media.durationMs - 1500L
            if ((nearEnd && ticks % 2 == 0) || ticks % 6 == 0) {
                MediaHub.pollActiveSession(context)
            }
        }
    }

    fun applyVolume(frac: Float) {
        val clamped = frac.coerceIn(0f, 1f)
        if (clamped > 0.01f) lastNonZeroVol = clamped
        CarAudioRouter.setMusicVolumeFraction(context, clamped)
    }

    val isActive = media.hasSession || media.isPlaying || media.title.isNotBlank()
    val boxStyle = LocalWidgetBoxStyle.current
    val op = boxStyle.opacity.coerceIn(0f, 1f)
    val cardTop by animateColorAsState(
        targetValue = boxStyle.tintColor.copy(alpha = op),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "mediaTop",
    )
    val cardBot by animateColorAsState(
        targetValue = boxStyle.tintColor.copy(alpha = (op * if (op > 0.7f) 0.92f else 0.65f).coerceIn(0f, 1f)),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "mediaBot",
    )
    val borderFactor = (op * 4f).coerceIn(0f, 1f)

    val shape = RoundedCornerShape(28.dp)
    val artBitmap = remember(media.artwork) { media.artwork?.asImageBitmap() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(
                if (isActive && artBitmap != null && op > 0.05f) {
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF19248A).copy(alpha = op.coerceAtLeast(0.45f)),
                            Color(0xFF0A143E).copy(alpha = op.coerceAtLeast(0.55f)),
                        ),
                    )
                } else {
                    Brush.verticalGradient(listOf(cardTop, cardBot))
                },
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.24f * borderFactor),
                        Color.White.copy(alpha = 0.06f * borderFactor),
                    ),
                ),
                shape = shape,
            ),
    ) {
        // Lightweight ambient album-art glow (zero heavy RenderEffect blur shader -> stays cool on weak GPUs!)
        if (isActive && artBitmap != null && op > 0.05f) {
            Image(
                bitmap = artBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Low,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha((0.26f * op.coerceAtLeast(0.35f)).coerceIn(0f, 0.32f)),
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF0C174A).copy(alpha = (0.58f * op.coerceAtLeast(0.6f)).coerceIn(0f, 0.78f)),
                                Color(0xFF091236).copy(alpha = (0.86f * op.coerceAtLeast(0.7f)).coerceIn(0f, 0.92f)),
                            ),
                        ),
                    ),
            )
        }

        AnimatedContent(
            targetState = isActive,
            transitionSpec = {
                (fadeIn(tween(260)) + scaleIn(initialScale = 0.96f, animationSpec = spring(dampingRatio = 0.78f))) togetherWith
                    (fadeOut(tween(180)) + scaleOut(targetScale = 0.96f))
            },
            label = "mediaIdleOrActive",
        ) { playingView ->
            if (!playingView) {
                // Ultra-clean minimal iOS idle state: ONLY shows "Chưa có bài nào được bật"
                Box(
                    Modifier
                        .fillMaxSize()
                        .bouncyClickable(pressedScale = 0.98f, onClick = onOpenMediaApp)
                        .padding(22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            Modifier
                                .size(58.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.White.copy(alpha = 0.1f))
                                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(18.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Text(
                            "Chưa có bài nào được bật",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White.copy(alpha = 0.9f),
                        )
                        if (!hasMediaListenerPermission) {
                            Spacer(Modifier.height(2.dp))
                            Box(
                                Modifier
                                    .bouncyClickable(onClick = onRequestMediaListener)
                                    .clip(CircleShape)
                                    .background(Everest.Warning.copy(alpha = 0.2f))
                                    .border(1.dp, Everest.Warning.copy(alpha = 0.45f), CircleShape)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    "Bật đồng bộ tên bài & ảnh bìa",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }
            } else {
                // Active Now Playing View (Screenshot 3 layout + iOS equalizer + smooth Volume Slider)
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    // 1. Top Row: Album Art (+ mini app badge) | Title + Equalizer & Artist | Cast icon
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            Modifier
                                .size(66.dp)
                                .bouncyClickable(onClick = onOpenMediaApp),
                        ) {
                            AnimatedContent(
                                targetState = artBitmap,
                                transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) },
                                label = "artFade",
                            ) { bmp ->
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .shadow(10.dp, RoundedCornerShape(15.dp))
                                        .clip(RoundedCornerShape(15.dp))
                                        .background(Brush.linearGradient(listOf(Everest.Sky, Everest.Blue)))
                                        .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(15.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
                                    }
                                }
                            }

                            if (media.packageName.isNotBlank()) {
                                Box(
                                    Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(3.dp)
                                        .size(20.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xAA000000)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    InstalledAppIcon(media.packageName, size = 18.dp)
                                }
                            }
                        }

                        Column(
                            Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = media.title.ifBlank { "Đang phát nhạc" },
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (media.isPlaying) {
                                    IosEqualizerBars()
                                }
                            }
                            Text(
                                text = when {
                                    media.artist.isNotBlank() && media.appName.isNotBlank() ->
                                        "${media.artist} • ${media.appName}"
                                    media.artist.isNotBlank() -> media.artist
                                    media.appName.isNotBlank() -> media.appName
                                    else -> audioOutput.label
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 14.sp),
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Box(
                            Modifier
                                .size(40.dp)
                                .bouncyClickable(onClick = { CarAudioRouter.openCarAudioPicker(context) })
                                .clip(CircleShape)
                                .background(
                                    if (audioOutput.isCarAudio) Everest.Success.copy(alpha = 0.22f)
                                    else Color.Transparent,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Cast,
                                contentDescription = audioOutput.label,
                                tint = if (audioOutput.isCarAudio) Everest.Success else Color.White.copy(alpha = 0.88f),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }

                    // 2. Center Row: Prev / animated Play-Pause / Next
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        Box(
                            Modifier
                                .size(48.dp)
                                .bouncyClickable(pressedScale = 0.86f, onClick = onPrevious),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Bài trước", tint = Color.White, modifier = Modifier.size(34.dp))
                        }

                        Box(
                            Modifier
                                .size(56.dp)
                                .bouncyClickable(pressedScale = 0.86f, onClick = onPlayPause)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            AnimatedContent(
                                targetState = media.isPlaying,
                                transitionSpec = {
                                    (scaleIn(spring(dampingRatio = 0.6f, stiffness = 500f)) + fadeIn(tween(140))) togetherWith
                                        (scaleOut(tween(120)) + fadeOut(tween(120)))
                                },
                                label = "playMorph",
                            ) { playing ->
                                Icon(
                                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (playing) "Tạm dừng" else "Phát",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp),
                                )
                            }
                        }

                        Box(
                            Modifier
                                .size(48.dp)
                                .bouncyClickable(pressedScale = 0.86f, onClick = onNext),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Bài tiếp theo", tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                    }

                    // 3. Scrubber Row
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            formatMmSs(positionMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.76f),
                            modifier = Modifier.width(42.dp),
                        )

                        val duration = media.durationMs.coerceAtLeast(1L)
                        val progress = if (media.durationMs > 0L) {
                            (positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                        } else 0f

                        IosThinSlider(
                            value = progress,
                            enabled = media.durationMs > 0L,
                            activeColor = Color.White,
                            onValueChange = { frac ->
                                if (media.durationMs > 0L) {
                                    draggingSeek = true
                                    positionMs = (frac * media.durationMs).toLong()
                                }
                            },
                            onValueChangeFinished = { finalFrac ->
                                draggingSeek = false
                                if (media.durationMs > 0L) {
                                    val target = (finalFrac * media.durationMs).toLong()
                                    positionMs = target
                                    onSeekTo(target)
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )

                        Text(
                            if (media.durationMs > 0L) formatMmSs(media.durationMs) else "--:--",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.76f),
                            modifier = Modifier.width(42.dp),
                        )
                    }

                    // 4. Volume Control Row
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .padding(horizontal = 10.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            Modifier
                                .size(32.dp)
                                .bouncyClickable(onClick = {
                                    if (volumeFrac > 0.01f) applyVolume(0f) else applyVolume(lastNonZeroVol)
                                }),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = when {
                                    volumeFrac <= 0.01f -> Icons.AutoMirrored.Rounded.VolumeOff
                                    volumeFrac < 0.5f -> Icons.AutoMirrored.Rounded.VolumeDown
                                    else -> Icons.AutoMirrored.Rounded.VolumeUp
                                },
                                contentDescription = "Âm lượng",
                                tint = Color.White.copy(alpha = 0.88f),
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        IosThinSlider(
                            value = volumeFrac,
                            enabled = true,
                            activeColor = Everest.Sky,
                            onValueChange = { applyVolume(it) },
                            modifier = Modifier.weight(1f),
                        )

                        Text(
                            "${(volumeFrac * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.84f),
                            modifier = Modifier.width(36.dp),
                        )
                    }
                }
            }
        }
    }
}

/** 3-bar iOS Apple Music dancing equalizer animation. */
@Composable
private fun IosEqualizerBars() {
    val inf = rememberInfiniteTransition(label = "eq")
    val b1 by inf.animateFloat(0.28f, 1f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "b1")
    val b2 by inf.animateFloat(0.95f, 0.25f, infiniteRepeatable(tween(340), RepeatMode.Reverse), label = "b2")
    val b3 by inf.animateFloat(0.4f, 0.88f, infiniteRepeatable(tween(510), RepeatMode.Reverse), label = "b3")
    Row(
        Modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        listOf(b1, b2, b3).forEach { frac ->
            Box(
                Modifier
                    .width(3.dp)
                    .height((14f * frac).dp)
                    .clip(CircleShape)
                    .background(Everest.Sky),
            )
        }
    }
}

private fun formatMmSs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60
    val sec = totalSec % 60
    return "%02d:%02d".format(min, sec)
}
