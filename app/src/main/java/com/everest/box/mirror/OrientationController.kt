package com.everest.box.mirror

import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager

/**
 * Forces the whole phone UI (YouTube, TikTok, ...) into landscape so it fills wide car screens.
 * Uses an invisible 1x1 overlay window that requests a landscape orientation.
 */
class OrientationController(private val context: Context) {
    private val wm = context.getSystemService(WindowManager::class.java)
    private var view: View? = null

    fun setLandscape(enabled: Boolean) {
        if (enabled) attach() else detach()
    }

    private fun attach() {
        if (view != null || !Settings.canDrawOverlays(context)) return
        val v = View(context)
        val lp = WindowManager.LayoutParams(
            1, 1,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            screenOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        runCatching { wm.addView(v, lp); view = v }
    }

    private fun detach() {
        view?.let { runCatching { wm.removeView(it) } }
        view = null
    }
}
