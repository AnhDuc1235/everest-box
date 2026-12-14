package com.everest.box.overlay

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.everest.box.R
import com.everest.box.core.AppCatalog
import com.everest.box.core.InstalledApp
import com.everest.box.core.Prefs
import com.everest.box.core.QuickApps
import com.everest.box.input.TouchInjectorService
import com.everest.box.ui.MainActivity
import com.everest.box.voice.VoiceController
import kotlin.math.abs

/**
 * Floating iOS AssistiveTouch-style Everest bubble shown whenever the user opens any app
 * through Everest Box. Tapping the bubble expands a compact split-screen menu to open
 * a second app side-by-side (for 10–12 inch car screens), trigger voice, or return home.
 */
class SplitBubbleService : Service() {

    private val main = Handler(Looper.getMainLooper())
    private lateinit var wm: WindowManager
    private var bubbleView: View? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var menuView: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WindowManager::class.java)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_HIDE -> {
                cancelRestoreNotification()
                removeAll()
                stopSelf()
            }
            ACTION_HIDE_TO_NOTIF -> {
                hideWithRestoreNotification()
            }
            else -> {
                cancelRestoreNotification()
                if (!Settings.canDrawOverlays(this)) {
                    stopSelf()
                } else {
                    showBubbleIfNeeded()
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        removeAll()
        super.onDestroy()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showBubbleIfNeeded() {
        if (bubbleView != null) return
        val d = resources.displayMetrics.density
        val sizePx = (56 * d).toInt()
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels

        val bubble = FrameLayout(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xE83D8BFF.toInt(), 0xE80F5BD8.toInt()),
            ).apply {
                shape = GradientDrawable.OVAL
                setStroke((1.5f * d).toInt(), 0x66FFFFFF)
            }
            elevation = 10 * d
        }

        // Clean 2-pane split-screen glyph inside the bubble
        val glyph = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            val paneW = (10 * d).toInt()
            val paneH = (20 * d).toInt()
            val gap = (3 * d).toInt()
            repeat(2) { i ->
                addView(
                    View(this@SplitBubbleService).apply {
                        background = GradientDrawable().apply {
                            setColor(Color.WHITE)
                            cornerRadius = 3 * d
                        }
                    },
                    LinearLayout.LayoutParams(paneW, paneH).apply {
                        if (i == 0) marginEnd = gap
                    },
                )
            }
        }
        bubble.addView(
            glyph,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.CENTER,
            ),
        )

        val lp = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenW - sizePx - (14 * d).toInt()
            y = (screenH * 0.34f).toInt()
        }

        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        var lastTapRealtime = 0L

        bubble.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = ev.rawX
                    downRawY = ev.rawY
                    startX = lp.x
                    startY = lp.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (ev.rawX - downRawX).toInt()
                    val dy = (ev.rawY - downRawY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) moved = true
                    lp.x = (startX + dx).coerceIn(0, resources.displayMetrics.widthPixels - sizePx)
                    lp.y = (startY + dy).coerceIn((24 * d).toInt(), resources.displayMetrics.heightPixels - sizePx - (24 * d).toInt())
                    runCatching { wm.updateViewLayout(bubble, lp) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        val now = SystemClock.elapsedRealtime()
                        if (now - lastTapRealtime < 320L) {
                            // Double-tap bubble -> jump straight back to Everest Box!
                            lastTapRealtime = 0L
                            returnToEverestBox()
                        } else {
                            lastTapRealtime = now
                            toggleMenu()
                        }
                    } else {
                        val curW = resources.displayMetrics.widthPixels
                        val margin = (10 * d).toInt()
                        lp.x = if (lp.x + sizePx / 2 < curW / 2) margin else curW - sizePx - margin
                        runCatching { wm.updateViewLayout(bubble, lp) }
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            wm.addView(bubble, lp)
            bubbleView = bubble
            bubbleParams = lp
        }
    }

    private fun toggleMenu() {
        if (menuView != null) {
            removeMenu()
            return
        }
        val d = resources.displayMetrics.density
        val pad = (14 * d).toInt()

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xF20A2A5E.toInt(), 0xF5061A3A.toInt()),
            ).apply {
                cornerRadius = 22 * d
                setStroke((1 * d).toInt(), 0x33FFFFFF)
            }
            elevation = 14 * d
        }

        // Header row
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(
            TextView(this).apply {
                text = "Everest Box • Chia đôi màn hình"
                setTextColor(Color.WHITE)
                textSize = 14f
                setTypeface(typeface, Typeface.BOLD)
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        header.addView(
            pillText("Đóng", 0x26FFFFFF) { removeMenu() },
        )
        card.addView(header)

        // Primary top row: prominent "Quay về Everest Box" + "Chia đôi màn hình" side-by-side
        val primaryRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val homeBtn = TextView(this).apply {
            text = "Về Everest Box"
            setTextColor(Color.WHITE)
            textSize = 13.5f
            gravity = Gravity.CENTER
            setTypeface(typeface, Typeface.BOLD)
            setPadding((10 * d).toInt(), (11 * d).toInt(), (10 * d).toInt(), (11 * d).toInt())
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(0xFF34C759.toInt(), 0xFF1F9D45.toInt()),
            ).apply { cornerRadius = 14 * d }
            setOnClickListener { returnToEverestBox() }
        }
        val splitNow = TextView(this).apply {
            text = "Chia đôi màn hình"
            setTextColor(Color.WHITE)
            textSize = 13.5f
            gravity = Gravity.CENTER
            setTypeface(typeface, Typeface.BOLD)
            setPadding((10 * d).toInt(), (11 * d).toInt(), (10 * d).toInt(), (11 * d).toInt())
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(0xFF3D8BFF.toInt(), 0xFF0F5BD8.toInt()),
            ).apply { cornerRadius = 14 * d }
            setOnClickListener {
                removeMenu()
                val inj = TouchInjectorService.get()
                if (inj != null) {
                    inj.toggleSplitScreen()
                } else {
                    Toast.makeText(
                        this@SplitBubbleService,
                        "Bật quyền Trợ năng trong Everest Box để chia đôi màn hình",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }
        primaryRow.addView(
            homeBtn,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = (8 * d).toInt()
            },
        )
        primaryRow.addView(
            splitNow,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        card.addView(
            primaryRow,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = (10 * d).toInt() },
        )

        // Full-width button: Multi-screen 2 / 3 / 4 layout arranger (10–12 inch car display)
        val multiSplitBtn = TextView(this).apply {
            text = "Chia 2 / 3 / 4 màn hình & sắp xếp app"
            setTextColor(Color.WHITE)
            textSize = 13f
            gravity = Gravity.CENTER
            setTypeface(typeface, Typeface.BOLD)
            setPadding((10 * d).toInt(), (10 * d).toInt(), (10 * d).toInt(), (10 * d).toInt())
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(0xFF5856D6.toInt(), 0xFF3634A3.toInt()),
            ).apply { cornerRadius = 14 * d }
            setOnClickListener { openMultiSplitArranger() }
        }
        card.addView(
            multiSplitBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = (8 * d).toInt() },
        )

        // Subheader: pick 2nd app to open in the other half
        card.addView(
            TextView(this).apply {
                text = "Hoặc chọn app thứ 2 mở song song:"
                setTextColor(0xB3FFFFFF.toInt())
                textSize = 12f
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = (10 * d).toInt(); bottomMargin = (6 * d).toInt() },
        )

        // Horizontal scroll row of real installed app icons
        val appsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val secondApps = collectSplitCandidates()
        for (app in secondApps) {
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding((8 * d).toInt(), (6 * d).toInt(), (8 * d).toInt(), (6 * d).toInt())
                background = GradientDrawable().apply {
                    setColor(0x14FFFFFF)
                    cornerRadius = 14 * d
                }
                setOnClickListener {
                    removeMenu()
                    openAdjacentApp(app)
                }
            }
            val iconView = ImageView(this).apply {
                val bmp = AppCatalog.loadIconBitmap(this@SplitBubbleService, app.packageName, (44 * d).toInt())
                if (bmp != null) setImageBitmap(bmp)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            item.addView(iconView, LinearLayout.LayoutParams((38 * d).toInt(), (38 * d).toInt()))
            item.addView(
                TextView(this).apply {
                    text = app.label
                    setTextColor(Color.WHITE)
                    textSize = 11f
                    maxLines = 1
                },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = (4 * d).toInt() },
            )
            appsRow.addView(
                item,
                LinearLayout.LayoutParams((72 * d).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = (8 * d).toInt()
                },
            )
        }
        val hScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(appsRow)
        }
        card.addView(hScroll)

        // Bottom quick actions: Voice | Hide bubble
        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        footer.addView(
            pillText("Ra lệnh giọng nói", 0x263D8BFF) {
                removeMenu()
                Toast.makeText(this, "Đang nghe lệnh…", Toast.LENGTH_SHORT).show()
                VoiceController.startListening(this) { msg ->
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                }
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = (8 * d).toInt() },
        )
        footer.addView(
            pillText("Ẩn bong bóng", 0x26FF453A) {
                hideWithRestoreNotification()
            },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT),
        )
        card.addView(
            footer,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = (12 * d).toInt() },
        )

        val panelW = (320 * d).toInt().coerceAtMost(resources.displayMetrics.widthPixels - (24 * d).toInt())
        val mlp = WindowManager.LayoutParams(
            panelW,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER
        }
        card.setOnTouchListener { _, ev ->
            if (ev.action == MotionEvent.ACTION_OUTSIDE) {
                removeMenu()
                true
            } else false
        }

        runCatching {
            wm.addView(card, mlp)
            menuView = card
        }
    }

    private fun returnToEverestBox() {
        cancelRestoreNotification()
        removeAll()
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
        }
        val launched = runCatching { startActivity(intent) }.isSuccess
        if (!launched) {
            runCatching {
                PendingIntent.getActivity(
                    this, 77, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ).send()
            }
        }
        stopSelf()
    }

    private fun openMultiSplitArranger() {
        cancelRestoreNotification()
        removeMenu()
        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra(EXTRA_OPEN_MULTI_SPLIT, true)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
        }
        val launched = runCatching { startActivity(intent) }.isSuccess
        if (!launched) {
            runCatching {
                PendingIntent.getActivity(
                    this, 78, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ).send()
            }
        }
    }

    private fun hideWithRestoreNotification() {
        removeAll()
        showRestoreNotification()
        Toast.makeText(
            this,
            "Đã ẩn bong bóng — kéo thanh thông báo để bật lại",
            Toast.LENGTH_SHORT,
        ).show()
        stopSelf()
    }

    private fun showRestoreNotification() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            RESTORE_CHANNEL,
            "Bật lại bong bóng chia màn hình",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Hiển thị khi bong bóng nổi Everest Box đang ẩn để bạn chạm bật lại nhanh"
            setSound(null, null)
            enableVibration(false)
        }
        nm.createNotificationChannel(channel)

        val restoreIntent = Intent(this, SplitBubbleService::class.java).setAction(ACTION_SHOW)
        val restorePi = PendingIntent.getService(
            this,
            270,
            restoreIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val openHomeIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
        }
        val homePi = PendingIntent.getActivity(
            this,
            271,
            openHomeIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val notification = NotificationCompat.Builder(this, RESTORE_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_stream)
            .setContentTitle("Bong bóng Everest Box đang ẩn")
            .setContentText("Chạm vào đây để hiện lại bong bóng chia màn hình & về app")
            .setColor(ContextCompat.getColor(this, R.color.everest_blue))
            .setAutoCancel(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(restorePi)
            .addAction(0, "Hiện lại bong bóng", restorePi)
            .addAction(0, "Về Everest Box", homePi)
            .build()

        runCatching { nm.notify(RESTORE_NOTIF_ID, notification) }
    }

    private fun cancelRestoreNotification() {
        runCatching {
            getSystemService(NotificationManager::class.java)?.cancel(RESTORE_NOTIF_ID)
        }
    }

    private fun openAdjacentApp(secondApp: InstalledApp) {
        val inj = TouchInjectorService.get()
        if (inj == null) {
            Toast.makeText(this, "Bật quyền Trợ năng (Cảm ứng từ xe) để tự mở chia đôi", Toast.LENGTH_LONG).show()
            return
        }
        val intent = packageManager.getLaunchIntentForPackage(secondApp.packageName) ?: return
        inj.toggleSplitScreen()
        main.postDelayed({
            runCatching {
                startActivity(
                    intent.addFlags(
                        Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_MULTIPLE_TASK,
                    ),
                )
            }
        }, 700L)
    }

    private fun collectSplitCandidates(): List<InstalledApp> {
        val seen = HashSet<String>()
        val list = ArrayList<InstalledApp>()
        for (qa in QuickApps.all) {
            if (qa.isDialer) continue
            val app = QuickApps.resolve(this, qa) ?: continue
            if (seen.add(app.packageName)) list += app
        }
        val installedByPkg = AppCatalog.installedApps(this).associateBy { it.packageName }
        for (pkg in Prefs.pinnedPackages.value) {
            val app = installedByPkg[pkg] ?: continue
            if (seen.add(app.packageName)) list += app
        }
        return list
    }

    private fun pillText(label: String, bgColor: Int, onClick: () -> Unit): TextView {
        val d = resources.displayMetrics.density
        return TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 12f
            gravity = Gravity.CENTER
            setTypeface(typeface, Typeface.BOLD)
            setPadding((10 * d).toInt(), (8 * d).toInt(), (10 * d).toInt(), (8 * d).toInt())
            background = GradientDrawable().apply {
                setColor(bgColor)
                cornerRadius = 12 * d
            }
            setOnClickListener { onClick() }
        }
    }

    private fun removeMenu() {
        menuView?.let { runCatching { wm.removeView(it) } }
        menuView = null
    }

    private fun removeAll() {
        removeMenu()
        bubbleView?.let { runCatching { wm.removeView(it) } }
        bubbleView = null
        bubbleParams = null
    }

    companion object {
        private const val ACTION_SHOW = "com.everest.box.bubble.SHOW"
        private const val ACTION_HIDE = "com.everest.box.bubble.HIDE"
        private const val ACTION_HIDE_TO_NOTIF = "com.everest.box.bubble.HIDE_TO_NOTIF"
        private const val RESTORE_CHANNEL = "bubble_restore"
        private const val RESTORE_NOTIF_ID = 27
        const val EXTRA_OPEN_MULTI_SPLIT = "com.everest.box.extra.OPEN_MULTI_SPLIT"

        fun show(context: Context) {
            if (!Settings.canDrawOverlays(context)) return
            runCatching {
                context.startService(
                    Intent(context, SplitBubbleService::class.java).setAction(ACTION_SHOW),
                )
            }
        }

        fun hide(context: Context) {
            runCatching {
                context.startService(
                    Intent(context, SplitBubbleService::class.java).setAction(ACTION_HIDE),
                )
            }
        }
    }
}
