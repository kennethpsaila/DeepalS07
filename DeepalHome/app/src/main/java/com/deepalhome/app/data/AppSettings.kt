package com.deepalhome.app.data

import android.content.Context

/** User preferences (nothing secret here). */
data class AppSettings(
    val refreshMinutes: Int = 2,
    val keepScreenOn: Boolean = true,
    val darkMode: Boolean = true,
    val alertChargingDone: Boolean = true,
    val alertLowBattery: Boolean = true,
    val lowBatteryPercent: Int = 20,
    val alertUnlocked: Boolean = true,
    val alertOpenWhileParked: Boolean = true,
    val alertTyres: Boolean = true,
    val alertWarnings: Boolean = true,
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
            )
        }
    }
}
