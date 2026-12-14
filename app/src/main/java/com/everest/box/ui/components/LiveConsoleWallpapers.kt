package com.everest.box.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class Ps4Bubble(
    val xFrac: Float,
    val yFrac: Float,
    val radiusDp: Float,
    val speed: Float,
    val phase: Float,
    val alpha: Float,
)

private data class Ps5BokehMote(
    val streamT: Float,     // position along diagonal golden PS5 stream (0..1)
    val spread: Float,      // perpendicular offset from stream axis (-1..1)
    val depth: Float,       // 0.25 (far blurry bokeh) .. 1.0 (near crisp spark)
    val radiusDp: Float,
    val driftSpeed: Float,
    val phase: Float,
    val warmGold: Boolean,
)

/**
 * Authentic PlayStation 4 ("PS4 Flow") live wallpaper:
 * Deep PlayStation royal cobalt gradient with iconic translucent curved silk wave ribbons,
 * crisp glowing crest filaments, and subtle rising bubbles (~28fps thermal-friendly).
 */
@Composable
fun Ps4WaveBackdrop(modifier: Modifier = Modifier) {
    var phase by remember { mutableFloatStateOf(0f) }
    val bubbles = remember {
        List(16) { i ->
            Ps4Bubble(
                xFrac = ((i * 41 + 13) % 100) / 100f,
                yFrac = ((i * 59 + 17) % 100) / 100f,
                radiusDp = 1.6f + (i % 4) * 1.1f,
                speed = 0.05f + (i % 4) * 0.02f,
                phase = i * 1.1f,
                alpha = 0.16f + (i % 4) * 0.08f,
            )
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(36L)
            phase = (phase + 0.014f) % (2f * PI.toFloat() * 100f)
        }
    }

    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Authentic PS4 royal cobalt-blue gradient
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF020D2D), Color(0xFF07349E), Color(0xFF041C5E), Color(0xFF020B26)),
                start = Offset(0f, 0f),
                end = Offset(w, h),
            ),
        )

        // Subtle luminous PS4 upper glow
        val glowCenter = Offset(w * (0.30f + 0.05f * sin(phase * 0.4f)), h * 0.14f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF3B82F6).copy(alpha = 0.36f), Color.Transparent),
                center = glowCenter,
                radius = size.maxDimension * 0.62f,
            ),
            radius = size.maxDimension * 0.62f,
            center = glowCenter,
        )

        // Iconic PS4 translucent sweeping silk ribbons + glowing crest lines
        val segments = 24
        val ribbons = listOf(
            Triple(0.50f, 0.12f, Color(0x3660A5FA)),
            Triple(0.58f, 0.10f, Color(0x2E93C5FD)),
            Triple(0.66f, 0.09f, Color(0x2838BDF8)),
        )
        ribbons.forEachIndexed { idx, (baseY, amp, fill) ->
            val t = phase * (0.85f + idx * 0.22f) + idx * 1.7f
            val ribbonPath = Path()
            val crestPath = Path()
            for (s in 0..segments) {
                val frac = s.toFloat() / segments
                val x = w * frac
                val diagonalSlope = (0.5f - frac) * h * 0.14f
                val wave = sin(frac * 3.4f + t) * amp * h +
                    cos(frac * 2.0f - t * 0.55f) * (amp * 0.42f) * h
                val y = h * baseY + diagonalSlope + wave
                if (s == 0) {
                    ribbonPath.moveTo(x, y)
                    crestPath.moveTo(x, y)
                } else {
                    ribbonPath.lineTo(x, y)
                    crestPath.lineTo(x, y)
                }
            }
            ribbonPath.lineTo(w, h)
            ribbonPath.lineTo(0f, h)
            ribbonPath.close()
            drawPath(
                path = ribbonPath,
                brush = Brush.verticalGradient(
                    colors = listOf(fill, Color.Transparent),
                    startY = h * (baseY - amp * 1.5f),
                    endY = h,
                ),
            )
            // Signature PS4 bright silk rim edge
            drawPath(
                path = crestPath,
                color = Color(0xFFBFDBFE).copy(alpha = 0.28f - idx * 0.05f),
                style = Stroke(width = (1.6f - idx * 0.3f).dp.toPx(), cap = StrokeCap.Round),
            )
        }

        // Soft drifting PS4 light bubbles
        for (b in bubbles) {
            val bx = ((b.xFrac + phase * b.speed * 0.06f) % 1f) * w
            val by = ((b.yFrac - phase * b.speed * 0.08f + 10f) % 1f) * h
            drawCircle(
                color = Color(0xFFDBEAFE).copy(alpha = b.alpha * (0.6f + 0.4f * sin(phase + b.phase))),
                radius = b.radiusDp.dp.toPx(),
                center = Offset(bx, by),
            )
        }
    }
}

/**
 * Authentic PlayStation 5 ("PS5 Golden Stardust & Bokeh") live wallpaper:
 * Completely distinct from PS4 (ZERO horizontal waves!) — velvety midnight obsidian canvas
 * swept by the iconic diagonal golden-amber nebula stream of layered 3D bokeh light orbs
 * and shimmering golden dust motes (~28fps thermal-friendly).
 */
@Composable
fun Ps5SilkBackdrop(modifier: Modifier = Modifier) {
    var phase by remember { mutableFloatStateOf(0f) }

    val motes = remember {
        List(54) { i ->
            val layer = i % 3
            val depth = when (layer) {
                0 -> 0.28f // large soft golden background bokeh orb
                1 -> 0.62f // mid glowing gold orb
                else -> 1.0f // crisp shimmering foreground dust spark
            }
            val radius = when (layer) {
                0 -> 14f + (i % 5) * 6.5f
                1 -> 3.2f + (i % 4) * 1.8f
                else -> 1.1f + (i % 3) * 0.7f
            }
            val spreadSign = if (i % 2 == 0) 1f else -1f
            val spreadMag = ((i * 29 + 7) % 100) / 100f
            Ps5BokehMote(
                streamT = ((i * 37 + 11) % 100) / 100f,
                spread = spreadSign * spreadMag * spreadMag, // concentrated densely along the golden ribbon!
                depth = depth,
                radiusDp = radius,
                driftSpeed = 0.018f + depth * 0.022f,
                phase = i * 0.83f,
                warmGold = i % 5 != 0,
            )
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(36L)
            phase = (phase + 0.016f) % (2f * PI.toFloat() * 100f)
        }
    }

    Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Authentic PS5 deep obsidian-velvet backdrop
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF151214), Color(0xFF090A10), Color(0xFF030408)),
                center = Offset(w * 0.52f, h * 0.48f),
                radius = size.maxDimension * 0.85f,
            ),
        )

        // Sweeping diagonal PS5 golden volumetric light beam (bottom-left -> top-right)
        val beamCenters = listOf(
            Triple(0.18f, 0.76f, 0.46f),
            Triple(0.48f, 0.52f, 0.54f),
            Triple(0.80f, 0.24f, 0.48f),
        )
        beamCenters.forEachIndexed { idx, (cxF, cyF, radF) ->
            val driftX = 0.03f * sin(phase * 0.45f + idx * 1.4f)
            val driftY = 0.025f * cos(phase * 0.40f + idx * 1.1f)
            val c = Offset(w * (cxF + driftX), h * (cyF + driftY))
            val r = size.maxDimension * radF
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFF59E0B).copy(alpha = 0.16f + idx * 0.03f),
                        Color(0xFFB45309).copy(alpha = 0.06f),
                        Color.Transparent,
                    ),
                    center = c,
                    radius = r,
                ),
                radius = r,
                center = c,
            )
        }

        // Subtle cool dark-sapphire corner depth (just like PS5 home vignette)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF1E3A8A).copy(alpha = 0.18f), Color.Transparent),
                center = Offset(w * 0.10f, h * 0.12f),
                radius = size.maxDimension * 0.50f,
            ),
            radius = size.maxDimension * 0.50f,
            center = Offset(w * 0.10f, h * 0.12f),
        )

        // Iconic PS5 3D-layered golden bokeh orbs & sparkling golden stardust along curved diagonal arc
        for (m in motes) {
            val t = (m.streamT + phase * m.driftSpeed) % 1f
            // Sweeping S-curved diagonal spine from bottom-left to top-right
            val spineX = w * (-0.06f + t * 1.12f)
            val spineY = h * (0.88f - t * 0.74f + 0.10f * sin(t * PI.toFloat() * 1.8f + phase * 0.35f))

            val spreadPx = m.spread * h * (0.28f + 0.10f * sin(phase * 0.5f + m.phase))
            val bobY = sin(phase * 0.9f + m.phase) * 7.dp.toPx() * m.depth
            val px = spineX + spreadPx * 0.42f
            val py = spineY + spreadPx * 0.85f + bobY

            val twinkle = 0.45f + 0.55f * sin(phase * (1.2f + m.depth) + m.phase)
            val radPx = m.radiusDp.dp.toPx()
            val baseColor = if (m.warmGold) {
                if (m.depth > 0.8f) Color(0xFFFEF3C7) else Color(0xFFFBBF24)
            } else {
                Color(0xFFFFEDD5)
            }

            if (m.depth < 0.4f) {
                // Soft out-of-focus PS5 background golden bokeh orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            baseColor.copy(alpha = 0.16f * twinkle),
                            Color(0xFFD97706).copy(alpha = 0.05f * twinkle),
                            Color.Transparent,
                        ),
                        center = Offset(px, py),
                        radius = radPx,
                    ),
                    radius = radPx,
                    center = Offset(px, py),
                )
            } else if (m.depth < 0.8f) {
                // Mid-layer luminous golden bokeh disc with soft halo
                drawCircle(
                    color = baseColor.copy(alpha = 0.22f * twinkle),
                    radius = radPx * 1.7f,
                    center = Offset(px, py),
                )
                drawCircle(
                    color = baseColor.copy(alpha = 0.55f * twinkle),
                    radius = radPx * 0.65f,
                    center = Offset(px, py),
                )
            } else {
                // Crisp sparkling foreground golden stardust
                drawCircle(
                    color = baseColor.copy(alpha = 0.88f * twinkle),
                    radius = radPx,
                    center = Offset(px, py),
                )
            }
        }
    }
}
