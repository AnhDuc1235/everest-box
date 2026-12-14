package com.everest.box.car

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.core.graphics.drawable.IconCompat
import com.everest.box.R
import com.everest.box.core.AppCatalog
import com.everest.box.core.MirrorHub
import com.everest.box.core.MirrorStatus
import com.everest.box.core.Prefs
import com.everest.box.core.QuickApps
import com.everest.box.overlay.SplitBubbleService
import com.everest.box.ui.MainActivity
import kotlin.math.ceil

/**
 * Native Android Auto App Drawer inside Everest Box.
 *
 * Lets the driver open ANY installed phone app (YouTube, Maps, Spotify, SoundCloud, TikTok,
 * FPT Play, Zalo, Chrome, pinned apps...) directly from the car head unit, then immediately
 * returns to [MirrorScreen] so the launched app renders live on the car screen with touch control.
 */
class CarAppsScreen(carContext: CarContext) : Screen(carContext) {

    private data class CarAppEntry(
        val label: String,
        val subtitle: String,
        val packageName: String?,
        val isMirrorTrigger: Boolean = false,
    )

    private var pageIndex = 0
    private val iconCache = HashMap<String, CarIcon>()

    override fun onGetTemplate(): Template {
        val entries = buildInstalledEntries()
        val maxRows = resolveRowLimit()
        val totalPages = ceil(entries.size / maxRows.toDouble()).toInt().coerceAtLeast(1)
        if (pageIndex >= totalPages) pageIndex = 0

        val from = pageIndex * maxRows
        val pageSlice = entries.subList(from, (from + maxRows).coerceAtMost(entries.size))

        val listBuilder = ItemList.Builder()
            .setNoItemsMessage("Không tìm thấy ứng dụng nào trên điện thoại")

        for (entry in pageSlice) {
            val row = Row.Builder()
                .setTitle(entry.label)
                .addText(entry.subtitle)
                .apply {
                    val icon = if (entry.packageName != null) loadAppCarIcon(entry.packageName) else null
                    if (icon != null) {
                        setImage(icon, Row.IMAGE_TYPE_SMALL)
                    } else {
                        setImage(
                            CarIcon.Builder(IconCompat.createWithResource(carContext, R.drawable.ic_car_play)).build(),
                            Row.IMAGE_TYPE_SMALL,
                        )
                    }
                }
                .setOnClickListener { onSelectEntry(entry) }
                .build()
            listBuilder.addItem(row)
        }

        val builder = ListTemplate.Builder()
            .setHeaderAction(Action.BACK)
            .setTitle(
                if (totalPages > 1) "Ứng dụng Everest Box (${pageIndex + 1}/$totalPages)"
                else "Ứng dụng Everest Box",
            )
            .setSingleList(listBuilder.build())

        if (totalPages > 1) {
            val strip = ActionStrip.Builder()
                .addAction(
                    Action.Builder()
                        .setTitle("Trước")
                        .setOnClickListener {
                            pageIndex = if (pageIndex > 0) pageIndex - 1 else totalPages - 1
                            invalidate()
                        }
                        .build(),
                )
                .addAction(
                    Action.Builder()
                        .setTitle("Tiếp")
                        .setOnClickListener {
                            pageIndex = (pageIndex + 1) % totalPages
                            invalidate()
                        }
                        .build(),
                )
                .build()
            builder.setActionStrip(strip)
        }

        return builder.build()
    }

    private fun resolveRowLimit(): Int {
        if (carContext.carAppApiLevel >= 2) {
            val hostLimit = runCatching {
                carContext.getCarService(ConstraintManager::class.java)
                    .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)
            }.getOrDefault(6)
            if (hostLimit in 4..12) return hostLimit
        }
        return 6
    }

    private fun buildInstalledEntries(): List<CarAppEntry> {
        val result = ArrayList<CarAppEntry>(24)
        val seenPackages = HashSet<String>()
        val isLive = MirrorHub.status.value is MirrorStatus.Live

        result += CarAppEntry(
            label = if (isLive) "Về màn hình Everest Box" else "Bắt đầu chiếu màn hình lên xe",
            subtitle = if (isLive) "Đang chiếu trực tiếp • Chạm để về Dashboard" else "Mở Everest Box để chiếu toàn bộ ứng dụng lên xe",
            packageName = carContext.packageName,
            isMirrorTrigger = true,
        )
        seenPackages += carContext.packageName

        // 1. Installed QuickApps (YouTube, Google Maps, Spotify, TikTok, FPT Play, Zalo...)
        for (qa in QuickApps.all) {
            val resolved = QuickApps.resolve(carContext, qa) ?: continue
            if (seenPackages.add(resolved.packageName)) {
                result += CarAppEntry(
                    label = qa.label,
                    subtitle = "Mở trực tiếp từ Everest Box",
                    packageName = resolved.packageName,
                )
            }
        }

        // 2. User-pinned apps in Everest Box
        val installedByPkg = AppCatalog.installedApps(carContext).associateBy { it.packageName }
        for (pkg in Prefs.pinnedPackages.value) {
            val info = installedByPkg[pkg] ?: continue
            if (seenPackages.add(info.packageName)) {
                result += CarAppEntry(
                    label = info.label,
                    subtitle = "Ứng dụng đã ghim",
                    packageName = info.packageName,
                )
            }
        }

        // 3. Remaining installed apps (sorted alphabetically, capped to keep list snappy)
        for (app in installedByPkg.values) {
            if (result.size >= 36) break
            if (seenPackages.add(app.packageName)) {
                result += CarAppEntry(
                    label = app.label,
                    subtitle = "Ứng dụng trên điện thoại",
                    packageName = app.packageName,
                )
            }
        }
        return result
    }

    private fun onSelectEntry(entry: CarAppEntry) {
        val isLive = MirrorHub.status.value is MirrorStatus.Live
        if (entry.isMirrorTrigger) {
            val intent = Intent(carContext, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                .apply { if (!isLive) putExtra(MainActivity.EXTRA_AUTOSTART, true) }
            runCatching { carContext.applicationContext.startActivity(intent) }
            CarToast.makeText(
                carContext,
                if (isLive) "Đã về Dashboard Everest Box" else "Bấm \"Bắt đầu\" trên điện thoại để chiếu lên màn hình xe",
                CarToast.LENGTH_LONG,
            ).show()
            screenManager.pop()
            return
        }

        val pkg = entry.packageName ?: return
        val launched = AppCatalog.launchPackage(carContext.applicationContext, pkg)
        if (launched) {
            SplitBubbleService.show(carContext.applicationContext)
            CarToast.makeText(
                carContext,
                if (isLive) "Đang mở ${entry.label}" else "Đã mở ${entry.label} • Chạm ▶ để chiếu màn hình lên xe",
                CarToast.LENGTH_SHORT,
            ).show()
            screenManager.pop()
        } else {
            CarToast.makeText(carContext, "Không thể mở ${entry.label}", CarToast.LENGTH_SHORT).show()
        }
    }

    private fun loadAppCarIcon(packageName: String): CarIcon? {
        iconCache[packageName]?.let { return it }
        return runCatching {
            val drawable = carContext.packageManager.getApplicationIcon(packageName)
            val size = 72
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(canvas)
            CarIcon.Builder(IconCompat.createWithBitmap(bmp)).build().also {
                iconCache[packageName] = it
            }
        }.getOrNull()
    }
}
