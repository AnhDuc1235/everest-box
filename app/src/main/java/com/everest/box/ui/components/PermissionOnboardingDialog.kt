package com.everest.box.ui.components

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.everest.box.core.PermissionSnapshot
import com.everest.box.ui.theme.Everest

/**
 * First-launch setup checklist for special Android permissions that cannot be granted
 * via standard runtime popups (Overlay, Notification Access for Now Playing, Accessibility).
 */
@Composable
fun PermissionOnboardingDialog(
    permissions: PermissionSnapshot,
    onOpenAppInfo: () -> Unit,
    onOpenOverlay: () -> Unit,
    onOpenMediaListener: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onRequestMissingRuntime: () -> Unit,
    onDismiss: () -> Unit,
) {
    val allSpecialDone = permissions.overlay && permissions.mediaListener && permissions.touch
    val hasMissingRuntime = !permissions.location || !permissions.contacts ||
        !permissions.callPhone || !permissions.microphone || !permissions.notifications || !permissions.bluetooth

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(28.dp))
                .background(Everest.Navy)
                .border(1.dp, Everest.GlassStroke, RoundedCornerShape(28.dp))
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Thiết lập quyền cho Everest Box",
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
            )
            Text(
                "Cấp đủ quyền bên dưới để hiển thị ảnh bìa + tên nhạc đang phát, bong bóng chia đôi màn hình, gọi ngay và tự mở khi kết nối ô tô.",
                style = MaterialTheme.typography.bodySmall,
                color = Everest.TextSecondary,
            )

            if (hasMissingRuntime) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .bouncyClickable(onClick = onRequestMissingRuntime)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.horizontalGradient(listOf(Everest.Sky, Everest.Blue))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "Cấp quyền Vị trí, Danh bạ, Gọi điện, Micro, Bluetooth",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                    )
                }
            }

            if (!permissions.mediaListener || !permissions.touch) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .bouncyClickable(onClick = onOpenAppInfo)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Everest.Warning.copy(alpha = 0.16f))
                        .border(1.dp, Everest.Warning.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    IconBadge(Icons.Rounded.LockOpen, Everest.Warning, size = 34.dp)
                    Column(Modifier.weight(1f)) {
                        Text("Android 13+ / Xiaomi: Mở khóa trước", style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text(
                            "Chạm vào đây → bật \"Cho phép cài đặt bị hạn chế\" để mở khóa 2 quyền bên dưới.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Everest.Ice,
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Color.White)
                }
            }

            OnboardingPermRow(
                icon = Icons.Rounded.Layers,
                tint = Everest.Blue,
                title = "Hiển thị trên ứng dụng khác",
                subtitle = "Hiện bong bóng chia đôi màn hình & tự mở khi lên xe",
                granted = permissions.overlay,
                onClick = onOpenOverlay,
            )
            OnboardingPermRow(
                icon = Icons.Rounded.MusicNote,
                tint = Color(0xFFFF375F),
                title = "Truy cập thông báo (Đọc nhạc)",
                subtitle = "Hiển thị tên bài hát, ảnh bìa & thanh tua chạy thật",
                granted = permissions.mediaListener,
                onClick = onOpenMediaListener,
            )
            OnboardingPermRow(
                icon = Icons.Rounded.TouchApp,
                tint = Everest.Sky,
                title = "Trợ năng (Cảm ứng & Chia đôi)",
                subtitle = "Chạm từ màn hình xe, chia đôi màn hình & tự phát video",
                granted = permissions.touch,
                onClick = onOpenAccessibility,
            )

            Spacer(Modifier.height(4.dp))

            Box(
                Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .bouncyClickable(onClick = onDismiss)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (allSpecialDone) Everest.Success else Color.White.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (allSpecialDone) "Hoàn tất – Bắt đầu sử dụng" else "Đóng (có thể bật sau trong ⚙)",
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                )
            }
        }
    }
}

@Composable
private fun OnboardingPermRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .bouncyClickable(onClick = onClick)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(
                1.dp,
                if (granted) Everest.Success.copy(alpha = 0.4f) else Everest.GlassStroke,
                RoundedCornerShape(16.dp),
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconBadge(icon, tint, size = 36.dp)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Color.White)
            Text(
                if (granted) "Đã bật" else subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) Everest.Success else Everest.TextSecondary,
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
