package com.everest.box.core

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import com.everest.box.input.TouchInjectorService
import com.everest.box.overlay.SplitBubbleService

/**
 * Launches 2, 3, or 4 native Android apps arranged across a 10–12 inch car display.
 *
 * - 2-screen: 50% / 50% side-by-side split-screen.
 * - 3-screen (iOS CarPlay / Stage Manager style): 56% main left + two 44%×50% stacked right slots.
 * - 4-screen (2×2 grid): four equal quadrants with explicit freeform/multi-window launch bounds.
 */
object MultiSplitLauncher {
    private val main = Handler(Looper.getMainLooper())

    fun computeSlotBounds(context: Context, count: Int): List<Rect> {
        val dm = context.resources.displayMetrics
        val w = dm.widthPixels.coerceAtLeast(800)
        val h = dm.heightPixels.coerceAtLeast(480)
        val pad = (8 * dm.density).toInt()
        val landscape = w >= h

        return when (count.coerceIn(2, 4)) {
            2 -> if (landscape) {
                listOf(
                    Rect(0, 0, w / 2, h),
                    Rect(w / 2, 0, w, h),
                )
            } else {
                listOf(
                    Rect(0, 0, w, h / 2),
                    Rect(0, h / 2, w, h),
                )
            }

            3 -> if (landscape) {
                val splitX = (w * 0.56f).toInt()
                listOf(
                    Rect(0, 0, splitX, h),
                    Rect(splitX + pad, pad, w - pad, h / 2 - pad / 2),
                    Rect(splitX + pad, h / 2 + pad / 2, w - pad, h - pad),
                )
            } else {
                val splitY = (h * 0.52f).toInt()
                listOf(
                    Rect(0, 0, w, splitY),
                    Rect(pad, splitY + pad, w / 2 - pad / 2, h - pad),
                    Rect(w / 2 + pad / 2, splitY + pad, w - pad, h - pad),
                )
            }

            else -> listOf(
                Rect(pad, pad, w / 2 - pad / 2, h / 2 - pad / 2),
                Rect(w / 2 + pad / 2, pad, w - pad, h / 2 - pad / 2),
                Rect(pad, h / 2 + pad / 2, w / 2 - pad / 2, h - pad),
                Rect(w / 2 + pad / 2, h / 2 + pad / 2, w - pad, h - pad),
            )
        }
    }

    /**
     * Launches the selected [slotPackages] into a [count]-screen arrangement (2, 3, or 4).
     * Returns a Vietnamese status message for user feedback.
     */
    fun launchLayout(context: Context, count: Int, slotPackages: List<String>): String {
        val targetCount = count.coerceIn(2, 4)
        val packages = slotPackages.take(targetCount).filter { it.isNotBlank() }
        if (packages.size < 2) {
            return "Hãy chọn ít nhất 2 ứng dụng để chia màn hình"
        }

        val appCtx = context.applicationContext
        val pm = appCtx.packageManager
        val resolvedIntents = packages.mapNotNull { pkg ->
            val intent = pm.getLaunchIntentForPackage(pkg) ?: return@mapNotNull null
            pkg to intent
        }
        if (resolvedIntents.size < 2) {
            return "Không tìm thấy đủ ứng dụng đã chọn trên máy"
        }

        CallManager.clearDialerSuppression()
        val bounds = computeSlotBounds(appCtx, targetCount)
        val injector = TouchInjectorService.get()

        // 1. Launch primary Slot 1
        val (pkg0, intent0) = resolvedIntents[0]
        launchInBounds(
            context = appCtx,
            intent = intent0,
            bounds = bounds[0],
            adjacent = false,
            multipleTask = pkg0 != appCtx.packageName,
        )

        // 2. Enter native split-screen if Accessibility is active so Android creates multi-window container
        val secondDelay = if (injector != null) {
            main.postDelayed({ injector.toggleSplitScreen() }, 420L)
            1050L
        } else {
            420L
        }

        // 3. Launch Slot 2 into the adjacent split pane
        val (_, intent1) = resolvedIntents[1]
        main.postDelayed({
            launchInBounds(
                context = appCtx,
                intent = intent1,
                bounds = bounds[1],
                adjacent = true,
                multipleTask = true,
            )
        }, secondDelay)

        // 4. For 3-screen & 4-screen layouts, launch Slots 3 & 4 into their dedicated quadrant bounds
        for (idx in 2 until resolvedIntents.size) {
            val (_, intentN) = resolvedIntents[idx]
            val rectN = bounds.getOrNull(idx) ?: bounds.last()
            val delay = secondDelay + 680L * (idx - 1)
            main.postDelayed({
                launchInBounds(
                    context = appCtx,
                    intent = intentN,
                    bounds = rectN,
                    adjacent = true,
                    multipleTask = true,
                )
            }, delay)
        }

        // Keep floating Everest bubble visible so user can return or rearrange anytime
        main.postDelayed({ SplitBubbleService.show(appCtx) }, secondDelay + 250L)

        return when (resolvedIntents.size) {
            2 -> "Đang mở chia đôi 2 màn hình…"
            3 -> "Đang sắp xếp chia 3 màn hình (1 chính + 2 phụ)…"
            else -> "Đang sắp xếp chia 4 màn hình lưới 2×2…"
        }
    }

    private fun launchInBounds(
        context: Context,
        intent: Intent,
        bounds: Rect,
        adjacent: Boolean,
        multipleTask: Boolean,
    ) {
        val launchIntent = Intent(intent).apply {
            var flags = Intent.FLAG_ACTIVITY_NEW_TASK
            if (adjacent) flags = flags or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT
            if (multipleTask) flags = flags or Intent.FLAG_ACTIVITY_MULTIPLE_TASK
            addFlags(flags)
        }
        val options = runCatching {
            ActivityOptions.makeBasic().setLaunchBounds(bounds).toBundle()
        }.getOrNull()

        val ok = runCatching {
            if (options != null) context.startActivity(launchIntent, options)
            else context.startActivity(launchIntent)
        }.isSuccess

        if (!ok) {
            runCatching { context.startActivity(launchIntent) }
        }
    }
}
