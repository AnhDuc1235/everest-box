package com.everest.box.ui.components

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.LruCache
import android.view.Surface
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RoundaboutRight
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Straight
import androidx.compose.material.icons.rounded.Streetview
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.TurnLeft
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.UTurnLeft
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.everest.box.core.MapGeocoder
import com.everest.box.core.MapNavHub
import com.everest.box.core.MapPlace
import com.everest.box.core.NavVoiceGuide
import com.everest.box.core.Prefs
import com.everest.box.core.RouteInfo
import com.everest.box.core.RouteStep
import com.everest.box.ui.theme.Everest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

private const val TILE_PX = 256

/** Base map styles (single-select, combinable with any multi-select MapDetailLayer). */
enum class MapBaseType(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val previewTop: Color,
    val previewBottom: Color,
    val nightFilter: Boolean,
) {
    DEFAULT("default", "Mặc định", Icons.Rounded.Map, Color(0xFF93C5FD), Color(0xFFDBEAFE), false),
    NIGHT("night", "Đêm", Icons.Rounded.DarkMode, Color(0xFF0E2954), Color(0xFF061630), true),
    SATELLITE("satellite", "Vệ tinh", Icons.Rounded.SatelliteAlt, Color(0xFF1F3B2C), Color(0xFF11221B), false),
    TERRAIN("terrain", "Địa hình", Icons.Rounded.Terrain, Color(0xFF6BA368), Color(0xFFA7C99E), false);

    companion object {
        fun fromId(id: String): MapBaseType = entries.firstOrNull { it.id == id } ?: NIGHT
    }
}

/** Combinable multi-select Google Maps detail overlays (user can enable multiple simultaneously!). */
enum class MapDetailLayer(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val accent: Color,
) {
    TRAFFIC("traffic", "Giao thông", Icons.Rounded.Traffic, Color(0xFF34C759)),
    TRANSIT("transit", "Phương tiện công cộng", Icons.Rounded.DirectionsTransit, Color(0xFF38BDF8)),
    BIKE("bike", "Đi xe đạp", Icons.AutoMirrored.Rounded.DirectionsBike, Color(0xFF10B981)),
    STREET_VIEW("streetview", "Chế độ xem Phố", Icons.Rounded.Streetview, Color(0xFFFFB020)),
    LABELS_3D("labels3d", "Toà nhà & Nhãn 3D", Icons.Rounded.Apartment, Color(0xFFA78BFA)),
}

/** Combines a base map type + multi-select detail set into a single crisp Google Maps tile spec. */
private data class CombinedMapSpec(
    val base: MapBaseType,
    val details: Set<String>,
) {
    val hasTraffic: Boolean get() = MapDetailLayer.TRAFFIC.id in details
    val hasTransit: Boolean get() = MapDetailLayer.TRANSIT.id in details
    val hasBike: Boolean get() = MapDetailLayer.BIKE.id in details
    val hasStreetView: Boolean get() = MapDetailLayer.STREET_VIEW.id in details
    val hasLabels3D: Boolean get() = MapDetailLayer.LABELS_3D.id in details

    val lyrsParam: String by lazy {
        val parts = ArrayList<String>(5)
        val hasOverlays = hasTraffic || hasTransit || hasBike
        when (base) {
            MapBaseType.DEFAULT, MapBaseType.NIGHT -> {
                parts += if (hasOverlays) "m@221097413" else "m"
            }
            MapBaseType.SATELLITE -> {
                val baseCode = if (hasLabels3D) "y" else "s"
                parts += if (hasOverlays) "$baseCode@221097413" else baseCode
            }
            MapBaseType.TERRAIN -> {
                parts += if (hasOverlays) "p@221097413" else "p"
                if (hasLabels3D) parts += "h"
            }
        }
        if (hasTraffic) parts += "traffic"
        if (hasTransit) parts += "transit"
        if (hasBike) parts += "bike"
        parts.joinToString(",")
    }

    val cachePrefix: String by lazy {
        val d = buildString {
            if (hasTraffic) append('T')
            if (hasTransit) append('P')
            if (hasBike) append('B')
            if (hasLabels3D) append('L')
        }.ifEmpty { "0" }
        "${base.id}_$d"
    }

    val allowDiskCache: Boolean get() = !hasTraffic
}

private object MapTileStore {
    @Volatile private var memory: LruCache<String, ImageBitmap>? = null
    private val inFlight = Collections.synchronizedSet(HashSet<String>())
    private val netGate = Semaphore(3)
    @Volatile private var cachedDir: File? = null

    private fun cache(context: Context): LruCache<String, ImageBitmap> {
        memory?.let { return it }
        val memClass = runCatching {
            context.getSystemService(ActivityManager::class.java)?.memoryClass ?: 192
        }.getOrDefault(192)
        val cap = if (memClass <= 192) 96 else 210
        return object : LruCache<String, ImageBitmap>(cap) {}.also { memory = it }
    }

    private fun tileDir(context: Context): File =
        cachedDir ?: File(context.cacheDir, "map_tiles_v3").apply { mkdirs() }.also { cachedDir = it }

    fun getCached(context: Context, key: String): ImageBitmap? = cache(context).get(key)

    fun readDiskSync(context: Context, allowDisk: Boolean, key: String): ImageBitmap? {
        val mem = cache(context)
        mem.get(key)?.let { return it }
        if (!allowDisk) return null
        val file = File(tileDir(context), "$key.png")
        if (!file.exists() || file.length() <= 100) return null
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = if (key.startsWith("sv_")) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565
        }
        return runCatching {
            BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()?.also {
                mem.put(key, it)
            }
        }.getOrNull()
    }

    suspend fun fetchBaseTile(
        context: Context,
        spec: CombinedMapSpec,
        z: Int,
        x: Int,
        y: Int,
    ): ImageBitmap? {
        val key = "${spec.cachePrefix}_${z}_${x}_$y"
        val mem = cache(context)
        mem.get(key)?.let { return it }
        if (!inFlight.add(key)) return null
        return try {
            withContext(Dispatchers.IO) {
                if (spec.allowDiskCache) {
                    readDiskSync(context, true, key)?.let { return@withContext it }
                }
                netGate.withPermit {
                    mem.get(key)?.let { return@withPermit it }
                    val server = (x + y) and 3
                    val urls = listOf(
                        "https://mt$server.google.com/vt?lyrs=${spec.lyrsParam}&hl=vi&x=$x&y=$y&z=$z",
                        "https://a.basemaps.cartocdn.com/rastertiles/voyager/$z/$x/$y.png",
                    )
                    val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
                    val file = File(tileDir(context), "$key.png")
                    for (u in urls) {
                        val bytes = download(u) ?: continue
                        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: continue
                        if (spec.allowDiskCache) runCatching { file.writeBytes(bytes) }
                        val img = bmp.asImageBitmap()
                        mem.put(key, img)
                        return@withPermit img
                    }
                    null
                }
            }
        } finally {
            inFlight.remove(key)
        }
    }

    suspend fun fetchStreetViewTile(context: Context, z: Int, x: Int, y: Int): ImageBitmap? {
        val key = "sv_${z}_${x}_$y"
        val mem = cache(context)
        mem.get(key)?.let { return it }
        if (!inFlight.add(key)) return null
        return try {
            withContext(Dispatchers.IO) {
                readDiskSync(context, true, key)?.let { return@withContext it }
                netGate.withPermit {
                    mem.get(key)?.let { return@withPermit it }
                    val server = (x + y) and 3
                    val url = "https://mt$server.google.com/vt?lyrs=svv|cb_client:apiv3&style=40,18&x=$x&y=$y&z=$z"
                    val bytes = download(url) ?: return@withPermit null
                    if (bytes.size <= 100) return@withPermit null
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withPermit null
                    runCatching { File(tileDir(context), "$key.png").writeBytes(bytes) }
                    val img = bmp.asImageBitmap()
                    mem.put(key, img)
                    img
                }
            }
        } finally {
            inFlight.remove(key)
        }
    }

    private fun download(url: String): ByteArray? = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) EverestBox/1.0")
            setRequestProperty("Accept", "image/png,image/*;q=0.9,*/*;q=0.8")
            setRequestProperty("Connection", "keep-alive")
        }
        try {
            if (conn.responseCode == 200) conn.inputStream.use { it.readBytes() } else null
        } finally {
            conn.disconnect()
        }
    }.getOrNull()
}

private val NIGHT_MAP_FILTER = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.52f, -1.29f, -0.13f, 0f, 240f,
            -0.38f, -0.39f, -0.13f, 0f, 248f,
            -0.38f, -1.29f, 0.77f, 0f, 266f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

private val GMAPS_TEAL = Color(0xFF005B4F)
private val GMAPS_TEAL_DARK = Color(0xFF00473D)
private val GMAPS_ROUTE_BLUE = Color(0xFF4F46E5)
private val GMAPS_ROUTE_BORDER = Color(0xFF1E1B4B)

/**
 * Persistent in-memory map & active-navigation session state that survives Landscape <-> Portrait
 * screen rotations and split-screen layout switches without ever resetting the map or active trip.
 */
private object MapSessionState {
    var centerLat by mutableDoubleStateOf(21.0285)
    var centerLng by mutableDoubleStateOf(105.8542)
    var userLat by mutableDoubleStateOf(21.0285)
    var userLng by mutableDoubleStateOf(105.8542)
    var hasInitialFix by mutableStateOf(false)
    var speedKmh by mutableIntStateOf(-1)
    var followUser by mutableStateOf(true)
    var zoomFloat by mutableDoubleStateOf(16.0)
    /** Map canvas rotation in degrees (negative of car's heading azimuth so travel direction points UP). */
    var bearingDeg by mutableFloatStateOf(0f)
    /** Car's real geographic heading azimuth in degrees [0..360), 0 = North, 90 = East. */
    var carHeadingDeg by mutableFloatStateOf(0f)
    var overviewMode by mutableStateOf(false)
    var selectedDest by mutableStateOf<MapPlace?>(null)
    var navigating by mutableStateOf(false)
    var routeInfo by mutableStateOf<RouteInfo?>(null)
    var routeDestKey by mutableStateOf("")
    var loadingRoute by mutableStateOf(false)
    var lastSpokenStepKey by mutableStateOf("")

    // Tracking state for smooth GPS + compass heading fusion
    var lastGpsFixRealtime = 0L
    var lastGpsHeadingRealtime = 0L
    var lastTrackLat = Double.NaN
    var lastTrackLng = Double.NaN

    fun applySmoothedHeading(targetHeadingDeg: Float, alpha: Float, minDeltaDeg: Float = 1.5f) {
        val normHeading = ((targetHeadingDeg % 360f) + 360f) % 360f
        carHeadingDeg = normHeading
        if (!followUser || overviewMode || !navigating) return
        val targetMapRot = -normHeading
        val diff = ((targetMapRot - bearingDeg + 540f) % 360f) - 180f
        if (abs(diff) < minDeltaDeg) return
        bearingDeg = ((bearingDeg + diff * alpha) % 360f)
    }
}

/**
 * Native Google Maps widget with in-box Google Maps Navigation HUD:
 *  - State persists cleanly in [MapSessionState] so rotating Portrait <-> Landscape NEVER resets
 *    your map position, destination, route, or active turn-by-turn navigation.
 *  - 3-source heading-up auto-rotation (GPS course + consecutive GPS displacement + orientation-aware
 *    rotation-vector compass + initial route alignment) keeps the map smoothly aligned ahead of the car.
 */
@SuppressLint("MissingPermission")
@Composable
fun LiveMapCard(
    hasLocationPermission: Boolean,
    onRequestLocation: () -> Unit,
    onOpenNativeMaps: (MapPlace?) -> Unit,
    onVoiceNavigate: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 320.dp,
) {
    val context = LocalContext.current
    val baseId by Prefs.mapBaseType.flow.collectAsStateWithLifecycle()
    val detailSet by Prefs.mapDetails.flow.collectAsStateWithLifecycle()
    val voiceNavRequest by MapNavHub.pending.collectAsStateWithLifecycle()

    val mapSpec = remember(baseId, detailSet) {
        CombinedMapSpec(MapBaseType.fromId(baseId), detailSet)
    }

    var showLayersSheet by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var showNavVolumeBar by remember { mutableStateOf(false) }
    var voiceGuidanceMuted by remember { mutableStateOf(NavVoiceGuide.isMuted()) }
    val navVoiceVol by Prefs.navVoiceVolume.flow.collectAsStateWithLifecycle()

    val loadedTiles = remember { mutableStateMapOf<String, ImageBitmap>() }
    val tileScope = rememberCoroutineScope()

    val centerLat = MapSessionState.centerLat
    val centerLng = MapSessionState.centerLng
    val userLat = MapSessionState.userLat
    val userLng = MapSessionState.userLng
    val speedKmh = MapSessionState.speedKmh
    val followUser = MapSessionState.followUser
    val zoomFloat = MapSessionState.zoomFloat
    val bearingDeg = MapSessionState.bearingDeg
    val carHeadingDeg = MapSessionState.carHeadingDeg
    val overviewMode = MapSessionState.overviewMode
    val selectedDest = MapSessionState.selectedDest
    val navigating = MapSessionState.navigating
    val routeInfo = MapSessionState.routeInfo
    val loadingRoute = MapSessionState.loadingRoute

    // Pre-warm Google Vietnamese TTS as soon as a destination is chosen so Start speaks immediately!
    LaunchedEffect(selectedDest) {
        if (selectedDest != null) NavVoiceGuide.warmUp(context)
    }

    fun alignBearingToRoute(route: RouteInfo?) {
        val pts = route?.points ?: return
        if (pts.size < 2) return
        val p0 = pts[0]
        // Pick a point ~20-50m ahead along the route for clean initial road alignment
        val ahead = pts.drop(1).firstOrNull {
            MapGeocoder.haversineMeters(p0.first, p0.second, it.first, it.second) >= 15.0
        } ?: pts[1]
        val initHeading = computeBearingDeg(p0.first, p0.second, ahead.first, ahead.second)
        MapSessionState.carHeadingDeg = initHeading
        MapSessionState.bearingDeg = -initHeading
    }

    fun startInAppTrip(dest: MapPlace) {
        val wasSameDest = MapSessionState.selectedDest == dest
        MapSessionState.selectedDest = dest
        MapSessionState.navigating = true
        MapSessionState.overviewMode = false
        MapSessionState.followUser = true
        MapSessionState.centerLat = MapSessionState.userLat
        MapSessionState.centerLng = MapSessionState.userLng
        // Integer zoom 17.0 avoids bilinear bitmap rescaling on every frame -> 3x faster & zero lag!
        MapSessionState.zoomFloat = 17.0
        MapSessionState.lastSpokenStepKey = ""
        MapSessionState.lastGpsHeadingRealtime = 0L

        val existingRoute = if (wasSameDest) MapSessionState.routeInfo else null
        if (existingRoute != null) {
            alignBearingToRoute(existingRoute)
        } else {
            // Immediately point toward destination until exact route polyline loads
            val approx = computeBearingDeg(MapSessionState.userLat, MapSessionState.userLng, dest.lat, dest.lng)
            MapSessionState.carHeadingDeg = approx
            MapSessionState.bearingDeg = -approx
        }

        // Immediately speak Google Maps-style Vietnamese start announcement!
        if (!voiceGuidanceMuted) {
            val firstStep = existingRoute?.steps?.firstOrNull { it.instruction.isNotBlank() }
            val announcement = buildString {
                append("Bắt đầu dẫn đường đến ${dest.name}")
                if (existingRoute != null) {
                    append(", khoảng ${MapGeocoder.formatDuration(existingRoute.durationSeconds)}")
                }
                if (firstStep != null) {
                    append(". ${firstStep.instruction}")
                    MapSessionState.lastSpokenStepKey = "${firstStep.instruction}_${firstStep.lat}_${firstStep.lng}"
                }
            }
            NavVoiceGuide.speak(context, announcement)
        }
    }

    fun stopInAppTrip() {
        NavVoiceGuide.stop()
        MapSessionState.navigating = false
        MapSessionState.overviewMode = false
        MapSessionState.selectedDest = null
        MapSessionState.routeInfo = null
        MapSessionState.routeDestKey = ""
        MapSessionState.lastSpokenStepKey = ""
        MapSessionState.followUser = true
        MapSessionState.centerLat = MapSessionState.userLat
        MapSessionState.centerLng = MapSessionState.userLng
        MapSessionState.zoomFloat = 16.0
        MapSessionState.bearingDeg = 0f
    }

    // Handle voice navigation commands 100% INSIDE the Map Box!
    LaunchedEffect(voiceNavRequest) {
        val req = voiceNavRequest ?: return@LaunchedEffect
        MapNavHub.consume(req.id)
        if (req.stopNavigation) {
            stopInAppTrip()
            return@LaunchedEffect
        }
        MapSessionState.loadingRoute = true
        val matches = MapGeocoder.searchPlaces(req.query, MapSessionState.userLat, MapSessionState.userLng)
        val best = matches.firstOrNull()
        if (best != null) {
            if (req.startImmediately) {
                startInAppTrip(best)
            } else {
                MapSessionState.navigating = false
                MapSessionState.selectedDest = best
            }
        } else {
            MapSessionState.loadingRoute = false
            showSearchSheet = true
        }
    }

    // Live GPS updates (high-rate 1s GPS during navigation + displacement bearing fallback!)
    DisposableEffect(hasLocationPermission, navigating) {
        if (!hasLocationPermission) return@DisposableEffect onDispose {}
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@DisposableEffect onDispose {}

        fun applyLocation(loc: Location?, isInitialLastKnown: Boolean = false) {
            if (loc == null) return
            val nowRt = SystemClock.elapsedRealtime()
            val isGps = loc.provider == LocationManager.GPS_PROVIDER

            // Ignore coarse network location updates while fresh GPS fixes are arriving
            if (!isInitialLastKnown && !isGps && nowRt - MapSessionState.lastGpsFixRealtime < 5_000L) {
                return
            }
            if (!isInitialLastKnown && isGps) {
                MapSessionState.lastGpsFixRealtime = nowRt
            }

            // Compute movement displacement bearing BEFORE updating userLat/userLng
            val prevLat = MapSessionState.lastTrackLat
            val prevLng = MapSessionState.lastTrackLng
            var movedMeters = 0.0
            if (!prevLat.isNaN() && !prevLng.isNaN()) {
                movedMeters = MapGeocoder.haversineMeters(prevLat, prevLng, loc.latitude, loc.longitude)
            }

            MapSessionState.userLat = loc.latitude
            MapSessionState.userLng = loc.longitude
            MapSessionState.speedKmh = if (loc.hasSpeed() && loc.speed >= 0.4f) {
                (loc.speed * 3.6f).roundToInt()
            } else {
                -1
            }

            // On first ever fix (never on rotation if user already panned!), center on user
            if (!MapSessionState.hasInitialFix) {
                MapSessionState.hasInitialFix = true
                if (MapSessionState.followUser && MapSessionState.selectedDest == null) {
                    MapSessionState.centerLat = loc.latitude
                    MapSessionState.centerLng = loc.longitude
                }
            } else if (MapSessionState.followUser && !MapSessionState.overviewMode &&
                (MapSessionState.selectedDest == null || MapSessionState.navigating)
            ) {
                MapSessionState.centerLat = loc.latitude
                MapSessionState.centerLng = loc.longitude
            }

            // Update car heading from GPS course-over-ground OR consecutive GPS displacement (>= 3.5m)
            if (!isInitialLastKnown && MapSessionState.navigating) {
                val gpsBearing: Float? = when {
                    loc.hasBearing() && loc.speed >= 1.0f -> loc.bearing
                    movedMeters >= 3.5 -> computeBearingDeg(prevLat, prevLng, loc.latitude, loc.longitude)
                    else -> null
                }
                if (gpsBearing != null) {
                    MapSessionState.lastGpsHeadingRealtime = nowRt
                    MapSessionState.applySmoothedHeading(gpsBearing, alpha = 0.48f, minDeltaDeg = 1.2f)
                }
            }

            if (prevLat.isNaN() || movedMeters >= 3.5) {
                MapSessionState.lastTrackLat = loc.latitude
                MapSessionState.lastTrackLng = loc.longitude
            }
        }

        if (!MapSessionState.hasInitialFix) {
            val bestLast = listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER,
            ).mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
                .maxByOrNull { it.time }
            applyLocation(bestLast, isInitialLastKnown = true)
        }

        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) = applyLocation(location, isInitialLastKnown = false)
            @Deprecated("Deprecated in Android API")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
        }
        val minTime = if (navigating) 1000L else 5000L
        val minDist = if (navigating) 1f else 8f
        runCatching {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, minTime, minDist, listener)
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, minTime + 2500L, minDist * 3f, listener)
            }
        }
        onDispose { runCatching { lm.removeUpdates(listener) } }
    }

    // Orientation-aware Hardware Compass (TYPE_ROTATION_VECTOR) ONLY while navigating & following!
    // Rotates the map smoothly at stops / low speeds / turns, and yields automatically to GPS heading at driving speed.
    DisposableEffect(navigating, followUser, overviewMode) {
        if (!navigating || !followUser || overviewMode) return@DisposableEffect onDispose {}
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            ?: return@DisposableEffect onDispose {}
        val rotSensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sm.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)
            ?: return@DisposableEffect onDispose {}

        val rotMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientAngles = FloatArray(3)
        var lastAppliedMs = 0L

        val sensorListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val now = SystemClock.elapsedRealtime()
                // Smooth 380ms cadence + 5-degree deadband eliminates main-thread jitter & keeps map silky smooth!
                if (now - lastAppliedMs < 380L) return
                if (now - MapSessionState.lastGpsHeadingRealtime < 2_500L) return
                lastAppliedMs = now

                SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                val displayRot = currentDisplayRotation(context)
                val (axisX, axisY) = when (displayRot) {
                    Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                    Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                    Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                    else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                }
                SensorManager.remapCoordinateSystem(rotMatrix, axisX, axisY, remappedMatrix)
                SensorManager.getOrientation(remappedMatrix, orientAngles)
                val azimuthDeg = ((Math.toDegrees(orientAngles[0].toDouble()).toFloat()) + 360f) % 360f
                MapSessionState.applySmoothedHeading(azimuthDeg, alpha = 0.42f, minDeltaDeg = 5.0f)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        runCatching {
            sm.registerListener(sensorListener, rotSensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
        onDispose { runCatching { sm.unregisterListener(sensorListener) } }
    }

    // Fetch route polyline + turn-by-turn steps ONLY when destination actually changes (never on screen rotate!)
    LaunchedEffect(selectedDest) {
        val dest = selectedDest
        if (dest == null) {
            MapSessionState.navigating = false
            MapSessionState.routeInfo = null
            MapSessionState.routeDestKey = ""
            MapSessionState.loadingRoute = false
            return@LaunchedEffect
        }
        val key = "${dest.lat},${dest.lng}"
        if (MapSessionState.routeDestKey == key && MapSessionState.routeInfo != null) {
            // Surviving screen rotation: keep exact route, camera, and navigation intact!
            return@LaunchedEffect
        }
        MapSessionState.loadingRoute = true
        if (MapSessionState.navigating) {
            MapSessionState.followUser = true
            MapSessionState.centerLat = MapSessionState.userLat
            MapSessionState.centerLng = MapSessionState.userLng
            MapSessionState.zoomFloat = 17.0
        } else {
            MapSessionState.followUser = false
            MapSessionState.centerLat = (MapSessionState.userLat + dest.lat) / 2.0
            MapSessionState.centerLng = (MapSessionState.userLng + dest.lng) / 2.0
            val distM = MapGeocoder.haversineMeters(MapSessionState.userLat, MapSessionState.userLng, dest.lat, dest.lng)
            MapSessionState.zoomFloat = fitZoomForDistance(distM)
            MapSessionState.bearingDeg = 0f
        }
        val fetched = MapGeocoder.fetchRoute(MapSessionState.userLat, MapSessionState.userLng, dest.lat, dest.lng)
        MapSessionState.routeInfo = fetched
        MapSessionState.routeDestKey = key
        MapSessionState.loadingRoute = false
        if (MapSessionState.navigating && MapSessionState.followUser && !MapSessionState.overviewMode &&
            SystemClock.elapsedRealtime() - MapSessionState.lastGpsHeadingRealtime > 2_500L
        ) {
            alignBearingToRoute(fetched)
        }
    }

    // Current + Next maneuver steps for Google Maps-style banner + "Sau đó" pill
    val stepPair = remember(routeInfo, userLat, userLng, navigating) {
        if (!navigating) null to null
        else pickCurrentAndNextSteps(routeInfo?.steps.orEmpty(), userLat, userLng)
    }
    val activeStep = stepPair.first
    val nextStep = stepPair.second

    // Speak upcoming turn instruction via Google Vietnamese TTS when route loads or step advances
    LaunchedEffect(activeStep, navigating, voiceGuidanceMuted) {
        if (!navigating || voiceGuidanceMuted) return@LaunchedEffect
        val step = activeStep ?: return@LaunchedEffect
        val key = "${step.instruction}_${step.lat}_${step.lng}"
        if (key != MapSessionState.lastSpokenStepKey) {
            MapSessionState.lastSpokenStepKey = key
            val distM = MapGeocoder.haversineMeters(userLat, userLng, step.lat, step.lng)
            val speech = if (distM in 35.0..900.0 && step.maneuverType != "depart") {
                "Sau ${MapGeocoder.formatDistance(distM)}, ${step.instruction}"
            } else {
                step.instruction
            }
            NavVoiceGuide.speak(context, speech)
        }
    }

    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(
                if (mapSpec.base.nightFilter || mapSpec.base == MapBaseType.SATELLITE) Color(0xFF0A1D3B)
                else Color(0xFFDCE6F2),
            )
            .border(
                1.dp,
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.08f))),
                shape,
            ),
    ) {
        // Map Canvas ALWAYS stays right inside this Map Box (never expands fullscreen!)
        InteractiveMapViewport(
            mapSpec = mapSpec,
            centerLat = centerLat,
            centerLng = centerLng,
            userLat = userLat,
            userLng = userLng,
            zoomFloat = zoomFloat,
            bearingDeg = bearingDeg,
            carHeadingDeg = carHeadingDeg,
            navigating = navigating,
            routeInfo = routeInfo,
            selectedDest = selectedDest,
            loadedTiles = loadedTiles,
            tileScope = tileScope,
            carVerticalBias = if (navigating && !overviewMode) 0.60f else 0.50f,
            onGestureStart = {
                MapSessionState.followUser = false
                MapSessionState.overviewMode = false
            },
            onCommitTransform = { pan, scale, rot ->
                MapSessionState.followUser = false
                MapSessionState.overviewMode = false
                val newBearing = (MapSessionState.bearingDeg + rot) % 360f
                val newZoom = if (scale > 0f && abs(scale - 1f) > 0.0005f) {
                    (MapSessionState.zoomFloat + ln(scale.toDouble()) / ln(2.0)).coerceIn(4.0, 19.0)
                } else {
                    MapSessionState.zoomFloat
                }
                MapSessionState.bearingDeg = newBearing
                MapSessionState.zoomFloat = newZoom
                if (pan != Offset.Zero) {
                    val (nLat, nLng) = applyPan(
                        MapSessionState.centerLat,
                        MapSessionState.centerLng,
                        pan,
                        newZoom,
                        newBearing,
                    )
                    MapSessionState.centerLat = nLat
                    MapSessionState.centerLng = nLng
                }
            },
        )

        if (navigating && selectedDest != null) {
            val dest = selectedDest!!
            val (etaMinText, detailText) = formatEtaSummary(routeInfo, userLat, userLng, dest, navigating = true)

            // 1. Authentic Google Maps Emerald-Teal Top Banner + tucked "Sau đó" pill RIGHT INSIDE the box!
            GoogleMapsTopTurnBanner(
                activeStep = activeStep,
                nextStep = nextStep,
                destName = dest.name,
                userLat = userLat,
                userLng = userLng,
                compact = true,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 10.dp, top = 10.dp, end = 54.dp),
            )

            // 2. Right-side Google Maps Circular Controls (scaled neatly for the Map Box)
            Column(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (abs(bearingDeg) > 1.5f) {
                    GoogleNavCircleButton(
                        icon = Icons.Rounded.Explore,
                        desc = "La bàn",
                        iconTint = Color(0xFFDC2626),
                        iconRotation = bearingDeg,
                        size = 34.dp,
                    ) {
                        MapSessionState.followUser = false
                        MapSessionState.bearingDeg = 0f
                    }
                }

                GoogleNavCircleButton(
                    icon = if (voiceGuidanceMuted || navVoiceVol <= 0.01f) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    desc = "Âm lượng giọng chỉ đường Google",
                    iconTint = if (voiceGuidanceMuted || navVoiceVol <= 0.01f) Color(0xFF6B7280) else Color(0xFF005B4F),
                    size = 34.dp,
                ) {
                    showNavVolumeBar = !showNavVolumeBar
                }

                GoogleNavCircleButton(
                    icon = if (overviewMode || !followUser) Icons.Rounded.MyLocation else Icons.AutoMirrored.Rounded.AltRoute,
                    desc = if (overviewMode || !followUser) "Bám theo hướng xe" else "Toàn cảnh lộ trình",
                    iconTint = if (overviewMode || !followUser) Everest.Blue else Color(0xFF111827),
                    size = 34.dp,
                ) {
                    if (overviewMode || !followUser) {
                        MapSessionState.overviewMode = false
                        MapSessionState.followUser = true
                        MapSessionState.centerLat = MapSessionState.userLat
                        MapSessionState.centerLng = MapSessionState.userLng
                        MapSessionState.zoomFloat = 17.0
                        MapSessionState.bearingDeg = -MapSessionState.carHeadingDeg
                    } else {
                        MapSessionState.overviewMode = true
                        MapSessionState.followUser = false
                        MapSessionState.centerLat = (MapSessionState.userLat + dest.lat) / 2.0
                        MapSessionState.centerLng = (MapSessionState.userLng + dest.lng) / 2.0
                        MapSessionState.zoomFloat = fitZoomForDistance(
                            MapGeocoder.haversineMeters(MapSessionState.userLat, MapSessionState.userLng, dest.lat, dest.lng),
                        )
                        MapSessionState.bearingDeg = 0f
                    }
                }

                GoogleNavCircleButton(
                    icon = Icons.Rounded.Layers,
                    desc = "Loại bản đồ",
                    size = 34.dp,
                ) { showLayersSheet = true }
            }

            // 2b. Floating Google Maps Voice Guidance Volume Slider Popover right inside the Map Box!
            if (showNavVolumeBar) {
                Row(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 52.dp)
                        .width(196.dp)
                        .shadow(10.dp, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xF20A1E3D))
                        .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier
                            .size(26.dp)
                            .bouncyClickable {
                                val nextMuted = !voiceGuidanceMuted
                                voiceGuidanceMuted = nextMuted
                                NavVoiceGuide.setMuted(nextMuted)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (voiceGuidanceMuted || navVoiceVol <= 0.01f) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Tắt/bật giọng map",
                            tint = if (voiceGuidanceMuted || navVoiceVol <= 0.01f) Everest.TextTertiary else Everest.Success,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IosThinSlider(
                        value = if (voiceGuidanceMuted) 0f else navVoiceVol,
                        enabled = true,
                        activeColor = Everest.Success,
                        onValueChange = { frac ->
                            if (voiceGuidanceMuted && frac > 0.02f) {
                                voiceGuidanceMuted = false
                                NavVoiceGuide.setMuted(false)
                            }
                            Prefs.navVoiceVolume.set(frac)
                        },
                        onValueChangeFinished = { frac ->
                            if (frac > 0.05f && !voiceGuidanceMuted) {
                                activeStep?.instruction?.let { NavVoiceGuide.speak(context, it) }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${((if (voiceGuidanceMuted) 0f else navVoiceVol) * 100).roundToInt()}%",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }

            // 3. Bottom-Left Compact Circular Speedometer (-- km/h) inside the box
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 10.dp, bottom = 60.dp)
                    .size(44.dp)
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.5.dp, Color(0xFFE5E7EB), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (speedKmh >= 0) "$speedKmh" else "--",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF111827),
                        lineHeight = 14.sp,
                    )
                    Text(
                        text = "km/h",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF4B5563),
                        lineHeight = 9.sp,
                    )
                }
            }

            // 4. Current Street Blue Pill (right beside/above car)
            val currentStreet = activeStep?.streetName?.takeIf { it.isNotBlank() }
            if (currentStreet != null) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 62.dp)
                        .shadow(5.dp, RoundedCornerShape(10.dp))
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1D4ED8))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        currentStreet,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // 5. Authentic Crisp White Google Maps Bottom Navigation Strip INSIDE the Map Box!
            Row(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .shadow(12.dp, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    .background(Color(0xFFFDFEFE))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Close X button (ends navigation, stays right in Everest Box!)
                Box(
                    Modifier
                        .size(36.dp)
                        .bouncyClickable(onClick = ::stopInAppTrip)
                        .clip(CircleShape)
                        .background(Color(0xFFF3F4F6))
                        .border(1.dp, Color(0xFFD1D5DB), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Kết thúc dẫn đường", tint = Color(0xFF1F2937), modifier = Modifier.size(19.dp))
                }

                // Center ETA minutes + distance • arrival clock
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = etaMinText,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFD97706),
                        lineHeight = 19.sp,
                    )
                    Text(
                        text = detailText,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF4B5563),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Right quick search button (change destination without leaving!)
                Box(
                    Modifier
                        .size(36.dp)
                        .bouncyClickable(onClick = { showSearchSheet = true })
                        .clip(CircleShape)
                        .background(Color(0xFFEFF6FF))
                        .border(1.dp, Color(0xFFBFDBFE), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = "Đổi điểm đến", tint = Color(0xFF1D4ED8), modifier = Modifier.size(18.dp))
                }
            }
        } else {
            // Normal Browse & Route Preview Mode inside the Map Box
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .align(Alignment.TopCenter)
                    .background(Brush.verticalGradient(listOf(Color(0xA6041024), Color.Transparent))),
            )
            Row(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 12.dp, top = 12.dp, end = 64.dp)
                    .height(44.dp)
                    .bouncyClickable(onClick = { showSearchSheet = true })
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xD9061A3A))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Search, contentDescription = "Tìm địa điểm", tint = Everest.Sky, modifier = Modifier.size(18.dp))
                Text(
                    text = selectedDest?.name ?: "Tìm địa điểm cần đến…",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selectedDest != null) Color.White else Everest.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (selectedDest != null) {
                    Box(
                        Modifier
                            .size(24.dp)
                            .bouncyClickable(onClick = ::stopInAppTrip)
                            .background(Color.White.copy(alpha = 0.14f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Xóa điểm đến", tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                } else {
                    Box(
                        Modifier
                            .size(26.dp)
                            .bouncyClickable(onClick = onVoiceNavigate)
                            .background(Everest.Blue.copy(alpha = 0.35f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = "Tìm đường bằng giọng nói", tint = Everest.Sky, modifier = Modifier.size(15.dp))
                    }
                }
            }

            // Right-side Map Controls
            Column(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Box {
                    MapControlButton(
                        icon = Icons.Rounded.Layers,
                        description = "Loại bản đồ & Chi tiết bản đồ",
                        tint = if (detailSet.isNotEmpty() || mapSpec.base != MapBaseType.NIGHT) Everest.Sky else Color.White,
                    ) { showLayersSheet = true }

                    if (detailSet.isNotEmpty()) {
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .size(16.dp)
                                .background(Everest.Blue, CircleShape)
                                .border(1.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("${detailSet.size}", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (abs(bearingDeg) > 1.5f) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .bouncyClickable(onClick = { MapSessionState.bearingDeg = 0f })
                            .background(Color(0xD9061A3A), CircleShape)
                            .border(1.dp, Everest.Sky.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Explore,
                            contentDescription = "Đặt lại hướng Bắc",
                            tint = Everest.Sky,
                            modifier = Modifier
                                .size(19.dp)
                                .graphicsLayer { rotationZ = bearingDeg },
                        )
                    }
                }

                MapControlButton(Icons.Rounded.Add, "Phóng to") {
                    MapSessionState.zoomFloat = (MapSessionState.zoomFloat + 1.0).coerceAtMost(19.0)
                }
                MapControlButton(Icons.Rounded.Remove, "Thu nhỏ") {
                    MapSessionState.zoomFloat = (MapSessionState.zoomFloat - 1.0).coerceAtLeast(4.0)
                }
                MapControlButton(
                    icon = Icons.Rounded.MyLocation,
                    description = "Vị trí của tôi",
                    tint = if (hasLocationPermission) Everest.Sky else Everest.Warning,
                ) {
                    if (!hasLocationPermission) {
                        onRequestLocation()
                    } else {
                        MapSessionState.followUser = true
                        MapSessionState.centerLat = MapSessionState.userLat
                        MapSessionState.centerLng = MapSessionState.userLng
                        MapSessionState.zoomFloat = 16.0
                        MapSessionState.bearingDeg = 0f
                    }
                }
            }

            // Bottom Action Bar (Browse / Route Preview)
            Row(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val dest = selectedDest
                if (dest != null) {
                    val (etaMinText, detailText) = formatEtaSummary(routeInfo, userLat, userLng, dest, navigating = false)
                    Row(
                        Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(Color(0xE6061A3A))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(15.dp))
                            .padding(horizontal = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (loadingRoute) {
                            CircularProgressIndicator(modifier = Modifier.size(15.dp), color = Everest.Sky, strokeWidth = 2.dp)
                            Text("Đang tính…", style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1)
                        } else {
                            Text(
                                "$etaMinText • $detailText",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Everest.Success,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Row(
                        Modifier
                            .height(40.dp)
                            .bouncyClickable(onClick = { startInAppTrip(dest) })
                            .shadow(10.dp, RoundedCornerShape(15.dp), ambientColor = Everest.Blue, spotColor = Everest.Blue)
                            .clip(RoundedCornerShape(15.dp))
                            .background(Brush.horizontalGradient(listOf(Everest.Sky, Everest.Blue)))
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(Icons.Rounded.Navigation, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("Bắt đầu hành trình", style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.SemiBold)
                    }

                    Row(
                        Modifier
                            .height(40.dp)
                            .bouncyClickable(onClick = { onOpenNativeMaps(dest) })
                            .clip(RoundedCornerShape(15.dp))
                            .background(Color(0xD9061A3A))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(15.dp))
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Google Maps", style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                } else {
                    if (!hasLocationPermission) {
                        Row(
                            Modifier
                                .height(38.dp)
                                .bouncyClickable(onClick = onRequestLocation)
                                .clip(CircleShape)
                                .background(Everest.Warning.copy(alpha = 0.9f))
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Bật vị trí", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    Row(
                        Modifier
                            .height(40.dp)
                            .bouncyClickable(onClick = { showSearchSheet = true })
                            .shadow(8.dp, CircleShape, ambientColor = Everest.Blue, spotColor = Everest.Blue)
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(Everest.Sky, Everest.Blue)))
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.Navigation, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("Bắt đầu hành trình", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }

                    Row(
                        Modifier
                            .height(40.dp)
                            .bouncyClickable(onClick = { onOpenNativeMaps(null) })
                            .clip(CircleShape)
                            .background(Color(0xD9061A3A))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Google Maps", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
            }
        }
    }

    if (showLayersSheet) {
        MapLayersSheet(
            selectedBase = mapSpec.base,
            selectedDetails = detailSet,
            onSelectBase = { Prefs.mapBaseType.set(it.id) },
            onToggleDetail = { Prefs.toggleMapDetail(it.id) },
            onDismiss = { showLayersSheet = false },
        )
    }

    if (showSearchSheet) {
        PlaceSearchSheet(
            userLat = userLat,
            userLng = userLng,
            onSelectPlace = { place ->
                MapSessionState.navigating = false
                MapSessionState.selectedDest = place
                showSearchSheet = false
            },
            onStartInAppNavigation = { place ->
                showSearchSheet = false
                startInAppTrip(place)
            },
            onDismiss = { showSearchSheet = false },
        )
    }
}

@Composable
private fun InteractiveMapViewport(
    mapSpec: CombinedMapSpec,
    centerLat: Double,
    centerLng: Double,
    userLat: Double,
    userLng: Double,
    zoomFloat: Double,
    bearingDeg: Float,
    carHeadingDeg: Float,
    navigating: Boolean,
    routeInfo: RouteInfo?,
    selectedDest: MapPlace?,
    loadedTiles: MutableMap<String, ImageBitmap>,
    tileScope: kotlinx.coroutines.CoroutineScope,
    onGestureStart: () -> Unit,
    onCommitTransform: (pan: Offset, scale: Float, rotation: Float) -> Unit,
    carVerticalBias: Float = 0.50f,
) {
    val context = LocalContext.current
    var canvasSize by remember { mutableStateOf(IntSize(600, 320)) }

    // Pure GPU 120Hz gesture transform state: zero Canvas/tile recomposition while fingers move!
    var livePan by remember { mutableStateOf(Offset.Zero) }
    var liveScale by remember { mutableFloatStateOf(1f) }
    var liveRotation by remember { mutableFloatStateOf(0f) }
    var isGesturing by remember { mutableStateOf(false) }

    val latestZoom by rememberUpdatedState(zoomFloat)
    val latestBias by rememberUpdatedState(carVerticalBias)
    val latestOnStart by rememberUpdatedState(onGestureStart)
    val latestOnCommit by rememberUpdatedState(onCommitTransform)

    fun commitLiveTransform() {
        val lp = livePan
        val ls = liveScale
        val lr = liveRotation
        if (lp == Offset.Zero && abs(ls - 1f) < 0.001f && abs(lr) < 0.05f) {
            livePan = Offset.Zero
            liveScale = 1f
            liveRotation = 0f
            return
        }
        Snapshot.withMutableSnapshot {
            latestOnCommit(lp, ls, lr)
            livePan = Offset.Zero
            liveScale = 1f
            liveRotation = 0f
        }
    }

    val baseZoom = floor(zoomFloat).toInt().coerceIn(4, 19)
    val zoomScale = 2.0.pow(zoomFloat - baseZoom).toFloat()

    // Pre-simplify OSRM polyline off the draw loop so 600+ road vertices NEVER lag Canvas rendering!
    val simplifiedRoutePoints = remember(routeInfo, baseZoom) {
        val pts = routeInfo?.points.orEmpty()
        if (pts.size <= 80) pts
        else buildList(120) {
            add(pts.first())
            var lastX = lngToWorldX(pts.first().second, baseZoom)
            var lastY = latToWorldY(pts.first().first, baseZoom)
            for (i in 1 until pts.lastIndex) {
                val p = pts[i]
                val px = lngToWorldX(p.second, baseZoom)
                val py = latToWorldY(p.first, baseZoom)
                val dx = px - lastX
                val dy = py - lastY
                if (dx * dx + dy * dy >= 16.0) { // skip micro-vertices < 4px apart
                    add(p)
                    lastX = px
                    lastY = py
                }
            }
            add(pts.last())
        }
    }

    val rotated = abs(bearingDeg) > 1.5f || isGesturing
    // Slight overscan ensures corners stay filled during smooth GPU 2-finger rotate & pan
    val fetchW = if (rotated) (max(canvasSize.width, canvasSize.height) * 1.26f).toInt() else (canvasSize.width * 1.12f).toInt()
    val fetchH = if (rotated) (max(canvasSize.width, canvasSize.height) * 1.26f).toInt() else (canvasSize.height * 1.12f).toInt()
    val visibleTiles = remember(centerLat, centerLng, baseZoom, mapSpec.cachePrefix, fetchW, fetchH) {
        computeVisibleTilesCenterFirst(centerLat, centerLng, baseZoom, mapSpec.cachePrefix, fetchW, fetchH)
    }

    LaunchedEffect(visibleTiles, mapSpec, isGesturing) {
        if (isGesturing) delay(70L)
        if (loadedTiles.size > 85) {
            val keep = HashSet<String>(visibleTiles.size * 2)
            for (t in visibleTiles) {
                keep += t.key
                if (mapSpec.hasStreetView) keep += t.svKey
            }
            val toRemove = loadedTiles.keys.filter { it !in keep }
            toRemove.forEach { loadedTiles.remove(it) }
        }

        val missingBase = ArrayList<TileCoord>(visibleTiles.size)
        val missingSv = ArrayList<TileCoord>()
        for (t in visibleTiles) {
            val cached = MapTileStore.getCached(context, t.key)
            if (cached != null) {
                if (loadedTiles[t.key] == null) loadedTiles[t.key] = cached
            } else {
                missingBase += t
            }
            if (mapSpec.hasStreetView) {
                val svCached = MapTileStore.getCached(context, t.svKey)
                if (svCached != null) {
                    if (loadedTiles[t.svKey] == null) loadedTiles[t.svKey] = svCached
                } else {
                    missingSv += t
                }
            }
        }
        if (missingBase.isEmpty() && missingSv.isEmpty()) return@LaunchedEffect

        val needNetBase = ArrayList<TileCoord>(missingBase.size)
        val needNetSv = ArrayList<TileCoord>(missingSv.size)
        val diskHits = withContext(Dispatchers.IO) {
            val hits = ArrayList<Pair<String, ImageBitmap>>()
            for (t in missingBase) {
                val bmp = MapTileStore.readDiskSync(context, mapSpec.allowDiskCache, t.key)
                if (bmp != null) hits += t.key to bmp else needNetBase += t
            }
            for (t in missingSv) {
                val bmp = MapTileStore.readDiskSync(context, true, t.svKey)
                if (bmp != null) hits += t.svKey to bmp else needNetSv += t
            }
            hits
        }
        for ((k, bmp) in diskHits) loadedTiles[k] = bmp

        for (t in needNetBase) {
            tileScope.launch {
                val img = MapTileStore.fetchBaseTile(context, mapSpec, t.z, t.wx, t.y)
                if (img != null) loadedTiles[t.key] = img
            }
        }
        for (t in needNetSv) {
            tileScope.launch {
                val img = MapTileStore.fetchStreetViewTile(context, t.z, t.wx, t.y)
                if (img != null) loadedTiles[t.svKey] = img
            }
        }
    }

    // Hardware-accelerated GPU 120Hz multi-touch pan + 2-finger pinch-zoom + 2-finger rotate!
    // Consumes multi-touch IMMEDIATELY (0 slop) so parent verticalScroll NEVER hijacks map gestures.
    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { if (it.width > 0 && it.height > 0) canvasSize = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var locked = false
                    var panAccum = 0f
                    try {
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount == 0) break

                            if (pressedCount >= 2) {
                                if (!locked) {
                                    locked = true
                                    isGesturing = true
                                    latestOnStart()
                                }
                                // Immediately consume ALL pointers so verticalScroll never steals 2-finger rotate/pinch
                                event.changes.forEach { it.consume() }

                                val stepPan = event.calculatePan()
                                val rawZoom = event.calculateZoom()
                                val rawRot = event.calculateRotation()
                                val centroid = event.calculateCentroid(useCurrent = true)

                                val stepZoom = if (rawZoom.isFinite() && rawZoom in 0.72f..1.38f) rawZoom else 1f
                                val stepRot = if (rawRot.isFinite() && abs(rawRot) < 42f) rawRot else 0f

                                val minScale = 2.0.pow(4.0 - latestZoom).toFloat().coerceAtLeast(0.25f)
                                val maxScale = 2.0.pow(19.0 - latestZoom).toFloat().coerceAtMost(4.0f)
                                val targetScale = (liveScale * stepZoom).coerceIn(minScale, maxScale)
                                val effZoom = if (liveScale > 0f) targetScale / liveScale else 1f

                                if (centroid != Offset.Unspecified) {
                                    val anchor = Offset(canvasSize.width * 0.5f, canvasSize.height * latestBias)
                                    val rel = centroid - anchor
                                    val d = rel - livePan
                                    val rad = stepRot * (PI.toFloat() / 180f)
                                    val c = cos(rad)
                                    val s = sin(rad)
                                    val rotD = Offset(d.x * c - d.y * s, d.x * s + d.y * c)
                                    livePan = rel + stepPan - rotD * effZoom
                                } else {
                                    livePan += stepPan
                                }
                                liveScale = targetScale
                                liveRotation += stepRot
                            } else {
                                // Single finger drag: lock at tiny 6px slop (far below verticalScroll's ~24px slop)
                                val stepPan = event.calculatePan()
                                if (!locked) {
                                    panAccum += stepPan.getDistance()
                                    if (panAccum > 6f) {
                                        locked = true
                                        isGesturing = true
                                        latestOnStart()
                                    }
                                }
                                if (locked) {
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                    livePan += stepPan
                                }
                            }

                            // Seamless mid-gesture tile commit only if user panned/zoomed very far continuously
                            val maxPanBeforeCommit = max(canvasSize.width, canvasSize.height) * 0.45f
                            if (locked && (liveScale > 1.72f || liveScale < 0.58f || livePan.getDistance() > maxPanBeforeCommit)) {
                                commitLiveTransform()
                            }
                        } while (true)
                    } finally {
                        isGesturing = false
                        if (locked) commitLiveTransform()
                    }
                }
            },
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = livePan.x
                    translationY = livePan.y
                    scaleX = liveScale
                    scaleY = liveScale
                    rotationZ = bearingDeg + liveRotation
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, carVerticalBias)
                },
        ) {
            val w = size.width
            val h = size.height
            val anchorX = w / 2.0
            val anchorY = h * carVerticalBias.toDouble()
            val cx = lngToWorldX(centerLng, baseZoom)
            val cy = latToWorldY(centerLat, baseZoom)
            val filter = if (mapSpec.base.nightFilter) NIGHT_MAP_FILTER else null

            val scaledTile = (TILE_PX * zoomScale).roundToInt() + 1
            for (t in visibleTiles) {
                val drawX = (anchorX + (t.tx * TILE_PX - cx) * zoomScale).roundToInt()
                val drawY = (anchorY + (t.ty * TILE_PX - cy) * zoomScale).roundToInt()
                val img = loadedTiles[t.key] ?: MapTileStore.getCached(context, t.key)
                if (img != null) {
                    drawImage(
                        image = img,
                        dstOffset = IntOffset(drawX, drawY),
                        dstSize = IntSize(scaledTile, scaledTile),
                        colorFilter = filter,
                    )
                } else if (t.z > 4) {
                    val parentKey = "${t.prefix}_${t.z - 1}_${t.wx shr 1}_${t.y shr 1}"
                    val parentImg = loadedTiles[parentKey] ?: MapTileStore.getCached(context, parentKey)
                    if (parentImg != null) {
                        val halfW = parentImg.width / 2
                        val halfH = parentImg.height / 2
                        val srcX = (t.wx and 1) * halfW
                        val srcY = (t.y and 1) * halfH
                        drawImage(
                            image = parentImg,
                            srcOffset = IntOffset(srcX, srcY),
                            srcSize = IntSize(halfW, halfH),
                            dstOffset = IntOffset(drawX, drawY),
                            dstSize = IntSize(scaledTile, scaledTile),
                            colorFilter = filter,
                        )
                    }
                }

                if (mapSpec.hasStreetView && t.z >= 14) {
                    val svImg = loadedTiles[t.svKey] ?: MapTileStore.getCached(context, t.svKey)
                    if (svImg != null) {
                        drawImage(
                            image = svImg,
                            dstOffset = IntOffset(drawX, drawY),
                            dstSize = IntSize(scaledTile, scaledTile),
                        )
                    }
                }
            }

            // Simplified route polyline (fast GPU draw!)
            if (simplifiedRoutePoints.size >= 2) {
                val path = Path()
                simplifiedRoutePoints.forEachIndexed { idx, (pLat, pLng) ->
                    val px = (anchorX + (lngToWorldX(pLng, baseZoom) - cx) * zoomScale).toFloat()
                    val py = (anchorY + (latToWorldY(pLat, baseZoom) - cy) * zoomScale).toFloat()
                    if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                drawPath(
                    path = path,
                    color = if (navigating) GMAPS_ROUTE_BORDER else Everest.Sky.copy(alpha = 0.42f),
                    style = Stroke(
                        width = if (navigating) 12.dp.toPx() else 10.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
                drawPath(
                    path = path,
                    color = if (navigating) GMAPS_ROUTE_BLUE else Color(0xFF38BDF8),
                    style = Stroke(
                        width = if (navigating) 7.5.dp.toPx() else 5.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }

            // Destination red pin
            selectedDest?.let { dest ->
                val dx = (anchorX + (lngToWorldX(dest.lng, baseZoom) - cx) * zoomScale).toFloat()
                val dy = (anchorY + (latToWorldY(dest.lat, baseZoom) - cy) * zoomScale).toFloat()
                drawCircle(color = Color(0x55FF3B30), radius = 16.dp.toPx(), center = Offset(dx, dy))
                drawCircle(color = Color.White, radius = 9.dp.toPx(), center = Offset(dx, dy))
                drawCircle(color = Color(0xFFFF3B30), radius = 6.5.dp.toPx(), center = Offset(dx, dy))
            }

            // User location: 3D White Car Avatar during active navigation OR crisp blue GPS puck!
            val ux = (anchorX + (lngToWorldX(userLng, baseZoom) - cx) * zoomScale).toFloat()
            val uy = (anchorY + (latToWorldY(userLat, baseZoom) - cy) * zoomScale).toFloat()
            if (navigating) {
                rotate(degrees = carHeadingDeg, pivot = Offset(ux, uy)) {
                    drawCarAvatar(Offset(ux, uy))
                }
            } else {
                val uCenter = Offset(ux, uy)
                drawCircle(color = Everest.Sky.copy(alpha = 0.28f), radius = 19.dp.toPx(), center = uCenter)
                drawCircle(color = Color.White, radius = 9.5.dp.toPx(), center = uCenter)
                drawCircle(color = Everest.Blue, radius = 6.5.dp.toPx(), center = uCenter)
            }
        }
    }
}

/** Draws a crisp top-down 3D white car avatar just like Google Maps driving mode! */
private fun DrawScope.drawCarAvatar(center: Offset) {
    val carW = 24.dp.toPx()
    val carH = 44.dp.toPx()
    val left = center.x - carW / 2f
    val top = center.y - carH / 2f

    // Ground drop shadow
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.34f),
        topLeft = Offset(left + 2.dp.toPx(), top + 3.dp.toPx()),
        size = Size(carW, carH),
        cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx()),
    )
    // White car chassis
    drawRoundRect(
        color = Color(0xFFF8FAFC),
        topLeft = Offset(left, top),
        size = Size(carW, carH),
        cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx()),
    )
    // Subtle metallic border
    drawRoundRect(
        color = Color(0xFF94A3B8),
        topLeft = Offset(left, top),
        size = Size(carW, carH),
        cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx()),
        style = Stroke(width = 1.2.dp.toPx()),
    )
    // Front windshield (tinted slate-blue)
    drawRoundRect(
        color = Color(0xFF334155),
        topLeft = Offset(left + 3.dp.toPx(), top + 9.dp.toPx()),
        size = Size(carW - 6.dp.toPx(), 9.dp.toPx()),
        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
    )
    // Roof panel
    drawRoundRect(
        color = Color(0xFFE2E8F0),
        topLeft = Offset(left + 4.dp.toPx(), top + 19.dp.toPx()),
        size = Size(carW - 8.dp.toPx(), 11.dp.toPx()),
        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
    )
    // Rear window
    drawRoundRect(
        color = Color(0xFF475569),
        topLeft = Offset(left + 3.5.dp.toPx(), top + 31.dp.toPx()),
        size = Size(carW - 7.dp.toPx(), 5.dp.toPx()),
        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
    )
    // Red tail lights
    drawRoundRect(
        color = Color(0xFFEF4444),
        topLeft = Offset(left + 2.5.dp.toPx(), top + carH - 3.5.dp.toPx()),
        size = Size(5.dp.toPx(), 2.5.dp.toPx()),
        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
    )
    drawRoundRect(
        color = Color(0xFFEF4444),
        topLeft = Offset(left + carW - 7.5.dp.toPx(), top + carH - 3.5.dp.toPx()),
        size = Size(5.dp.toPx(), 2.5.dp.toPx()),
        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
    )
}

/** Authentic Google Maps emerald-teal top turn banner + tucked "Sau đó" next-maneuver sub-pill. */
@Composable
private fun GoogleMapsTopTurnBanner(
    activeStep: RouteStep?,
    nextStep: RouteStep?,
    destName: String,
    userLat: Double,
    userLng: Double,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val distToTurn = activeStep?.let { MapGeocoder.haversineMeters(userLat, userLng, it.lat, it.lng) }
    val leadText = when {
        distToTurn != null && distToTurn > 20 -> MapGeocoder.formatDistance(distToTurn)
        activeStep != null && activeStep.streetName.isNotBlank() -> "về hướng"
        else -> "Đang đi"
    }
    val mainLine = activeStep?.streetName?.takeIf { it.isNotBlank() }
        ?: activeStep?.instruction
        ?: destName

    Column(modifier = modifier) {
        Row(
            Modifier
                .shadow(12.dp, RoundedCornerShape(18.dp))
                .clip(RoundedCornerShape(18.dp))
                .background(GMAPS_TEAL)
                .padding(
                    horizontal = if (compact) 12.dp else 16.dp,
                    vertical = if (compact) 9.dp else 13.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = maneuverIcon(activeStep),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(if (compact) 28.dp else 36.dp),
            )
            Column(Modifier.weight(1f, fill = false)) {
                Text(
                    text = leadText,
                    fontSize = if (compact) 12.sp else 14.sp,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 1,
                )
                Text(
                    text = mainLine,
                    fontSize = if (compact) 16.sp else 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Tucked "Sau đó ↰" secondary pill just like Google Maps
        if (nextStep != null) {
            Row(
                Modifier
                    .padding(start = 10.dp)
                    .shadow(8.dp, RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp))
                    .clip(RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp))
                    .background(GMAPS_TEAL_DARK)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    "Sau đó",
                    fontSize = if (compact) 12.sp else 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.92f),
                )
                Icon(
                    imageVector = maneuverIcon(nextStep),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(if (compact) 16.dp else 20.dp),
                )
            }
        }
    }
}

@Composable
private fun GoogleNavCircleButton(
    icon: ImageVector,
    desc: String,
    iconTint: Color = Color(0xFF111827),
    iconRotation: Float = 0f,
    size: Dp = 44.dp,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(size)
            .shadow(6.dp, CircleShape)
            .bouncyClickable(onClick = onClick)
            .clip(CircleShape)
            .background(Color.White)
            .border(1.dp, Color(0xFFE5E7EB), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = desc,
            tint = iconTint,
            modifier = Modifier
                .size(size * 0.50f)
                .graphicsLayer { rotationZ = iconRotation },
        )
    }
}

private fun formatEtaSummary(
    routeInfo: RouteInfo?,
    userLat: Double,
    userLng: Double,
    dest: MapPlace,
    navigating: Boolean,
): Pair<String, String> {
    val meters = if (navigating) {
        MapGeocoder.haversineMeters(userLat, userLng, dest.lat, dest.lng)
    } else {
        routeInfo?.distanceMeters ?: MapGeocoder.haversineMeters(userLat, userLng, dest.lat, dest.lng)
    }
    val sec = if (routeInfo != null && !navigating) {
        routeInfo.durationSeconds
    } else if (routeInfo != null && routeInfo.distanceMeters > 0) {
        (routeInfo.durationSeconds * (meters / routeInfo.distanceMeters)).coerceAtLeast(60.0)
    } else {
        (meters / 8.5).coerceAtLeast(60.0)
    }
    val arrivalMs = System.currentTimeMillis() + (sec * 1000.0).toLong()
    val clock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(arrivalMs))
    return MapGeocoder.formatDuration(sec) to "${MapGeocoder.formatDistance(meters)} • $clock"
}

private fun fitZoomForDistance(distM: Double): Double = when {
    distM < 800 -> 15.8
    distM < 2500 -> 14.2
    distM < 7000 -> 12.8
    distM < 20000 -> 11.4
    distM < 60000 -> 9.8
    else -> 8.2
}

private fun applyPan(
    centerLat: Double,
    centerLng: Double,
    pan: Offset,
    zoomFloat: Double,
    bearingDeg: Float,
): Pair<Double, Double> {
    val rad = -bearingDeg * PI / 180.0
    val cosA = cos(rad)
    val sinA = sin(rad)
    val worldDx = pan.x * cosA - pan.y * sinA
    val worldDy = pan.x * sinA + pan.y * cosA
    val scaleNow = 2.0.pow(zoomFloat - floor(zoomFloat))
    val zInt = floor(zoomFloat).toInt().coerceIn(4, 19)
    val cx = lngToWorldX(centerLng, zInt) - worldDx / scaleNow
    val cy = latToWorldY(centerLat, zInt) - worldDy / scaleNow
    return worldYToLat(cy, zInt).coerceIn(-85.0, 85.0) to worldXToLng(cx, zInt)
}

/**
 * Google Maps-style combinable "Loại bản đồ" + multi-select "Chi tiết bản đồ" bottom sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MapLayersSheet(
    selectedBase: MapBaseType,
    selectedDetails: Set<String>,
    onSelectBase: (MapBaseType) -> Unit,
    onToggleDetail: (MapDetailLayer) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF141C2E),
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Loại bản đồ",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                )
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .bouncyClickable(onClick = onDismiss)
                        .background(Color.White.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = Color.White, modifier = Modifier.size(17.dp))
                }
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MapBaseType.entries.forEach { base ->
                    val active = base == selectedBase
                    Column(
                        Modifier
                            .weight(1f)
                            .bouncyClickable { onSelectBase(base) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(Brush.linearGradient(listOf(base.previewTop, base.previewBottom)))
                                .border(
                                    width = if (active) 2.5.dp else 1.dp,
                                    color = if (active) Everest.Sky else Color.White.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(15.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                base.icon,
                                contentDescription = base.label,
                                tint = if (base == MapBaseType.DEFAULT) Color(0xFF1D4ED8) else Color.White,
                                modifier = Modifier.size(25.dp),
                            )
                        }
                        Text(
                            base.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) Everest.Sky else Everest.TextSecondary,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Chi tiết bản đồ",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                )
                Text(
                    "Chọn kết hợp nhiều lớp",
                    style = MaterialTheme.typography.labelSmall,
                    color = Everest.Sky,
                )
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MapDetailLayer.entries.forEach { detail ->
                    val active = detail.id in selectedDetails
                    Column(
                        Modifier
                            .weight(1f)
                            .bouncyClickable { onToggleDetail(detail) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(
                                    if (active) detail.accent.copy(alpha = 0.24f)
                                    else Color.White.copy(alpha = 0.08f),
                                )
                                .border(
                                    width = if (active) 2.5.dp else 1.dp,
                                    color = if (active) Everest.Sky else Color.White.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(15.dp),
                                ),
                        ) {
                            Icon(
                                detail.icon,
                                contentDescription = detail.label,
                                tint = if (active) detail.accent else Color.White.copy(alpha = 0.85f),
                                modifier = Modifier
                                    .size(25.dp)
                                    .align(Alignment.Center),
                            )
                            if (active) {
                                Box(
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(3.dp)
                                        .size(16.dp)
                                        .background(Everest.Sky, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color(0xFF061630),
                                        modifier = Modifier.size(11.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            detail.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) Everest.Sky else Everest.TextSecondary,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

private fun pickCurrentAndNextSteps(
    steps: List<RouteStep>,
    userLat: Double,
    userLng: Double,
): Pair<RouteStep?, RouteStep?> {
    if (steps.isEmpty()) return null to null
    if (steps.size == 1) return steps.first() to null
    var closestIdx = 0
    var bestDist = Double.MAX_VALUE
    steps.forEachIndexed { idx, s ->
        val d = MapGeocoder.haversineMeters(userLat, userLng, s.lat, s.lng)
        if (d < bestDist) {
            bestDist = d
            closestIdx = idx
        }
    }
    val cur = steps.getOrNull(closestIdx + 1) ?: steps[closestIdx]
    val next = steps.getOrNull(closestIdx + 2)
    return cur to next
}

private fun maneuverIcon(step: RouteStep?): ImageVector {
    if (step == null) return Icons.Rounded.Straight
    return when {
        step.maneuverType == "roundabout" || step.maneuverType == "rotary" -> Icons.Rounded.RoundaboutRight
        step.modifier == "uturn" -> Icons.Rounded.UTurnLeft
        step.modifier.contains("left") -> Icons.Rounded.TurnLeft
        step.modifier.contains("right") -> Icons.Rounded.TurnRight
        else -> Icons.Rounded.Straight
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaceSearchSheet(
    userLat: Double,
    userLng: Double,
    onSelectPlace: (MapPlace) -> Unit,
    onStartInAppNavigation: (MapPlace) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<MapPlace>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2) {
            results = emptyList()
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(300L)
        results = MapGeocoder.searchPlaces(q, userLat, userLng)
        searching = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Everest.Navy,
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Chọn điểm đến hành trình", style = MaterialTheme.typography.headlineSmall, color = Color.White)
            Text(
                "Xem lộ trình & dẫn đường trực tiếp ngay trên bản đồ Everest Box",
                style = MaterialTheme.typography.bodySmall,
                color = Everest.TextSecondary,
            )

            Row(
                Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.09f))
                    .border(1.dp, Everest.GlassStroke, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = Everest.Sky, modifier = Modifier.size(20.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text("VD: Sân bay Nội Bài, Hồ Gươm, Cây xăng…", style = MaterialTheme.typography.bodyMedium, color = Everest.TextTertiary)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                        cursorBrush = SolidColor(Everest.Sky),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (searching) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Everest.Sky, strokeWidth = 2.dp)
                } else if (query.isNotEmpty()) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Xóa",
                        tint = Everest.TextSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .bouncyClickable(onClick = { query = "" }),
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Cây xăng", "Bãi đỗ xe", "Quán cà phê", "Nhà hàng").forEach { quick ->
                    Box(
                        Modifier
                            .weight(1f)
                            .height(34.dp)
                            .bouncyClickable(onClick = { query = quick })
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.07f))
                            .border(1.dp, Everest.GlassStroke, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(quick, style = MaterialTheme.typography.labelSmall, color = Everest.Ice, maxLines = 1)
                    }
                }
            }

            LazyColumn(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 200.dp, max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (results.isEmpty() && !searching && query.trim().length >= 2) {
                    item {
                        Text(
                            "Không tìm thấy địa điểm phù hợp. Hãy thử thêm tên quận/thành phố.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Everest.TextSecondary,
                            modifier = Modifier.padding(vertical = 16.dp),
                        )
                    }
                }
                items(results) { place ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .bouncyClickable(onClick = { onSelectPlace(place) })
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(1.dp, Everest.GlassStroke, RoundedCornerShape(16.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        IconBadge(Icons.Rounded.Place, Everest.Blue, size = 36.dp)
                        Column(Modifier.weight(1f)) {
                            Text(
                                place.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val dist = place.distanceMeters?.let { MapGeocoder.formatDistance(it) + " • " }.orEmpty()
                            Text(
                                "$dist${place.address}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Everest.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            Modifier
                                .size(36.dp)
                                .bouncyClickable(onClick = { onStartInAppNavigation(place) })
                                .background(Everest.Success.copy(alpha = 0.2f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Navigation, contentDescription = "Dẫn đường trong app", tint = Everest.Success, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun MapControlButton(
    icon: ImageVector,
    description: String,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(36.dp)
            .bouncyClickable(onClick = onClick)
            .background(Color(0xD9061A3A), CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(18.dp))
    }
}

private data class TileCoord(val prefix: String, val z: Int, val tx: Int, val wx: Int, val ty: Int) {
    val y: Int get() = ty
    val key: String get() = "${prefix}_${z}_${wx}_$ty"
    val svKey: String get() = "sv_${z}_${wx}_$ty"
}

private fun computeVisibleTilesCenterFirst(
    lat: Double,
    lng: Double,
    z: Int,
    prefix: String,
    width: Int,
    height: Int,
): List<TileCoord> {
    val cx = lngToWorldX(lng, z)
    val cy = latToWorldY(lat, z)
    val left = cx - width / 2.0
    val top = cy - height / 2.0
    val tx0 = floor(left / TILE_PX).toInt()
    val ty0 = floor(top / TILE_PX).toInt()
    val tx1 = floor((left + width) / TILE_PX).toInt()
    val ty1 = floor((top + height) / TILE_PX).toInt()
    val maxT = 1 shl z
    val list = ArrayList<TileCoord>(((tx1 - tx0 + 1) * (ty1 - ty0 + 1)).coerceAtLeast(1))
    for (tx in tx0..tx1) {
        for (ty in ty0..ty1) {
            if (ty < 0 || ty >= maxT) continue
            val wx = ((tx % maxT) + maxT) % maxT
            list += TileCoord(prefix, z, tx, wx, ty)
        }
    }
    val centerTx = cx / TILE_PX
    val centerTy = cy / TILE_PX
    list.sortBy { t ->
        val dx = (t.tx + 0.5) - centerTx
        val dy = (t.ty + 0.5) - centerTy
        dx * dx + dy * dy
    }
    return list
}

private fun lngToWorldX(lng: Double, z: Int): Double = (lng + 180.0) / 360.0 * 2.0.pow(z) * TILE_PX

private fun latToWorldY(lat: Double, z: Int): Double {
    val rad = lat * PI / 180.0
    return (1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0 * 2.0.pow(z) * TILE_PX
}

private fun worldXToLng(x: Double, z: Int): Double = x / (2.0.pow(z) * TILE_PX) * 360.0 - 180.0

private fun worldYToLat(y: Double, z: Int): Double {
    val n = PI - 2.0 * PI * y / (2.0.pow(z) * TILE_PX)
    return 180.0 / PI * atan(0.5 * (exp(n) - exp(-n)))
}

/** Computes geographic forward azimuth in degrees [0..360) from (lat1, lng1) to (lat2, lng2). */
private fun computeBearingDeg(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Float {
    val phi1 = Math.toRadians(lat1)
    val phi2 = Math.toRadians(lat2)
    val dLambda = Math.toRadians(lng2 - lng1)
    val y = sin(dLambda) * cos(phi2)
    val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
    val deg = Math.toDegrees(atan2(y, x)).toFloat()
    return ((deg % 360f) + 360f) % 360f
}

/** Returns the current display rotation (ROTATION_0 / 90 / 180 / 270) for accurate compass axis remapping. */
private fun currentDisplayRotation(context: Context): Int = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        context.display?.rotation ?: Surface.ROTATION_0
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(WindowManager::class.java)?.defaultDisplay?.rotation ?: Surface.ROTATION_0
    }
}.getOrDefault(Surface.ROTATION_0)
