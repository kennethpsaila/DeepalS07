package com.deepalhome.app.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.deepalhome.app.R
import com.deepalhome.app.api.VehicleStatus
import com.deepalhome.app.data.AppSettings
import com.deepalhome.app.ui.MainActivity

/**
 * Turns changes between two snapshots into notifications. Each alert fires
 * once per event (for example "left unlocked" fires again only after the car
 * has been locked in between).
 */
object Alerts {

    const val CHANNEL_ID = "car_alerts"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_ID, "Car alerts", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Charging, battery, locks, doors, tyres and warning lights"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun evaluate(context: Context, previous: VehicleStatus?, current: VehicleStatus, settings: AppSettings) {
        val memory = context.getSharedPreferences("alert_memory", Context.MODE_PRIVATE)
        val edit = memory.edit()

        // Charging finished or stopped.
        if (settings.alertChargingDone && previous?.charging == true && current.charging == false) {
            val soc = current.socPercent?.let { " at $it%" } ?: ""
            if (current.chargerConnected) notify(context, 1, "Charging finished$soc", "The car has stopped charging and is still plugged in.")
            else notify(context, 1, "Charging stopped$soc", "The charging cable was disconnected.")
        }

        // Battery dropped below the threshold.
        val soc = current.socPercent
        val prevSoc = previous?.socPercent
        if (settings.alertLowBattery && soc != null && soc < settings.lowBatteryPercent && current.charging != true &&
            (prevSoc == null || prevSoc >= settings.lowBatteryPercent)
        ) {
            notify(context, 2, "Battery low: $soc%", current.rangeKm?.let { "About $it km of range left." } ?: "Consider charging soon.")
        }

        // Left unlocked while switched off.
        val unlockedParked = !current.locked && !current.poweredOn
        if (settings.alertUnlocked && unlockedParked && !memory.getBoolean("unlocked", false)) {
            notify(context, 3, "Car is unlocked", "The car is switched off but not locked.")
        }
        edit.putBoolean("unlocked", unlockedParked)

        // Doors, boot or windows open while switched off.
        val openParked = (current.anyDoorOpen || current.anyWindowOpen) && !current.poweredOn
        if (settings.alertOpenWhileParked && openParked && !memory.getBoolean("open", false)) {
            notify(context, 4, "Something is open", describeOpen(current))
        }
        edit.putBoolean("open", openParked)

        // Tyre alarm.
        if (settings.alertTyres && current.anyTyreAlarm && previous?.anyTyreAlarm != true) {
            notify(context, 5, "Tyre pressure warning", "Check the tyres in the app.")
        }

        // New warning lights.
        val newWarnings = current.warnings - (previous?.warnings ?: emptyList()).toSet()
        if (settings.alertWarnings && newWarnings.isNotEmpty()) {
            notify(context, 6, "Warning light on", newWarnings.joinToString(", "))
        }
        edit.apply()
    }

    fun describeOpen(s: VehicleStatus): String {
        val parts = mutableListOf<String>()
        val doorNames = listOf("driver's door", "passenger door", "rear left door", "rear right door")
        s.doorsOpen.forEachIndexed { i, open -> if (open) parts += doorNames[i] }
        if (s.trunkOpen) parts += "boot"
        if (s.hoodOpen == true) parts += "bonnet"
        val windowCount = s.windowsOpen.count { it }
        if (windowCount > 0) parts += if (windowCount == 1) "a window" else "$windowCount windows"
        return parts.joinToString(", ").replaceFirstChar { it.uppercase() } + " open."
    }

    private fun notify(context: Context, id: Int, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (ignored: SecurityException) {
        }
    }
}
