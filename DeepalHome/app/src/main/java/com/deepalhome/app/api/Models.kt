package com.deepalhome.app.api

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset

/** One car on the account, from the vehicle list. */
data class Vehicle(
    val carId: String,
    val vin: String,
    val seriesName: String,
    val seriesCode: String?,
    val modelName: String?,
    val modelCode: String?,
    val nickName: String?,
    val licensePlate: String?,
    val imageUrl: String?,
    val carPlatform: Int?,
    val protocolType: String?,
    /** Software version fields found in the vehicle list reply, if Changan sends any. */
    val softwareVersions: List<Pair<String, String>> = emptyList(),
) {
    val displayName: String get() = nickName?.takeIf { it.isNotBlank() } ?: listOfNotNull(seriesName, modelName).joinToString(" ")

    /** The S07 family: series code C673, model code SC6471, or "S07" in a name. */
    val isS07: Boolean
        get() = isS07Model(modelCode) || isS07Model(seriesCode) || isS07Model(seriesName)

    fun toJson(): JSONObject = JSONObject().apply {
        put("carId", carId); put("vin", vin); put("seriesName", seriesName)
        putOpt("seriesCode", seriesCode); putOpt("modelName", modelName); putOpt("modelCode", modelCode)
        putOpt("nickName", nickName); putOpt("licensePlate", licensePlate); putOpt("imgUrl", imageUrl)
        putOpt("carPlatform", carPlatform); putOpt("protocolType", protocolType)
    }

    companion object {
        fun isS07Model(code: String?): Boolean {
            val text = (code ?: "").uppercase().filter { it.isLetterOrDigit() }
            return "S07" in text || text.startsWith("SC6471") || "C673" in text
        }

        fun fromJson(item: JSONObject): Vehicle? {
            val carId = item.text("carId") ?: item.text("car_id") ?: return null
            if (carId.isEmpty()) return null
            return Vehicle(
                carId = carId,
                vin = item.text("vin") ?: "",
                seriesName = item.text("seriesName") ?: item.text("series_name") ?: "Deepal",
                seriesCode = item.text("seriesCode") ?: item.text("series_code"),
                modelName = item.text("modelName") ?: item.text("model_name"),
                modelCode = item.text("modelCode") ?: item.text("model_code"),
                nickName = item.text("nickName") ?: item.text("carName"),
                licensePlate = item.text("licensePlate") ?: item.text("plateNumber"),
                imageUrl = item.text("imgUrl") ?: item.text("vehicleImageUrl") ?: item.text("imageUrl")
                    ?: item.text("carImageUrl") ?: item.text("modelImageUrl"),
                carPlatform = asInt(item.raw("carPlatform") ?: item.raw("car_platform")),
                protocolType = item.text("protocolType") ?: item.text("protocol_type"),
                softwareVersions = findSoftwareVersions(item),
            )
        }
    }
}

data class TyreStatus(val pressureBar: Double?, val temperatureC: Double?, val alarm: Boolean)

/**
 * A parsed snapshot of the car. Null means "unknown" (the car did not report it,
 * or reported a no-reading marker); it never means "off".
 *
 * The mapping follows deepal_sdk's parse_condition, including the S07 rules.
 */
data class VehicleStatus(
    val lastUpdatedEpochSec: Long?,
    val socPercent: Int?,
    val rangeKm: Int?,
    val odometerKm: Double?,
    val speedKmh: Double?,
    val powerStatus: Int?,
    val poweredOn: Boolean,
    val connected: Boolean?,
    // Charging
    val chargeStatusRaw: String?,
    val charging: Boolean?,
    val chargeComplete: Boolean,
    val chargerConnected: Boolean,
    val acGunConnected: Boolean?,
    val dcGunConnected: Boolean?,
    val chargeCurrentA: Double?,
    val dcChargeCurrentA: Double?,
    val batteryVoltageV: Double?,
    val batteryCurrentA: Double?,
    val remainingChargeMin: Int?,
    val chargeLimitPercent: Int?,
    val chargeScheduleEnabled: Boolean,
    val chargeScheduleStart: String?,
    val chargeScheduleEnd: String?,
    val chargePlanId: String?,
    val chargePlanType: Int?,
    val chargePlanTimeFormat: Int?,
    val chargePlanTimeZone: String?,
    // Fuel (range-extender versions)
    val fuelPercent: Int?,
    val fuelRangeKm: Int?,
    // Doors and windows
    val locked: Boolean,
    val doorsOpen: List<Boolean>, // driver, passenger, rear left, rear right
    val trunkOpen: Boolean,
    val hoodOpen: Boolean?,
    val windowsOpen: List<Boolean>, // front left, front right, rear left, rear right
    val windowOpenings: List<Int?>,
    // Climate
    val acOn: Boolean?,
    val targetTempC: Double?,
    val insideTempC: Double?,
    val outsideTempC: Double?,
    val humidityPercent: Double?,
    val pm25: Double?,
    val defrostOn: Boolean?,
    val steeringHeaterOn: Boolean?,
    val seatHeat: List<Int?>, // front left, front right, rear left, rear right
    val seatVent: List<Int?>,
    // Lights
    val lowBeam: Boolean?,
    val highBeam: Boolean?,
    val positionLamp: Boolean?,
    // Tyres: front left, front right, rear left, rear right
    val tyres: List<TyreStatus>,
    val warnings: List<String>,
    // Extra telemetry
    val gear: String? = null,
    val parkingBrake: Int? = null,
    val vehicleStatusCode: Int? = null,
    val steeringHeaterLevel: Int? = null,
    val acChargeCurrentA: Double? = null,
    val fuelVolumeL: Double? = null,
    val fuelTankL: Double? = null,
    val fuelTempC: Double? = null,
    val fanLevel: Int? = null,
    val airQualityLevel: Int? = null,
    val frontFog: Boolean? = null,
    val rearFog: Boolean? = null,
    val leftTurn: Boolean? = null,
    val rightTurn: Boolean? = null,
    val driverLocked: Boolean? = null,
    val passengerLocked: Boolean? = null,
    val location: CarLocation? = null,
) {
    val anyDoorOpen: Boolean get() = doorsOpen.any { it } || trunkOpen || hoodOpen == true
    val anyWindowOpen: Boolean get() = windowsOpen.any { it }
    val anyTyreAlarm: Boolean get() = tyres.any { it.alarm }

    companion object {
        private const val CHARGE_TIME_SENTINEL = 8191
        private const val MAX_CHARGE_CURRENT_A = 600.0

        // S07 REST codes (seen on real cars)
        private const val S07_CHARGE_COMPLETE = 0
        private const val S07_NOT_CHARGING = 1
        private const val S07_CHARGING = 6
        private const val S07_GUN_DISCONNECTED = 1
        private const val S07_GUN_CONNECTED = 3

        fun s07ChargeActive(v: Any?): Boolean? = when (asInt(v)) {
            S07_CHARGING -> true
            S07_CHARGE_COMPLETE, S07_NOT_CHARGING -> false
            else -> null
        }

        fun s07GunConnected(v: Any?): Boolean? {
            if (v is Boolean) return v
            return when (asInt(v)) {
                S07_GUN_CONNECTED -> true
                0, S07_GUN_DISCONNECTED -> false
                else -> null
            }
        }

        private fun flag(v: Any?): Boolean { val n = asLong(v); return n != null && n != 0L }
        private fun boolOrNull(v: Any?): Boolean? = asLong(v)?.let { it != 0L }
        private fun percent(v: Any?): Int? = asInt(v)?.takeIf { it in 0..100 }
        private fun tenths(v: Any?): Double? = asDouble(v)?.div(10)
        private fun level(v: Any?): Int? = asInt(v)?.takeIf { it in 0..3 }
        private fun currentMagnitude(v: Any?, max: Double = MAX_CHARGE_CURRENT_A): Double? =
            asDouble(v)?.let { Math.abs(it) }?.takeIf { it <= max }

        /** Epoch milliseconds from epoch seconds/ms or an ISO-8601 string. */
        fun toMillis(v: Any?): Long? {
            if (v is Boolean || v == null) return null
            if (v is Number) {
                val n = v.toLong()
                return if (Math.abs(n) >= 100_000_000_000L) n else n * 1000
            }
            if (v is String && v.isNotBlank()) {
                val t = v.trim()
                t.toDoubleOrNull()?.let { val n = it.toLong(); return if (Math.abs(n) >= 100_000_000_000L) n else n * 1000 }
                return try {
                    OffsetDateTime.parse(t.replace("Z", "+00:00")).toInstant().toEpochMilli()
                } catch (e: Exception) {
                    try {
                        LocalDateTime.parse(t.replace(' ', 'T')).toInstant(ZoneOffset.UTC).toEpochMilli()
                    } catch (e2: Exception) { null }
                }
            }
            return null
        }

        /** Parse the "data" of the vehicle-condition response. */
        fun parse(raw: JSONObject, modelCode: String?): VehicleStatus {
            val s07 = Vehicle.isS07Model(modelCode)
            val status = raw.obj("vehicleStatus") ?: JSONObject()
            val door = raw.obj("door") ?: JSONObject()
            val hvac = raw.obj("hvac") ?: JSONObject()
            val charge = raw.obj("charge") ?: JSONObject()
            val fuel = raw.obj("fuel") ?: JSONObject()
            val tire = raw.obj("tire") ?: JSONObject()
            val seat = raw.obj("seat") ?: JSONObject()
            val window = raw.obj("window") ?: JSONObject()
            val lamp = raw.obj("lamp") ?: JSONObject()
            val warningsObj = raw.obj("warningLights") ?: JSONObject()

            // Charge plan: first valid plan, else the first entry.
            val plans = charge.arr("chargePlanList") ?: JSONArray()
            val planObjs = (0 until plans.length()).mapNotNull { plans.rawAt(it) as? JSONObject }
            val plan = planObjs.firstOrNull { asInt(it.raw("isValid")) == 1 } ?: planObjs.firstOrNull() ?: JSONObject()
            val planValid = asInt(plan.raw("isValid"))

            val chargeStatusValue = charge.raw("chargeStatus")
            val chargeStatus = asInt(chargeStatusValue)
            val conStatus = charge.raw("chargeConStatus")
            val dcGunValue = charge.raw("dcChargeGunConnectStatus")
            val acGunValue = charge.raw("acChargeGunConnectStatus")

            val charging: Boolean?
            val chargerConnected: Boolean
            val acGun: Boolean?
            val dcGun: Boolean?
            val dcCurrentValid: Boolean
            if (s07) {
                charging = s07ChargeActive(chargeStatusValue)
                chargerConnected = s07GunConnected(conStatus) == true ||
                    s07GunConnected(dcGunValue) == true || charging == true
                dcGun = s07GunConnected(dcGunValue)
                var ac = s07GunConnected(acGunValue ?: conStatus)
                if (acGunValue == null && ac == true && dcGun == true) ac = null
                acGun = ac
                dcCurrentValid = dcGun == true && charging == true
            } else {
                // Other models (S05 enum): 3/4 charging, 1/2/8 connected, 5 stopped.
                charging = when (chargeStatus) { 3, 4 -> true; null -> null; else -> false }
                chargerConnected = when {
                    chargeStatus != null && chargeStatus != 0 -> true
                    else -> asLong(conStatus)?.let { it != 0L } ?: false
                }
                dcGun = asLong(dcGunValue)?.let { it != 0L } ?: false
                acGun = asLong(acGunValue)?.let { it != 0L }
                dcCurrentValid = true
            }

            var remaining = asInt(charge.raw("remainChargeTime"))
            if (remaining == CHARGE_TIME_SENTINEL) remaining = null

            val doors = door.arr("doors") ?: JSONArray()
            val driverLock = asInt(door.raw("driverLock"))
            val passengerLock = asInt(door.raw("passengerLock"))
            val locked = when {
                driverLock != null -> driverLock == 0
                passengerLock != null -> passengerLock == 0
                else -> true
            }
            val hood = door.raw("hood")
            val hoodOpen = if (s07 && (asInt(hood) == null || asInt(hood) == 3)) null else flag(hood)

            val windows = window.arr("windows") ?: JSONArray()
            val openDegree = window.arr("openDegree")
            val openings: List<Int?> = if (s07 && openDegree != null && openDegree.length() == 4 &&
                (0 until 4).all { asInt(openDegree.rawAt(it)) != null }
            ) (0 until 4).map { asInt(openDegree.rawAt(it)) } else listOf(null, null, null, null)

            fun seatData(pos: String) = seat.obj(pos) ?: JSONObject()
            val seatPositions = listOf("leftFront", "rightFront", "leftBack", "rightBack")
            val seatHeat = seatPositions.map { p -> val d = seatData(p); level(d.raw("heatStatus") ?: d.raw("level")) }
            val seatVent = seatPositions.map { p -> level(seatData(p).raw("ventStatus")) }

            val tyres = seatPositions.map { p ->
                val d = tire.obj(p) ?: JSONObject()
                val pressure = asDouble(d.raw("pressure"))
                val st = d.raw("status")
                TyreStatus(
                    pressureBar = pressure?.let { Math.round(it) / 100.0 },
                    temperatureC = asDouble(d.raw("temperature")),
                    alarm = flag(d.raw("alarm")) || (st != null && asLong(st) != 0L),
                )
            }

            // The S07 sends 3 as a per-lamp "no reading" marker.
            fun lampValue(v: Any?): Boolean? = if (s07 && asInt(v) == 3) null else flag(v)

            val insideTemp = tenths(hvac.raw("insideTemp"))
            val humidity: Double? = if (s07) {
                asDouble(hvac.raw("relativeHumidity")) ?: asDouble(hvac.raw("insideHumidity"))?.let { h ->
                    val v = if (h > 100) h / 10 else h
                    v.takeIf { it > 0 && it <= 100 }
                }
            } else null
            val pm = asDouble(hvac.raw("insidePm25"))?.let { if (s07 && it > 1000) null else it }
            val acStatus = hvac.raw("acStatus")
            val defrost = asInt(hvac.raw("defrostStatus"))
            val steering = asInt(status.raw("steeringWheelHeater"))

            val powerStatus = asInt(status.raw("powerStatus"))
            val engineStatus = asInt(status.raw("engineSts"))
            val poweredOn = if (powerStatus != null) powerStatus != 0 else (engineStatus != null && engineStatus != 0)

            val warnings = mutableListOf<String>()
            if (powerStatus != 0) {
                val names = linkedMapOf(
                    "battery12v" to "12 V battery", "tpms" to "Tyre pressure", "abs" to "ABS",
                    "airbag" to "Airbag", "brakeFluid" to "Brake fluid", "brake" to "Brake", "eps" to "Steering (EPS)",
                    "powerLimit" to "Power limited", "powerSystem" to "Power system",
                    "tractionBatteryLow" to "Traction battery low", "coolantTemperature" to "Coolant temperature",
                )
                for ((k, label) in names) if (boolOrNull(warningsObj.raw(k)) == true) warnings += label
            }

            val lastUpdated = toMillis(raw.raw("lastUpdatedAt") ?: status.raw("lastUpdatedAt"))

            val fuelRange = listOf(
                "remainingRange", "fuelWltcRemainingMileage", "fuelNedcRemainingMileage",
                "fuelCltcRemainingMileage", "fuelSumRemainingMileage",
            ).firstNotNullOfOrNull { asInt(fuel.raw(it)) }

            return VehicleStatus(
                lastUpdatedEpochSec = lastUpdated?.div(1000),
                socPercent = percent(status.raw("soc")),
                rangeKm = asInt(status.raw("drvMileage")),
                odometerKm = asDouble(status.raw("totalMileage")),
                speedKmh = asDouble(status.raw("speed")),
                powerStatus = powerStatus,
                poweredOn = poweredOn,
                connected = status.raw("connectStatus")?.let { asInt(it) == 1 },
                chargeStatusRaw = scalarText(chargeStatusValue),
                charging = charging,
                chargeComplete = s07 && chargeStatus == S07_CHARGE_COMPLETE && chargerConnected,
                chargerConnected = chargerConnected,
                acGunConnected = acGun,
                dcGunConnected = dcGun,
                chargeCurrentA = currentMagnitude(charge.raw("chargeCurrent")),
                dcChargeCurrentA = if (dcCurrentValid) currentMagnitude(charge.raw("dcChargeCurrent")) else null,
                batteryVoltageV = if (s07) asDouble(charge.raw("liveBatteryVoltage")) else null,
                batteryCurrentA = if (s07) asDouble(charge.raw("liveBatteryCurrent")) else null,
                remainingChargeMin = remaining,
                chargeLimitPercent = percent(charge.raw("maxSocPercent")),
                chargeScheduleEnabled = if (planValid != null) planValid != 0 else
                    asInt(plan.raw("startSwitch")) == 1 && asInt(plan.raw("endSwitch")) == 1,
                chargeScheduleStart = plan.text("startTime"),
                chargeScheduleEnd = plan.text("endTime"),
                chargePlanId = plan.text("planId"),
                chargePlanType = asInt(plan.raw("planType")),
                chargePlanTimeFormat = asInt(plan.raw("timeFormat")),
                chargePlanTimeZone = plan.text("timeZone"),
                fuelPercent = asInt(fuel.raw("leftPercent")),
                fuelRangeKm = fuelRange,
                locked = locked,
                doorsOpen = (0 until 4).map { flag(doors.rawAt(it)) },
                trunkOpen = flag(door.raw("trunk")),
                hoodOpen = hoodOpen,
                windowsOpen = (0 until 4).map { flag(windows.rawAt(it)) },
                windowOpenings = openings,
                acOn = acStatus?.let { asLong(it) != 0L },
                targetTempC = asDouble(hvac.raw("remoteTemp"))?.div(10),
                insideTempC = insideTemp,
                outsideTempC = tenths(hvac.raw("outsideTemp")),
                humidityPercent = humidity,
                pm25 = pm,
                defrostOn = defrost?.let { it != 0 },
                steeringHeaterOn = steering?.let { it != 0 },
                seatHeat = seatHeat,
                seatVent = seatVent,
                lowBeam = lampValue(lamp.raw("lowBeam")),
                highBeam = lampValue(lamp.raw("highBeam")),
                positionLamp = lampValue(lamp.raw("positionLamp")),
                tyres = tyres,
                warnings = warnings,
                gear = scalarText(status.raw("gearSignal")),
                parkingBrake = asInt(status.raw("epbSts")),
                vehicleStatusCode = asInt(status.raw("status")),
                steeringHeaterLevel = asInt(status.raw("steeringWheelHeaterLevel")),
                acChargeCurrentA = currentMagnitude(charge.raw("acChargeCurrent")),
                fuelVolumeL = asDouble(fuel.raw("leftVolume")),
                fuelTankL = asDouble(fuel.raw("tankVolume")),
                fuelTempC = asDouble(fuel.raw("temperature")),
                fanLevel = asInt(hvac.raw("fanLevel")),
                airQualityLevel = asInt(hvac.raw("insideAirQualityLevel")),
                // The S07 REST condition has no fog lamps: absent means unknown there.
                frontFog = lamp.raw("frontFoglamp").let { if (s07 && it == null) null else lampValue(it) },
                rearFog = lamp.raw("rearFoglamp").let { if (s07 && it == null) null else lampValue(it) },
                leftTurn = lampValue(lamp.raw("leftTurn")),
                rightTurn = lampValue(lamp.raw("rightTurn")),
                driverLocked = driverLock?.let { it == 0 },
                passengerLocked = passengerLock?.let { it == 0 },
                location = LocationParser.find(raw, lastUpdated?.div(1000)),
            )
        }
    }
}

/** Result of polling a remote command. */
enum class CommandState { PENDING, SUCCESS, ALREADY_DONE, FAILED }

data class CommandResult(val state: CommandState, val code: Int?, val message: String?) {
    companion object {
        fun from(payload: JSONObject): CommandResult {
            val raw = payload.raw("resultCode")
            val code = if (raw == null) null else asInt(raw)
            val state = when {
                raw == null -> CommandState.PENDING
                code == null -> CommandState.FAILED
                code == -100 -> CommandState.PENDING
                code == 0 || code == 1201 -> CommandState.SUCCESS
                code == 1015 -> CommandState.ALREADY_DONE
                else -> CommandState.FAILED
            }
            return CommandResult(state, code, payload.text("errorMsg"))
        }
    }
}
