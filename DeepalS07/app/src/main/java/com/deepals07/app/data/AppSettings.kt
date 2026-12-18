package com.deepals07.app.data

import android.content.Context

/** User preferences (nothing secret here). */
data class AppSettings(
    val refreshMinutes: Int = 2,
    val keepScreenOn: Boolean = true,
    val darkMode: Boolean = false,
    val alertChargingDone: Boolean = true,
    val alertLowBattery: Boolean = true,
    val lowBatteryPercent: Int = 20,
    val alertUnlocked: Boolean = true,
    val alertOpenWhileParked: Boolean = true,
    val alertTyres: Boolean = true,
    val alertWarnings: Boolean = true,
    // Summer / Winter Mode
    val modeUnlock: Boolean = true,
    val modeWindows: Boolean = true,
    val modePassengerSeat: Boolean = true,
    val modeMinutes: Int = 20,
    // Trips
    val recordTrips: Boolean = true,
    val tripKeepDays: Int = 30,
    /** Battery version for the Energy page: "LFP" (78 kWh), "NCM" (79.97 kWh) or "UNKNOWN". */
    val battery: String = "LFP",
    // Map
    val mapThreeD: Boolean = false,
    // Car picture on Home: true = show the whole car (for pictures on a plain background), false = fill the space
    val carPictureWhole: Boolean = true,
    // Play the short car animation when the app opens
    val openingAnimation: Boolean = true,
) {
    fun save(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt("refreshMinutes", refreshMinutes)
            .putBoolean("keepScreenOn", keepScreenOn)
            .putBoolean("darkMode", darkMode)
            .putBoolean("alertChargingDone", alertChargingDone)
            .putBoolean("alertLowBattery", alertLowBattery)
            .putInt("lowBatteryPercent", lowBatteryPercent)
            .putBoolean("alertUnlocked", alertUnlocked)
            .putBoolean("alertOpenWhileParked", alertOpenWhileParked)
            .putBoolean("alertTyres", alertTyres)
            .putBoolean("alertWarnings", alertWarnings)
            .putBoolean("modeUnlock", modeUnlock)
            .putBoolean("modeWindows", modeWindows)
            .putBoolean("modePassengerSeat", modePassengerSeat)
            .putInt("modeMinutes", modeMinutes)
            .putBoolean("recordTrips", recordTrips)
            .putInt("tripKeepDays", tripKeepDays)
            .putString("battery", battery)
            .putBoolean("mapThreeD", mapThreeD)
            .putBoolean("carPictureWhole", carPictureWhole)
            .putBoolean("openingAnimation", openingAnimation)
            .apply()
    }

    companion object {
        private const val PREFS = "settings"

        fun load(context: Context): AppSettings {
            val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val d = AppSettings()
            return AppSettings(
                refreshMinutes = p.getInt("refreshMinutes", d.refreshMinutes),
                keepScreenOn = p.getBoolean("keepScreenOn", d.keepScreenOn),
                darkMode = p.getBoolean("darkMode", d.darkMode),
                alertChargingDone = p.getBoolean("alertChargingDone", d.alertChargingDone),
                alertLowBattery = p.getBoolean("alertLowBattery", d.alertLowBattery),
                lowBatteryPercent = p.getInt("lowBatteryPercent", d.lowBatteryPercent),
                alertUnlocked = p.getBoolean("alertUnlocked", d.alertUnlocked),
                alertOpenWhileParked = p.getBoolean("alertOpenWhileParked", d.alertOpenWhileParked),
                alertTyres = p.getBoolean("alertTyres", d.alertTyres),
                alertWarnings = p.getBoolean("alertWarnings", d.alertWarnings),
                modeUnlock = p.getBoolean("modeUnlock", d.modeUnlock),
                modeWindows = p.getBoolean("modeWindows", d.modeWindows),
                modePassengerSeat = p.getBoolean("modePassengerSeat", d.modePassengerSeat),
                modeMinutes = p.getInt("modeMinutes", d.modeMinutes),
                recordTrips = p.getBoolean("recordTrips", d.recordTrips),
                tripKeepDays = p.getInt("tripKeepDays", d.tripKeepDays),
                battery = p.getString("battery", d.battery) ?: d.battery,
                mapThreeD = p.getBoolean("mapThreeD", d.mapThreeD),
                carPictureWhole = p.getBoolean("carPictureWhole", d.carPictureWhole),
                openingAnimation = p.getBoolean("openingAnimation", d.openingAnimation),
            )
        }
    }
}
