package com.everest.box.core

import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.telecom.TelecomManager
import android.view.View
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

data class QuickApp(
    val id: String,
    val label: String,
    val packages: List<String>,
    val aliases: List<String>,
    val excludedKeywords: List<String> = emptyList(),
    val icon: ImageVector,
    val tint: Color,
    val isDialer: Boolean = false,
)

/**
 * Popular in-car native apps. Always launches the native Android app installed on the phone
 * (never falls back to opening a web URL in a browser).
 */
object QuickApps {
    val all: List<QuickApp> = listOf(
        QuickApp(
            id = "youtube",
            label = "YouTube",
            packages = listOf(
                "com.google.android.youtube",
                "app.revanced.android.youtube",
                "com.vanced.android.youtube",
            ),
            aliases = listOf("youtube", "you tube", "du tup", "du tuc", "yu tup", "iu tup"),
            excludedKeywords = listOf("music", "studio", "kids"),
            icon = Icons.Rounded.PlayArrow,
            tint = Color(0xFFFF3B30),
        ),
        QuickApp(
            id = "fptplay",
            label = "FPT Play",
            packages = listOf(
                "com.fptplay.activity",
                "vn.fptplay.app",
                "com.fpt.fptplay",
                "com.fptplay.ott",
            ),
            aliases = listOf("fpt play", "fptplay", "fpt", "ep pi ti", "ep pi ti play"),
            icon = Icons.Rounded.LiveTv,
            tint = Color(0xFFFF7A00),
        ),
        QuickApp(
            id = "tiktok",
            label = "TikTok",
            packages = listOf(
                "com.ss.android.ugc.trill",
                "com.zhiliaoapp.musically",
                "com.ss.android.ugc.aweme",
                "com.zhiliaoapp.musically.go",
            ),
            aliases = listOf("tiktok", "tik tok", "tich toc", "tic toc"),
            icon = Icons.Rounded.MusicNote,
            tint = Color(0xFF14B8A6),
        ),
        QuickApp(
            id = "call",
            label = "Gọi điện",
            packages = emptyList(),
            aliases = listOf("goi dien", "dien thoai", "call", "phone", "cuoc goi"),
            icon = Icons.Rounded.Call,
            tint = Color(0xFF34C759),
            isDialer = true,
        ),
        QuickApp(
            id = "maps",
            label = "Bản đồ",
            packages = listOf("com.google.android.apps.maps"),
            aliases = listOf("google maps", "google map", "maps", "map", "ban do"),
            icon = Icons.Rounded.Map,
            tint = Color(0xFF3D8BFF),
        ),
        QuickApp(
            id = "zalo",
            label = "Zalo",
            packages = listOf("com.zing.zalo"),
            aliases = listOf("zalo", "za lo", "da lo"),
            icon = Icons.AutoMirrored.Rounded.Chat,
            tint = Color(0xFF0068FF),
        ),
    )

    fun resolve(context: Context, app: QuickApp): InstalledApp? =
        if (app.isDialer) null
        else AppCatalog.resolveInstalledPackage(context, app.packages, app.aliases, app.excludedKeywords)

    /** Resolves the real installed package name (including the default Phone dialer) so we show real app icons. */
    fun resolvePackageName(context: Context, app: QuickApp): String? {
        if (app.isDialer) {
            val telecom = runCatching {
                context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
            }.getOrNull()
            if (!telecom.isNullOrBlank()) return telecom
            val resolved = context.packageManager.resolveActivity(Intent(Intent.ACTION_DIAL), 0)
            return resolved?.activityInfo?.packageName
        }
        return resolve(context, app)?.packageName
    }

    /** Opens the native app installed on the phone (zooming smoothly from [sourceRect] if provided). */
    fun launch(
        context: Context,
        app: QuickApp,
        phoneNumber: String? = null,
        sourceView: View? = null,
        sourceRect: Rect? = null,
    ): Boolean {
        if (app.isDialer) {
            val uri = phoneNumber?.filter { it.isDigit() || it == '+' }?.takeIf { it.isNotEmpty() }
                ?.let { Uri.parse("tel:$it") }
            val intent = if (uri != null) Intent(Intent.ACTION_DIAL, uri) else Intent(Intent.ACTION_DIAL)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val opts = AppCatalog.buildIconRevealOptions(sourceView, sourceRect)
            return runCatching {
                if (opts != null) context.startActivity(intent, opts)
                else context.startActivity(intent)
            }.isSuccess
        }
        val installed = resolve(context, app) ?: return false
        return AppCatalog.launchPackage(context, installed.packageName, sourceView, sourceRect)
    }
}
