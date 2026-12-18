package com.deepalhome.app.data

import org.json.JSONObject

/**
 * Works out trips from the status snapshots the app reads from the Changan cloud
 * (the cloud keeps no trip history of its own that the app can read).
 *
 * A trip starts when the odometer goes up (or the car reports a speed) and ends when
 * the car is switched off, or the odometer hasn't moved for [IDLE_END_SEC]. Start and
 * end times are as precise as the snapshots: about every 15 minutes in the background,
 * every few minutes while the app is open, plus whatever the car sends when it's
 * switched on or off.
 *
 * Pure Kotlin (plus org.json) so it can be tested off the device.
 */
object TripDetector {
    const val IDLE_END_SEC = 20 * 60L
    const val MAX_GAP_SEC = 6 * 3600L
    const val MIN_TRIP_KM = 0.3
    private const val MOVE_KM = 0.2
    private const val MOVE_KMH = 3.0

    data class Sample(
        val timeSec: Long,
        val odoKm: Double?,
        val soc: Int?,
        val rangeKm: Int?,
        val poweredOn: Boolean,
        val speedKmh: Double?,
        val lat: Double?,
        val lng: Double?,
    )

    data class Open(val start: Sample, val last: Sample, val lastMoveSec: Long, val maxSpeed: Double)

    data class State(val prev: Sample? = null, val open: Open? = null)

    data class Trip(
        val startSec: Long,
        val endSec: Long,
        val startOdo: Double,
        val endOdo: Double,
        val startSoc: Int?,
        val endSoc: Int?,
        val startRange: Int?,
        val endRange: Int?,
        val startLat: Double?,
        val startLng: Double?,
        val endLat: Double?,
        val endLng: Double?,
        val maxSpeed: Double,
    ) {
        val distanceKm get() = endOdo - startOdo
        val durationSec get() = (endSec - startSec).coerceAtLeast(0)
        val socUsed get() = if (startSoc != null && endSoc != null) startSoc - endSoc else null
    }

    /** Feeds one snapshot in. Returns the new state and a finished trip, if one ended. */
    fun step(state: State, s: Sample): Pair<State, Trip?> {
        val odo = s.odoKm ?: return state to null
        val prev = state.prev
        // The same car report read twice: nothing new.
        if (prev != null && s.timeSec <= prev.timeSec && odo == prev.odoKm) return state to null

        var open = state.open
        var finished: Trip? = null

        // A long silence with the trip still open: close it where we last saw the car moving.
        if (open != null && s.timeSec - open.last.timeSec > MAX_GAP_SEC) {
            finished = close(open, open.last)
            open = null
        }

        val moved = prev?.odoKm != null && odo - prev.odoKm!! >= MOVE_KM
        val moving = moved || (s.speedKmh ?: 0.0) > MOVE_KMH

        if (open == null) {
            if (moving) {
                // The trip began some time after the previous snapshot; start from it if it's recent.
                val start = if (prev?.odoKm != null && s.timeSec - prev.timeSec <= MAX_GAP_SEC && odo >= prev.odoKm!!) prev else s
                open = Open(start, s, s.timeSec, maxOf(s.speedKmh ?: 0.0, start.speedKmh ?: 0.0))
            }
        } else {
            val o: Open = open
            val stillMoving = odo - (o.last.odoKm ?: odo) >= MOVE_KM || (s.speedKmh ?: 0.0) > MOVE_KMH
            if (stillMoving && !s.poweredOn && (s.speedKmh ?: 0.0) <= MOVE_KMH) {
                // The switch-off report: it carries the last bit of distance, and the trip is over.
                val o2 = o.copy(last = s, lastMoveSec = s.timeSec)
                if (finished == null) finished = close(o2, s)
                open = null
            } else if (stillMoving) {
                open = o.copy(last = s, lastMoveSec = s.timeSec, maxSpeed = maxOf(o.maxSpeed, s.speedKmh ?: 0.0))
            } else if (!s.poweredOn || s.timeSec - o.lastMoveSec >= IDLE_END_SEC) {
                // Parked. The switch-off report itself is the best "arrived" snapshot when it's close by.
                val end = if (!s.poweredOn && s.timeSec - o.last.timeSec <= 15 * 60) s else o.last
                val t = close(o, end)
                if (finished == null) finished = t
                open = null
            } else {
                // Stopped for a moment with the car on (traffic lights, a queue): keep the trip open.
                open = o
            }
        }
        val keep = finished?.takeIf { it.distanceKm >= MIN_TRIP_KM }
        return State(prev = s, open = open) to keep
    }

    private fun close(o: Open, end: Sample): Trip {
        val endOdo = maxOf(end.odoKm ?: o.last.odoKm ?: 0.0, o.last.odoKm ?: 0.0)
        return Trip(
            startSec = o.start.timeSec,
            endSec = maxOf(end.timeSec, o.start.timeSec),
            startOdo = o.start.odoKm ?: endOdo,
            endOdo = endOdo,
            startSoc = o.start.soc,
            endSoc = end.soc ?: o.last.soc,
            startRange = o.start.rangeKm,
            endRange = end.rangeKm ?: o.last.rangeKm,
            startLat = o.start.lat,
            startLng = o.start.lng,
            endLat = end.lat ?: o.last.lat,
            endLng = end.lng ?: o.last.lng,
            maxSpeed = o.maxSpeed,
        )
    }

    // ---- saving the in-progress state between app runs ---------------------------------

    fun stateToJson(st: State): String = JSONObject().apply {
        st.prev?.let { put("prev", sampleJson(it)) }
        st.open?.let {
            put("open", JSONObject().put("start", sampleJson(it.start)).put("last", sampleJson(it.last))
                .put("lastMove", it.lastMoveSec).put("maxSpeed", it.maxSpeed))
        }
    }.toString()

    fun stateFromJson(text: String?): State {
        if (text.isNullOrBlank()) return State()
        return try {
            val j = JSONObject(text)
            val prev = j.optJSONObject("prev")?.let(::sampleFrom)
            val open = j.optJSONObject("open")?.let {
                Open(sampleFrom(it.getJSONObject("start")), sampleFrom(it.getJSONObject("last")), it.getLong("lastMove"), it.optDouble("maxSpeed", 0.0))
            }
            State(prev, open)
        } catch (e: Exception) {
            State()
        }
    }

    private fun sampleJson(s: Sample) = JSONObject().apply {
        put("t", s.timeSec); put("on", s.poweredOn)
        s.odoKm?.let { put("odo", it) }; s.soc?.let { put("soc", it) }; s.rangeKm?.let { put("range", it) }
        s.speedKmh?.let { put("speed", it) }; s.lat?.let { put("lat", it) }; s.lng?.let { put("lng", it) }
    }

    private fun sampleFrom(j: JSONObject) = Sample(
        timeSec = j.getLong("t"),
        odoKm = if (j.has("odo")) j.getDouble("odo") else null,
        soc = if (j.has("soc")) j.getInt("soc") else null,
        rangeKm = if (j.has("range")) j.getInt("range") else null,
        poweredOn = j.optBoolean("on", false),
        speedKmh = if (j.has("speed")) j.getDouble("speed") else null,
        lat = if (j.has("lat")) j.getDouble("lat") else null,
        lng = if (j.has("lng")) j.getDouble("lng") else null,
    )
}
