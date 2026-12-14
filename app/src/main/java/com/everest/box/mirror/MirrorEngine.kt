package com.everest.box.mirror

import android.content.Context
import android.graphics.Rect
import android.graphics.SurfaceTexture
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.projection.MediaProjection
import android.opengl.EGL14
import android.opengl.EGLSurface
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.Process
import android.util.DisplayMetrics
import android.util.Log
import android.view.Display
import android.view.Surface
import com.everest.box.core.MirrorHub
import com.everest.box.core.Prefs
import com.everest.box.mirror.gl.EglCore
import com.everest.box.mirror.gl.GlRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Zero-copy GPU pipeline:
 *
 *   MediaProjection ─► VirtualDisplay ─► SurfaceTexture (OES texture)
 *                                              │  (GL thread)
 *                                              ▼
 *                         GlRenderer ─► EGL window surface = Android Auto car surface
 *
 * The capture side (projection) and the output side (car surface) have independent
 * lifecycles: the VirtualDisplay survives car-surface recreation, which matters because
 * Android 14+ only allows one VirtualDisplay per MediaProjection token.
 *
 * All mutable state below is confined to the GL thread.
 */
object MirrorEngine {
    private const val TAG = "MirrorEngine"

    private lateinit var app: Context
    private lateinit var handler: Handler
    private val displayManager by lazy { app.getSystemService(DisplayManager::class.java) }

    private var egl: EglCore? = null
    private var renderer: GlRenderer? = null

    // Output (car)
    private var windowSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var outW = 0
    private var outH = 0
    private var outDpi = 160
    private var outputIsCar = false
    private var visibleArea: Rect? = null
    private var idleKey: Pair<IdleArt.Kind, Long>? = null

    // Input (phone capture)
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var surfaceTexture: SurfaceTexture? = null
    private var inputSurface: Surface? = null
    private var oesTexture = 0
    private var srcW = 0
    private var srcH = 0
    private var phoneW = 0
    private var phoneH = 0
    private var hasFrame = false
    private var framesWaiting = 0
    private var drawScheduled = false
    private val texMatrix = FloatArray(16)

    private val layoutRef = AtomicReference<MirrorLayout?>(null)

    /** Current placement of the phone image on the car screen (thread-safe). */
    val layout: MirrorLayout? get() = layoutRef.get()

    fun init(context: Context) {
        app = context.applicationContext
        val thread = HandlerThread("everest-gl", Process.THREAD_PRIORITY_DISPLAY).apply { start() }
        handler = Handler(thread.looper)
        CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            combine(Prefs.quality.flow, Prefs.roundedCorners.flow) { _, _ -> }.collect {
                handler.post { updateSourceSize(); render() }
            }
        }
    }

    // ---------------------------------------------------------------- capture side

    fun attachProjection(mp: MediaProjection) = handler.post {
        releaseCapture()
        val gl = ensureGl() ?: return@post
        projection = mp
        readPhoneSize()
        val (w, h, dpi) = sourceSpec()
        oesTexture = gl.createOesTexture()
        val st = SurfaceTexture(oesTexture).apply {
            setDefaultBufferSize(w, h)
            setOnFrameAvailableListener(frameListener, handler)
        }
        surfaceTexture = st
        inputSurface = Surface(st)
        srcW = w; srcH = h
        virtualDisplay = try {
            mp.createVirtualDisplay(
                "EverestBox", w, h, dpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                if (windowSurface != EGL14.EGL_NO_SURFACE) inputSurface else null, null, handler,
            )
        } catch (e: Exception) {
            Log.e(TAG, "createVirtualDisplay failed", e)
            null
        }
        displayManager.registerDisplayListener(displayListener, handler)
        render()
    }

    fun detachProjection() = handler.post { releaseCapture(); render() }

    private fun releaseCapture() {
        if (projection == null && virtualDisplay == null) return
        runCatching { displayManager.unregisterDisplayListener(displayListener) }
        virtualDisplay?.release(); virtualDisplay = null
        inputSurface?.release(); inputSurface = null
        surfaceTexture?.release(); surfaceTexture = null
        renderer?.deleteTexture(oesTexture); oesTexture = 0
        projection = null
        hasFrame = false
        framesWaiting = 0
    }

    private val frameListener = SurfaceTexture.OnFrameAvailableListener {
        framesWaiting++
        if (!drawScheduled) {
            drawScheduled = true
            handler.post(drawFrame)
        }
    }

    /** Latch every queued frame (keeping only the newest) and draw once: lowest latency. */
    private val drawFrame = Runnable {
        drawScheduled = false
        val st = surfaceTexture ?: return@Runnable
        val n = framesWaiting
        framesWaiting = 0
        egl?.let { if (windowSurface != EGL14.EGL_NO_SURFACE) it.makeCurrent(windowSurface) else it.makeIdleCurrent() }
        repeat(n) { runCatching { st.updateTexImage() } }
        if (n > 0) hasFrame = true
        render()
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayChanged(displayId: Int) {
            if (displayId != Display.DEFAULT_DISPLAY) return
            readPhoneSize()
            updateSourceSize()
            render()
        }
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
    }

    @Suppress("DEPRECATION")
    private fun readPhoneSize() {
        val m = DisplayMetrics()
        displayManager.getDisplay(Display.DEFAULT_DISPLAY)?.getRealMetrics(m)
        phoneW = m.widthPixels.coerceAtLeast(1)
        phoneH = m.heightPixels.coerceAtLeast(1)
    }

    /** Virtual display size: phone aspect ratio, no bigger than the quality cap or the car area. */
    private fun sourceSpec(): Triple<Int, Int, Int> {
        val dpi = app.resources.displayMetrics.densityDpi
        var scale = min(1f, Prefs.quality.value.maxSide / max(phoneW, phoneH).toFloat())
        if (outW > 0 && outH > 0) {
            // Rendering more pixels than the car can show only costs battery and heat.
            val fit = min(outW / phoneW.toFloat(), outH / phoneH.toFloat())
            scale = min(scale, max(fit * 1.25f, 0.25f))
        }
        val w = ((phoneW * scale).roundToInt() / 2 * 2).coerceAtLeast(2)
        val h = ((phoneH * scale).roundToInt() / 2 * 2).coerceAtLeast(2)
        return Triple(w, h, dpi)
    }

    private fun updateSourceSize() {
        val vd = virtualDisplay ?: return
        val (w, h, dpi) = sourceSpec()
        if (w == srcW && h == srcH) return
        srcW = w; srcH = h
        surfaceTexture?.setDefaultBufferSize(w, h)
        vd.resize(w, h, dpi)
    }

    // ---------------------------------------------------------------- output side

    fun attachOutput(surface: Surface, width: Int, height: Int, dpi: Int, isCarDisplay: Boolean = true) = handler.post {
        if (!isCarDisplay && outputIsCar) return@post
        ensureGl() ?: return@post
        releaseWindow()
        val egl = egl ?: return@post
        windowSurface = egl.createWindowSurface(surface) ?: EGL14.EGL_NO_SURFACE
        if (windowSurface == EGL14.EGL_NO_SURFACE) return@post
        outW = width; outH = height; outDpi = dpi
        outputIsCar = isCarDisplay
        visibleArea = null
        idleKey = null
        egl.makeCurrent(windowSurface)
        if (isCarDisplay) MirrorHub.setCarDisplay(true)
        updateSourceSize()
        virtualDisplay?.surface = inputSurface // resume capture
        render()
    }

    fun setVisibleArea(area: Rect) = handler.post {
        visibleArea = Rect(area)
        render()
    }

    /** Must block: the car surface becomes invalid as soon as the callback returns. */
    fun detachOutput(isCarDisplay: Boolean = true) {
        runOnGlAndWait {
            if (!isCarDisplay && outputIsCar) return@runOnGlAndWait
            releaseWindow()
            virtualDisplay?.surface = null // pause capture while nothing is shown
            layoutRef.set(null)
            if (outputIsCar) {
                outputIsCar = false
                MirrorHub.setCarDisplay(false)
            }
        }
    }

    private fun releaseWindow() {
        if (windowSurface != EGL14.EGL_NO_SURFACE) {
            egl?.releaseSurface(windowSurface)
            windowSurface = EGL14.EGL_NO_SURFACE
        }
    }

    // ---------------------------------------------------------------- rendering

    private fun render() {
        val egl = egl ?: return
        val r = renderer ?: return
        if (windowSurface == EGL14.EGL_NO_SURFACE) {
            layoutRef.set(null); return
        }
        if (!egl.makeCurrent(windowSurface)) return
        val st = surfaceTexture
        if (projection != null && hasFrame && st != null && srcW > 0) {
            val density = outDpi / 160f
            val layout = MirrorLayout.fit(
                outW, outH, visibleArea, srcW, srcH, margin = 10f * density,
                phoneW = phoneW, phoneH = phoneH,
            )
            layoutRef.set(layout)
            st.getTransformMatrix(texMatrix)
            val radius = if (Prefs.roundedCorners.value) 18f * density else 0f
            r.drawMirror(oesTexture, texMatrix, layout.content, radius, outW, outH)
        } else {
            layoutRef.set(null)
            val kind = if (projection == null) IdleArt.Kind.WAITING_PHONE else IdleArt.Kind.WAITING_FRAMES
            val key = kind to (outW.toLong() shl 32 or outH.toLong())
            if (idleKey != key) {
                val bmp = IdleArt.render(outW, outH, kind)
                r.setIdleBitmap(bmp)
                bmp.recycle()
                idleKey = key
            }
            r.drawIdle(outW, outH)
        }
        egl.swapBuffers(windowSurface)
    }

    private fun ensureGl(): GlRenderer? {
        renderer?.let { return it }
        return try {
            egl = EglCore()
            GlRenderer().also { renderer = it }
        } catch (e: Exception) {
            Log.e(TAG, "GL init failed", e)
            null
        }
    }

    private fun runOnGlAndWait(timeoutMs: Long = 1500, block: () -> Unit) {
        if (Looper.myLooper() == handler.looper) { block(); return }
        val latch = CountDownLatch(1)
        handler.post { try { block() } finally { latch.countDown() } }
        latch.await(timeoutMs, TimeUnit.MILLISECONDS)
    }
}
