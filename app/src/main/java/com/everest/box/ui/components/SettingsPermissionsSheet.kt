package com.everest.box.ui.components

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.everest.box.core.NavVoiceGuide
import com.everest.box.core.PermissionSnapshot
import com.everest.box.core.Prefs
import com.everest.box.core.StreamQuality
import com.everest.box.ui.theme.Everest
import kotlin.math.roundToInt

/**
 * Unified Settings & Direct-Action Permissions Sheet.
 * Runtime permissions trigger Android's native system popup directly; special system
 * permissions deep-link straight to Everest Box's exact toggle screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsPermissionsSheet(
    permissions: PermissionSnapshot,
    quality: StreamQuality,
    autoOpenOnCarConnect: Boolean,
    roundedCorners: Boolean,
    forceLandscape: Boolean,
    keepScreenOn: Boolean,
    invertScroll: Boolean,
    onOpenAppearance: () -> Unit,
    onOpenMultiSplit: () -> Unit,
    onOpenAppDetails: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenOverlay: () -> Unit,
    onOpenMediaListener: () -> Unit,
    onRequestLocation: () -> Unit,
    onRequestContacts: () -> Unit,
    onRequestCallPermissions: () -> Unit,
    onRequestMicrophone: () -> Unit,
    onRequestBluetooth: () -> Unit,
    onRequestNotifications: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val allCallGranted = permissions.callPhone && permissions.phoneState && permissions.answerCalls
    val navVoiceVol by Prefs.navVoiceVolume.flow.collectAsStateWithLifecycle()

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
            Text(
                "Cài đặt & Quyền hệ thống",
                style = MaterialTheme.typography.headlineSmall,
                color = Everest.TextPrimary,
            )

            // Quick shortcuts to Appearance & Multi-Screen Split Arranger
            GlassCard(Modifier.fillMaxWidth(), padding = PaddingValues(12.dp)) {
                ActionRowItem(
                    icon = Icons.Rounded.Palette,
                    tint = Color(0xFFBF5AF2),
                    title = "Hình nền, Màu & Độ trong suốt Widget Box",
                    subtitle = "Đổi ảnh nền, màu hộp widget và độ trong suốt (0% – 100%)",
                    onClick = {
                        onDismiss()
                        onOpenAppearance()
                    },
                )
                SheetDivider()
                ActionRowItem(
                    icon = Icons.Rounded.GridView,
                    tint = Color(0xFF5E5CE6),
                    title = "Chia 2 / 3 / 4 màn hình & Sắp xếp app",
                    subtitle = "Chọn bố cục chia đa màn hình kiểu iOS cho màn xe 10\" – 12.3\"",
                    onClick = {
                        onDismiss()
                        onOpenMultiSplit()
                    },
                )
            }

            // Car connection & display settings
            SectionTitle("Kết nối & Hiển thị trên xe")
            GlassCard(Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
                SettingRow(
                    icon = Icons.Rounded.DirectionsCar,
                    tint = Everest.Success,
                    title = "Tự mở khi kết nối dây / Bluetooth xe",
                    subtitle = "Tự động mở Everest Box khi cắm cáp USB hoặc kết nối Bluetooth ô tô",
                ) {
                    IosSwitch(
                        checked = autoOpenOnCarConnect,
                        onCheckedChange = { want ->
                            Prefs.autoOpenOnCarConnect.set(want)
                            if (want && !permissions.bluetooth) onRequestBluetooth()
                        },
                    )
                }
                SheetDivider()

                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    IconBadge(Icons.Rounded.HighQuality, Everest.Sky, size = 34.dp)
                    Column(Modifier.weight(1f)) {
                        Text("Độ phân giải màn hình xe", style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text("Tự khớp tỷ lệ màn hình 8\" – 12.3\"", style = MaterialTheme.typography.bodySmall, color = Everest.TextSecondary)
                    }
                }
                val qualities = StreamQuality.entries
                SegmentedControl(
                    options = qualities.map { it.label },
                    selectedIndex = qualities.indexOf(quality).coerceAtLeast(0),
                    onSelect = { Prefs.quality.set(qualities[it]) },
                )

                Spacer(Modifier.height(10.dp))
                SheetDivider()

                // Dedicated Map Navigation Voice Volume Slider
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    IconBadge(Icons.AutoMirrored.Rounded.VolumeUp, Everest.Success, size = 34.dp)
                    Column(Modifier.weight(1f)) {
                        Text("Âm lượng giọng chỉ đường bản đồ", style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text("Chỉnh riêng độ lớn giọng đọc Google Maps", style = MaterialTheme.typography.bodySmall, color = Everest.TextSecondary)
                    }
                    Text("${(navVoiceVol * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge, color = Everest.Success)
                }
                IosThinSlider(
                    value = navVoiceVol,
                    enabled = true,
                    activeColor = Everest.Success,
                    onValueChange = { Prefs.navVoiceVolume.set(it) },
                    onValueChangeFinished = { frac ->
                        if (frac > 0.05f) NavVoiceGuide.speak(context, "Âm lượng chỉ đường ${(frac * 100).roundToInt()} phần trăm")
                    },
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(8.dp))
                SheetDivider()

                SettingRow(
                    icon = Icons.Rounded.ScreenRotation,
                    tint = Everest.Blue,
                    title = "Ép xoay ngang màn hình",
                    subtitle = "Phủ rộng màn hình 12\" khi xem YouTube, FPT Play",
                ) {
                    IosSwitch(
                        checked = forceLandscape,
                        onCheckedChange = { want ->
                            if (want && !permissions.overlay) onOpenOverlay() else Prefs.forceLandscape.set(want)
                        },
                    )
                }
                SheetDivider()

                SettingRow(
                    icon = Icons.Rounded.RoundedCorner,
                    tint = Everest.Sky,
                    title = "Bo góc khung hình kiểu iOS",
                    subtitle = "Tạo viền bo mềm mại trên màn hình xe",
                ) {
                    IosSwitch(checked = roundedCorners, onCheckedChange = { Prefs.roundedCorners.set(it) })
                }
                SheetDivider()

                SettingRow(
                    icon = Icons.Rounded.WbSunny,
                    tint = Everest.Warning,
                    title = "Giữ màn hình luôn sáng",
                    subtitle = "Tránh tắt màn hình khi đang lái xe",
                ) {
                    IosSwitch(checked = keepScreenOn, onCheckedChange = { Prefs.keepScreenOn.set(it) })
                }
                SheetDivider()

                SettingRow(
                    icon = Icons.Rounded.SwapVert,
                    tint = Everest.Success,
                    title = "Đảo chiều cuộn trên xe",
                    subtitle = "Đổi hướng vuốt nếu cuộn TikTok / YouTube bị ngược",
                ) {
                    IosSwitch(checked = invertScroll, onCheckedChange = { Prefs.invertScroll.set(it) })
                }
            }

            // Permissions checklist (each taps STRAIGHT into the exact popup or exact app toggle)
            SectionTitle("Cấp quyền nhanh (Mở thẳng đúng mục)")
            GlassCard(Modifier.fillMaxWidth(), padding = PaddingValues(12.dp)) {
                PermissionRowItem(Icons.Rounded.MyLocation, Everest.Success, "Vị trí GPS (Bản đồ trực tiếp)", permissions.location, onRequestLocation)
                SheetDivider()
                PermissionRowItem(Icons.Rounded.Contacts, Color(0xFF34C759), "Danh bạ điện thoại", permissions.contacts, onRequestContacts)
                SheetDivider()
                PermissionRowItem(Icons.Rounded.Call, Color(0xFF30D158), "Gọi & Ngắt cuộc gọi trên thanh xe", allCallGranted, onRequestCallPermissions)
                SheetDivider()
                PermissionRowItem(Icons.Rounded.Mic, Everest.Sky, "Micro (Trợ lý giọng nói)", permissions.microphone, onRequestMicrophone)
                SheetDivider()
                PermissionRowItem(Icons.Rounded.Bluetooth, Everest.Blue, "Bluetooth (Kết nối xe tự động)", permissions.bluetooth, onRequestBluetooth)
                SheetDivider()
                PermissionRowItem(Icons.Rounded.NotificationsActive, Everest.Warning, "Thông báo dịch vụ", permissions.notifications, onRequestNotifications)
                SheetDivider()
                PermissionRowItem(Icons.Rounded.Layers, Everest.Blue, "Hiển thị trên ứng dụng khác (Bong bóng)", permissions.overlay, onOpenOverlay)
                SheetDivider()
                PermissionRowItem(Icons.Rounded.MusicNote, Color(0xFFFF375F), "Truy cập thông báo (Tên bài & Ảnh bìa)", permissions.mediaListener, onOpenMediaListener)
                SheetDivider()
                PermissionRowItem(Icons.Rounded.TouchApp, Everest.Sky, "Trợ năng (Cảm ứng, Chia đôi & Tự phát)", permissions.touch, onOpenAccessibility)
            }

            // Clear Device Setup & Android Auto Notes (what to toggle on phone settings)
            SectionTitle("Lưu ý thiết lập trên máy & Android Auto")
            GlassCard(Modifier.fillMaxWidth(), padding = PaddingValues(14.dp)) {
                SetupHintItem(
                    icon = Icons.Rounded.DirectionsCar,
                    tint = Everest.Success,
                    title = "Android Auto (Bắt buộc khi dùng trên màn xe)",
                    detail = "Cài sẵn ứng dụng Android Auto trên điện thoại. Kết nối qua cáp USB truyền dữ liệu hoặc bật \"Android Auto không dây\" (Bluetooth + Wi-Fi).",
                )
                SheetDivider()
                SetupHintItem(
                    icon = Icons.Rounded.Security,
                    tint = Everest.Warning,
                    title = "Cài đặt bị hạn chế (Android 13+ / Xiaomi MIUI)",
                    detail = "Nếu nút Trợ năng hoặc Truy cập thông báo bị xám: bấm vào dòng dưới → dấu ⋮ góc trên phải → chọn \"Cho phép cài đặt bị hạn chế\".",
                    onClick = onOpenAppDetails,
                )
                SheetDivider()
                SetupHintItem(
                    icon = Icons.Rounded.BatteryChargingFull,
                    tint = Color(0xFF34D399),
                    title = "Chạy nền & Tiết kiệm pin (Khuyên bật)",
                    detail = "Đặt chế độ pin của Everest Box thành \"Không hạn chế\" để box nhạc không bị đơ khi đổi bài, tự mở app khi lên xe và giữ bong bóng nổi ổn định.",
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        }.onFailure { onOpenAppDetails() }
                    },
                )
                SheetDivider()
                SetupHintItem(
                    icon = Icons.Rounded.DeveloperMode,
                    tint = Everest.Sky,
                    title = "Chế độ Nhà phát triển & Gỡ lỗi USB (Không bắt buộc)",
                    detail = "Dùng hàng ngày trên ô tô KHÔNG cần bật Chế độ Nhà phát triển hay Gỡ lỗi USB. Chỉ cần bật nếu bạn tự cài APK từ máy tính hoặc thử giả lập DHU.",
                )
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun ActionRowItem(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .bouncyClickable(onClick = onClick)
            .clip(RoundedCornerShape(12.dp))
            .padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconBadge(icon, tint, size = 34.dp)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Everest.TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Everest.TextSecondary)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Everest.TextTertiary, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun PermissionRowItem(
    icon: ImageVector,
    tint: Color,
    title: String,
    granted: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .bouncyClickable(onClick = onClick)
            .clip(RoundedCornerShape(12.dp))
            .padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconBadge(icon, tint, size = 32.dp)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Everest.TextPrimary)
            Text(
                if (granted) "Đã cấp quyền" else "Chạm để cấp quyền ngay",
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) Everest.Success else Everest.Warning,
            )
        }
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = if (granted) Everest.Success else Everest.TextTertiary,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun SetupHintItem(
    icon: ImageVector,
    tint: Color,
    title: String,
    detail: String,
    onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.bouncyClickable(onClick = onClick) else Modifier)
            .clip(RoundedCornerShape(12.dp))
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconBadge(icon, tint, size = 32.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Everest.TextPrimary)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Everest.TextSecondary)
        }
        if (onClick != null) {
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = Everest.TextTertiary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SheetDivider() {
    HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 1.dp)
}
