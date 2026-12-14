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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.everest.box.ui.theme.Everest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectionGuideSheet(
    onOpenAppDetails: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "Hướng dẫn kết nối lên ô tô",
                style = MaterialTheme.typography.headlineSmall,
                color = Everest.TextPrimary,
            )
            Text(
                "Hỗ trợ màn hình 12 inch qua dây USB hoặc Bluetooth / Android Auto không dây.",
                style = MaterialTheme.typography.bodySmall,
                color = Everest.TextSecondary,
            )

            // Connection modes
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassCard(Modifier.weight(1f)) {
                    IconBadge(Icons.Rounded.Usb, Everest.Sky, size = 34.dp)
                    Spacer(Modifier.height(10.dp))
                    Text("Cáp USB", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    Text(
                        "Ổn định nhất, độ trễ thấp, vừa chiếu vừa sạc pin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Everest.TextSecondary,
                    )
                }
                GlassCard(Modifier.weight(1f)) {
                    IconBadge(Icons.Rounded.Bluetooth, Everest.Blue, size = 34.dp)
                    Spacer(Modifier.height(10.dp))
                    Text("Bluetooth / Wireless", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    Text(
                        "Ghép Bluetooth với xe để tự kích hoạt Android Auto không dây.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Everest.TextSecondary,
                    )
                }
            }

            GlassCard(Modifier.fillMaxWidth()) {
                GuideStep(
                    "1",
                    "Bật \"Nguồn không xác định\" trong Android Auto",
                    "Vào Cài đặt điện thoại → Android Auto → chạm 10 lần vào mục Phiên bản → mở menu 3 chấm góc trên → Cài đặt nhà phát triển → tích \"Nguồn không xác định\".",
                )
                Spacer(Modifier.height(12.dp))
                GuideStep(
                    "2",
                    "Cấp quyền Điều khiển cảm ứng (Android 13+)",
                    "Nếu nút Trợ năng bị khóa do cài file APK ngoài CH Play: nhấn nút bên dưới → góc trên bên phải chọn 3 chấm → \"Cho phép cài đặt bị hạn chế\".",
                )
                Spacer(Modifier.height(12.dp))
                GuideStep(
                    "3",
                    "Cắm cáp hoặc kết nối Bluetooth với xe",
                    "Trên màn hình xe mở app Everest Box, sau đó nhấn Bắt đầu trên điện thoại. Mở YouTube, FPT Play, TikTok hoặc Gọi điện như bình thường.",
                )
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .bouncyClickable(onClick = onOpenAppDetails)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.horizontalGradient(listOf(Everest.Sky, Everest.Blue)))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(16.dp)),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.SettingsApplications, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                Text("Mở Thông tin ứng dụng (Cấp quyền APK)", style = MaterialTheme.typography.labelLarge, color = Color.White)
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun GuideStep(number: String, title: String, detail: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .size(26.dp)
                .background(Everest.Blue, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(number, style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Everest.TextPrimary)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Everest.TextSecondary)
        }
    }
}
