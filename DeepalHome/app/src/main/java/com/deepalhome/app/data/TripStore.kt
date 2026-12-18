package com.deepalhome.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.deepalhome.app.api.VehicleStatus

/** A saved trip, with its database id. */
data class SavedTrip(val id: Long, val trip: TripDetector.Trip)

/** Trips kept on this device in a small SQLite database. Old ones are deleted after the chosen number of days. */
class TripStore private constructor(context: Context) : SQLiteOpenHelper(context, "trips.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE trips (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                start_sec INTEGER NOT NULL UNIQUE, end_sec INTEGER NOT NULL,
                start_odo REAL NOT NULL, end_odo REAL NOT NULL,
                start_soc INTEGER, end_soc INTEGER, start_range INTEGER, end_range INTEGER,
                start_lat REAL, start_lng REAL, end_lat REAL, end_lng REAL,
                max_speed REAL NOT NULL DEFAULT 0)""",
        )
        db.execSQL("CREATE INDEX trips_end ON trips(end_sec)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun add(t: TripDetector.Trip) {
        val v = ContentValues().apply {
            put("start_sec", t.startSec); put("end_sec", t.endSec)
            put("start_odo", t.startOdo); put("end_odo", t.endOdo)
            put("start_soc", t.startSoc); put("end_soc", t.endSoc)
            put("start_range", t.startRange); put("end_range", t.endRange)
            put("start_lat", t.startLat); put("start_lng", t.startLng)
            put("end_lat", t.endLat); put("end_lng", t.endLng)
            put("max_speed", t.maxSpeed)
        }
        writableDatabase.insertWithOnConflict("trips", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    /** Newest first. */
    fun all(): List<SavedTrip> = readableDatabase.rawQuery("SELECT * FROM trips ORDER BY start_sec DESC", null).use { c ->
        buildList { while (c.moveToNext()) add(read(c)) }
    }

    fun delete(id: Long) { writableDatabase.delete("trips", "id = ?", arrayOf(id.toString())) }

    fun deleteAll() { writableDatabase.delete("trips", null, null) }

    fun purgeOlderThan(days: Int) {
        val cutoff = System.currentTimeMillis() / 1000 - days * 86_400L
        writableDatabase.delete("trips", "end_sec < ?", arrayOf(cutoff.toString()))
    }

    private fun read(c: Cursor): SavedTrip {
        fun d(n: String) = c.getColumnIndexOrThrow(n).let { if (c.isNull(it)) null else c.getDouble(it) }
        fun i(n: String) = c.getColumnIndexOrThrow(n).let { if (c.isNull(it)) null else c.getInt(it) }
        fun l(n: String) = c.getLong(c.getColumnIndexOrThrow(n))
        return SavedTrip(
            l("id"),
            TripDetector.Trip(
                startSec = l("start_sec"), endSec = l("end_sec"),
                startOdo = d("start_odo") ?: 0.0, endOdo = d("end_odo") ?: 0.0,
                startSoc = i("start_soc"), endSoc = i("end_soc"),
                startRange = i("start_range"), endRange = i("end_range"),
                startLat = d("start_lat"), startLng = d("start_lng"),
                endLat = d("end_lat"), endLng = d("end_lng"),
                maxSpeed = d("max_speed") ?: 0.0,
            ),
        )
    }

    companion object {
        @Volatile private var instance: TripStore? = null
        fun get(context: Context): TripStore =
            instance ?: synchronized(this) { instance ?: TripStore(context.applicationContext).also { instance = it } }
    }
}

/** Feeds each new status into the trip detector and saves finished trips. */
object TripRecorder {
    private const val PREFS = "trip_recorder"

    /** Bumped whenever a trip is saved or deleted, so the Trips page reloads. */
    val changes = kotlinx.coroutines.flow.MutableStateFlow(0)

    @Synchronized
    fun onStatus(context: Context, status: VehicleStatus, fetchedAtMs: Long) {
        val settings = AppSettings.load(context)
        if (!settings.recordTrips) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val state = TripDetector.stateFromJson(prefs.getString("state", null))
        val sample = TripDetector.Sample(
            timeSec = status.lastUpdatedEpochSec ?: (fetchedAtMs / 1000),
            odoKm = status.odometerKm,
            soc = status.socPercent,
            rangeKm = status.rangeKm,
            poweredOn = status.poweredOn,
            speedKmh = status.speedKmh,
            lat = status.location?.latitude,
            lng = status.location?.longitude,
        )
        val (next, trip) = TripDetector.step(state, sample)
        prefs.edit().putString("state", TripDetector.stateToJson(next)).apply()
        val store = TripStore.get(context)
        if (trip != null) store.add(trip)
        store.purgeOlderThan(settings.tripKeepDays)
        if (trip != null) changes.value += 1
    }

    /** Forget any half-recorded trip (used when recording is switched off or the user logs out). */
    fun reset(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }
}
