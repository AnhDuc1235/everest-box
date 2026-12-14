package com.everest.box.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.view.View
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.everest.box.car.CarConnectionMonitor
import com.everest.box.car.CarLinkKind
import com.everest.box.car.CarLinkState
import com.everest.box.core.CallManager
import com.everest.box.core.InstalledApp
import com.everest.box.core.MapPlace
import com.everest.box.core.MirrorHub
import com.everest.box.core.PermissionSnapshot
import com.everest.box.core.PhoneContact
import com.everest.box.core.Prefs
import com.everest.box.core.QuickApp
import com.everest.box.core.QuickApps
import com.everest.box.media.MediaHub
import com.everest.box.ui.components.ActiveCallBar
import com.everest.box.ui.components.AppPickerSheet
import com.everest.box.ui.components.BackgroundPickerSheet
import com.everest.box.ui.components.BackgroundThemes
import com.everest.box.ui.components.ConnectionGuideSheet
import com.everest.box.ui.components.ContactsWidgetCard
import com.everest.box.ui.components.GlassCard
import com.everest.box.ui.components.IconBadge
import com.everest.box.ui.components.InstalledAppIcon
import com.everest.box.ui.components.LiveMapCard
import com.everest.box.ui.components.LocalWidgetBoxStyle
import com.everest.box.ui.components.MultiSplitSheet
import com.everest.box.ui.components.NowPlayingCard
import com.everest.box.ui.components.PermissionOnboardingDialog
import com.everest.box.ui.components.Ps4WaveBackdrop
import com.everest.box.ui.components.Ps5SilkBackdrop
import com.everest.box.ui.components.SettingsPermissionsSheet
import com.everest.box.ui.components.StatusPill
import com.everest.box.ui.components.VoiceCommandSheet
import com.everest.box.ui.components.bouncyClickable
import com.everest.box.ui.components.iosEntrance
import com.everest.box.ui.theme.Everest
import com.everest.box.voice.VoiceController
import com.everest.box.voice.VoiceUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun HomeScreen(
    permissions: PermissionSnapshot,
    installedApps: List<InstalledApp>,
    contacts: List<PhoneContact>,
    voiceSheetOpen: Boolean,
    multiSplitSheetOpen: Boolean,
    showOnboarding: Boolean,
    onDismissOnboarding: () -> Unit,
    onOpenMultiSplit: () -> Unit,
    onDismissMultiSplit: () -> Unit,
    onLaunchMultiSplit: (Int, List<String>) -> Unit,
    onRequestAllRuntimePermissions: () -> Unit,
    onOpenVoice: () -> Unit,
    onDismissVoice: () -> Unit,
    onToggleVoiceListen: () -> Unit,
    onRunVoiceSample: (String) -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenOverlay: () -> Unit,
    onOpenMediaListener: () -> Unit,
    onRequestLocation: () -> Unit,
    onRequestContacts: () -> Unit,
    onRequestCallPermissions: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestMicrophone: () -> Unit,
    onRequestBluetooth: () -> Unit,
    onOpenAppDetails: () -> Unit,
    onPickWallpaper: () -> Unit,
    onClearWallpaper: () -> Unit,
    onLaunchQuickApp: (QuickApp, View?, Rect?) -> Unit,
    onLaunchInstalledApp: (InstalledApp, View?, Rect?) -> Unit,
    onOpenNativeMaps: (MapPlace?) -> Unit,
    onCallDirectly: (String, String?) -> Unit,
    onOpenDialpad: () -> Unit,
    onEndCall: () -> Unit,
    onAnswerCall: () -> Unit,
    onToggleCallMute: () -> Unit,
    onToggleCallSpeaker: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaSeekTo: (Long) -> Unit,
    onOpenMediaApp: () -> Unit,
) {
    val context = LocalContext.current
    val carConnected by MirrorHub.carDisplay.collectAsStateWithLifecycle()
    val voiceState by VoiceController.state.collectAsStateWithLifecycle()
    val mediaState by MediaHub.state.collectAsStateWithLifecycle()
    val callState by CallManager.state.collectAsStateWithLifecycle()

    val pinnedPackages by Prefs.pinnedPackages.flow.collectAsStateWithLifecycle()
    val keepScreenOn by Prefs.keepScreenOn.flow.collectAsStateWithLifecycle()
    val forceLandscape by Prefs.forceLandscape.flow.collectAsStateWithLifecycle()
    val invertScroll by Prefs.invertScroll.flow.collectAsStateWithLifecycle()
    val roundedCorners by Prefs.roundedCorners.flow.collectAsStateWithLifecycle()
    val autoOpenOnCarConnect by Prefs.autoOpenOnCarConnect.flow.collectAsStateWithLifecycle()
    val quality by Prefs.quality.flow.collectAsStateWithLifecycle()

    val bgThemeId by Prefs.bgThemeId.flow.collectAsStateWithLifecycle()
    val bgCustomColor by Prefs.bgCustomColor.flow.collectAsStateWithLifecycle()
    val bgWallpaperPath by Prefs.bgWallpaperPath.flow.collectAsStateWithLifecycle()
    val bgWallpaperDim by Prefs.bgWallpaperDim.flow.collectAsStateWithLifecycle()
    val bgWallpaperScaleMode by Prefs.bgWallpaperScaleMode.flow.collectAsStateWithLifecycle()
    val bgWallpaperZoom by Prefs.bgWallpaperZoom.flow.collectAsStateWithLifecycle()
    val bgWallpaperOffsetX by Prefs.bgWallpaperOffsetX.flow.collectAsStateWithLifecycle()
    val bgWallpaperOffsetY by Prefs.bgWallpaperOffsetY.flow.collectAsStateWithLifecycle()

    val cardThemeId by Prefs.cardThemeId.flow.collectAsStateWithLifecycle()
    val cardCustomColor by Prefs.cardCustomColor.flow.collectAsStateWithLifecycle()
    val cardOpacity by Prefs.cardOpacity.flow.collectAsStateWithLifecycle()

    var carLink by remember { mutableStateOf(CarLinkState(CarLinkKind.STANDBY, "Sẵn sàng kết nối xe")) }
    LaunchedEffect(carConnected, permissions.bluetooth) {
        while (true) {
            carLink = withContext(Dispatchers.IO) { CarConnectionMonitor.current(context) }
            delay(5000L)
        }
    }

    var showGuide by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showAppearance by remember { mutableStateOf(false) }
    var showAppPicker by remember { mutableStateOf(false) }

    val pinnedInstalled = remember(pinnedPackages, installedApps) {
        val byPkg = installedApps.associateBy { it.packageName }
        pinnedPackages.mapNotNull { byPkg[it] }
    }

    val widgetBoxStyle = remember(cardThemeId, cardCustomColor, cardOpacity) {
        BackgroundThemes.resolveCardStyle(cardThemeId, cardCustomColor, cardOpacity)
    }

    CompositionLocalProvider(LocalWidgetBoxStyle provides widgetBoxStyle) {
        Box(Modifier.fillMaxSize()) {
            CustomDashboardBackdrop(
                themeId = bgThemeId,
                customArgb = bgCustomColor,
                wallpaperPath = bgWallpaperPath,
                wallpaperDim = bgWallpaperDim,
                wallpaperScaleMode = bgWallpaperScaleMode,
                wallpaperZoom = bgWallpaperZoom,
                wallpaperOffsetX = bgWallpaperOffsetX,
                wallpaperOffsetY = bgWallpaperOffsetY,
            )

            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                val isWide = maxWidth >= 680.dp
                val heroHeight = if (isWide) 320.dp else 284.dp

                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = if (isWide) 24.dp else 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    TopHeader(
                        carLink = carLink,
                        missingPermissions = permissions.missingEssentialCount,
                        onOpenVoice = onOpenVoice,
                        onOpenAppearance = { showAppearance = true },
                        onOpenSettings = { showSettings = true },
                        onOpenGuide = { showGuide = true },
                    )

                    // Hero row: Live Google Map (left) + iOS Now Playing Media Box (right)
                    if (isWide) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            LiveMapCard(
                                hasLocationPermission = permissions.location,
                                onRequestLocation = onRequestLocation,
                                onOpenNativeMaps = onOpenNativeMaps,
                                onVoiceNavigate = onOpenVoice,
                                height = heroHeight,
                                modifier = Modifier
                                    .weight(1.22f)
                                    .iosEntrance(delayMs = 30L),
                            )
                            NowPlayingCard(
                                media = mediaState,
                                hasMediaListenerPermission = permissions.mediaListener,
                                onPlayPause = onMediaPlayPause,
                                onNext = onMediaNext,
                                onPrevious = onMediaPrevious,
                                onSeekTo = onMediaSeekTo,
                                onOpenMediaApp = onOpenMediaApp,
                                onRequestMediaListener = onOpenMediaListener,
                                height = heroHeight,
                                modifier = Modifier
                                    .weight(1f)
                                    .iosEntrance(delayMs = 90L),
                            )
                        }

                        // Row 2: Voice + Real-Icon Apps Grid (left) | Direct-Call Contacts (right)
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(
                                Modifier
                                    .weight(1.1f)
                                    .iosEntrance(delayMs = 150L),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                VoiceAssistantCard(voiceState = voiceState, onOpenVoice = onOpenVoice)
                                QuickAppsSection(
                                    pinnedApps = pinnedInstalled,
                                    onLaunchQuickApp = onLaunchQuickApp,
                                    onLaunchInstalledApp = onLaunchInstalledApp,
                                    onAddApp = { showAppPicker = true },
                                    onRemovePinned = { Prefs.removePinnedPackage(it.packageName) },
                                )
                            }
                            Column(
                                Modifier
                                    .weight(1f)
                                    .iosEntrance(delayMs = 210L),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                ContactsWidgetCard(
                                    contacts = contacts,
                                    hasContactsPermission = permissions.contacts,
                                    onRequestContactsPermission = onRequestContacts,
                                    onCallDirectly = { num ->
                                        val match = contacts.firstOrNull { it.cleanNumber == num }
                                        onCallDirectly(num, match?.name)
                                    },
                                    onOpenDialpad = onOpenDialpad,
                                )
                            }
                        }
                    } else {
                        LiveMapCard(
                            hasLocationPermission = permissions.location,
                            onRequestLocation = onRequestLocation,
                            onOpenNativeMaps = onOpenNativeMaps,
                            onVoiceNavigate = onOpenVoice,
                            height = heroHeight,
                            modifier = Modifier.iosEntrance(delayMs = 30L),
                        )
                        NowPlayingCard(
                            media = mediaState,
                            hasMediaListenerPermission = permissions.mediaListener,
                            onPlayPause = onMediaPlayPause,
                            onNext = onMediaNext,
                            onPrevious = onMediaPrevious,
                            onSeekTo = onMediaSeekTo,
                            onOpenMediaApp = onOpenMediaApp,
                            onRequestMediaListener = onOpenMediaListener,
                            height = 286.dp,
                            modifier = Modifier.iosEntrance(delayMs = 90L),
                        )
                        VoiceAssistantCard(
                            voiceState = voiceState,
                            onOpenVoice = onOpenVoice,
                            modifier = Modifier.iosEntrance(delayMs = 140L),
                        )
                        QuickAppsSection(
                            pinnedApps = pinnedInstalled,
                            onLaunchQuickApp = onLaunchQuickApp,
                            onLaunchInstalledApp = onLaunchInstalledApp,
                            onAddApp = { showAppPicker = true },
                            onRemovePinned = { Prefs.removePinnedPackage(it.packageName) },
                            modifier = Modifier.iosEntrance(delayMs = 190L),
                        )
                        ContactsWidgetCard(
                            contacts = contacts,
                            hasContactsPermission = permissions.contacts,
                            onRequestContactsPermission = onRequestContacts,
                            onCallDirectly = { num ->
                                val match = contacts.firstOrNull { it.cleanNumber == num }
                                onCallDirectly(num, match?.name)
                            },
                            onOpenDialpad = onOpenDialpad,
                            modifier = Modifier.iosEntrance(delayMs = 240L),
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                }

                // Pinned iOS Dynamic Island Active Call Bar — ALWAYS visible at top even when scrolled down!
                ActiveCallBar(
                    callState = callState,
                    onEndCall = onEndCall,
                    onAnswerCall = onAnswerCall,
                    onToggleMute = onToggleCallMute,
                    onToggleSpeaker = onToggleCallSpeaker,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = if (isWide) 24.dp else 16.dp, vertical = 8.dp),
                )
            }
        }

        if (showGuide) {
            ConnectionGuideSheet(
                onOpenAppDetails = {
                    showGuide = false
                    onOpenAppDetails()
                },
                onDismiss = { showGuide = false },
            )
        }

        if (showAppearance) {
            BackgroundPickerSheet(
                themeId = bgThemeId,
                customArgb = bgCustomColor,
                wallpaperPath = bgWallpaperPath,
                wallpaperDim = bgWallpaperDim,
                cardThemeId = cardThemeId,
                cardCustomArgb = cardCustomColor,
                cardOpacity = cardOpacity,
                onPickWallpaper = onPickWallpaper,
                onClearWallpaper = onClearWallpaper,
                onDismiss = { showAppearance = false },
            )
        }

        if (showSettings) {
            SettingsPermissionsSheet(
                permissions = permissions,
                quality = quality,
                autoOpenOnCarConnect = autoOpenOnCarConnect,
                roundedCorners = roundedCorners,
                forceLandscape = forceLandscape,
                keepScreenOn = keepScreenOn,
                invertScroll = invertScroll,
                onOpenAppearance = { showAppearance = true },
                onOpenMultiSplit = onOpenMultiSplit,
                onOpenAppDetails = onOpenAppDetails,
                onOpenAccessibility = onOpenAccessibility,
                onOpenOverlay = onOpenOverlay,
                onOpenMediaListener = onOpenMediaListener,
                onRequestLocation = onRequestLocation,
                onRequestContacts = onRequestContacts,
                onRequestCallPermissions = onRequestCallPermissions,
                onRequestMicrophone = onRequestMicrophone,
                onRequestBluetooth = onRequestBluetooth,
                onRequestNotifications = onRequestNotifications,
                onDismiss = { showSettings = false },
            )
        }

        if (multiSplitSheetOpen) {
            MultiSplitSheet(
                installedApps = installedApps,
                hasAccessibility = permissions.touch,
                onLaunchMultiSplit = onLaunchMultiSplit,
                onOpenAccessibility = onOpenAccessibility,
                onDismiss = onDismissMultiSplit,
            )
        }

        if (voiceSheetOpen) {
            // Auto-close the voice sheet cleanly after successful execution so user sees Nav HUD / Call Bar!
            LaunchedEffect(voiceState) {
                val done = voiceState as? VoiceUiState.Done
                if (done != null && done.success) {
                    delay(1100L)
                    onDismissVoice()
                }
            }
            VoiceCommandSheet(
                state = voiceState,
                onToggleListen = onToggleVoiceListen,
                onRunSample = onRunVoiceSample,
                onDismiss = onDismissVoice,
            )
        }

        if (showAppPicker) {
            AppPickerSheet(
                title = "Thêm ứng dụng lên xe",
                subtitle = "Chọn các ứng dụng đã cài trên điện thoại để ghim vào bảng Ứng dụng trên xe",
                installedApps = installedApps,
                selectedPackages = pinnedPackages.toSet(),
                singleSelect = false,
                onToggleApp = { app ->
                    if (app.packageName in pinnedPackages) Prefs.removePinnedPackage(app.packageName)
                    else Prefs.addPinnedPackage(app.packageName)
                },
                onDismiss = { showAppPicker = false },
            )
        }

        if (showOnboarding) {
            PermissionOnboardingDialog(
                permissions = permissions,
                onOpenAppInfo = onOpenAppDetails,
                onOpenOverlay = onOpenOverlay,
                onOpenMediaListener = onOpenMediaListener,
                onOpenAccessibility = onOpenAccessibility,
                onRequestMissingRuntime = onRequestAllRuntimePermissions,
                onDismiss = onDismissOnboarding,
            )
        }
    }
}

@Composable
private fun CustomDashboardBackdrop(
    themeId: String,
    customArgb: Int,
    wallpaperPath: String,
    wallpaperDim: Float,
    wallpaperScaleMode: String,
    wallpaperZoom: Float,
    wallpaperOffsetX: Float,
    wallpaperOffsetY: Float,
) {
    val wallpaperBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = wallpaperPath) {
        value = if (wallpaperPath.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                File(wallpaperPath).takeIf { it.exists() }?.let { file ->
                    val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
                    runCatching { BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap() }.getOrNull()
                }
            }
        }
    }

    val bmp = wallpaperBitmap
    if (bmp != null) {
        val contentScale = when (wallpaperScaleMode) {
            "fit" -> ContentScale.Fit
            else -> ContentScale.Crop
        }
        val zoom = if (wallpaperScaleMode == "custom") wallpaperZoom.coerceIn(1f, 3f) else 1f
        val ox = if (wallpaperScaleMode == "custom") wallpaperOffsetX.coerceIn(-1f, 1f) else 0f
        val oy = if (wallpaperScaleMode == "custom") wallpaperOffsetY.coerceIn(-1f, 1f) else 0f

        Box(Modifier.fillMaxSize().background(Color(0xFF040B1A))) {
            Image(
                bitmap = bmp,
                contentDescription = null,
                contentScale = contentScale,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        translationX = ox * size.width * 0.45f
                        translationY = oy * size.height * 0.45f
                    },
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = wallpaperDim.coerceIn(0.10f, 0.85f))),
            )
        }
    } else if (themeId == "ps4_wave") {
        Ps4WaveBackdrop(Modifier.fillMaxSize())
    } else if (themeId == "ps5_silk") {
        Ps5SilkBackdrop(Modifier.fillMaxSize())
    } else {
        val theme = remember(themeId, customArgb) { BackgroundThemes.resolveColors(themeId, customArgb) }
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(theme.top, theme.mid, theme.bottom),
                ),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(theme.glow.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(size.width * 0.12f, size.height * 0.04f),
                    radius = size.maxDimension * 0.65f,
                ),
                radius = size.maxDimension * 0.65f,
                center = Offset(size.width * 0.12f, size.height * 0.04f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(theme.top.copy(alpha = 0.35f), Color.Transparent),
                    center = Offset(size.width * 0.92f, size.height * 0.45f),
                    radius = size.maxDimension * 0.55f,
                ),
                radius = size.maxDimension * 0.55f,
                center = Offset(size.width * 0.92f, size.height * 0.45f),
            )
        }
    }
}

@Composable
private fun TopHeader(
    carLink: CarLinkState,
    missingPermissions: Int,
    onOpenVoice: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGuide: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .iosEntrance(delayMs = 0L),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text("EVEREST BOX", style = MaterialTheme.typography.labelSmall, color = Everest.Sky)
            Text(
                "Car Dashboard",
                style = MaterialTheme.typography.headlineSmall,
                color = Everest.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Sleek iOS live Car Link badge (Bluetooth / USB / Android Auto — NO record button!)
        val (badgeColor, badgeIcon) = when (carLink.kind) {
            CarLinkKind.ANDROID_AUTO -> Everest.Success to Icons.Rounded.DirectionsCar
            CarLinkKind.BLUETOOTH -> Everest.Sky to Icons.Rounded.BluetoothConnected
            CarLinkKind.USB -> Everest.Success to Icons.Rounded.Usb
            CarLinkKind.STANDBY -> Everest.TextSecondary to Icons.Rounded.DirectionsCar
        }
        Row(
            Modifier
                .height(36.dp)
                .bouncyClickable(onClick = onOpenGuide)
                .clip(CircleShape)
                .background(badgeColor.copy(alpha = 0.16f))
                .border(1.dp, badgeColor.copy(alpha = 0.32f), CircleShape)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(badgeIcon, contentDescription = null, tint = badgeColor, modifier = Modifier.size(16.dp))
            Text(
                carLink.label,
                style = MaterialTheme.typography.labelMedium,
                color = if (carLink.kind == CarLinkKind.STANDBY) Color.White.copy(alpha = 0.85f) else badgeColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        CircleAction(Icons.Rounded.Mic, "Giọng nói", accent = Color(0xFF38BDF8), onClick = onOpenVoice)
        CircleAction(Icons.Rounded.Palette, "Hình nền & Màu Box", accent = Color(0xFFC084FC), onClick = onOpenAppearance)
        CircleAction(
            icon = Icons.Rounded.Settings,
            description = "Cài đặt & Quyền",
            accent = Color(0xFF60A5FA),
            showBadge = missingPermissions > 0,
            onClick = onOpenSettings,
        )
        CircleAction(Icons.AutoMirrored.Rounded.HelpOutline, "Hướng dẫn", accent = Color(0xFF34D399), onClick = onOpenGuide)
    }
}

@Composable
private fun CircleAction(
    icon: ImageVector,
    description: String,
    accent: Color = Everest.Sky,
    showBadge: Boolean = false,
    onClick: () -> Unit,
) {
    val boxStyle = LocalWidgetBoxStyle.current
    val baseAlpha = (boxStyle.opacity + 0.10f).coerceIn(0.16f, 0.52f)
    Box(
        Modifier
            .size(40.dp)
            .bouncyClickable(pressedScale = 0.88f, onClick = onClick)
            .shadow(8.dp, CircleShape, ambientColor = accent.copy(alpha = 0.45f), spotColor = Color.Black)
            .background(
                Brush.linearGradient(
                    listOf(
                        accent.copy(alpha = 0.30f),
                        boxStyle.tintColor.copy(alpha = baseAlpha),
                    ),
                ),
                CircleShape,
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.44f), Color.White.copy(alpha = 0.10f)),
                ),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(19.dp))
        if (showBadge) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(8.dp)
                    .background(Everest.Warning, CircleShape)
                    .border(1.dp, Color.White, CircleShape),
            )
        }
    }
}

@Composable
private fun VoiceAssistantCard(
    voiceState: VoiceUiState,
    onOpenVoice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listening = voiceState is VoiceUiState.Listening
    GlassCard(
        modifier.fillMaxWidth(),
        onClick = onOpenVoice,
        padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconBadge(
                icon = Icons.Rounded.Mic,
                tint = if (listening) Everest.Success else Everest.Sky,
                size = 40.dp,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (listening) "Đang nghe lệnh…" else "Ra lệnh bằng giọng nói",
                    style = MaterialTheme.typography.titleSmall,
                    color = Everest.TextPrimary,
                )
                Text(
                    "Nói \"Mở bài Sơn Tùng trên YouTube\", \"Gọi cho…\", \"Chỉ đường đến…\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = Everest.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            StatusPill(
                text = if (listening) "Đang nghe" else "Nói ngay",
                color = if (listening) Everest.Success else Everest.Sky,
                pulsing = listening,
            )
        }
    }
}

private sealed interface AppGridItem {
    data class Default(val app: QuickApp) : AppGridItem
    data class Pinned(val app: InstalledApp) : AppGridItem
    data object AddTile : AppGridItem
}

@Composable
private fun QuickAppsSection(
    pinnedApps: List<InstalledApp>,
    onLaunchQuickApp: (QuickApp, View?, Rect?) -> Unit,
    onLaunchInstalledApp: (InstalledApp, View?, Rect?) -> Unit,
    onAddApp: () -> Unit,
    onRemovePinned: (InstalledApp) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val hostView = LocalView.current
    var editing by remember { mutableStateOf(false) }

    val defaultPackages by produceState<Map<String, String?>>(initialValue = emptyMap()) {
        value = withContext(Dispatchers.IO) {
            QuickApps.all.associate { qa -> qa.id to QuickApps.resolvePackageName(context, qa) }
        }
    }

    // ONLY display installed native apps (never show icons for apps that aren't installed!)
    val items = remember(pinnedApps, defaultPackages) {
        buildList<AppGridItem> {
            QuickApps.all.forEach { qa ->
                if (defaultPackages[qa.id] != null) add(AppGridItem.Default(qa))
            }
            pinnedApps.forEach { add(AppGridItem.Pinned(it)) }
            add(AppGridItem.AddTile)
        }
    }

    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "ỨNG DỤNG TRÊN XE",
                style = MaterialTheme.typography.labelSmall,
                color = Everest.TextTertiary,
                modifier = Modifier.padding(start = 6.dp),
            )
            if (pinnedApps.isNotEmpty()) {
                Text(
                    if (editing) "Xong" else "Chỉnh sửa",
                    style = MaterialTheme.typography.labelMedium,
                    color = Everest.Sky,
                    modifier = Modifier
                        .bouncyClickable(onClick = { editing = !editing })
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }

        // Clean Apple iOS / CarPlay 4-column SpringBoard icon grid — ZERO rectangular boxes around icons!
        GlassCard(Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 14.dp, vertical = 18.dp)) {
            val cols = 4
            val rows = items.chunked(cols)
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowItems.forEach { item ->
                            when (item) {
                                is AppGridItem.Default -> {
                                    val resolvedPkg = defaultPackages[item.app.id]
                                    var iconRect by remember(item.app.id) { mutableStateOf<Rect?>(null) }
                                    Column(
                                        Modifier
                                            .weight(1f)
                                            .bouncyClickable(pressedScale = 0.90f, onClick = {
                                                onLaunchQuickApp(item.app, hostView, iconRect)
                                            }),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(7.dp),
                                    ) {
                                        Box(
                                            Modifier
                                                .onGloballyPositioned { coords ->
                                                    val b = coords.boundsInWindow()
                                                    iconRect = Rect(
                                                        b.left.roundToInt(),
                                                        b.top.roundToInt(),
                                                        b.right.roundToInt(),
                                                        b.bottom.roundToInt(),
                                                    )
                                                }
                                                .shadow(
                                                    elevation = 10.dp,
                                                    shape = RoundedCornerShape(16.dp),
                                                    ambientColor = Color.Black,
                                                    spotColor = Color.Black,
                                                ),
                                        ) {
                                            if (resolvedPkg != null) {
                                                InstalledAppIcon(resolvedPkg, size = 56.dp)
                                            } else {
                                                IconBadge(item.app.icon, item.app.tint, size = 56.dp)
                                            }
                                        }
                                        Text(
                                            item.app.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Everest.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                is AppGridItem.Pinned -> {
                                    var iconRect by remember(item.app.packageName) { mutableStateOf<Rect?>(null) }
                                    Column(
                                        Modifier
                                            .weight(1f)
                                            .bouncyClickable(
                                                pressedScale = 0.90f,
                                                onClick = {
                                                    if (editing) onRemovePinned(item.app)
                                                    else onLaunchInstalledApp(item.app, hostView, iconRect)
                                                },
                                            ),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(7.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Box(
                                                Modifier
                                                    .onGloballyPositioned { coords ->
                                                        val b = coords.boundsInWindow()
                                                        iconRect = Rect(
                                                            b.left.roundToInt(),
                                                            b.top.roundToInt(),
                                                            b.right.roundToInt(),
                                                            b.bottom.roundToInt(),
                                                        )
                                                    }
                                                    .shadow(
                                                        elevation = 10.dp,
                                                        shape = RoundedCornerShape(16.dp),
                                                        ambientColor = Color.Black,
                                                        spotColor = Color.Black,
                                                    ),
                                            ) {
                                                InstalledAppIcon(item.app.packageName, size = 56.dp)
                                            }
                                            if (editing) {
                                                Box(
                                                    Modifier
                                                        .align(Alignment.TopEnd)
                                                        .size(20.dp)
                                                        .background(Everest.Danger, CircleShape)
                                                        .border(1.5.dp, Color.White, CircleShape),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(Icons.Rounded.Close, contentDescription = "Xóa", tint = Color.White, modifier = Modifier.size(12.dp))
                                                }
                                            }
                                        }
                                        Text(
                                            item.app.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Everest.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                AppGridItem.AddTile -> {
                                    Column(
                                        Modifier
                                            .weight(1f)
                                            .bouncyClickable(pressedScale = 0.90f, onClick = onAddApp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(7.dp),
                                    ) {
                                        Box(
                                            Modifier
                                                .size(56.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(Color.White.copy(alpha = 0.14f))
                                                .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(16.dp)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = "Thêm app", tint = Color.White, modifier = Modifier.size(28.dp))
                                        }
                                        Text(
                                            "Thêm app",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Everest.Ice,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                        repeat(cols - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
