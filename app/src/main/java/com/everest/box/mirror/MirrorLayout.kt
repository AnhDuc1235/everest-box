package com.everest.box.mirror

import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import kotlin.math.min

/**
 * Where the phone image sits on the car surface, plus the phone's real size,
 * so car touch coordinates can be translated into phone screen coordinates.
 */
data class MirrorLayout(
    val content: RectF,
    val phoneWidth: Int,
    val phoneHeight: Int,
) {
    /** Phone pixels per car pixel. */
    val phoneScale: Float get() = phoneWidth / content.width()

    fun toPhone(x: Float, y: Float): PointF? {
        if (!content.contains(x, y)) return null
        val u = (x - content.left) / content.width()
        val v = (y - content.top) / content.height()
        return PointF(
            (u * phoneWidth).coerceIn(0f, phoneWidth - 1f),
            (v * phoneHeight).coerceIn(0f, phoneHeight - 1f),
        )
    }

    companion object {
        /** Aspect-fit [srcW]x[srcH] inside the visible area of the car surface, with a margin. */
        fun fit(
            surfaceW: Int, surfaceH: Int, visible: Rect?, srcW: Int, srcH: Int,
            margin: Float, phoneW: Int, phoneH: Int,
        ): MirrorLayout {
            val area = visible?.takeIf { !it.isEmpty && it.width() > 0 && it.height() > 0 }
                ?: Rect(0, 0, surfaceW, surfaceH)
            val availW = (area.width() - 2 * margin).coerceAtLeast(1f)
            val availH = (area.height() - 2 * margin).coerceAtLeast(1f)
            val scale = min(availW / srcW, availH / srcH)
            val w = srcW * scale
            val h = srcH * scale
            val left = area.left + (area.width() - w) / 2f
            val top = area.top + (area.height() - h) / 2f
            return MirrorLayout(RectF(left, top, left + w, top + h), phoneW, phoneH)
        }
    }
}
