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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.everest.box.ui.theme.Everest

/**
 * Guides Android 13+/MIUI/HyperOS users through unlocking the greyed-out
 * "Restricted settings" switch for Accessibility & Notification Access on sideloaded APKs.
 */
@Composable
fun RestrictedPermissionDialog(
    featureTitle: String,
    step2ButtonLabel: String,
    onOpenAppInfo: () -> Unit,
    onOpenTargetSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Everest.Navy)
                .border(1.dp, Everest.GlassStroke, RoundedCornerShape(26.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBadge(Icons.Rounded.LockOpen, Everest.Warning, size = 38.dp)
                Column(Modifier.weight(1f)) {
                    Text("Mở khóa quyền bị ẩn trên Android 13+", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Text(featureTitle, style = MaterialTheme.typography.bodySmall, color = Everest.Sky)
                }
            }

            Text(
                "Vì cài bằng file APK ngoài CH Play, Android/Xiaomi khóa mờ công tắc quyền này. Hãy làm nhanh 2 bước:",
                style = MaterialTheme.typography.bodySmall,
                color = Everest.TextSecondary,
            )

            StepLine(
                "1",
                "Bấm \"Mở Thông tin ứng dụng\" bên dưới → kéo xuống cuối (hoặc bấm dấu 3 chấm góc trên phải) → bật \"Cho phép cài đặt bị hạn chế\".",
            )
            StepLine(
                "2",
                "Quay lại đây và bấm \"$step2ButtonLabel\" — công tắc sẽ sáng lên để bạn gạt bật.",
            )

            Spacer(Modifier.height(2.dp))

            Box(
                Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .bouncyClickable(onClick = onOpenAppInfo)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.horizontalGradient(listOf(Everest.Sky, Everest.Blue))),
                contentAlignment = Alignment.Center,
            ) {
                Text("Bước 1: Mở Thông tin ứng dụng", style = MaterialTheme.typography.labelLarge, color = Color.White)
            }

            Box(
                Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .bouncyClickable(onClick = {
                        onDismiss()
                        onOpenTargetSettings()
                    })
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.09f))
                    .border(1.dp, Everest.GlassStroke, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text("Bước 2: $step2ButtonLabel", style = MaterialTheme.typography.labelLarge, color = Color.White)
            }
        }
    }
}

@Composable
private fun StepLine(num: String, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .size(22.dp)
                .background(Everest.Blue, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(num, style = MaterialTheme.typography.labelMedium, color = Color.White)
        }
        Text(text, style = MaterialTheme.typography.bodySmall, color = Everest.TextPrimary, modifier = Modifier.weight(1f))
    }
}
