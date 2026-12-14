package com.everest.box.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.everest.box.core.Prefs
import com.everest.box.ui.theme.Everest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

data class BgThemePreset(
    val id: String,
    val label: String,
    val top: Color,
    val mid: Color,
    val bottom: Color,
    val glow: Color,
)

data class CardThemePreset(
    val id: String,
    val label: String,
    val tint: Color,
    val defaultOpacity: Float,
)

object BackgroundThemes {
    /** Full-spectrum 12-color curated backdrop palette + PS4 & PS5 authentic live wallpapers. */
    val presets: List<BgThemePreset> = listOf(
        BgThemePreset("everest", "Everest", Color(0xFF0A2A5E), Color(0xFF061A3A), Color(0xFF020B1C), Color(0xFF3D8BFF)),
        BgThemePreset("ps4_wave", "PS4", Color(0xFF08349E), Color(0xFF041C5E), Color(0xFF020D2D), Color(0xFF60A5FA)),
        BgThemePreset("ps5_silk", "PS5", Color(0xFF1A1412), Color(0xFF0A0B12), Color(0xFF030408), Color(0xFFF59E0B)),
        BgThemePreset("midnight", "Đêm Đen", Color(0xFF1A202C), Color(0xFF0E1117), Color(0xFF05070A), Color(0xFF60A5FA)),
        BgThemePreset("cyan", "Xanh Ngọc", Color(0xFF084B5A), Color(0xFF052E38), Color(0xFF021419), Color(0xFF22D3EE)),
        BgThemePreset("emerald", "Lục Bảo", Color(0xFF064E3B), Color(0xFF042F25), Color(0xFF021712), Color(0xFF34D399)),
        BgThemePreset("gold", "Vàng Gold", Color(0xFF543C0A), Color(0xFF312105), Color(0xFF160E02), Color(0xFFFBBF24)),
        BgThemePreset("sunset", "Cam Cháy", Color(0xFF6B240C), Color(0xFF3D1307), Color(0xFF1B0703), Color(0xFFFB923C)),
        BgThemePreset("sport", "Đỏ Sport", Color(0xFF5C1120), Color(0xFF330812), Color(0xFF140307), Color(0xFFFF453A)),
        BgThemePreset("rose", "Hồng Rose", Color(0xFF5E1742), Color(0xFF360C26), Color(0xFF180511), Color(0xFFF472B6)),
        BgThemePreset("purple", "Tím Vũ Trụ", Color(0xFF361466), Color(0xFF1D0A3B), Color(0xFF0C041A), Color(0xFFA855F7)),
        BgThemePreset("titanium", "Xám Titan", Color(0xFF333B47), Color(0xFF1E232B), Color(0xFF0D1014), Color(0xFF94A3B8)),
    )

    val cardPresets: List<CardThemePreset> = listOf(
        CardThemePreset("glass", "Kính iOS", Color.White, 0.14f),
        CardThemePreset("everest", "Everest", Color(0xFF1E57C8), 0.34f),
        CardThemePreset("graphite", "CarPlay", Color(0xFF161A22), 0.62f),
        CardThemePreset("ice", "Xanh Băng", Color(0xFF56B4FF), 0.24f),
        CardThemePreset("midnight", "Tím Đêm", Color(0xFF4F46E5), 0.32f),
        CardThemePreset("champagne", "Vàng Sang", Color(0xFFD6A85B), 0.24f),
    )

    fun resolveColors(themeId: String, customArgb: Int): BgThemePreset {
        if (themeId == "custom") {
            val base = Color(customArgb)
            val dark = Color(
                red = (base.red * 0.48f).coerceIn(0f, 1f),
                green = (base.green * 0.48f).coerceIn(0f, 1f),
                blue = (base.blue * 0.48f).coerceIn(0f, 1f),
            )
            val night = Color(
                red = (base.red * 0.20f).coerceIn(0f, 1f),
                green = (base.green * 0.20f).coerceIn(0f, 1f),
                blue = (base.blue * 0.20f).coerceIn(0f, 1f),
            )
            val glow = Color(
                red = (base.red + 0.32f).coerceIn(0f, 1f),
                green = (base.green + 0.32f).coerceIn(0f, 1f),
                blue = (base.blue + 0.32f).coerceIn(0f, 1f),
            )
            return BgThemePreset("custom", "Tự chọn", base, dark, night, glow)
        }
        return presets.firstOrNull { it.id == themeId } ?: presets.first()
    }

    fun resolveCardStyle(cardThemeId: String, customArgb: Int, opacity: Float): WidgetBoxStyle {
        val tint = if (cardThemeId == "custom") {
            Color(customArgb)
        } else {
            cardPresets.firstOrNull { it.id == cardThemeId }?.tint ?: Color.White
        }
        return WidgetBoxStyle(tintColor = tint, opacity = opacity.coerceIn(0f, 1f))
    }
}

private val RAINBOW_SPECTRUM = listOf(
    Color(0xFFFF3B30),
    Color(0xFFFF9500),
    Color(0xFFFFCC00),
    Color(0xFF34C759),
    Color(0xFF00C7BE),
    Color(0xFF007AFF),
    Color(0xFF5856D6),
    Color(0xFFAF52DE),
    Color(0xFFFF2D55),
    Color(0xFFFF3B30),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackgroundPickerSheet(
    themeId: String,
    customArgb: Int,
    wallpaperPath: String,
    wallpaperDim: Float,
    cardThemeId: String,
    cardCustomArgb: Int,
    cardOpacity: Float,
    onPickWallpaper: () -> Unit,
    onClearWallpaper: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scaleMode by Prefs.bgWallpaperScaleMode.flow.collectAsStateWithLifecycle()
    val wpZoom by Prefs.bgWallpaperZoom.flow.collectAsStateWithLifecycle()
    val wpOffsetX by Prefs.bgWallpaperOffsetX.flow.collectAsStateWithLifecycle()
    val wpOffsetY by Prefs.bgWallpaperOffsetY.flow.collectAsStateWithLifecycle()

    val previewWallpaper by produceState<ImageBitmap?>(initialValue = null, key1 = wallpaperPath) {
        value = if (wallpaperPath.isBlank()) null
        else withContext(Dispatchers.IO) {
            File(wallpaperPath).takeIf { it.exists() }?.let { f ->
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.RGB_565
                    inSampleSize = 2
                }
                runCatching { BitmapFactory.decodeFile(f.absolutePath, opts)?.asImageBitmap() }.getOrNull()
            }
        }
    }

    val initialBgHsv = remember(customArgb) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(customArgb, it) }
    }
    var bgHue by remember(customArgb) { mutableFloatStateOf(initialBgHsv[0]) }
    var bgSat by remember(customArgb) { mutableFloatStateOf(initialBgHsv[1].coerceIn(0.05f, 1f)) }
    var bgVal by remember(customArgb) { mutableFloatStateOf(initialBgHsv[2].coerceIn(0.12f, 0.92f)) }

    val initialCardHsv = remember(cardCustomArgb) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(cardCustomArgb, it) }
    }
    var cardHue by remember(cardCustomArgb) { mutableFloatStateOf(initialCardHsv[0]) }

    fun applyCustomBg() {
        val c = android.graphics.Color.HSVToColor(floatArrayOf(bgHue, bgSat, bgVal))
        Prefs.bgCustomColor.set(c)
        Prefs.bgThemeId.set("custom")
    }

    fun applyCustomCard(hue: Float) {
        val c = android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.65f, 0.85f))
        Prefs.cardCustomColor.set(c)
        Prefs.cardThemeId.set("custom")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Everest.Navy,
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Giao diện, Hình nền & Màu Box", style = MaterialTheme.typography.headlineSmall, color = Color.White)

            // 1. Widget Box Color & Opacity Customization
            SectionTitle("Màu & Độ trong suốt Widget Box")
            GlassCard(Modifier.fillMaxWidth()) {
                val cardRows = BackgroundThemes.cardPresets.chunked(3)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    cardRows.forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { preset ->
                                val selected = cardThemeId == preset.id
                                Row(
                                    Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .bouncyClickable(onClick = {
                                            Prefs.cardThemeId.set(preset.id)
                                            Prefs.cardOpacity.set(preset.defaultOpacity)
                                        })
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(preset.tint.copy(alpha = (preset.defaultOpacity + 0.15f).coerceIn(0.18f, 0.75f)))
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) Color.White else Color.White.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(14.dp),
                                        )
                                        .padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    if (selected) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Text(preset.label, style = MaterialTheme.typography.labelMedium, color = Color.White)
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                val cardPreview = Color(android.graphics.Color.HSVToColor(floatArrayOf(cardHue, 0.65f, 0.85f)))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Tự pha màu Box", style = MaterialTheme.typography.bodySmall, color = Everest.TextSecondary)
                    Text(
                        if (cardThemeId == "custom") "#%06X".format(cardPreview.toArgb() and 0xFFFFFF) else "Kéo dải màu",
                        style = MaterialTheme.typography.labelMedium,
                        color = Everest.Sky,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(RAINBOW_SPECTRUM)),
                )
                IosThinSlider(
                    value = cardHue / 360f,
                    enabled = true,
                    activeColor = cardPreview,
                    onValueChange = {
                        cardHue = it * 360f
                        applyCustomCard(cardHue)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Độ trong suốt Widget Box", style = MaterialTheme.typography.bodySmall, color = Everest.TextSecondary)
                    Text(
                        when {
                            cardOpacity <= 0.02f -> "Trong suốt 0%"
                            cardOpacity >= 0.98f -> "Đục hẳn 100%"
                            else -> "${(cardOpacity * 100).roundToInt()}%"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = Everest.Sky,
                    )
                }
                Spacer(Modifier.height(4.dp))
                IosThinSlider(
                    value = cardOpacity.coerceIn(0f, 1f),
                    enabled = true,
                    activeColor = Color.White,
                    onValueChange = { frac -> Prefs.cardOpacity.set(frac.coerceIn(0f, 1f)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "Trong suốt (0%)" to 0f,
                        "Kính mờ (18%)" to 0.18f,
                        "Đục hẳn (100%)" to 1f,
                    ).forEach { (label, level) ->
                        val active = kotlin.math.abs(cardOpacity - level) < 0.04f
                        Box(
                            Modifier
                                .weight(1f)
                                .height(34.dp)
                                .bouncyClickable(onClick = { Prefs.cardOpacity.set(level) })
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) Everest.Blue else Color.White.copy(alpha = 0.08f))
                                .border(1.dp, if (active) Everest.Sky else Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
                        }
                    }
                }
            }

            // 2. Custom wallpaper photo + Manual Size / Crop / Zoom / Positioner
            SectionTitle("Ảnh nền từ điện thoại")
            GlassCard(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        Modifier
                            .weight(1f)
                            .height(46.dp)
                            .bouncyClickable(onClick = onPickWallpaper)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.horizontalGradient(listOf(Everest.Sky, Everest.Blue)))
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (wallpaperPath.isBlank()) "Chọn ảnh nền từ máy" else "Đổi ảnh nền khác",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                        )
                    }

                    if (wallpaperPath.isNotBlank()) {
                        Box(
                            Modifier
                                .size(46.dp)
                                .bouncyClickable(onClick = onClearWallpaper)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Everest.Danger.copy(alpha = 0.22f))
                                .border(1.dp, Everest.Danger.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Xóa ảnh nền", tint = Everest.Danger, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                if (wallpaperPath.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    val modes = listOf("crop" to "Lấp đầy", "fit" to "Vừa khung", "custom" to "Tự căn size")
                    SegmentedControl(
                        options = modes.map { it.second },
                        selectedIndex = modes.indexOfFirst { it.first == scaleMode }.coerceAtLeast(0),
                        onSelect = { idx -> Prefs.bgWallpaperScaleMode.set(modes[idx].first) },
                    )

                    // Live draggable preview + Zoom / Pan controls when "Tự căn size" is chosen!
                    if (scaleMode == "custom") {
                        Spacer(Modifier.height(12.dp))
                        val bmp = previewWallpaper
                        if (bmp != null) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(132.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF040B1A))
                                    .border(1.dp, Everest.Sky.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                    .pointerInput(Unit) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            val nx = (Prefs.bgWallpaperOffsetX.value + dragAmount.x / size.width * 1.4f).coerceIn(-1f, 1f)
                                            val ny = (Prefs.bgWallpaperOffsetY.value + dragAmount.y / size.height * 1.4f).coerceIn(-1f, 1f)
                                            Prefs.bgWallpaperOffsetX.set(nx)
                                            Prefs.bgWallpaperOffsetY.set(ny)
                                        }
                                    },
                            ) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            scaleX = wpZoom
                                            scaleY = wpZoom
                                            translationX = wpOffsetX * size.width * 0.45f
                                            translationY = wpOffsetY * size.height * 0.45f
                                        },
                                )
                                Box(
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .bouncyClickable {
                                            Prefs.bgWallpaperZoom.set(1.0f)
                                            Prefs.bgWallpaperOffsetX.set(0f)
                                            Prefs.bgWallpaperOffsetY.set(0f)
                                        }
                                        .clip(CircleShape)
                                        .background(Color(0xCC061A3A))
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Icon(Icons.Rounded.RestartAlt, contentDescription = "Đặt lại", tint = Color.White, modifier = Modifier.size(13.dp))
                                        Text("Đặt lại", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Phóng to / Thu nhỏ", style = MaterialTheme.typography.bodySmall, color = Everest.TextSecondary)
                            Text("${"%.1f".format(wpZoom)}x", style = MaterialTheme.typography.labelMedium, color = Everest.Sky)
                        }
                        IosThinSlider(
                            value = ((wpZoom - 1f) / 2f).coerceIn(0f, 1f),
                            enabled = true,
                            activeColor = Everest.Sky,
                            onValueChange = { Prefs.bgWallpaperZoom.set(1f + it * 2f) },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Căn ngang (Trái / Phải)", style = MaterialTheme.typography.bodySmall, color = Everest.TextSecondary)
                            Text("${(wpOffsetX * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = Everest.Sky)
                        }
                        IosThinSlider(
                            value = ((wpOffsetX + 1f) / 2f).coerceIn(0f, 1f),
                            enabled = true,
                            activeColor = Everest.Sky,
                            onValueChange = { Prefs.bgWallpaperOffsetX.set(it * 2f - 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Căn dọc (Lên / Xuống)", style = MaterialTheme.typography.bodySmall, color = Everest.TextSecondary)
                            Text("${(wpOffsetY * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = Everest.Sky)
                        }
                        IosThinSlider(
                            value = ((wpOffsetY + 1f) / 2f).coerceIn(0f, 1f),
                            enabled = true,
                            activeColor = Everest.Sky,
                            onValueChange = { Prefs.bgWallpaperOffsetY.set(it * 2f - 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Độ tối lớp phủ ảnh nền", style = MaterialTheme.typography.bodySmall, color = Everest.TextSecondary)
                        Text("${(wallpaperDim * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = Everest.Sky)
                    }
                    Spacer(Modifier.height(4.dp))
                    IosThinSlider(
                        value = ((wallpaperDim - 0.10f) / 0.75f).coerceIn(0f, 1f),
                        enabled = true,
                        activeColor = Everest.Sky,
                        onValueChange = { frac -> Prefs.bgWallpaperDim.set(0.10f + frac * 0.75f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // 3. Full-spectrum 12-color & PS4/PS5 live wallpaper swatches (clean, zero clutter)
            SectionTitle("Màu nền & Hình nền động")
            val bgRows = BackgroundThemes.presets.chunked(4)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                bgRows.forEach { rowPresets ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowPresets.forEach { preset ->
                            val selected = wallpaperPath.isBlank() && themeId == preset.id
                            Column(
                                Modifier
                                    .weight(1f)
                                    .bouncyClickable(onClick = {
                                        if (wallpaperPath.isNotBlank()) onClearWallpaper()
                                        Prefs.bgThemeId.set(preset.id)
                                    }),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(preset.glow, preset.top, preset.bottom)))
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) Color.White else Everest.GlassStroke,
                                            shape = CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                }
                                Text(preset.label, style = MaterialTheme.typography.labelSmall, color = Everest.TextSecondary, maxLines = 1)
                            }
                        }
                        repeat(4 - rowPresets.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            // 4. Full Rainbow RGB / HSV Background Color Mixer (every color in the spectrum!)
            GlassCard(Modifier.fillMaxWidth()) {
                val previewBg = Color(android.graphics.Color.HSVToColor(floatArrayOf(bgHue, bgSat, bgVal)))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(previewBg)
                            .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
                    )
                    Column(Modifier.weight(1f)) {
                        Text("Tự pha đủ dải màu nền", style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text("#%06X".format(previewBg.toArgb() and 0xFFFFFF), style = MaterialTheme.typography.bodySmall, color = Everest.TextSecondary)
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text("Tông màu (Đủ dải cầu vồng)", style = MaterialTheme.typography.labelSmall, color = Everest.TextSecondary)
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(RAINBOW_SPECTRUM)),
                )
                IosThinSlider(
                    value = (bgHue / 360f).coerceIn(0f, 1f),
                    enabled = true,
                    activeColor = previewBg,
                    onValueChange = {
                        bgHue = it * 360f
                        if (wallpaperPath.isNotBlank()) onClearWallpaper()
                        applyCustomBg()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Độ đậm màu", style = MaterialTheme.typography.labelSmall, color = Everest.TextSecondary)
                    Text("${(bgSat * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = Everest.Sky)
                }
                IosThinSlider(
                    value = bgSat.coerceIn(0f, 1f),
                    enabled = true,
                    activeColor = previewBg,
                    onValueChange = {
                        bgSat = it.coerceIn(0.05f, 1f)
                        if (wallpaperPath.isNotBlank()) onClearWallpaper()
                        applyCustomBg()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Độ sáng nền", style = MaterialTheme.typography.labelSmall, color = Everest.TextSecondary)
                    Text("${(bgVal * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = Everest.Sky)
                }
                IosThinSlider(
                    value = ((bgVal - 0.12f) / 0.80f).coerceIn(0f, 1f),
                    enabled = true,
                    activeColor = previewBg,
                    onValueChange = {
                        bgVal = (0.12f + it * 0.80f).coerceIn(0.12f, 0.92f)
                        if (wallpaperPath.isNotBlank()) onClearWallpaper()
                        applyCustomBg()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}
