package com.everest.box.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.everest.box.core.AppCatalog
import com.everest.box.core.InstalledApp
import com.everest.box.ui.theme.Everest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun InstalledAppIcon(
    packageName: String,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val initial = remember(packageName) { AppCatalog.getCachedIcon(packageName)?.asImageBitmap() }
    val imageBitmap by produceState<ImageBitmap?>(initialValue = initial, key1 = packageName) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                AppCatalog.loadIconBitmap(context, packageName)?.asImageBitmap()
            }
        }
    }
    val bmp = imageBitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = null,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(size * 0.28f)),
        )
    } else {
        IconBadge(Icons.Rounded.Apps, Everest.Blue, size = size)
    }
}

/**
 * Bottom sheet showing every installed native app on the phone so the user can
 * pin/unpin apps to the "Ứng dụng trên xe" grid (or pick an app for split-screen).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPickerSheet(
    title: String,
    subtitle: String,
    installedApps: List<InstalledApp>,
    selectedPackages: Set<String>,
    singleSelect: Boolean = false,
    onToggleApp: (InstalledApp) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    val normQuery = remember(query) { AppCatalog.normalize(query) }
    val filtered = remember(installedApps, normQuery) {
        if (normQuery.isEmpty()) installedApps
        else installedApps.filter {
            it.normalizedLabel.contains(normQuery) || it.packageName.contains(normQuery, ignoreCase = true)
        }
    }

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
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = Everest.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Everest.TextSecondary)

            // Search box
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Everest.GlassStroke, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = Everest.TextSecondary, modifier = Modifier.size(18.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text("Tìm tên ứng dụng đã cài…", style = MaterialTheme.typography.bodyMedium, color = Everest.TextTertiary)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                        cursorBrush = SolidColor(Everest.Sky),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            LazyColumn(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp, max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    val checked = app.packageName in selectedPackages
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .bouncyClickable(onClick = {
                                onToggleApp(app)
                                if (singleSelect) onDismiss()
                            })
                            .background(
                                if (checked) Everest.Blue.copy(alpha = 0.22f)
                                else Color.White.copy(alpha = 0.06f),
                            )
                            .border(
                                1.dp,
                                if (checked) Everest.Sky.copy(alpha = 0.45f) else Everest.GlassStroke,
                                RoundedCornerShape(16.dp),
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        InstalledAppIcon(app.packageName, size = 38.dp)
                        Column(Modifier.weight(1f)) {
                            Text(
                                app.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = Everest.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                app.packageName,
                                style = MaterialTheme.typography.bodySmall,
                                color = Everest.TextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = if (checked) Icons.Rounded.CheckCircle else Icons.Rounded.AddCircleOutline,
                            contentDescription = null,
                            tint = if (checked) Everest.Success else Everest.TextSecondary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            if (!singleSelect) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .bouncyClickable(onClick = onDismiss)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Everest.Blue),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Xong", style = MaterialTheme.typography.titleSmall, color = Color.White)
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
