package com.deepals07.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.deepals07.app.api.VehicleStatus

/** Small readings for the Energy page (battery % and what was on), kept for 31 days on this device only. */
class EnergyStore private constructor(private val context: Context) : SQLiteOpenHelper(context, "energy.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE samples (t INTEGER PRIMARY KEY, soc INTEGER NOT NULL, charging INTEGER NOT NULL, car_on INTEGER NOT NULL, climate INTEGER NOT NULL, heating INTEGER NOT NULL, phone_wh REAL NOT NULL DEFAULT 0)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL("ALTER TABLE samples ADD COLUMN phone_wh REAL NOT NULL DEFAULT 0")
    }

    /** Saves a reading from a status report; the same report time is only stored once. */
    fun record(s: VehicleStatus, nowMs: Long) {
        val soc = s.socPercent ?: return
        val t = s.lastUpdatedEpochSec ?: (nowMs / 1000)
        val v = ContentValues().apply {
            put("t", t)
            put("soc", soc)
            put("charging", if (s.charging == true) 1 else 0)
            put("car_on", if (s.poweredOn) 1 else 0)
            put("climate", if (s.acOn == true || s.defrostOn == true) 1 else 0)
            put("heating", if (s.seatHeat.any { (it ?: 0) > 0 } || s.seatVent.any { (it ?: 0) > 0 } || s.steeringHeaterOn == true) 1 else 0)
        }
        val phoneWh = PhoneCharging.energySinceLastCheck(context, carOn = s.poweredOn, nowMs = nowMs)
        v.put("phone_wh", phoneWh)
        val row = writableDatabase.insertWithOnConflict("samples", null, v, SQLiteDatabase.CONFLICT_IGNORE)
        // Same car report seen again: keep the phone energy measured since, on that reading.
        if (row == -1L && phoneWh > 0) writableDatabase.execSQL("UPDATE samples SET phone_wh = phone_wh + ? WHERE t = ?", arrayOf<Any>(phoneWh, t))
        writableDatabase.delete("samples", "t < ?", arrayOf((nowMs / 1000 - 31L * 86_400).toString()))
    }

    fun since(fromSec: Long): List<EnergyAnalysis.Sample> {
        val out = mutableListOf<EnergyAnalysis.Sample>()
        readableDatabase.rawQuery("SELECT t, soc, charging, car_on, climate, heating, phone_wh FROM samples WHERE t >= ? ORDER BY t", arrayOf(fromSec.toString())).use { c ->
            while (c.moveToNext()) out += EnergyAnalysis.Sample(c.getLong(0), c.getInt(1), c.getInt(2) == 1, c.getInt(3) == 1, c.getInt(4) == 1, c.getInt(5) == 1, c.getDouble(6))
        }
        return out
    }

    fun deleteAll() { writableDatabase.delete("samples", null, null) }

    companion object {
        @Volatile private var instance: EnergyStore? = null
        fun get(context: Context): EnergyStore = instance ?: synchronized(this) {
            instance ?: EnergyStore(context.applicationContext).also { instance = it }
        }
    }
}

/**
 * Measures how much energy the car gave your phone, from the phone's own battery: when the phone is charging
 * while the car is switched on, the rise in phone battery × the phone's real capacity, plus charger losses
 * (about 30 % on a wireless pad, 10 % on a cable; Android says which one is in use).
 */
object PhoneCharging {
    private const val PREFS = "phone_charging"
    /** Phone battery voltage used to turn mAh into Wh. */
    private const val NOMINAL_V = 3.85

    fun energySinceLastCheck(context: Context, carOn: Boolean, nowMs: Long): Double {
        val battery = context.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED)) ?: return 0.0
        val level = battery.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1)
        val scale = battery.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100)
        if (level < 0 || scale <= 0) return 0.0
        val pct = level * 100.0 / scale
        val plugged = battery.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, 0)
        val charging = plugged != 0
        val wireless = plugged == android.os.BatteryManager.BATTERY_PLUGGED_WIRELESS

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val lastPct = prefs.getFloat("pct", -1f).toDouble()
        val lastMs = prefs.getLong("ms", 0L)
        val lastFromCar = prefs.getBoolean("fromCar", false)
        val fromCar = charging && carOn
        prefs.edit().putFloat("pct", pct.toFloat()).putLong("ms", nowMs).putBoolean("fromCar", fromCar).apply()

        // Count only when the phone was charging from the car at both checks, less than an hour apart.
        if (!fromCar || !lastFromCar || lastPct < 0 || nowMs - lastMs > 3_600_000L) return 0.0
        val gained = pct - lastPct
        if (gained <= 0) return 0.0
        val capacityWh = phoneCapacityWh(context, pct) ?: 17.0 // typical phone if Android doesn't say
        val efficiency = if (wireless) 0.70 else 0.90
        return gained / 100.0 * capacityWh / efficiency
    }

    /** The phone's full capacity in Wh, from Android's charge counter, or null if the phone doesn't report it. */
    private fun phoneCapacityWh(context: Context, pct: Double): Double? {
        if (pct < 5) return null
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? android.os.BatteryManager ?: return null
        val microAh = bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
        if (microAh <= 0 || microAh == Int.MIN_VALUE) return null
        val fullMah = microAh / 1000.0 / (pct / 100.0)
        return (fullMah * NOMINAL_V / 1000.0).takeIf { it in 5.0..40.0 }
    }
}
