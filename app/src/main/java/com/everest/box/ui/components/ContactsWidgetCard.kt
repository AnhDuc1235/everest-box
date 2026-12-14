package com.everest.box.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.OpenInFull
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.everest.box.core.AppCatalog
import com.everest.box.core.PhoneContact
import com.everest.box.ui.theme.Everest

/**
 * Contacts box widget showing the device's phonebook with live search and 1-tap calling
 * via Android's default Phone / Dialer app.
 */
@Composable
fun ContactsWidgetCard(
    contacts: List<PhoneContact>,
    hasContactsPermission: Boolean,
    onRequestContactsPermission: () -> Unit,
    onCallDirectly: (String) -> Unit,
    onOpenDialpad: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    var showFullSheet by remember { mutableStateOf(false) }

    val filtered = remember(contacts, query) { filterContacts(contacts, query) }
    val typedDigits = remember(query) { query.filter { it.isDigit() || it == '+' } }

    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "DANH BẠ GỌI ĐIỆN",
                style = MaterialTheme.typography.labelSmall,
                color = Everest.TextTertiary,
                modifier = Modifier.padding(start = 6.dp),
            )
            if (hasContactsPermission && contacts.isNotEmpty()) {
                Text(
                    "${contacts.size} liên hệ",
                    style = MaterialTheme.typography.labelMedium,
                    color = Everest.Sky,
                )
            }
        }

        GlassCard(Modifier.fillMaxWidth(), padding = PaddingValues(16.dp)) {
            if (!hasContactsPermission) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    IconBadge(Icons.Rounded.Contacts, Everest.Success, size = 40.dp)
                    Column(Modifier.weight(1f)) {
                        Text("Hiển thị toàn bộ danh bạ", style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text(
                            "Gọi nhanh qua ứng dụng Gọi điện mặc định trên điện thoại",
                            style = MaterialTheme.typography.bodySmall,
                            color = Everest.TextSecondary,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(44.dp)
                            .bouncyClickable(onClick = onRequestContactsPermission)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.horizontalGradient(listOf(Everest.Success, Color(0xFF20A847)))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Cho phép đọc danh bạ", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                    Box(
                        Modifier
                            .height(44.dp)
                            .bouncyClickable(onClick = onOpenDialpad)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Everest.GlassStroke, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Dialpad, contentDescription = "Bàn phím số", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            } else {
                // Search bar + Dialpad + Expand full phonebook
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ContactSearchInput(
                        query = query,
                        onQueryChange = { query = it },
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        Modifier
                            .size(40.dp)
                            .bouncyClickable(onClick = onOpenDialpad)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Everest.Success.copy(alpha = 0.2f))
                            .border(1.dp, Everest.Success.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Dialpad, contentDescription = "Mở bàn phím", tint = Everest.Success, modifier = Modifier.size(18.dp))
                    }
                    Box(
                        Modifier
                            .size(40.dp)
                            .bouncyClickable(onClick = { showFullSheet = true })
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Everest.GlassStroke, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.OpenInFull, contentDescription = "Xem toàn bộ danh bạ", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }

                Spacer(Modifier.height(12.dp))

                // If user typed a raw phone number, offer 1-tap direct call right at top
                if (typedDigits.length >= 3) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .bouncyClickable(onClick = { onCallDirectly(typedDigits) })
                            .clip(RoundedCornerShape(14.dp))
                            .background(Everest.Success.copy(alpha = 0.2f))
                            .border(1.dp, Everest.Success.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = null, tint = Everest.Success, modifier = Modifier.size(18.dp))
                        Text(
                            "Gọi ngay số $typedDigits",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                if (filtered.isEmpty()) {
                    if (typedDigits.length < 3) {
                        Text(
                            if (contacts.isEmpty()) "Chưa có số liên hệ nào trong danh bạ"
                            else "Không tìm thấy liên hệ phù hợp",
                            style = MaterialTheme.typography.bodySmall,
                            color = Everest.TextSecondary,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                } else {
                    // Show scrollable phonebook right inside the widget box
                    LazyColumn(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(filtered, key = { it.id }) { contact ->
                            ContactRow(contact = contact, onCall = { onCallDirectly(contact.cleanNumber) })
                        }
                    }

                    if (filtered.size > 4) {
                        Spacer(Modifier.height(8.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                                .bouncyClickable(onClick = { showFullSheet = true })
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.06f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "Mở toàn bộ danh bạ (${filtered.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = Everest.Sky,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFullSheet) {
        FullContactsSheet(
            contacts = contacts,
            onCallDirectly = { num ->
                showFullSheet = false
                onCallDirectly(num)
            },
            onOpenDialpad = onOpenDialpad,
            onDismiss = { showFullSheet = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FullContactsSheet(
    contacts: List<PhoneContact>,
    onCallDirectly: (String) -> Unit,
    onOpenDialpad: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    val filtered = remember(contacts, query) { filterContacts(contacts, query) }
    val typedDigits = remember(query) { query.filter { it.isDigit() || it == '+' } }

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
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Toàn bộ danh bạ", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                    Text("${filtered.size} liên hệ • Chạm vào số để gọi ngay", style = MaterialTheme.typography.bodySmall, color = Everest.TextSecondary)
                }
                Box(
                    Modifier
                        .size(40.dp)
                        .bouncyClickable(onClick = onOpenDialpad)
                        .background(Everest.Success.copy(alpha = 0.22f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Dialpad, contentDescription = "Bàn phím", tint = Everest.Success, modifier = Modifier.size(20.dp))
                }
            }

            ContactSearchInput(query = query, onQueryChange = { query = it }, modifier = Modifier.fillMaxWidth())

            if (typedDigits.length >= 3) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .bouncyClickable(onClick = { onCallDirectly(typedDigits) })
                        .clip(RoundedCornerShape(14.dp))
                        .background(Everest.Success.copy(alpha = 0.22f))
                        .border(1.dp, Everest.Success.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = null, tint = Everest.Success, modifier = Modifier.size(18.dp))
                    Text("Gọi ngay số $typedDigits", style = MaterialTheme.typography.titleSmall, color = Color.White)
                }
            }

            LazyColumn(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 260.dp, max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered, key = { it.id }) { contact ->
                    ContactRow(contact = contact, onCall = { onCallDirectly(contact.cleanNumber) })
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun ContactSearchInput(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Everest.GlassStroke, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = Everest.TextSecondary, modifier = Modifier.size(18.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text("Tìm tên hoặc số điện thoại…", style = MaterialTheme.typography.bodySmall, color = Everest.TextTertiary)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                cursorBrush = SolidColor(Everest.Sky),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ContactRow(contact: PhoneContact, onCall: () -> Unit) {
    val initial = contact.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "#"
    Row(
        Modifier
            .fillMaxWidth()
            .bouncyClickable(onClick = onCall)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(38.dp)
                .background(
                    Brush.linearGradient(listOf(Everest.Sky, Everest.Blue)),
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(initial, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
        }
        Column(Modifier.weight(1f)) {
            Text(
                contact.name,
                style = MaterialTheme.typography.titleSmall,
                color = Everest.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                contact.phoneNumber,
                style = MaterialTheme.typography.bodySmall,
                color = Everest.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            Modifier
                .clip(CircleShape)
                .background(Everest.Success.copy(alpha = 0.18f))
                .padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Call, contentDescription = "Gọi", tint = Everest.Success, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("Gọi", style = MaterialTheme.typography.labelMedium, color = Everest.Success)
        }
    }
}

private fun filterContacts(contacts: List<PhoneContact>, rawQuery: String): List<PhoneContact> {
    val q = rawQuery.trim()
    if (q.isEmpty()) return contacts
    val normQ = AppCatalog.normalize(q)
    val digitsQ = q.filter { it.isDigit() }
    val vnAlt = when {
        digitsQ.startsWith("0") && digitsQ.length > 1 -> "84" + digitsQ.substring(1)
        digitsQ.startsWith("84") && digitsQ.length > 2 -> "0" + digitsQ.substring(2)
        else -> ""
    }
    return contacts.filter { c ->
        val cDigits = c.cleanNumber.filter { it.isDigit() }
        (normQ.isNotEmpty() && c.normalizedName.contains(normQ)) ||
            (digitsQ.isNotEmpty() && cDigits.contains(digitsQ)) ||
            (vnAlt.isNotEmpty() && cDigits.contains(vnAlt))
    }
}
