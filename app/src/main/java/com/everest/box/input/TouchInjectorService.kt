package com.everest.box.input

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.everest.box.core.CallManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Turns taps/swipes from the car screen into real phone gestures, and assists
 * voice commands by typing & submitting a spoken search keyword inside native apps
 * that do not expose a direct Android search Intent (e.g. FPT Play, TikTok, Zalo).
 */
class TouchInjectorService : AccessibilityService() {

    private data class PendingSearch(
        val targetPackage: String,
        val query: String,
        val autoPlayFirst: Boolean,
        val expiresAt: Long,
        var clickedSearchIcon: Boolean = false,
        var typed: Boolean = false,
    )

    private val main = Handler(Looper.getMainLooper())
    private var pendingSearch: PendingSearch? = null

    private val searchTicker = object : Runnable {
        override fun run() {
            val task = pendingSearch ?: return
            if (SystemClock.elapsedRealtime() > task.expiresAt) {
                pendingSearch = null
                return
            }
            if (!stepInAppSearch(task)) {
                main.postDelayed(this, 450L)
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _connected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return

        // Instantly snap Everest Box back if system Phone/InCallUI tries to steal focus during a call.
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            CallManager.shouldSuppressSystemDialer() &&
            isSystemDialerPackage(pkg)
        ) {
            CallManager.bringEverestToFront(this)
            return
        }

        val task = pendingSearch ?: return
        if (pkg == task.targetPackage) {
            main.removeCallbacks(searchTicker)
            main.postDelayed(searchTicker, 220L)
        }
    }

    private fun isSystemDialerPackage(pkg: String): Boolean {
        val lower = pkg.lowercase()
        return lower in DIALER_PACKAGES ||
            lower.contains("incallui") ||
            lower.endsWith(".dialer") ||
            lower.endsWith(".phone")
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        clear()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        clear()
        super.onDestroy()
    }

    private fun clear() {
        main.removeCallbacksAndMessages(null)
        pendingSearch = null
        if (instance === this) instance = null
        _connected.value = false
    }

    fun tap(x: Float, y: Float): Boolean = stroke(
        Path().apply { moveTo(x.safe(), y.safe()); lineTo(x.safe(), y.safe()) }, 40,
    )

    fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Long): Boolean = stroke(
        Path().apply { moveTo(x1.safe(), y1.safe()); lineTo(x2.safe(), y2.safe()) }, durationMs,
    )

    fun global(action: Int): Boolean = performGlobalAction(action)

    /** Enters or exits Android native split-screen mode (ideal for 10–12 inch car screens). */
    fun toggleSplitScreen(): Boolean = performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)

    /** Schedules automatic in-app search typing once [packageName] comes to the foreground. */
    fun scheduleInAppSearch(packageName: String, query: String, autoPlayFirst: Boolean = false) {
        main.post {
            main.removeCallbacks(searchTicker)
            pendingSearch = PendingSearch(
                targetPackage = packageName,
                query = query,
                autoPlayFirst = autoPlayFirst,
                expiresAt = SystemClock.elapsedRealtime() + 10_000L,
            )
            main.postDelayed(searchTicker, 700L)
        }
    }

    /**
     * Automatically taps the first playable search result card inside YouTube / video apps
     * after search results finish loading (so "Mở bài Sơn Tùng trên YouTube" plays immediately).
     */
    fun scheduleAutoPlayFirstResult(packageName: String, delayMs: Long = 1900L) {
        main.postDelayed({
            tapFirstResultInApp(packageName, retriesLeft = 3)
        }, delayMs)
    }

    private fun tapFirstResultInApp(packageName: String, retriesLeft: Int) {
        val root = rootInActiveWindow
        if (root == null || root.packageName?.toString() != packageName) {
            if (retriesLeft > 0) {
                main.postDelayed({ tapFirstResultInApp(packageName, retriesLeft - 1) }, 650L)
            }
            return
        }
        // If media is already actively playing (e.g. MEDIA_PLAY_FROM_SEARCH auto-started playback!), don't click!
        val alreadyPlaying = runCatching {
            val am = getSystemService(android.media.AudioManager::class.java)
            am?.isMusicActive == true
        }.getOrDefault(false)
        if (alreadyPlaying) return

        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels
        val minY = (screenH * 0.14f).toInt()
        val maxY = (screenH * 0.78f).toInt()
        val minWidth = (screenW * 0.28f).toInt()
        val minHeight = (screenH * 0.08f).toInt()

        var bestNode: AccessibilityNodeInfo? = null
        var bestTop = Int.MAX_VALUE
        traverse(root) { node ->
            if (!node.isVisibleToUser || !node.isClickable) return@traverse
            val cls = node.className?.toString().orEmpty()
            if (node.isEditable || cls.endsWith("EditText")) return@traverse
            val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
            val id = node.viewIdResourceName?.lowercase().orEmpty()
            // Skip sponsored/ad/filter chips, shorts shelf, and search bar controls
            if (desc.contains("search") || desc.contains("tìm") || desc.contains("filter") ||
                desc.contains("sponsored") || desc.contains("quảng cáo") || desc.contains("shorts") ||
                desc.contains("navigate up") || desc.contains("quay lại") || id.contains("search")
            ) return@traverse
            val rect = Rect()
            node.getBoundsInScreen(rect)
            if (rect.top in minY..maxY && rect.width() >= minWidth && rect.height() >= minHeight) {
                if (rect.top < bestTop) {
                    bestTop = rect.top
                    bestNode = node
                }
            }
        }
        val target = bestNode
        if (target != null) {
            clickNodeOrCenter(target)
        } else if (retriesLeft > 0) {
            main.postDelayed({ tapFirstResultInApp(packageName, retriesLeft - 1) }, 650L)
        }
    }

    /** Returns true when the search task is completed (or cancelled). */
    private fun stepInAppSearch(task: PendingSearch): Boolean {
        val root = rootInActiveWindow ?: return false
        if (root.packageName?.toString() != task.targetPackage) return false

        // 1. If a search EditText is already visible, type the query and submit.
        val editNode = findEditableNode(root)
        if (editNode != null && !task.typed) {
            editNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            editNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, task.query)
            }
            val setOk = editNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            if (setOk) {
                task.typed = true
                main.postDelayed({ submitSearch(task) }, 350L)
                return true
            }
        }

        // 2. Otherwise, look for the app's search icon/bar and click it once.
        if (!task.clickedSearchIcon) {
            val trigger = findSearchTrigger(root)
            if (trigger != null) {
                task.clickedSearchIcon = true
                clickNodeOrCenter(trigger)
                main.postDelayed(searchTicker, 650L)
                return true
            }
        }
        return false
    }

    private fun submitSearch(task: PendingSearch) {
        val root = rootInActiveWindow
        if (root != null && root.packageName?.toString() == task.targetPackage) {
            val edit = findEditableNode(root)
            var submitted = false
            if (edit != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                submitted = edit.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
            }
            if (!submitted) {
                findSubmitButton(root)?.let { clickNodeOrCenter(it) }
            }
        }
        if (task.autoPlayFirst) {
            scheduleAutoPlayFirstResult(task.targetPackage, delayMs = 1700L)
        }
        pendingSearch = null
    }

    private fun findEditableNode(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val candidates = ArrayList<AccessibilityNodeInfo>()
        traverse(root) { node ->
            if (!node.isVisibleToUser) return@traverse
            val cls = node.className?.toString().orEmpty()
            if (node.isEditable || cls.endsWith("EditText")) {
                candidates += node
            }
        }
        // Prefer an input explicitly focused or labelled as search.
        return candidates.firstOrNull { it.isFocused }
            ?: candidates.firstOrNull { matchesSearchHint(it) }
            ?: candidates.firstOrNull()
    }

    private fun findSearchTrigger(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var best: AccessibilityNodeInfo? = null
        var bestScore = Int.MIN_VALUE
        traverse(root) { node ->
            if (!node.isVisibleToUser) return@traverse
            if (!matchesSearchHint(node)) return@traverse
            val rect = Rect()
            node.getBoundsInScreen(rect)
            if (rect.width() <= 0 || rect.height() <= 0) return@traverse

            var score = 0
            val id = node.viewIdResourceName?.lowercase().orEmpty()
            val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
            val text = node.text?.toString()?.lowercase().orEmpty()
            if (id.contains("search")) score += 40
            if (desc.contains("search") || desc.contains("tìm")) score += 35
            if (text.contains("search") || text.contains("tìm")) score += 20
            if (node.isClickable) score += 15
            // Prefer top-half search icons/bars over bottom navigation tabs.
            if (rect.top < 600) score += 25
            if (score > bestScore) {
                bestScore = score
                best = node
            }
        }
        return best
    }

    private fun findSubmitButton(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var best: AccessibilityNodeInfo? = null
        traverse(root) { node ->
            if (!node.isVisibleToUser || !node.isClickable) return@traverse
            val cls = node.className?.toString().orEmpty()
            if (node.isEditable || cls.endsWith("EditText")) return@traverse
            val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
            val text = node.text?.toString()?.lowercase().orEmpty()
            val id = node.viewIdResourceName?.lowercase().orEmpty()
            val hit = text == "tìm" || text == "tìm kiếm" || text == "search" ||
                desc.contains("search") || desc.contains("tìm") || id.contains("search_button") ||
                id.contains("btn_search")
            if (hit && best == null) best = node
        }
        return best
    }

    private fun matchesSearchHint(node: AccessibilityNodeInfo): Boolean {
        val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
        val text = node.text?.toString()?.lowercase().orEmpty()
        val id = node.viewIdResourceName?.lowercase().orEmpty()
        val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            node.hintText?.toString()?.lowercase().orEmpty()
        } else ""
        val combined = "$desc $text $id $hint"
        return combined.contains("search") || combined.contains("tìm") || combined.contains("tim kiem")
    }

    private fun clickNodeOrCenter(node: AccessibilityNodeInfo) {
        var cur: AccessibilityNodeInfo? = node
        while (cur != null) {
            if (cur.isClickable && cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return
            cur = cur.parent
        }
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (!rect.isEmpty) {
            tap(rect.exactCenterX(), rect.exactCenterY())
        }
    }

    private fun traverse(node: AccessibilityNodeInfo, visit: (AccessibilityNodeInfo) -> Unit) {
        visit(node)
        for (i in 0 until node.childCount) {
            node.getChild(i)?.let { traverse(it, visit) }
        }
    }

    private fun stroke(path: Path, durationMs: Long): Boolean = runCatching {
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, durationMs.coerceAtLeast(1)))
            .build()
        dispatchGesture(gesture, null, null)
    }.getOrDefault(false)

    private fun Float.safe() = coerceAtLeast(0f)

    companion object {
        private val DIALER_PACKAGES = setOf(
            "com.android.incallui",
            "com.google.android.dialer",
            "com.android.dialer",
            "com.miui.phone",
            "com.android.phone",
            "com.samsung.android.incallui",
            "com.samsung.android.dialer",
            "com.oneplus.dialer",
            "com.oplus.dialer",
            "com.vivo.dialer",
            "com.huawei.contacts",
        )
        @Volatile private var instance: TouchInjectorService? = null
        private val _connected = MutableStateFlow(false)
        val connected: StateFlow<Boolean> = _connected.asStateFlow()
        val isConnected: Boolean get() = instance != null
        fun get(): TouchInjectorService? = instance
    }
}
