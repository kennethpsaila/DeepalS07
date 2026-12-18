package com.deepalhome.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Plan route: driving route from the car to a destination, a check against the range the car
 * reports, and charging stops along the way when the range isn't enough.
 *
 * - Route: OSRM (router.project-osrm.org, free, OpenStreetMap roads).
 * - Chargers: OpenStreetMap charging stations near the route, via the Overpass API.
 * - Range: the car's own estimate, with a 10 % safety margin and a reserve kept at arrival.
 *
 * The planning itself ([plan]) is plain Kotlin with no network, so it can be tested on its own.
 */
object RoutePlanner {

    data class LatLon(val lat: Double, val lon: Double)

    data class Route(val points: List<LatLon>, val distanceKm: Double, val durationMin: Double) {
        /** Distance along the route (km) at each point. */
        val along: List<Double> by lazy {
            val out = ArrayList<Double>(points.size)
            var d = 0.0
            points.forEachIndexed { i, p -> if (i > 0) d += distanceKm(points[i - 1], p); out += d }
            // Scale so the last point matches the road distance the router reported.
            val k = if (d > 0) distanceKm / d else 1.0
            out.map { it * k }
        }
    }

    data class Charger(
        val name: String,
        val operator: String?,
        val position: LatLon,
        val powerKw: Double?,
        val sockets: Int?,
    )

    /** A charger placed on the route: how far along it is and how far off the road. */
    data class RouteCharger(val charger: Charger, val alongKm: Double, val offRouteKm: Double)

    data class Stop(
        val charger: RouteCharger,
        /** Battery left when arriving at this charger (estimate). */
        val arrivePercent: Int,
        /** Charge to this level before driving on. */
        val chargeToPercent: Int,
    )

    sealed class Plan {
        abstract val route: Route
        abstract val startPercent: Int
        abstract val startRangeKm: Double

        /** Enough range: no stop needed. */
        data class Direct(override val route: Route, override val startPercent: Int, override val startRangeKm: Double, val arrivePercent: Int, val arriveRangeKm: Double) : Plan()

        /** Needs charging: the stops in order. */
        data class WithStops(override val route: Route, override val startPercent: Int, override val startRangeKm: Double, val stops: List<Stop>, val arrivePercent: Int, val arriveRangeKm: Double) : Plan()

        /** Not reachable even with the chargers found: [stops] got as far as [stuckAtKm]. */
        data class NotReachable(override val route: Route, override val startPercent: Int, override val startRangeKm: Double, val stops: List<Stop>, val stuckAtKm: Double) : Plan()
    }

    /** Use only 90 % of the car's range estimate (hills, speed, cold, air conditioning). */
    const val SAFETY = 0.9
    /** Charge to 80 % at each stop: fast charging slows down a lot above that. */
    const val CHARGE_TO = 80
    /** Arrive anywhere with at least this much battery left. */
    const val RESERVE_PERCENT = 10
    /** Chargers further than this from the road are ignored. */
    const val MAX_OFF_ROUTE_KM = 3.0

    /**
     * Works out whether the car gets there and, if not, picks charging stops: each time the
     * furthest charger it can still reach with the reserve kept (among equally far ones, the
     * most powerful).
     */
    fun plan(route: Route, socPercent: Int, rangeKm: Double, chargers: List<RouteCharger>): Plan {
        val soc = socPercent.coerceIn(1, 100)
        // Full-battery range implied by what the car reports now.
        val fullKm = rangeKm * 100.0 / soc
        val kmPerPercent = fullKm / 100.0
        val reserveKm = RESERVE_PERCENT * kmPerPercent
        fun drivable(rangeNow: Double) = max(0.0, rangeNow * SAFETY - reserveKm)

        var pos = 0.0
        var rangeHere = rangeKm
        val stops = mutableListOf<Stop>()
        val sorted = chargers.sortedBy { it.alongKm }
        while (route.distanceKm - pos > drivable(rangeHere)) {
            val reach = pos + drivable(rangeHere)
            val candidates = sorted.filter { it.alongKm > pos + 1.0 && it.alongKm + it.offRouteKm <= reach }
            if (candidates.isEmpty() || stops.size >= 10) {
                return Plan.NotReachable(route, soc, rangeKm, stops, pos)
            }
            // Furthest reachable; within the last 15 km of reach, prefer the most powerful.
            val far = candidates.maxOf { it.alongKm }
            val pick = candidates.filter { it.alongKm >= far - 15 }.maxWith(compareBy<RouteCharger>({ it.charger.powerKw ?: 0.0 }, { it.alongKm }))
            val usedKm = (pick.alongKm - pos + pick.offRouteKm) / SAFETY
            val arrive = ((rangeHere - usedKm) / kmPerPercent).roundToInt().coerceIn(0, 100)
            stops += Stop(pick, arrive, CHARGE_TO)
            pos = pick.alongKm
            rangeHere = CHARGE_TO * kmPerPercent - pick.offRouteKm / SAFETY
        }
        val leftKm = rangeHere - (route.distanceKm - pos) / SAFETY
        val arrivePct = (leftKm / kmPerPercent).roundToInt().coerceIn(0, 100)
        return if (stops.isEmpty()) Plan.Direct(route, soc, rangeKm, arrivePct, max(0.0, leftKm))
        else Plan.WithStops(route, soc, rangeKm, stops, arrivePct, max(0.0, leftKm))
    }

    /** Places chargers on the route; drops those too far from the road and merges duplicates. */
    fun placeOnRoute(route: Route, chargers: List<Charger>): List<RouteCharger> {
        val pts = route.points
        val along = route.along
        // Check every ~150 m of route at most, to keep this quick on long trips.
        val step = max(1, pts.size / 4000)
        val placed = chargers.mapNotNull { c ->
            var best = Double.MAX_VALUE
            var bestAlong = 0.0
            var i = 0
            while (i < pts.size) {
                val d = distanceKm(pts[i], c.position)
                if (d < best) { best = d; bestAlong = along[i] }
                i += step
            }
            if (best <= MAX_OFF_ROUTE_KM) RouteCharger(c, bestAlong, best) else null
        }
        // Several charge points of one site are often mapped separately: keep one per 150 m.
        val out = mutableListOf<RouteCharger>()
        placed.sortedByDescending { it.charger.powerKw ?: 0.0 }.forEach { rc ->
            if (out.none { distanceKm(it.charger.position, rc.charger.position) < 0.15 }) out += rc
        }
        return out.sortedBy { it.alongKm }
    }

    fun distanceKm(a: LatLon, b: LatLon): Double {
        val r = 6371.0
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lon - a.lon)
        val h = sin(dLat / 2).let { it * it } + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).let { it * it }
        return 2 * r * asin(min(1.0, sqrt(h)))
    }

    // ------------------------------------------------------------------ network (call off the main thread)

    private const val UA = "DeepalS07-app (personal use)"

    /** Driving route from OSRM. */
    fun fetchRoute(from: LatLon, to: LatLon): Route {
        val url = String.format(
            Locale.US,
            "https://router.project-osrm.org/route/v1/driving/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson",
            from.lon, from.lat, to.lon, to.lat,
        )
        val json = JSONObject(get(url))
        if (json.optString("code") != "Ok") throw RouteException(
            if (json.optString("code") == "NoRoute") "There's no road route to that place (it may need a ferry)." else "The route service couldn't plan this route."
        )
        val r = json.getJSONArray("routes").getJSONObject(0)
        val coords = r.getJSONObject("geometry").getJSONArray("coordinates")
        val pts = (0 until coords.length()).map { i -> coords.getJSONArray(i).let { LatLon(it.getDouble(1), it.getDouble(0)) } }
        return Route(pts, r.getDouble("distance") / 1000.0, r.getDouble("duration") / 60.0)
    }

    /** Charging stations within [MAX_OFF_ROUTE_KM] of the route, from OpenStreetMap. */
    fun fetchChargers(route: Route): List<Charger> {
        // Sample the route roughly every 2 km for the search line.
        val along = route.along
        val sample = mutableListOf<LatLon>()
        var next = 0.0
        route.points.forEachIndexed { i, p -> if (along[i] >= next || i == route.points.lastIndex) { sample += p; next = along[i] + 2.0 } }
        val line = sample.joinToString(",") { String.format(Locale.US, "%.5f,%.5f", it.lat, it.lon) }
        val radius = (MAX_OFF_ROUTE_KM * 1000).toInt()
        val query = "[out:json][timeout:40];nwr[\"amenity\"=\"charging_station\"](around:$radius,$line);out center tags;"
        val body = "data=" + URLEncoder.encode(query, "UTF-8")
        var last: Exception? = null
        for (server in listOf("https://overpass-api.de/api/interpreter", "https://overpass.kumi.systems/api/interpreter")) {
            try {
                return parseChargers(JSONObject(post(server, body)))
            } catch (e: Exception) { last = e }
        }
        throw RouteException("Couldn't load charging stations right now (${last?.message ?: "no answer"}).")
    }

    fun parseChargers(json: JSONObject): List<Charger> {
        val els = json.optJSONArray("elements") ?: JSONArray()
        return (0 until els.length()).mapNotNull { i ->
            val e = els.getJSONObject(i)
            val lat = if (e.has("lat")) e.getDouble("lat") else e.optJSONObject("center")?.optDouble("lat") ?: return@mapNotNull null
            val lon = if (e.has("lon")) e.getDouble("lon") else e.optJSONObject("center")?.optDouble("lon") ?: return@mapNotNull null
            val tags = e.optJSONObject("tags") ?: JSONObject()
            if (tags.optString("access") in setOf("private", "no", "customers_only_private")) return@mapNotNull null
            val power = tags.keys().asSequence()
                .filter { (it.startsWith("socket:") && it.endsWith(":output")) || it == "charging_station:output" || it == "maxpower" }
                .mapNotNull { parsePowerKw(tags.optString(it)) }
                .maxOrNull()
            val name = tags.optString("name").ifBlank { null }
                ?: tags.optString("operator").ifBlank { null }?.let { "$it charger" }
                ?: tags.optString("brand").ifBlank { null }?.let { "$it charger" }
                ?: "Charging station"
            Charger(
                name = name,
                operator = tags.optString("operator").ifBlank { null }?.takeIf { it != name && "$it charger" != name },
                position = LatLon(lat, lon),
                powerKw = power,
                sockets = tags.optString("capacity").toIntOrNull(),
            )
        }
    }

    /** "150 kW", "22kW", "7400 W", "50" → kW. */
    fun parsePowerKw(text: String): Double? {
        val t = text.lowercase(Locale.US).split(';').first().trim()
        val n = Regex("([0-9]+(?:[.,][0-9]+)?)").find(t)?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull() ?: return null
        return when {
            "kw" in t -> n
            t.endsWith("w") || "watt" in t -> n / 1000.0
            n > 1000 -> n / 1000.0
            else -> n
        }.takeIf { it in 1.0..1000.0 }
    }

    private fun get(url: String): String = request(url, null)
    private fun post(url: String, body: String): String = request(url, body)

    private fun request(url: String, body: String?): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000
            c.readTimeout = 45_000
            c.setRequestProperty("User-Agent", UA)
            c.setRequestProperty("Accept", "application/json")
            if (body != null) {
                c.requestMethod = "POST"
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                c.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) throw RouteException("Server answered $code")
            return text
        } finally {
            c.disconnect()
        }
    }

    class RouteException(message: String) : Exception(message)
}
