package com.deepalhome.app.api

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset

/** Where the car is, if it reported a GPS fix. */
data class CarLocation(val latitude: Double, val longitude: Double, val fixEpochSec: Long?)

/**
 * Finds the car's position anywhere in a condition payload, like deepal_sdk's
 * location.py: lat/latitude paired with lng/lon/longitude in the same object
 * (any depth, keys case-insensitive), (0, 0) and out-of-range values dropped,
 * and fixes stamped with a year-2000 gpsTime ignored (no satellite fix yet).
 */
object LocationParser {
    private val LAT = setOf("lat", "latitude")
    private val LNG = setOf("lng", "lon", "longitude")
    private const val MAX_DEPTH = 6
    private const val FIRST_VALID_FIX = 978_307_200L // 2001-01-01 UTC
    private const val MAX_AHEAD_SEC = 86_400L

    fun find(raw: JSONObject, reportedAtSec: Long?): CarLocation? {
        val found = search(raw, MAX_DEPTH) ?: return null
        var fix = found.fixEpochSec
        if (fix == null || (reportedAtSec != null && fix > reportedAtSec + MAX_AHEAD_SEC)) fix = reportedAtSec
        return found.copy(fixEpochSec = fix)
    }

    private fun search(node: Any?, depth: Int): CarLocation? {
        if (depth < 0) return null
        when (node) {
            is JSONObject -> {
                var lat: Double? = null
                var lng: Double? = null
                var fix: Long? = null
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val name = key.lowercase()
                    val value = node.raw(key)
                    when (name) {
                        in LAT -> lat = coerce(value)
                        in LNG -> lng = coerce(value)
                        "gpstime" -> fix = fixTime(value)
                    }
                }
                if (lat != null && lng != null && valid(lat, lng) && (fix == null || fix >= FIRST_VALID_FIX)) {
                    return CarLocation(lat, lng, fix)
                }
                val again = node.keys()
                while (again.hasNext()) {
                    search(node.raw(again.next()), depth - 1)?.let { return it }
                }
            }
            is JSONArray -> for (i in 0 until node.length()) search(node.rawAt(i), depth - 1)?.let { return it }
        }
        return null
    }

    private fun coerce(v: Any?): Double? = if (v is Boolean) null else asDouble(v)

    private fun fixTime(v: Any?): Long? {
        coerce(v)?.let { s -> return (if (s > 1e11) s / 1000 else s).toLong() }
        val t = (v as? String)?.trim() ?: return null
        return try {
            OffsetDateTime.parse(t).toEpochSecond()
        } catch (e: Exception) {
            try {
                LocalDateTime.parse(t.replace(' ', 'T')).toEpochSecond(ZoneOffset.UTC)
            } catch (e2: Exception) {
                null
            }
        }
    }

    private fun valid(lat: Double, lng: Double): Boolean =
        lat in -90.0..90.0 && lng in -180.0..180.0 && !(lat == 0.0 && lng == 0.0)
}
