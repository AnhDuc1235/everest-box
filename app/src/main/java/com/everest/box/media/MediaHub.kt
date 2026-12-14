package com.everest.box.media

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.util.Log
import android.view.KeyEvent
import com.everest.box.core.AppCatalog
import com.everest.box.core.Permissions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max

data class NowPlayingState(
    val title: String = "",
    val artist: String = "",
    val appName: String = "",
    val packageName: String = "",
    val artwork: Bitmap? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val lastUpdateRealtime: Long = 0L,
    val hasSession: Boolean = false,
) {
    fun currentPositionMs(): Long {
        if (durationMs <= 0L) return 0L
        if (!isPlaying || lastUpdateRealtime <= 0L) {
            return positionMs.coerceIn(0L, durationMs)
        }
        val speed = if (playbackSpeed > 0f) playbackSpeed else 1f
        val elapsed = (SystemClock.elapsedRealtime() - lastUpdateRealtime).coerceAtLeast(0L)
        val computed = positionMs + (elapsed * speed).toLong()
        return computed.coerceIn(0L, durationMs)
    }
}

/**
 * Shared live media playback state & transport controls for ALL music/video apps.
 *
 * Connects directly via [MediaSessionManager] whenever Notification Access is granted so
 * MIUI/HyperOS killing the background NotificationListenerService never breaks song title,
 * artist, album art, or progress synchronization when returning to Everest Box.
 */
object MediaHub {
    private const val TAG = "MediaHub"
    private val main = Handler(Looper.getMainLooper())
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(NowPlayingState())
    val state: StateFlow<NowPlayingState> = _state.asStateFlow()

    @Volatile private var appCtx: Context? = null
    @Volatile private var activeController: MediaController? = null
    @Volatile private var directListenerRegistered = false
    @Volatile private var cachedArtUri: String? = null
    @Volatile private var cachedArtBitmap: Bitmap? = null
    @Volatile private var suppressAudioPollUntil = 0L
    @Volatile private var seekGuardUntil = 0L
    @Volatile private var seekTargetMs = 0L

    private val directControllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            val ctx = appCtx ?: return
            val ctrl = activeController
            val icon = ctrl?.packageName?.let { MediaBridgeService.findLargeIcon(it) }
            update(ctx, ctrl, icon)
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            val ctx = appCtx ?: return
            val ctrl = activeController
            val icon = ctrl?.packageName?.let { MediaBridgeService.findLargeIcon(it) }
            update(ctx, ctrl, icon)
        }

        override fun onSessionDestroyed() {
            appCtx?.let { refreshDirect(it) }
        }
    }

    private val directSessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        val ctx = appCtx ?: return@OnActiveSessionsChangedListener
        bindBestDirect(ctx, controllers.orEmpty())
    }

    /**
     * Reads active [MediaController]s directly from [MediaSessionManager] using our enabled
     * [MediaBridgeService] component — works reliably even if MIUI unbound the service.
     */
    fun refreshDirect(context: Context) {
        val ctx = context.applicationContext
        appCtx = ctx
        if (!Permissions.isMediaListenerEnabled(ctx)) {
            syncAudioState(ctx)
            return
        }

        val component = ComponentName(ctx, MediaBridgeService::class.java)
        if (!MediaBridgeService.isBound) {
            runCatching { NotificationListenerService.requestRebind(component) }
        }

        val sm = ctx.getSystemService(MediaSessionManager::class.java) ?: return
        if (!directListenerRegistered) {
            runCatching {
                sm.addOnActiveSessionsChangedListener(directSessionsListener, component, main)
                directListenerRegistered = true
            }
        }

        val controllers = runCatching { sm.getActiveSessions(component) }.getOrNull()
        if (controllers != null) {
            bindBestDirect(ctx, controllers)
        } else {
            syncAudioState(ctx)
        }
    }

    /**
     * Lightweight active-session check called near track completion & every ~3s while playing
     * so apps that switch tracks silently (like SoundCloud auto-advance) NEVER freeze the UI!
     */
    fun pollActiveSession(context: Context) {
        val ctx = context.applicationContext
        appCtx = ctx
        if (!Permissions.isMediaListenerEnabled(ctx)) {
            syncAudioState(ctx)
            return
        }
        val component = ComponentName(ctx, MediaBridgeService::class.java)
        val sm = ctx.getSystemService(MediaSessionManager::class.java) ?: return
        val controllers = runCatching { sm.getActiveSessions(component) }.getOrNull()
        if (controllers != null) {
            bindBestDirect(ctx, controllers)
        } else {
            val ctrl = activeController
            if (ctrl != null) {
                val icon = ctrl.packageName?.let { MediaBridgeService.findLargeIcon(it) }
                update(ctx, ctrl, icon)
            }
        }
    }

    private fun bindBestDirect(context: Context, controllers: List<MediaController>) {
        val best = pickBestController(controllers)
        val prev = activeController
        if (prev?.sessionToken != best?.sessionToken) {
            runCatching { prev?.unregisterCallback(directControllerCallback) }
            activeController = best
            runCatching { best?.registerCallback(directControllerCallback, main) }
        }
        val icon = best?.packageName?.let { MediaBridgeService.findLargeIcon(it) }
        update(context, best, icon)
    }

    internal fun pickBestController(controllers: List<MediaController>): MediaController? =
        controllers.firstOrNull {
            val st = it.playbackState?.state
            st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_BUFFERING
        } ?: controllers.firstOrNull {
            it.metadata != null && !extractTitle(it.metadata).isBlank()
        } ?: controllers.firstOrNull {
            it.metadata != null
        } ?: controllers.firstOrNull()

    private fun extractTitle(meta: MediaMetadata?): String =
        meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: meta?.description?.title?.toString()
            ?: ""

    internal fun update(
        context: Context,
        controller: MediaController?,
        notifLargeIcon: Bitmap? = null,
    ) {
        appCtx = context.applicationContext
        if (activeController?.sessionToken != controller?.sessionToken) {
            runCatching { activeController?.unregisterCallback(directControllerCallback) }
            activeController = controller
            runCatching { controller?.registerCallback(directControllerCallback, main) }
        }
        if (controller == null) {
            val musicActive = isSystemMusicActive(context)
            val now = SystemClock.elapsedRealtime()
            _state.value = NowPlayingState(
                isPlaying = musicActive,
                lastUpdateRealtime = if (musicActive) now else 0L,
            )
            return
        }

        val meta = controller.metadata
        val pb = controller.playbackState
        val pkg = controller.packageName.orEmpty()
        val appLabel = runCatching {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        }.getOrDefault(pkg)

        val title = extractTitle(meta)
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: meta?.description?.subtitle?.toString()
            ?: ""
        val rawDirectArt = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            ?: meta?.description?.iconBitmap
            ?: notifLargeIcon
        val directArt = rawDirectArt?.let { downscaleArt(it) }

        val artUri = meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ART_URI)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)
            ?: meta?.description?.iconUri?.toString()

        val duration = (meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)
        val rawPos = (pb?.position ?: 0L).coerceAtLeast(0L)
        val pbState = pb?.state ?: PlaybackState.STATE_NONE
        val playing = pbState == PlaybackState.STATE_PLAYING || pbState == PlaybackState.STATE_BUFFERING
        val speed = pb?.playbackSpeed?.takeIf { it > 0f } ?: if (playing) 1f else 0f
        val nowRt = SystemClock.elapsedRealtime()
        val inSeekGuard = nowRt < seekGuardUntil && kotlin.math.abs(rawPos - seekTargetMs) > 2500L
        val effectivePos = if (inSeekGuard) seekTargetMs else rawPos
        val updatedAt = if (inSeekGuard) nowRt else (pb?.lastPositionUpdateTime?.takeIf { it > 0L } ?: nowRt)

        val prev = _state.value
        val sameTrack = prev.packageName == pkg && prev.title == title && title.isNotBlank()
        val resolvedArt = directArt
            ?: (if (!artUri.isNullOrBlank() && artUri == cachedArtUri) cachedArtBitmap else null)
            ?: (if (sameTrack) prev.artwork else null)

        Log.d(TAG, "update pkg=$pkg state=$pbState playing=$playing title=$title dur=$duration pos=$rawPos art=${resolvedArt != null} uri=$artUri")

        _state.value = NowPlayingState(
            title = title,
            artist = artist,
            appName = appLabel,
            packageName = pkg,
            artwork = resolvedArt,
            isPlaying = playing,
            positionMs = effectivePos,
            durationMs = duration,
            playbackSpeed = speed,
            lastUpdateRealtime = updatedAt,
            hasSession = title.isNotBlank() || playing || pkg.isNotBlank(),
        )

        // Fetch artwork from URL/Content URI asynchronously if no inline bitmap was provided.
        if (directArt == null && !artUri.isNullOrBlank() && artUri != cachedArtUri) {
            val appContext = context.applicationContext
            val expectedPkg = pkg
            val expectedTitle = title
            ioScope.launch {
                val loaded = loadBitmapFromUri(appContext, artUri)
                if (loaded != null) {
                    cachedArtUri = artUri
                    cachedArtBitmap = loaded
                    val cur = _state.value
                    if (cur.packageName == expectedPkg && cur.title == expectedTitle) {
                        _state.value = cur.copy(artwork = loaded)
                    }
                }
            }
        }
    }

    /** Fallback sync via AudioManager ONLY when Notification Access isn't enabled yet. */
    fun syncAudioState(context: Context) {
        if (activeController != null) return
        if (Permissions.isMediaListenerEnabled(context)) {
            refreshDirect(context)
            return
        }
        if (SystemClock.elapsedRealtime() < suppressAudioPollUntil) return
        val active = isSystemMusicActive(context)
        if (_state.value.isPlaying != active) {
            _state.value = _state.value.copy(
                isPlaying = active,
                lastUpdateRealtime = if (active) SystemClock.elapsedRealtime() else 0L,
            )
        }
    }

    /** Returns the freshest live MediaController (crucial for Chrome tabs that recreate sessions on track change). */
    private fun freshController(context: Context): MediaController? {
        if (Permissions.isMediaListenerEnabled(context)) {
            val ctx = context.applicationContext
            val sm = ctx.getSystemService(MediaSessionManager::class.java)
            val component = ComponentName(ctx, MediaBridgeService::class.java)
            val live = runCatching { sm?.getActiveSessions(component) }.getOrNull()
            if (!live.isNullOrEmpty()) {
                val best = pickBestController(live)
                if (best != null && best.sessionToken != activeController?.sessionToken) {
                    runCatching { activeController?.unregisterCallback(directControllerCallback) }
                    activeController = best
                    runCatching { best.registerCallback(directControllerCallback, main) }
                }
                if (best != null) return best
            }
        }
        return activeController
    }

    fun play(context: Context) {
        val c = freshController(context)
        if (c != null) {
            val actions = c.playbackState?.actions ?: 0L
            val pkg = c.packageName.orEmpty()
            val supportsPlay = (actions and PlaybackState.ACTION_PLAY) != 0L ||
                (actions and PlaybackState.ACTION_PLAY_PAUSE) != 0L ||
                actions == 0L
            if (supportsPlay) {
                c.transportControls.play()
            } else if (!MediaBridgeService.triggerNotifAction(pkg, "play_pause")) {
                dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY)
            }
            main.postDelayed({ pollActiveSession(context.applicationContext) }, 350L)
        } else {
            suppressAudioPollUntil = SystemClock.elapsedRealtime() + 1200L
            dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY)
            _state.value = _state.value.copy(isPlaying = true, lastUpdateRealtime = SystemClock.elapsedRealtime())
            main.postDelayed({ syncAudioState(context.applicationContext) }, 1300L)
        }
    }

    fun pause(context: Context) {
        val c = freshController(context)
        if (c != null) {
            val actions = c.playbackState?.actions ?: 0L
            val pkg = c.packageName.orEmpty()
            val supportsPause = (actions and PlaybackState.ACTION_PAUSE) != 0L ||
                (actions and PlaybackState.ACTION_PLAY_PAUSE) != 0L ||
                actions == 0L
            if (supportsPause) {
                c.transportControls.pause()
            } else if (!MediaBridgeService.triggerNotifAction(pkg, "play_pause")) {
                dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PAUSE)
            }
            main.postDelayed({ pollActiveSession(context.applicationContext) }, 350L)
        } else {
            suppressAudioPollUntil = SystemClock.elapsedRealtime() + 1200L
            dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PAUSE)
            _state.value = _state.value.copy(isPlaying = false)
            main.postDelayed({ syncAudioState(context.applicationContext) }, 1300L)
        }
    }

    fun playPause(context: Context) {
        val c = freshController(context)
        if (c != null) {
            val pb = c.playbackState
            val pbState = pb?.state ?: PlaybackState.STATE_NONE
            val currentlyPlaying = pbState == PlaybackState.STATE_PLAYING || pbState == PlaybackState.STATE_BUFFERING
            val actions = pb?.actions ?: 0L
            val pkg = c.packageName.orEmpty()
            val isBrowser = pkg.contains("chrome", true) || pkg.contains("browser", true) || pkg.contains("edge", true)

            if (currentlyPlaying) {
                if ((actions and PlaybackState.ACTION_PAUSE) != 0L || (actions and PlaybackState.ACTION_PLAY_PAUSE) != 0L || actions == 0L) {
                    c.transportControls.pause()
                } else if (!MediaBridgeService.triggerNotifAction(pkg, "play_pause")) {
                    dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PAUSE)
                }
            } else {
                if ((actions and PlaybackState.ACTION_PLAY) != 0L || (actions and PlaybackState.ACTION_PLAY_PAUSE) != 0L || actions == 0L) {
                    c.transportControls.play()
                } else if (!MediaBridgeService.triggerNotifAction(pkg, "play_pause")) {
                    dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY)
                }
            }

            // If browser (Chrome) ignored MediaController transportControls after track switch, fallback to its notification action!
            val expectedPlaying = !currentlyPlaying
            val appContext = context.applicationContext
            main.postDelayed({
                pollActiveSession(appContext)
                if (isBrowser && _state.value.isPlaying != expectedPlaying) {
                    MediaBridgeService.triggerNotifAction(pkg, "play_pause")
                    main.postDelayed({ pollActiveSession(appContext) }, 300L)
                }
            }, 350L)
        } else {
            val currentlyActive = isSystemMusicActive(context)
            val targetPlaying = !currentlyActive
            suppressAudioPollUntil = SystemClock.elapsedRealtime() + 1200L
            dispatchMediaKey(
                context,
                if (currentlyActive) KeyEvent.KEYCODE_MEDIA_PAUSE else KeyEvent.KEYCODE_MEDIA_PLAY,
            )
            _state.value = _state.value.copy(
                isPlaying = targetPlaying,
                lastUpdateRealtime = if (targetPlaying) SystemClock.elapsedRealtime() else 0L,
            )
            main.postDelayed({ syncAudioState(context.applicationContext) }, 1300L)
        }
    }

    fun skipNext(context: Context) {
        val c = freshController(context)
        if (c != null) {
            val actions = c.playbackState?.actions ?: 0L
            val pkg = c.packageName.orEmpty()
            val prevTitle = _state.value.title
            if ((actions and PlaybackState.ACTION_SKIP_TO_NEXT) != 0L || actions == 0L) {
                c.transportControls.skipToNext()
            } else if (!MediaBridgeService.triggerNotifAction(pkg, "next")) {
                dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT)
            }
            val appContext = context.applicationContext
            main.postDelayed({
                pollActiveSession(appContext)
                if (pkg.contains("chrome", true) && _state.value.title == prevTitle) {
                    MediaBridgeService.triggerNotifAction(pkg, "next")
                    main.postDelayed({ pollActiveSession(appContext) }, 450L)
                }
            }, 450L)
        } else {
            suppressAudioPollUntil = SystemClock.elapsedRealtime() + 1200L
            dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT)
            main.postDelayed({ syncAudioState(context.applicationContext) }, 1300L)
        }
    }

    fun skipPrevious(context: Context) {
        val c = freshController(context)
        if (c != null) {
            val actions = c.playbackState?.actions ?: 0L
            val pkg = c.packageName.orEmpty()
            if ((actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0L || actions == 0L) {
                c.transportControls.skipToPrevious()
            } else if (!MediaBridgeService.triggerNotifAction(pkg, "prev")) {
                dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            }
            val appContext = context.applicationContext
            main.postDelayed({ pollActiveSession(appContext) }, 450L)
        } else {
            suppressAudioPollUntil = SystemClock.elapsedRealtime() + 1200L
            dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            main.postDelayed({ syncAudioState(context.applicationContext) }, 1300L)
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        val now = SystemClock.elapsedRealtime()
        seekTargetMs = clamped
        seekGuardUntil = now + 850L
        val c = appCtx?.let { freshController(it) } ?: activeController
        c?.transportControls?.seekTo(clamped)
        _state.value = _state.value.copy(
            positionMs = clamped,
            lastUpdateRealtime = now,
        )
    }

    fun openSourceApp(context: Context): String? {
        val pkg = _state.value.packageName
        if (pkg.isNotBlank() && AppCatalog.launchPackage(context, pkg)) return pkg
        val fallback = AppCatalog.resolveInstalledPackage(
            context,
            knownPackages = listOf(
                "com.soundcloud.android",
                "com.google.android.apps.youtube.music",
                "com.spotify.music",
                "com.zing.mp3",
                "com.google.android.youtube",
            ),
        )
        return if (fallback != null && AppCatalog.launchPackage(context, fallback.packageName)) {
            fallback.packageName
        } else null
    }

    private fun isSystemMusicActive(context: Context): Boolean =
        runCatching { context.getSystemService(AudioManager::class.java)?.isMusicActive == true }
            .getOrDefault(false)

    private fun dispatchMediaKey(context: Context, keyCode: Int) {
        val am = context.getSystemService(AudioManager::class.java) ?: return
        val now = SystemClock.uptimeMillis()
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
    }

    private fun downscaleArt(src: Bitmap, maxDim: Int = 256): Bitmap {
        val largest = max(src.width, src.height)
        if (largest <= maxDim || largest <= 0) return src
        val ratio = maxDim.toFloat() / largest.toFloat()
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return runCatching { Bitmap.createScaledBitmap(src, w, h, true) }.getOrDefault(src)
    }

    private fun loadBitmapFromUri(context: Context, uriStr: String): Bitmap? = runCatching {
        val raw = if (uriStr.startsWith("http://") || uriStr.startsWith("https://")) {
            val conn = (URL(uriStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) EverestBox/1.0")
            }
            try {
                if (conn.responseCode == 200) {
                    conn.inputStream.use { BitmapFactory.decodeStream(it) }
                } else null
            } finally {
                conn.disconnect()
            }
        } else {
            context.contentResolver.openInputStream(Uri.parse(uriStr))?.use {
                BitmapFactory.decodeStream(it)
            }
        }
        raw?.let { downscaleArt(it) }
    }.getOrNull()
}
