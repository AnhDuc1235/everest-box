package com.everest.box.input

import android.graphics.PointF
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.everest.box.core.Prefs
import com.everest.box.mirror.MirrorEngine
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Maps Android Auto surface events (car pixels) to phone gestures (phone pixels).
 *
 * - click  → tap at the mapped point
 * - scroll → accumulated while the finger moves, then replayed as one smooth swipe
 * - fling  → fast swipe so lists/feeds (TikTok, YouTube) keep their momentum
 */
class GestureBridge(private val onTouchUnavailable: () -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    private var anchor: PointF? = null
    private var accX = 0f
    private var accY = 0f
    private var lastWarning = 0L

    private val flushScroll = Runnable { dispatchSwipe(accX, accY, fast = false) }

    fun click(x: Float, y: Float) {
        val layout = MirrorEngine.layout ?: return
        val p = layout.toPhone(x, y) ?: return
        val svc = service() ?: return
        anchor = p
        svc.tap(p.x, p.y)
    }

    /** [distanceX]/[distanceY] follow GestureDetector: positive when the finger moves left/up. */
    fun scroll(distanceX: Float, distanceY: Float) {
        val dir = if (Prefs.invertScroll.value) 1f else -1f
        accX += dir * distanceX
        accY += dir * distanceY
        main.removeCallbacks(flushScroll)
        main.postDelayed(flushScroll, SCROLL_IDLE_MS)
    }

    /** Velocities are in the finger's direction, pixels/second. */
    fun fling(velocityX: Float, velocityY: Float) {
        main.removeCallbacks(flushScroll)
        val dir = if (Prefs.invertScroll.value) -1f else 1f
        dispatchSwipe(accX + dir * velocityX * 0.08f, accY + dir * velocityY * 0.08f, fast = true)
    }

    fun global(action: Int) {
        service()?.global(action)
    }

    private fun dispatchSwipe(dxCar: Float, dyCar: Float, fast: Boolean) {
        accX = 0f; accY = 0f
        val layout = MirrorEngine.layout ?: return
        val dx = dxCar * layout.phoneScale
        val dy = dyCar * layout.phoneScale
        if (abs(dx) + abs(dy) < MIN_SWIPE_PX) return
        val svc = service() ?: return

        val w = layout.phoneWidth.toFloat()
        val h = layout.phoneHeight.toFloat()
        val center = anchor ?: PointF(w / 2f, h / 2f)
        // Centre the stroke on the anchor and keep it away from the system edges.
        val minX = w * EDGE; val maxX = w * (1 - EDGE)
        val minY = h * EDGE; val maxY = h * (1 - EDGE)
        val cdx = dx.coerceIn(-(maxX - minX), maxX - minX)
        val cdy = dy.coerceIn(-(maxY - minY), maxY - minY)
        val sx = (center.x - cdx / 2f).coerceIn(minX, maxX)
        val sy = (center.y - cdy / 2f).coerceIn(minY, maxY)
        val ex = (sx + cdx).coerceIn(minX, maxX)
        val ey = (sy + cdy).coerceIn(minY, maxY)

        val distance = hypot(ex - sx, ey - sy)
        val duration = if (fast) 90L else (distance / 2.2f).toLong().coerceIn(180L, 450L)
        svc.swipe(sx, sy, ex, ey, duration)
    }

    private fun service(): TouchInjectorService? {
        val svc = TouchInjectorService.get()
        if (svc == null) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastWarning > 4000) { lastWarning = now; onTouchUnavailable() }
        }
        return svc
    }

    private companion object {
        const val SCROLL_IDLE_MS = 110L
        const val MIN_SWIPE_PX = 6f
        const val EDGE = 0.06f
    }
}
