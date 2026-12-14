package com.everest.box.ui

import android.Manifest
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.everest.box.core.AppCatalog
import com.everest.box.core.CallManager
import com.everest.box.core.CallUiState
import com.everest.box.core.CarAudioRouter
import com.everest.box.core.ContactsRepository
import com.everest.box.core.InstalledApp
import com.everest.box.core.MapPlace
import com.everest.box.core.MirrorHub
import com.everest.box.core.MirrorStatus
import com.everest.box.core.MultiSplitLauncher
import com.everest.box.core.PermissionSnapshot
import com.everest.box.core.Permissions
import com.everest.box.core.PhoneContact
import com.everest.box.core.Prefs
import com.everest.box.core.QuickApps
import com.everest.box.input.TouchInjectorService
import com.everest.box.media.MediaBridgeService
import com.everest.box.media.MediaHub
import com.everest.box.mirror.ProjectionService
import com.everest.box.overlay.SplitBubbleService
import com.everest.box.ui.theme.EverestTheme
import com.everest.box.voice.VoiceController
import com.everest.box.voice.VoiceUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

class MainActivity : ComponentActivity() {

    private var permissions by mutableStateOf(
        PermissionSnapshot(
            touch = false,
            overlay = false,
            notifications = true,
            microphone = false,
            location = false,
            contacts = false,
            callPhone = false,
            phoneState = false,
            answerCalls = false,
            mediaListener = false,
            bluetooth = true,
        ),
    )
    private var installedApps by mutableStateOf<List<InstalledApp>>(emptyList())
    private var contacts by mutableStateOf<List<PhoneContact>>(emptyList())
    private var voiceSheetOpen by mutableStateOf(false)
    private var multiSplitSheetOpen by mutableStateOf(false)
    private var showOnboarding by mutableStateOf(false)
    private var startListeningAfterMicGrant = false
    private var pendingDirectCall: Pair<String, String?>? = null

    private val allRuntimeLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        refreshPermissions()
        if (permissions.contacts) loadContacts()
        if (permissions.phoneState) CallManager.ensureListening(this)
        if (!permissions.overlay || !permissions.mediaListener || !permissions.touch) {
            showOnboarding = true
        }
    }

    private val singleGroupLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        refreshPermissions()
        if (permissions.contacts) loadContacts()
        if (permissions.phoneState) CallManager.ensureListening(this)
        // If user permanently denied a permission ("Don't ask again"), jump straight to Everest Box App Info.
        val allDenied = results.isNotEmpty() && results.values.all { !it }
        val permanentlyDenied = allDenied && results.keys.none { shouldShowRequestPermissionRationale(it) }
        if (permanentlyDenied) {
            Toast.makeText(this, "Quyền đang bị chặn – mở thẳng trang Quyền của Everest Box", Toast.LENGTH_SHORT).show()
            runCatching { startActivity(Permissions.appDetails(this)) }
        }
    }

    private val captureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val data = result.data
        if (result.resultCode == RESULT_OK && data != null) {
            ProjectionService.start(this, result.resultCode, data)
        } else {
            Toast.makeText(this, "Đã hủy chia sẻ màn hình", Toast.LENGTH_SHORT).show()
        }
    }

    private val callPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        refreshPermissions()
        if (permissions.phoneState) CallManager.ensureListening(this)
        val pending = pendingDirectCall
        pendingDirectCall = null
        if (pending != null) {
            if (Permissions.hasCallPhonePermission(this)) {
                CallManager.startCall(this, pending.first, pending.second)
            } else {
                ContactsRepository.openInDialer(this, pending.first)
            }
        }
    }

    private val microphoneLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        refreshPermissions()
        val shouldStart = startListeningAfterMicGrant
        startListeningAfterMicGrant = false
        if (granted && shouldStart) {
            voiceSheetOpen = true
            VoiceController.startListening(this)
        } else if (!granted && shouldStart) {
            Toast.makeText(this, "Cần quyền Micro để ra lệnh bằng giọng nói", Toast.LENGTH_SHORT).show()
        }
    }

    private val wallpaperLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) saveWallpaperFromUri(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CallManager.attachHost(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        refreshPermissions()
        loadInstalledApps()
        loadContacts()

        lifecycleScope.launch {
            TouchInjectorService.connected.collect { refreshPermissions() }
        }
        lifecycleScope.launch {
            CallManager.state.collect { st ->
                volumeControlStream = if (st is CallUiState.InCall) {
                    AudioManager.STREAM_VOICE_CALL
                } else {
                    AudioManager.STREAM_MUSIC
                }
            }
        }
        volumeControlStream = AudioManager.STREAM_MUSIC

        setContent {
            EverestTheme {
                HomeScreen(
                    permissions = permissions,
                    installedApps = installedApps,
                    contacts = contacts,
                    voiceSheetOpen = voiceSheetOpen,
                    multiSplitSheetOpen = multiSplitSheetOpen,
                    showOnboarding = showOnboarding,
                    onDismissOnboarding = { showOnboarding = false },
                    onOpenMultiSplit = { multiSplitSheetOpen = true },
                    onDismissMultiSplit = { multiSplitSheetOpen = false },
                    onLaunchMultiSplit = { count, slotPackages ->
                        val msg = MultiSplitLauncher.launchLayout(this, count, slotPackages)
                        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                    },
                    onRequestAllRuntimePermissions = ::requestAllMissingRuntimePermissions,
                    onOpenVoice = ::openVoiceAndListen,
                    onDismissVoice = {
                        voiceSheetOpen = false
                        VoiceController.reset()
                    },
                    onToggleVoiceListen = {
                        if (VoiceController.state.value is VoiceUiState.Listening) {
                            VoiceController.stopListening()
                        } else {
                            openVoiceAndListen()
                        }
                    },
                    onRunVoiceSample = { sample ->
                        VoiceController.runCommandText(this, sample)
                    },
                    // Case 2: Every permission button opens the EXACT target screen or system popup directly!
                    onOpenAccessibility = {
                        runCatching { startActivity(Permissions.accessibilitySettings(this)) }
                    },
                    onOpenOverlay = {
                        runCatching { startActivity(Permissions.overlaySettings(this)) }
                    },
                    onOpenMediaListener = {
                        runCatching { startActivity(Permissions.notificationListenerSettings(this)) }
                    },
                    onRequestLocation = {
                        singleGroupLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                    },
                    onRequestContacts = {
                        singleGroupLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS))
                    },
                    onRequestCallPermissions = ::requestCallPermissionGroup,
                    onRequestNotifications = ::requestNotificationsOrOpenExact,
                    onRequestMicrophone = {
                        startListeningAfterMicGrant = false
                        singleGroupLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                    },
                    onRequestBluetooth = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            singleGroupLauncher.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT))
                        }
                    },
                    onOpenAppDetails = { runCatching { startActivity(Permissions.appDetails(this)) } },
                    onPickWallpaper = { wallpaperLauncher.launch(arrayOf("image/*")) },
                    onClearWallpaper = ::removeCustomWallpaper,
                    onLaunchQuickApp = { app, view, rect ->
                        CallManager.clearDialerSuppression()
                        if (QuickApps.launch(this, app, sourceView = view, sourceRect = rect)) {
                            SplitBubbleService.show(this)
                        } else {
                            Toast.makeText(
                                this,
                                "Chưa cài ứng dụng ${app.label} trên điện thoại",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                    onLaunchInstalledApp = { app, view, rect ->
                        CallManager.clearDialerSuppression()
                        if (AppCatalog.launchPackage(this, app.packageName, view, rect)) {
                            SplitBubbleService.show(this)
                        } else {
                            Toast.makeText(this, "Không thể mở ${app.label}", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onOpenNativeMaps = { dest ->
                        CallManager.clearDialerSuppression()
                        if (dest != null) {
                            startGoogleMapsNavigation(dest)
                        } else {
                            val mapsApp = QuickApps.all.first { it.id == "maps" }
                            if (QuickApps.launch(this, mapsApp)) {
                                SplitBubbleService.show(this)
                            } else {
                                Toast.makeText(this, "Chưa cài Google Maps trên điện thoại", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onCallDirectly = ::startInAppCall,
                    onOpenDialpad = {
                        CallManager.clearDialerSuppression()
                        if (!ContactsRepository.openInDialer(this, null)) {
                            Toast.makeText(this, "Không mở được ứng dụng Gọi điện", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onEndCall = {
                        if (!CallManager.endCall(this) && !Permissions.hasAnswerCallsPermission(this)) {
                            requestCallPermissionGroup()
                        }
                    },
                    onAnswerCall = { CallManager.answerCall(this) },
                    onToggleCallMute = { CallManager.toggleMute(this) },
                    onToggleCallSpeaker = { CallManager.toggleSpeaker(this) },
                    onMediaPlayPause = { MediaHub.playPause(this) },
                    onMediaNext = { MediaHub.skipNext(this) },
                    onMediaPrevious = { MediaHub.skipPrevious(this) },
                    onMediaSeekTo = { MediaHub.seekTo(it) },
                    onOpenMediaApp = {
                        CallManager.clearDialerSuppression()
                        if (MediaHub.openSourceApp(this) != null) {
                            SplitBubbleService.show(this)
                        } else {
                            Toast.makeText(this, "Chưa tìm thấy ứng dụng nghe nhạc trên máy", Toast.LENGTH_SHORT).show()
                        }
                    },
                )
            }
        }

        handleIncomingIntent(intent)
        runFirstLaunchPermissionFlowIfNeeded()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (CarAudioRouter.handleHardwareKey(this, event)) return true
        return super.dispatchKeyEvent(event)
    }

    override fun onResume() {
        super.onResume()
        CallManager.onHostVisibilityChanged(this, foreground = true)
        SplitBubbleService.hide(this)
        refreshPermissions()
        if (permissions.phoneState) CallManager.ensureListening(this)
        CarAudioRouter.syncVolumes(this)
        CarAudioRouter.ensureCarAudioRouting(this)
        MediaHub.refreshDirect(this)
        MediaBridgeService.requestRefresh(this)
        if (installedApps.isEmpty()) loadInstalledApps()
        if (permissions.contacts && contacts.isEmpty()) loadContacts()
    }

    override fun onPause() {
        super.onPause()
        CallManager.onHostVisibilityChanged(this, foreground = false)
    }

    override fun onDestroy() {
        CallManager.detachHost(this)
        super.onDestroy()
    }

    private fun refreshPermissions() {
        permissions = Permissions.snapshot(this)
    }

    /** Case 1: On first open, immediately pop up ALL Android runtime permissions in-app! */
    private fun runFirstLaunchPermissionFlowIfNeeded() {
        if (Prefs.firstLaunchPermissionsAsked.value) return
        Prefs.firstLaunchPermissionsAsked.set(true)
        val missing = collectMissingRuntimePermissions()
        if (missing.isNotEmpty()) {
            allRuntimeLauncher.launch(missing.toTypedArray())
        } else if (!permissions.overlay || !permissions.mediaListener || !permissions.touch) {
            showOnboarding = true
        }
    }

    private fun requestAllMissingRuntimePermissions() {
        val missing = collectMissingRuntimePermissions()
        if (missing.isNotEmpty()) {
            allRuntimeLauncher.launch(missing.toTypedArray())
        } else {
            Toast.makeText(this, "Đã cấp đủ các quyền cơ bản", Toast.LENGTH_SHORT).show()
        }
    }

    private fun collectMissingRuntimePermissions(): List<String> = buildList {
        if (!Permissions.hasLocationPermission(this@MainActivity)) {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
        if (!Permissions.hasContactsPermission(this@MainActivity)) {
            add(Manifest.permission.READ_CONTACTS)
        }
        if (!Permissions.hasCallPhonePermission(this@MainActivity)) {
            add(Manifest.permission.CALL_PHONE)
        }
        if (!Permissions.hasPhoneStatePermission(this@MainActivity)) {
            add(Manifest.permission.READ_PHONE_STATE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !Permissions.hasAnswerCallsPermission(this@MainActivity)
        ) {
            add(Manifest.permission.ANSWER_PHONE_CALLS)
        }
        if (!Permissions.hasMicrophonePermission(this@MainActivity)) {
            add(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !Permissions.hasNotificationPermission(this@MainActivity)
        ) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            !Permissions.hasBluetoothPermission(this@MainActivity)
        ) {
            add(Manifest.permission.BLUETOOTH_CONNECT)
        }
    }

    private fun requestCallPermissionGroup() {
        val perms = buildList {
            add(Manifest.permission.CALL_PHONE)
            add(Manifest.permission.READ_PHONE_STATE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                add(Manifest.permission.ANSWER_PHONE_CALLS)
            }
        }
        callPermissionsLauncher.launch(perms.toTypedArray())
    }

    private fun requestNotificationsOrOpenExact() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!Permissions.hasNotificationPermission(this)) {
                singleGroupLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
            } else {
                runCatching { startActivity(Permissions.appNotificationSettings(this)) }
            }
        } else {
            runCatching { startActivity(Permissions.appNotificationSettings(this)) }
        }
    }

    private fun loadInstalledApps() {
        lifecycleScope.launch {
            installedApps = withContext(Dispatchers.IO) { AppCatalog.installedApps(this@MainActivity) }
        }
    }

    private fun loadContacts() {
        if (!Permissions.hasContactsPermission(this)) return
        lifecycleScope.launch {
            contacts = ContactsRepository.loadAll(this@MainActivity)
        }
    }

    /** Places the call immediately and keeps Everest Box in front with the Car Call Bar! */
    private fun startInAppCall(number: String, displayName: String?) {
        if (Permissions.hasCallPhonePermission(this)) {
            if (!CallManager.startCall(this, number, displayName)) {
                Toast.makeText(this, "Không thể thực hiện cuộc gọi", Toast.LENGTH_SHORT).show()
            }
        } else {
            pendingDirectCall = number to displayName
            requestCallPermissionGroup()
        }
    }

    private fun saveWallpaperFromUri(uri: Uri) {
        lifecycleScope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                        ?: return@runCatching null
                    val maxSide = 1920f
                    val scale = max(raw.width, raw.height).let { if (it > maxSide) maxSide / it else 1f }
                    val bmp = if (scale < 1f) {
                        Bitmap.createScaledBitmap(
                            raw,
                            (raw.width * scale).toInt().coerceAtLeast(1),
                            (raw.height * scale).toInt().coerceAtLeast(1),
                            true,
                        ).also { raw.recycle() }
                    } else raw

                    val dest = File(filesDir, "everest_wallpaper_${System.currentTimeMillis()}.jpg")
                    filesDir.listFiles { f -> f.name.startsWith("everest_wallpaper_") }
                        ?.forEach { runCatching { it.delete() } }
                    FileOutputStream(dest).use { out ->
                        bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                    }
                    bmp.recycle()
                    dest.absolutePath
                }.getOrNull()
            }
            if (savedPath != null) {
                Prefs.bgWallpaperPath.set(savedPath)
                Toast.makeText(this@MainActivity, "Đã áp dụng ảnh nền mới", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this@MainActivity, "Không thể đọc ảnh đã chọn", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun removeCustomWallpaper() {
        val old = Prefs.bgWallpaperPath.value
        Prefs.bgWallpaperPath.set("")
        if (old.isNotBlank()) runCatching { File(old).delete() }
    }

    private fun openVoiceAndListen() {
        if (Permissions.hasMicrophonePermission(this)) {
            voiceSheetOpen = true
            VoiceController.startListening(this)
        } else {
            startListeningAfterMicGrant = true
            microphoneLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun startGoogleMapsNavigation(dest: MapPlace) {
        val mapsPkg = QuickApps.resolve(this, QuickApps.all.first { it.id == "maps" })?.packageName
        if (mapsPkg == null) {
            Toast.makeText(this, "Chưa cài Google Maps trên điện thoại", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = Uri.parse("google.navigation:q=${dest.lat},${dest.lng}")
        val intent = Intent(Intent.ACTION_VIEW, uri)
            .setPackage(mapsPkg)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { startActivity(intent) }.isSuccess) {
            SplitBubbleService.show(this)
        } else {
            Toast.makeText(this, "Không thể bắt đầu dẫn đường tới ${dest.name}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(SplitBubbleService.EXTRA_OPEN_MULTI_SPLIT, false) == true) {
            intent.removeExtra(SplitBubbleService.EXTRA_OPEN_MULTI_SPLIT)
            multiSplitSheetOpen = true
        }
        if (intent?.getBooleanExtra(EXTRA_AUTOSTART, false) == true &&
            MirrorHub.status.value is MirrorStatus.Idle
        ) {
            intent.removeExtra(EXTRA_AUTOSTART)
            requestScreenCapture()
        }
    }

    private fun toggleStream() {
        when (MirrorHub.status.value) {
            MirrorStatus.Idle -> requestScreenCapture()
            MirrorStatus.Starting, is MirrorStatus.Live -> ProjectionService.stop()
        }
    }

    private fun requestScreenCapture() {
        val mpm = getSystemService(MediaProjectionManager::class.java)
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            mpm.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
        } else {
            mpm.createScreenCaptureIntent()
        }
        captureLauncher.launch(intent)
    }

    companion object {
        const val EXTRA_AUTOSTART = "autostart"
    }
}
