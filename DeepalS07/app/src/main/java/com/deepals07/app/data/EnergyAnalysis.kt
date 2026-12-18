package com.deepals07.app.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Estimates where the battery went, from the status readings the app saves (battery %, and what was on).
 * Changan's cloud doesn't report energy by category, so each drop in battery between two readings is
 * put down to what the car was doing at the time: driving (car switched on), climate or seat/steering
 * heating while parked, or standby. Rises in battery count as charging. Plain Kotlin, tested on the JVM.
 */
object EnergyAnalysis {

    enum class Use(val label: String) {
        DRIVING("Driving"), CLIMATE("Climate while parked"), HEATING("Seat & wheel heating while parked"), STANDBY("Standby"), PHONE("Phone charging")
    }

    /**
     * One saved reading. [t] is the car's report time in seconds. [phoneWh] is the energy the car gave your
     * phone since the previous reading (measured on the phone, charger losses included).
     */
    data class Sample(val t: Long, val soc: Int, val charging: Boolean, val carOn: Boolean, val climate: Boolean, val heating: Boolean, val phoneWh: Double = 0.0)

    data class Day(val date: LocalDate, val used: Map<Use, Double>, val charged: Double) {
        val total: Double get() = used.values.sum()
    }

    data class Report(
        val fromSec: Long,
        val toSec: Long,
        /** Battery percentage points used, by use. */
        val used: Map<Use, Double>,
        /** Battery percentage points added by charging. */
        val charged: Double,
        val chargeSessions: Int,
        val days: List<Day>,
        /** Time of the first reading in the period, or null when there are none. */
        val firstSampleSec: Long?,
    ) {
        val totalUsed: Double get() = used.values.sum()
    }

    /** Usable battery (kWh) for each battery choice in Settings. */
    fun usableKwh(battery: String): Double = when (battery) {
        "NCM" -> 77.6   // 79.97 kWh NCM, about 77.6 usable
        "LFP" -> 76.0   // 78 kWh LFP, about 76 usable
        else -> 77.0    // not sure: within about 1% of either
    }

    fun analyse(samples: List<Sample>, fromSec: Long, toSec: Long, zone: ZoneId = ZoneId.systemDefault(), usableKwh: Double = 76.0): Report {
        val list = samples.filter { it.t in fromSec..toSec }.sortedBy { it.t }
        val used = Use.entries.associateWith { 0.0 }.toMutableMap()
        val firstDay = Instant.ofEpochSecond(fromSec).atZone(zone).toLocalDate()
        val lastDay = Instant.ofEpochSecond(toSec).atZone(zone).toLocalDate()
        val dayUse = mutableMapOf<LocalDate, MutableMap<Use, Double>>()
        val dayCharge = mutableMapOf<LocalDate, Double>()
        var charged = 0.0
        var sessions = 0
        var rising = false
        for (i in 1 until list.size) {
            val a = list[i - 1]
            val b = list[i]
            val day = Instant.ofEpochSecond(b.t).atZone(zone).toLocalDate()
            val delta = a.soc - b.soc
            val chargingNow = b.charging || b.soc > a.soc
            if (chargingNow && !rising && (b.soc > a.soc || (b.charging && !a.charging))) sessions++
            rising = chargingNow
            // Phone charging: measured energy, turned into battery % and taken out of what the car was doing.
            val phonePct = b.phoneWh / (usableKwh * 10.0)
            if (phonePct > 0) {
                used[Use.PHONE] = used.getValue(Use.PHONE) + phonePct
                val m = dayUse.getOrPut(day) { mutableMapOf() }
                m[Use.PHONE] = (m[Use.PHONE] ?: 0.0) + phonePct
            }
            if (b.soc > a.soc) {
                val add = (b.soc - a.soc).toDouble()
                charged += add
                dayCharge[day] = (dayCharge[day] ?: 0.0) + add
                continue
            }
            if (delta <= 0 || (a.charging && b.charging)) continue
            val use = when {
                a.carOn || b.carOn -> Use.DRIVING
                a.climate -> Use.CLIMATE
                a.heating -> Use.HEATING
                else -> Use.STANDBY
            }
            val rest = (delta - phonePct).coerceAtLeast(0.0)
            used[use] = used.getValue(use) + rest
            val m = dayUse.getOrPut(day) { mutableMapOf() }
            m[use] = (m[use] ?: 0.0) + rest
        }
        val days = generateSequence(firstDay) { it.plusDays(1) }.takeWhile { !it.isAfter(lastDay) }
            .map { d -> Day(d, Use.entries.associateWith { u -> dayUse[d]?.get(u) ?: 0.0 }, dayCharge[d] ?: 0.0) }
            .toList()
        return Report(fromSec, toSec, used, charged, sessions, days, list.firstOrNull()?.t)
    }
}
