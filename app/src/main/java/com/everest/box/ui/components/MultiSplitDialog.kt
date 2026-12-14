package com.everest.box.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.everest.box.core.InstalledApp
import com.everest.box.core.Prefs
import com.everest.box.ui.theme.Everest

/**
 * Apple iOS / CarPlay-style Multi-Window Split Arranger for 10–12 inch car screens.
 * Supports 2-screen (50/50), 3-screen (Stage Manager 1 main + 2 stacked), and 4-screen (2×2 grid)
 * with visual slot picking and 1-tap swap ordering.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiSplitSheet(
    installedApps: List<InstalledApp>,
    hasAccessibility: Boolean,
    onLaunchMultiSplit: (count: Int, slots: List<String>) -> Unit,
    onOpenAccessibility: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val splitCount by Prefs.splitModeCount.flow.collectAsState()
    val slots by Prefs.splitSlotPackages.flow.collectAsState()

    var pickingSlot by remember { mutableIntStateOf(-1) }
    var swapSourceSlot by remember { mutableIntStateOf(-1) }

    val allAppsIncludingSelf = remember(installedApps) {
        val selfPkg = context.packageName
        if (installedApps.any { it.packageName == selfPkg }) installedApps
        else listOf(InstalledApp(selfPkg, "Everest Box", "everest box")) + installedApps
    }
    val appByPkg = remember(allAppsIncludingSelf) {
        allAppsIncludingSelf.associateBy { it.packageName }
    }

    val activeSlots = slots.take(splitCount)
    val filledCount = activeSlots.count { it.isNotBlank() }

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
            // Header
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                IconBadge(Icons.Rounded.GridView, Color(0xFF5E5CE6), size = 38.dp)
                Column(Modifier.weight(1f)) {
                    Text(
                        "Chia đa màn hình (10\" – 12.3\")",
                        style = MaterialTheme.typography.titleLarge,
                        color = Everest.TextPrimary,
                    )
                    Text(
                        if (swapSourceSlot >= 0) {
                            "Đang đổi vị trí Ô ${swapSourceSlot + 1} — chạm vào ô muốn hoán đổi"
                        } else {
                            "Chạm từng ô để chọn ứng dụng, hoặc bấm Đổi chỗ để sắp xếp"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (swapSourceSlot >= 0) Everest.Sky else Everest.TextSecondary,
                    )
                }
            }

            // 2 / 3 / 4 screen mode picker
            SegmentedControl(
                options = listOf("Chia 2", "Chia 3", "Chia 4"),
                selectedIndex = (splitCount - 2).coerceIn(0, 2),
                onSelect = { idx ->
                    swapSourceSlot = -1
                    Prefs.splitModeCount.set(idx + 2)
                },
            )

            // Interactive iOS widescreen car display preview
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(if (splitCount == 2) 196.dp else 236.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF040E22))
                    .border(1.5.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(24.dp))
                    .padding(10.dp),
            ) {
                val onSlotTap: (Int) -> Unit = { idx ->
                    if (swapSourceSlot >= 0) {
                        if (swapSourceSlot != idx) Prefs.swapSplitSlots(swapSourceSlot, idx)
                        swapSourceSlot = -1
                    } else {
                        pickingSlot = idx
                    }
                }
                val onSlotSwapClick: (Int) -> Unit = { idx ->
                    swapSourceSlot = if (swapSourceSlot == idx) -1 else idx
                }

                when (splitCount) {
                    2 -> Row(
                        Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SplitSlotTile(
                            index = 0,
                            slotLabel = "Trái • 50%",
                            app = appByPkg[slots.getOrElse(0) { "" }],
                            isSwapSelected = swapSourceSlot == 0,
                            swapModeActive = swapSourceSlot >= 0,
                            onTap = { onSlotTap(0) },
                            onSwap = { onSlotSwapClick(0) },
                            onClear = { Prefs.setSplitSlot(0, "") },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                        SplitSlotTile(
                            index = 1,
                            slotLabel = "Phải • 50%",
                            app = appByPkg[slots.getOrElse(1) { "" }],
                            isSwapSelected = swapSourceSlot == 1,
                            swapModeActive = swapSourceSlot >= 0,
                            onTap = { onSlotTap(1) },
                            onSwap = { onSlotSwapClick(1) },
                            onClear = { Prefs.setSplitSlot(1, "") },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }

                    3 -> Row(
                        Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // iOS CarPlay / Stage Manager: 1 large main pane on left + 2 stacked right panes
                        SplitSlotTile(
                            index = 0,
                            slotLabel = "Màn chính • 56%",
                            app = appByPkg[slots.getOrElse(0) { "" }],
                            isSwapSelected = swapSourceSlot == 0,
                            swapModeActive = swapSourceSlot >= 0,
                            onTap = { onSlotTap(0) },
                            onSwap = { onSlotSwapClick(0) },
                            onClear = { Prefs.setSplitSlot(0, "") },
                            modifier = Modifier.weight(1.25f).fillMaxHeight(),
                        )
                        Column(
                            Modifier.weight(1f).fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SplitSlotTile(
                                index = 1,
                                slotLabel = "Phải trên",
                                app = appByPkg[slots.getOrElse(1) { "" }],
                                isSwapSelected = swapSourceSlot == 1,
                                swapModeActive = swapSourceSlot >= 0,
                                compact = true,
                                onTap = { onSlotTap(1) },
                                onSwap = { onSlotSwapClick(1) },
                                onClear = { Prefs.setSplitSlot(1, "") },
                                modifier = Modifier.fillMaxWidth().weight(1f),
                            )
                            SplitSlotTile(
                                index = 2,
                                slotLabel = "Phải dưới",
                                app = appByPkg[slots.getOrElse(2) { "" }],
                                isSwapSelected = swapSourceSlot == 2,
                                swapModeActive = swapSourceSlot >= 0,
                                compact = true,
                                onTap = { onSlotTap(2) },
                                onSwap = { onSlotSwapClick(2) },
                                onClear = { Prefs.setSplitSlot(2, "") },
                                modifier = Modifier.fillMaxWidth().weight(1f),
                            )
                        }
                    }

                    else -> Column(
                        Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SplitSlotTile(
                                index = 0,
                                slotLabel = "Ô 1 • Trái trên",
                                app = appByPkg[slots.getOrElse(0) { "" }],
                                isSwapSelected = swapSourceSlot == 0,
                                swapModeActive = swapSourceSlot >= 0,
                                compact = true,
                                onTap = { onSlotTap(0) },
                                onSwap = { onSlotSwapClick(0) },
                                onClear = { Prefs.setSplitSlot(0, "") },
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                            SplitSlotTile(
                                index = 1,
                                slotLabel = "Ô 2 • Phải trên",
                                app = appByPkg[slots.getOrElse(1) { "" }],
                                isSwapSelected = swapSourceSlot == 1,
                                swapModeActive = swapSourceSlot >= 0,
                                compact = true,
                                onTap = { onSlotTap(1) },
                                onSwap = { onSlotSwapClick(1) },
                                onClear = { Prefs.setSplitSlot(1, "") },
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SplitSlotTile(
                                index = 2,
                                slotLabel = "Ô 3 • Trái dưới",
                                app = appByPkg[slots.getOrElse(2) { "" }],
                                isSwapSelected = swapSourceSlot == 2,
                                swapModeActive = swapSourceSlot >= 0,
                                compact = true,
                                onTap = { onSlotTap(2) },
                                onSwap = { onSlotSwapClick(2) },
                                onClear = { Prefs.setSplitSlot(2, "") },
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                            SplitSlotTile(
                                index = 3,
                                slotLabel = "Ô 4 • Phải dưới",
                                app = appByPkg[slots.getOrElse(3) { "" }],
                                isSwapSelected = swapSourceSlot == 3,
                                swapModeActive = swapSourceSlot >= 0,
                                compact = true,
                                onTap = { onSlotTap(3) },
                                onSwap = { onSlotSwapClick(3) },
                                onClear = { Prefs.setSplitSlot(3, "") },
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            )
                        }
                    }
                }
            }

            if (!hasAccessibility) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .bouncyClickable(onClick = onOpenAccessibility)
                        .background(Everest.Warning.copy(alpha = 0.16f))
                        .border(1.dp, Everest.Warning.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "Bật Trợ năng để chia đa màn hình tự động mượt nhất",
                        style = MaterialTheme.typography.bodySmall,
                        color = Everest.Warning,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "Bật ngay",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // Bottom action row: Clear all + Launch multi-screen
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .bouncyClickable {
                            swapSourceSlot = -1
                            Prefs.splitSlotPackages.set(listOf("", "", "", ""))
                        }
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(1.dp, Everest.GlassStroke, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            tint = Everest.TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text("Xóa ô", style = MaterialTheme.typography.labelLarge, color = Everest.TextSecondary)
                    }
                }

                Box(
                    Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .bouncyClickable(enabled = filledCount >= 2) {
                            onDismiss()
                            onLaunchMultiSplit(splitCount, activeSlots)
                        }
                        .background(
                            if (filledCount >= 2) {
                                Brush.horizontalGradient(listOf(Everest.Blue, Color(0xFF5E5CE6)))
                            } else {
                                Brush.horizontalGradient(
                                    listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.08f)),
                                )
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (filledCount >= 2) "Mở chia $splitCount màn hình ($filledCount/$splitCount app)"
                        else "Chọn ít nhất 2 app để mở",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (filledCount >= 2) Color.White else Everest.TextTertiary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }

    if (pickingSlot in 0..3) {
        val currentPkg = slots.getOrElse(pickingSlot) { "" }
        AppPickerSheet(
            title = "Chọn app cho Ô ${pickingSlot + 1}",
            subtitle = "Chọn bất kỳ ứng dụng nào trên điện thoại để đặt vào vị trí này",
            installedApps = allAppsIncludingSelf,
            selectedPackages = if (currentPkg.isNotBlank()) setOf(currentPkg) else emptySet(),
            singleSelect = true,
            onToggleApp = { app ->
                Prefs.setSplitSlot(pickingSlot, app.packageName)
            },
            onDismiss = { pickingSlot = -1 },
        )
    }
}

@Composable
private fun SplitSlotTile(
    index: Int,
    slotLabel: String,
    app: InstalledApp?,
    isSwapSelected: Boolean,
    swapModeActive: Boolean,
    onTap: () -> Unit,
    onSwap: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val borderColor by animateColorAsState(
        targetValue = when {
            isSwapSelected -> Everest.Sky
            swapModeActive -> Color(0xFF5E5CE6).copy(alpha = 0.7f)
            app != null -> Color.White.copy(alpha = 0.24f)
            else -> Color.White.copy(alpha = 0.12f)
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "slotBorder",
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            isSwapSelected -> Everest.Blue.copy(alpha = 0.30f)
            app != null -> Color(0xFF142A54).copy(alpha = 0.85f)
            else -> Color.White.copy(alpha = 0.05f)
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "slotBg",
    )

    Box(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .bouncyClickable(onClick = onTap)
            .background(bgColor)
            .border(if (isSwapSelected) 2.dp else 1.dp, borderColor, RoundedCornerShape(18.dp))
            .padding(if (compact) 8.dp else 10.dp),
    ) {
        // Top label badge
        Text(
            text = slotLabel,
            style = MaterialTheme.typography.labelSmall,
            color = Everest.TextTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.TopStart),
        )

        // Top-right swap & clear micro-buttons
        if (app != null) {
            Row(
                Modifier.align(Alignment.TopEnd),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .bouncyClickable(onClick = onSwap)
                        .background(if (isSwapSelected) Everest.Sky else Color.White.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.SwapHoriz,
                        contentDescription = "Đổi vị trí",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Box(
                    Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .bouncyClickable(onClick = onClear)
                        .background(Color.White.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Bỏ chọn",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }

        // Center content: real app icon + name OR "+ Chọn app"
        Column(
            Modifier
                .align(Alignment.Center)
                .padding(top = if (compact) 14.dp else 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
        ) {
            if (app != null) {
                InstalledAppIcon(
                    packageName = app.packageName,
                    size = if (compact) 34.dp else 48.dp,
                )
                Text(
                    text = app.label,
                    style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            } else {
                Box(
                    Modifier
                        .size(if (compact) 30.dp else 38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = null,
                        tint = Everest.Sky,
                        modifier = Modifier.size(if (compact) 18.dp else 22.dp),
                    )
                }
                Text(
                    text = if (swapModeActive) "Đặt vào Ô ${index + 1}" else "Chọn ứng dụng",
                    style = MaterialTheme.typography.labelSmall,
                    color = Everest.TextSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}
