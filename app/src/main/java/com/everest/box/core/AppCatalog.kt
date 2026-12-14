package com.everest.box.core

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Build
import android.view.View
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap

data class InstalledApp(
    val packageName: String,
    val label: String,
    val normalizedLabel: String,
)

/**
 * Discovers installed native Android apps and resolves them by package name,
 * common Vietnamese/English aliases, or installed label. Never opens web URLs.
 */
object AppCatalog {

    private val DIACRITICS = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val iconCache = ConcurrentHashMap<String, Bitmap>()
    @Volatile private var cachedApps: List<InstalledApp>? = null
    @Volatile private var cachedAppsAtMs: Long = 0L

    /** Fast non-blocking memory cache lookup for UI composables. */
    fun getCachedIcon(packageName: String): Bitmap? = iconCache[packageName]

    /** Loads and caches the real launcher icon bitmap for an installed Android package. */
    fun loadIconBitmap(context: Context, packageName: String, sizePx: Int = 96): Bitmap? {
        iconCache[packageName]?.let { return it }
        return runCatching {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(canvas)
            iconCache[packageName] = bmp
            bmp
        }.getOrNull()
    }

    fun normalize(input: String): String {
        val decomposed = Normalizer.normalize(input.trim().lowercase(), Normalizer.Form.NFD)
        return DIACRITICS.replace(decomposed, "")
            .replace('đ', 'd')
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /** Returns every user-launchable app currently installed on this phone (15s memory cache). */
    fun installedApps(context: Context, forceRefresh: Boolean = false): List<InstalledApp> {
        val now = android.os.SystemClock.elapsedRealtime()
        val cached = cachedApps
        if (!forceRefresh && cached != null && now - cachedAppsAtMs < 15_000L) {
            return cached
        }
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        val seen = HashSet<String>()
        val result = ArrayList<InstalledApp>(activities.size)
        for (ri in activities) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg == context.packageName || !seen.add(pkg)) continue
            val label = ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
            result += InstalledApp(pkg, label, normalize(label))
        }
        return result.sortedBy { it.label.lowercase() }.also {
            cachedApps = it
            cachedAppsAtMs = now
        }
    }

    /**
     * Resolves the best installed native package for [knownPackages] and [aliases].
     * Returns null if no matching app is installed.
     */
    fun resolveInstalledPackage(
        context: Context,
        knownPackages: List<String>,
        aliases: List<String> = emptyList(),
        excludedPackageKeywords: List<String> = emptyList(),
    ): InstalledApp? {
        val pm = context.packageManager
        for (pkg in knownPackages) {
            if (pm.getLaunchIntentForPackage(pkg) != null) {
                val label = runCatching {
                    val info = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(info).toString()
                }.getOrDefault(pkg)
                return InstalledApp(pkg, label, normalize(label))
            }
        }
        if (aliases.isEmpty()) return null
        val normalizedAliases = aliases.map(::normalize).filter { it.isNotEmpty() }
        val apps = installedApps(context)
        return findBestMatch(apps, normalizedAliases, excludedPackageKeywords)
    }

    /** Resolves an arbitrary spoken app name against all installed native apps. */
    fun findBySpokenName(context: Context, spokenName: String): InstalledApp? {
        val target = normalize(spokenName)
        if (target.isEmpty()) return null
        val apps = installedApps(context)
        return findBestMatch(apps, listOf(target))
    }

    internal fun findBestMatch(
        apps: List<InstalledApp>,
        normalizedQueries: List<String>,
        excludedPackageKeywords: List<String> = emptyList(),
    ): InstalledApp? {
        val filtered = if (excludedPackageKeywords.isEmpty()) apps else apps.filter { app ->
            excludedPackageKeywords.none { kw ->
                app.packageName.contains(kw, ignoreCase = true) ||
                    app.normalizedLabel.contains(kw, ignoreCase = true)
            }
        }

        // 1. Exact label match
        for (q in normalizedQueries) {
            filtered.firstOrNull { it.normalizedLabel == q }?.let { return it }
        }
        // 2. Compact (no-space) exact match ("fpt play" == "fptplay", "tik tok" == "tiktok")
        for (q in normalizedQueries) {
            val compactQ = q.replace(" ", "")
            filtered.firstOrNull { it.normalizedLabel.replace(" ", "") == compactQ }?.let { return it }
        }
        // 3. Label starts with query or contains query
        for (q in normalizedQueries) {
            if (q.length < 2) continue
            filtered.firstOrNull { it.normalizedLabel.startsWith(q) }?.let { return it }
            filtered.firstOrNull { it.normalizedLabel.contains(q) }?.let { return it }
        }
        // 4. Compact contains match
        for (q in normalizedQueries) {
            val compactQ = q.replace(" ", "")
            if (compactQ.length < 3) continue
            filtered.firstOrNull { it.normalizedLabel.replace(" ", "").contains(compactQ) }?.let { return it }
        }
        return null
    }

    /**
     * Launches an installed native app directly (never a web browser), optionally zooming straight
     * out of the tapped icon bounds on screen (Xiaomi MIUI / iOS SpringBoard zoom-from-icon feel!).
     */
    fun launchPackage(
        context: Context,
        packageName: String,
        sourceView: View? = null,
        sourceRect: Rect? = null,
    ): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val options = buildIconRevealOptions(sourceView, sourceRect)
        return runCatching {
            if (options != null) context.startActivity(intent, options)
            else context.startActivity(intent)
        }.isSuccess
    }

    fun buildIconRevealOptions(sourceView: View?, sourceRect: Rect?): android.os.Bundle? {
        if (sourceView == null || sourceRect == null || sourceRect.isEmpty) return null
        val w = sourceRect.width().coerceAtLeast(1)
        val h = sourceRect.height().coerceAtLeast(1)
        return runCatching {
            ActivityOptions.makeClipRevealAnimation(sourceView, sourceRect.left, sourceRect.top, w, h).toBundle()
        }.getOrElse {
            runCatching {
                ActivityOptions.makeScaleUpAnimation(sourceView, sourceRect.left, sourceRect.top, w, h).toBundle()
            }.getOrNull()
        }
    }
}
