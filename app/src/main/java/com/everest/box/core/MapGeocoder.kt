package com.everest.box.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class MapPlace(
    val name: String,
    val address: String,
    val lat: Double,
    val lng: Double,
    val distanceMeters: Double? = null,
)

data class RouteStep(
    val instruction: String,
    val streetName: String,
    val distanceMeters: Double,
    val lat: Double,
    val lng: Double,
    val maneuverType: String,
    val modifier: String,
)

data class RouteInfo(
    val points: List<Pair<Double, Double>>, // (lat, lng)
    val distanceMeters: Double,
    val durationSeconds: Double,
    val steps: List<RouteStep> = emptyList(),
)

data class InAppMapNavRequest(
    val query: String = "",
    val startImmediately: Boolean = true,
    val stopNavigation: Boolean = false,
    val id: Long = System.currentTimeMillis(),
)

/** Dispatches voice/external map navigation requests straight into the in-app LiveMapCard. */
object MapNavHub {
    private val _pending = MutableStateFlow<InAppMapNavRequest?>(null)
    val pending: StateFlow<InAppMapNavRequest?> = _pending.asStateFlow()

    fun request(query: String, startImmediately: Boolean) {
        if (query.isBlank()) return
        _pending.value = InAppMapNavRequest(query = query.trim(), startImmediately = startImmediately)
    }

    fun stopNavigation() {
        _pending.value = InAppMapNavRequest(stopNavigation = true)
    }

    fun consume(id: Long) {
        if (_pending.value?.id == id) _pending.value = null
    }
}

/**
 * Lightweight zero-API-key place search (Photon + Nominatim fallback) and driving
 * route polyline fetcher (OSRM) for the in-app Everest Box Map widget.
 */
object MapGeocoder {

    suspend fun searchPlaces(query: String, biasLat: Double, biasLng: Double): List<MapPlace> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.length < 2) return@withContext emptyList()
            val encoded = URLEncoder.encode(trimmed, "UTF-8")

            // 1. Photon geocoder (fast, biased to current GPS coordinates)
            val photonResults = runCatching {
                val url = "https://photon.komoot.io/api/?q=$encoded&lat=$biasLat&lon=$biasLng&limit=8"
                val json = httpGet(url) ?: return@runCatching emptyList()
                val features = JSONObject(json).optJSONArray("features") ?: return@runCatching emptyList()
                buildList {
                    for (i in 0 until features.length()) {
                        val f = features.getJSONObject(i)
                        val coords = f.getJSONObject("geometry").getJSONArray("coordinates")
                        val lng = coords.getDouble(0)
                        val lat = coords.getDouble(1)
                        val props = f.getJSONObject("properties")
                        val name = props.optString("name").ifBlank {
                            props.optString("street").ifBlank { props.optString("city") }
                        }
                        if (name.isBlank()) continue
                        val addrParts = listOfNotNull(
                            props.optString("housenumber").takeIf { it.isNotBlank() },
                            props.optString("street").takeIf { it.isNotBlank() && it != name },
                            props.optString("district").takeIf { it.isNotBlank() },
                            props.optString("city").takeIf { it.isNotBlank() && it != name },
                            props.optString("state").takeIf { it.isNotBlank() && it != name },
                        )
                        val address = addrParts.joinToString(", ").ifBlank {
                            props.optString("country").ifBlank { "%.4f, %.4f".format(lat, lng) }
                        }
                        add(
                            MapPlace(
                                name = name,
                                address = address,
                                lat = lat,
                                lng = lng,
                                distanceMeters = haversineMeters(biasLat, biasLng, lat, lng),
                            ),
                        )
                    }
                }
            }.getOrDefault(emptyList())

            if (photonResults.isNotEmpty()) {
                return@withContext photonResults.sortedBy { it.distanceMeters ?: Double.MAX_VALUE }
            }

            // 2. Nominatim fallback (especially good for exact Vietnamese street addresses)
            runCatching {
                val url = "https://nominatim.openstreetmap.org/search?format=json&q=$encoded&limit=8&accept-language=vi"
                val json = httpGet(url) ?: return@runCatching emptyList()
                val arr = JSONArray(json)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val lat = o.getString("lat").toDoubleOrNull() ?: continue
                        val lng = o.getString("lon").toDoubleOrNull() ?: continue
                        val display = o.optString("display_name")
                        val parts = display.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                        val name = parts.firstOrNull() ?: display
                        val addr = parts.drop(1).take(3).joinToString(", ")
                        add(
                            MapPlace(
                                name = name,
                                address = addr,
                                lat = lat,
                                lng = lng,
                                distanceMeters = haversineMeters(biasLat, biasLng, lat, lng),
                            ),
                        )
                    }
                }.sortedBy { it.distanceMeters ?: Double.MAX_VALUE }
            }.getOrDefault(emptyList())
        }

    suspend fun fetchRoute(
        fromLat: Double,
        fromLng: Double,
        toLat: Double,
        toLng: Double,
    ): RouteInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://router.project-osrm.org/route/v1/driving/" +
                "$fromLng,$fromLat;$toLng,$toLat?overview=full&geometries=geojson&steps=true"
            val json = httpGet(url) ?: return@runCatching null
            val routes = JSONObject(json).optJSONArray("routes") ?: return@runCatching null
            if (routes.length() == 0) return@runCatching null
            val route = routes.getJSONObject(0)
            val dist = route.optDouble("distance", 0.0)
            val dur = route.optDouble("duration", 0.0)
            val coords = route.getJSONObject("geometry").getJSONArray("coordinates")
            val pts = ArrayList<Pair<Double, Double>>(coords.length())
            for (i in 0 until coords.length()) {
                val c = coords.getJSONArray(i)
                pts += c.getDouble(1) to c.getDouble(0) // (lat, lng)
            }
            val parsedSteps = ArrayList<RouteStep>()
            val legs = route.optJSONArray("legs")
            if (legs != null && legs.length() > 0) {
                val stepsArr = legs.getJSONObject(0).optJSONArray("steps")
                if (stepsArr != null) {
                    for (i in 0 until stepsArr.length()) {
                        val s = stepsArr.getJSONObject(i)
                        val maneuver = s.optJSONObject("maneuver") ?: continue
                        val loc = maneuver.optJSONArray("location") ?: continue
                        val mLng = loc.optDouble(0, fromLng)
                        val mLat = loc.optDouble(1, fromLat)
                        val type = maneuver.optString("type", "continue")
                        val modifier = maneuver.optString("modifier", "straight")
                        val street = s.optString("name", "").trim()
                        val sDist = s.optDouble("distance", 0.0)
                        parsedSteps += RouteStep(
                            instruction = formatVietnameseStep(type, modifier, street),
                            streetName = street,
                            distanceMeters = sDist,
                            lat = mLat,
                            lng = mLng,
                            maneuverType = type,
                            modifier = modifier,
                        )
                    }
                }
            }
            RouteInfo(
                points = pts,
                distanceMeters = dist,
                durationSeconds = dur,
                steps = parsedSteps,
            )
        }.getOrNull()
    }

    private fun formatVietnameseStep(type: String, modifier: String, street: String): String {
        val intoStreet = if (street.isNotBlank()) " vào $street" else ""
        val onStreet = if (street.isNotBlank()) " trên $street" else ""
        return when (type) {
            "arrive" -> "Đã đến điểm đích"
            "depart" -> if (street.isNotBlank()) "Đi theo $street" else "Khởi hành theo lộ trình"
            "roundabout", "rotary" -> "Vào vòng xuyến$intoStreet"
            "merge" -> "Nhập làn$intoStreet"
            "fork", "off ramp", "on ramp" -> when {
                modifier.contains("left") -> "Đi nhánh trái$intoStreet"
                modifier.contains("right") -> "Đi nhánh phải$intoStreet"
                else -> "Đi thẳng$onStreet"
            }
            else -> when (modifier) {
                "left" -> "Rẽ trái$intoStreet"
                "slight left" -> "Chếch sang trái$intoStreet"
                "sharp left" -> "Rẽ gắt sang trái$intoStreet"
                "right" -> "Rẽ phải$intoStreet"
                "slight right" -> "Chếch sang phải$intoStreet"
                "sharp right" -> "Rẽ gắt sang phải$intoStreet"
                "uturn" -> "Quay đầu$onStreet"
                else -> "Đi thẳng$onStreet"
            }
        }
    }

    private fun httpGet(url: String): String? = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 7000
            readTimeout = 7000
            setRequestProperty("User-Agent", "EverestBoxCarApp/1.0 (Android)")
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (conn.responseCode == 200) conn.inputStream.bufferedReader().use { it.readText() }
            else null
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }

    fun formatDistance(meters: Double): String =
        if (meters < 1000.0) "${meters.toInt()} m"
        else "%.1f km".format(meters / 1000.0)

    fun formatDuration(seconds: Double): String {
        val mins = (seconds / 60.0).toInt().coerceAtLeast(1)
        return if (mins < 60) "$mins phút"
        else "${mins / 60} giờ ${mins % 60} phút"
    }
}
