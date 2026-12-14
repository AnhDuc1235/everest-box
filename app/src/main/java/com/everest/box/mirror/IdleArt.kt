package com.everest.box.mirror

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlin.math.max
import kotlin.math.min

/** Renders the "waiting" card shown on the car display (drawn once, uploaded as a texture). */
object IdleArt {

    enum class Kind(val title: String, val subtitle: String) {
        WAITING_PHONE(
            "Sẵn sàng kết nối xe",
            "Chạm màn hình xe hoặc nút ▶ rồi bấm Bắt đầu trên điện thoại để chiếu Everest Box & mở mọi ứng dụng lên xe",
        ),
        WAITING_FRAMES(
            "Đang nhận hình ảnh…",
            "Nếu màn hình điện thoại đang tắt, hãy mở khóa điện thoại",
        ),
    }

    fun render(width: Int, height: Int, kind: Kind): Bitmap {
        val w = width.coerceAtLeast(2)
        val h = height.coerceAtLeast(2)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val unit = min(w, h) / 100f

        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                intArrayOf(0xFF0A2A5E.toInt(), 0xFF061A3A.toInt(), 0xFF020B1C.toInt()),
                null, Shader.TileMode.CLAMP,
            )
        })
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply {
            shader = RadialGradient(
                w * 0.15f, 0f, max(w, h) * 0.7f,
                0x553D8BFF, 0x003D8BFF, Shader.TileMode.CLAMP,
            )
        })

        // Brand
        val brand = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xB3FFFFFF.toInt()
            textSize = unit * 4f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            letterSpacing = 0.25f
        }
        c.drawText("EVEREST BOX", unit * 6f, unit * 9f, brand)

        // Glass card
        val cardW = min(w * 0.82f, unit * 150f)
        val cardH = min(h * 0.72f, unit * 78f)
        val card = RectF((w - cardW) / 2f, (h - cardH) / 2f, (w + cardW) / 2f, (h + cardH) / 2f)
        val radius = unit * 7f
        c.drawRoundRect(card, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x1AFFFFFF })
        c.drawRoundRect(card, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = unit * 0.4f; color = 0x26FFFFFF
        })

        // Icon bubble
        val iconR = unit * 10f
        val cx = card.centerX()
        val cy = card.top + cardH * 0.30f
        c.drawCircle(cx, cy, iconR, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx - iconR, cy - iconR, cx + iconR, cy + iconR,
                0xFF3D8BFF.toInt(), 0xFF0F5BD8.toInt(), Shader.TileMode.CLAMP,
            )
        })
        drawCastGlyph(c, cx, cy, iconR * 0.95f)

        // Texts
        val title = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = unit * 7f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        c.drawText(kind.title, cx, cy + iconR + unit * 11f, title)

        val sub = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xBFFFFFFF.toInt()
            textSize = unit * 4.2f
        }
        val textWidth = (cardW * 0.82f).toInt()
        val layout = StaticLayout.Builder.obtain(kind.subtitle, 0, kind.subtitle.length, sub, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.15f)
            .build()
        c.save()
        c.translate(cx - textWidth / 2f, cy + iconR + unit * 16f)
        layout.draw(c)
        c.restore()
        return bmp
    }

    /** Simple "screen + waves" glyph. */
    private fun drawCastGlyph(c: Canvas, cx: Float, cy: Float, r: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt(); style = Paint.Style.STROKE
            strokeWidth = r * 0.11f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        val screen = RectF(cx - r * 0.55f, cy - r * 0.38f, cx + r * 0.55f, cy + r * 0.38f)
        val path = Path().apply {
            moveTo(screen.left, screen.top + r * 0.22f)
            lineTo(screen.left, screen.top)
            lineTo(screen.right, screen.top)
            lineTo(screen.right, screen.bottom)
            lineTo(screen.left + r * 0.35f, screen.bottom)
        }
        c.drawPath(path, p)
        val ox = screen.left
        val oy = screen.bottom
        for (i in 1..2) {
            val rr = r * 0.17f * i
            c.drawArc(RectF(ox - rr, oy - rr, ox + rr, oy + rr), 270f, 90f, false, p)
        }
        c.drawCircle(ox, oy, r * 0.05f, p.apply { style = Paint.Style.FILL })
    }
}
