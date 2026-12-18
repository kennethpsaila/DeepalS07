package com.deepalhome.app.api

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.util.Base64

/** Regional Changan gateways (from the official app's environment list). */
enum class Environment(
    val label: String,
    val baseUrl: String,
    val appId: String,
    val pathPrefix: String = "/intl-app-gw",
) {
    EUROPE("Europe", "https://m.iov.changanauto.com.de", "ca"),
    LATIN_AMERICA("Latin America", "https://m.mx.changanauto.link", "ca"),
    ASEAN("South-East Asia", "https://m.iov.changanauto.sg", "ca", "/appgw"),
    ASEAN_CONNECT("South-East Asia (Connect)", "https://m.iov.changanauto.sg", "changan", "/ca-appgw"),
}

/** Everything needed to resume a login later. Stored encrypted on the device. */
data class Session(
    val accessToken: String,
    val refreshToken: String?,
    val cacToken: String?,
    val userId: String?,
    val caUserId: String?,
    val cacUserId: String?,
    val privateKeyPem: String?,
    val publicKey: String?,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("accessToken", accessToken)
        putOpt("refreshToken", refreshToken); putOpt("cacToken", cacToken)
        putOpt("userId", userId); putOpt("caUserId", caUserId); putOpt("cacUserId", cacUserId)
        putOpt("privateKeyPem", privateKeyPem); putOpt("publicKey", publicKey)
    }

    companion object {
        fun fromJson(o: JSONObject): Session? {
            val token = o.text("accessToken") ?: return null
            return Session(
                token, o.text("refreshToken"), o.text("cacToken"), o.text("userId"),
                o.text("caUserId"), o.text("cacUserId"), o.text("privateKeyPem"), o.text("publicKey"),
            )
        }
    }
}

/** HTTP abstraction so the client can be tested without a network. */
fun interface Transport {
    /** POST [body] to [url]; returns (HTTP status, response text). */
    @Throws(IOException::class)
    fun post(url: String, headers: Map<String, String>, body: String): Pair<Int, String>
}

class HttpTransport(private val timeoutMs: Int = 30_000) : Transport {
    override fun post(url: String, headers: Map<String, String>, body: String): Pair<Int, String> {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.doOutput = true
            conn.instanceFollowRedirects = false
            for ((k, v) in headers) conn.setRequestProperty(k, v)
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = conn.responseCode
            val stream = if (status >= 400) conn.errorStream else conn.inputStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            return status to text
        } finally {
            conn.disconnect()
        }
    }
}

/**
 * Client for the Changan / Deepal international cloud: the same API the
 * official app uses. Ported from the MIT-licensed deepal_sdk
 * (github.com/Sunek0/ha-deepal-alternative). Calls are blocking: run them off
 * the main thread.
 *
 * This is unofficial. Changan can change the API at any time.
 */
class DeepalClient(
    val environment: Environment = Environment.EUROPE,
    /** Sales country (ISO code such as "MT", "GB", "ES"), sent as "selectcountry". */
    val country: String = "GB",
    val language: String = "en_US",
    /** A stable 32-hex-character id for this installation. */
    val deviceId: String = newDeviceId(),
    session: Session? = null,
    private val transport: Transport = HttpTransport(),
) {
    @Volatile
    var session: Session? = session
        private set

    /** The remote-control session token obtained with the PIN (in memory only). */
    @Volatile
    var rcToken: String? = null

    /** Called whenever the session changes (login, refresh), so it can be saved. */
    var onSessionChanged: ((Session?) -> Unit)? = null

    // ---------------------------------------------------------------- login

    fun requestEmailCode(email: String) {
        request(EMAIL_SEND_CODE, mapOf("type" to "0", "email" to DeepalCrypto.encryptRequestValue(email.trim())))
    }

    fun loginWithEmailCode(email: String, code: String): Session {
        val data = request(
            EMAIL_LOGIN,
            mapOf(
                "authCode" to code.trim(),
                "salesCountry" to country,
                "email" to DeepalCrypto.encryptRequestValue(email.trim()),
                "pubKey" to ensurePubKey(),
            ),
        )
        return storeTokens(data)
    }

    /** [phone] is the national number without the country prefix; [dialCode] like "356". */
    fun requestSmsCode(phone: String, dialCode: String) {
        request(
            SMS_SEND_CODE,
            mapOf("countryCode" to normalizeDialCode(dialCode), "mobile" to DeepalCrypto.encryptRequestValue(normalizePhone(phone))),
        )
    }

    fun loginWithSmsCode(phone: String, code: String, dialCode: String): Session {
        val data = request(
            SMS_LOGIN,
            mapOf(
                "authCode" to code.trim(),
                "countryCode" to normalizeDialCode(dialCode),
                "mobile" to DeepalCrypto.encryptRequestValue(normalizePhone(phone)),
                "salesCountry" to country,
                "pubKey" to ensurePubKey(),
            ),
        )
        return storeTokens(data)
    }

    fun logout() {
        if (session == null) return
        try {
            request(LOGOUT, emptyMap(), auth = true)
        } catch (ignored: DeepalException) {
        } finally {
            updateSession(null)
            rcToken = null
        }
    }

    /** True when the access token's JWT "exp" is within [marginSec] seconds. */
    fun accessTokenExpiresSoon(marginSec: Long = 300): Boolean {
        val exp = jwtExpiry(session?.accessToken) ?: return false
        return System.currentTimeMillis() / 1000 >= exp - marginSec
    }

    fun refreshTokens(): Session {
        val current = session ?: throw DeepalAuthException("Not logged in.")
        val refresh = current.refreshToken ?: throw DeepalAuthException("No refresh token; log in again.")
        val data = request(REFRESH_TOKEN, mapOf("refreshToken" to refresh)) as? JSONObject
        val token = data?.text("token") ?: throw DeepalAuthException("Refresh did not return a token; log in again.")
        val updated = current.copy(
            accessToken = token,
            refreshToken = data.text("refreshToken") ?: current.refreshToken,
            cacToken = data.text("cacToken") ?: current.cacToken,
            userId = data.text("userId") ?: current.userId,
            caUserId = data.text("caUserId") ?: current.caUserId,
            cacUserId = data.text("cacUserId") ?: current.cacUserId,
        )
        updateSession(updated)
        return updated
    }

    // ---------------------------------------------------------------- data

    fun getVehicles(): List<Vehicle> {
        val data = request(MY_CARS, emptyMap(), auth = true)
        val items: JSONArray = when (data) {
            is JSONArray -> data
            is JSONObject -> data.arr("list") ?: JSONArray()
            else -> JSONArray()
        }
        return (0 until items.length()).mapNotNull { (items.rawAt(it) as? JSONObject)?.let(Vehicle::fromJson) }
    }

    /** The car's latest reported condition, as cached by the cloud. */
    fun getConditionRaw(vehicleId: String): JSONObject {
        val criteria = linkedMapOf(
            "seat" to "1", "door" to "1", "hvac" to "1", "charge" to "1", "lamp" to "1",
            "window" to "1", "tire" to "1", "vehicleStatus" to "1", "fuel" to "1",
            "location" to "1", // used by "Find car"; European cars currently send no position
        )
        val data = request(CONDITION, mapOf("vechileCriteria" to criteria, "vehicleId" to vehicleId), auth = true)
        return data as? JSONObject ?: JSONObject()
    }

    fun getCondition(vehicle: Vehicle): VehicleStatus =
        VehicleStatus.parse(getConditionRaw(vehicle.carId), vehicle.modelCode ?: vehicle.seriesCode ?: vehicle.seriesName)

    // ---------------------------------------------------------------- commands

    /** Ask the car to upload fresh data (wakes its connection). */
    fun requestFreshCondition(vehicleId: String): String =
        signedCommand(CMD_CONDITION_INQUIRY, vehicleId, linkedMapOf("command" to "COMMAND_GET_NEW_CONDITION"))

    fun setClimate(vehicleId: String, on: Boolean, targetTempC: Double, runTimeMin: Int = 30, windMode: Int = 1): String =
        signedCommand(
            CMD_AIR_CONDITIONER, vehicleId,
            linkedMapOf(
                "command" to "air", "enabled" to on, "runTime" to runTimeMin,
                "targetTemp" to Math.round(targetTempC * 10).toInt(), "windMode" to windMode,
            ),
        )

    /** Lock ([unlock] = false) or unlock. Needs the PIN. */
    fun setDoors(vehicleId: String, unlock: Boolean, pin: String?): String =
        signedCommand(CMD_DOORS, vehicleId, linkedMapOf("command" to "lock", "open" to unlock), pin = pin, needsPin = true)

    fun setWindows(vehicleId: String, open: Boolean, pin: String?, openType: Int = 10): String =
        signedCommand(
            CMD_WINDOWS, vehicleId, linkedMapOf("command" to "window", "open" to open, "openType" to openType),
            pin = pin, needsPin = true,
        )

    fun setTrunk(vehicleId: String, open: Boolean, pin: String?): String =
        signedCommand(CMD_TRUNK, vehicleId, linkedMapOf("command" to "trunk", "open" to open), pin = pin, needsPin = true)

    fun setChargeLimit(vehicleId: String, percent: Int): String =
        signedCommand(
            CMD_CHARGE_LIMIT, vehicleId, linkedMapOf("chargePercentageMax" to percent, "command" to "charge_max"),
            serialType = "2",
        )

    /** [type]: 1 flash lights, 2 horn, 3 both. */
    fun flashOrHonk(vehicleId: String, type: Int): String =
        signedCommand(CMD_FLASH_HONK, vehicleId, linkedMapOf("command" to "flash_bee", "type" to type))

    fun setSteeringWheelHeat(vehicleId: String, on: Boolean): String =
        signedCommand(CMD_STEERING_HEAT, vehicleId, linkedMapOf("command" to "steering_wheel_heating", "open" to on))

    /** Seat heating: [driver] true for the driver's seat, else the passenger's. Level 0 = off, 1-3. */
    fun setSeatHeat(vehicleId: String, driver: Boolean, level: Int): String =
        signedCommand(CMD_SEATS_HEAT, vehicleId, seatPayload("seats_heat", driver, level))

    fun setSeatVent(vehicleId: String, driver: Boolean, level: Int): String =
        signedCommand(CMD_SEATS_WIND, vehicleId, seatPayload("seats_wind", driver, level))

    /** Front defrost. Found in the official app but NOT confirmed to work on a car. */
    fun setFrontDefrost(vehicleId: String, on: Boolean): String =
        signedCommand(CMD_DEFROST, vehicleId, linkedMapOf("command" to "defrost", "enabled" to on))

    // ---- Charging schedule. Times are "HHMM" (for example "2300"); timeZone like "GMT+01:00".

    /** Change an existing charging plan (confirmed on real cars). */
    fun modifyChargePlan(
        vehicleId: String, planId: String, startTime: String, endTime: String, enabled: Boolean,
        timeZone: String, planType: Int = 1, timeFormat: Int = 1,
    ): String = signedCommand(
        CMD_CHARGE_MODIFY_PLAN, vehicleId,
        linkedMapOf(
            "command" to "modify-plan", "endSwitch" to (if (enabled) 1 else 0), "endTime" to endTime,
            "planId" to planId, "planType" to planType, "startTime" to startTime,
            "timeFormat" to timeFormat, "timeZone" to timeZone,
        ),
        serialType = "2",
    )

    /** Add a charging plan. [endTime] null means "charge until full". */
    fun addChargePlan(
        vehicleId: String, startTime: String, endTime: String?, endSwitch: Int,
        timeZone: String, planType: Int = 1, timeFormat: Int = 1,
    ): String {
        val p = linkedMapOf<String, Any?>(
            "command" to "add_charge_plan", "endSwitch" to endSwitch, "planType" to planType,
            "startTime" to startTime, "timeFormat" to timeFormat, "timeZone" to timeZone,
        )
        if (endTime != null) p["endTime"] = endTime
        return signedCommand(CMD_CHARGE_ADD_PLAN, vehicleId, p, serialType = "2")
    }

    fun deleteChargePlan(vehicleId: String, planId: String): String =
        signedCommand(CMD_CHARGE_DELETE_PLAN, vehicleId, linkedMapOf("command" to "delete_charge_plan", "planId" to planId), serialType = "2")

    fun setChargePlanEnabled(vehicleId: String, planId: String, enabled: Boolean): String =
        signedCommand(
            CMD_CHARGE_VALIDITY, vehicleId,
            linkedMapOf("command" to "COMMAND_VALID_CHARGE_PLAN", "enabled" to enabled, "planId" to planId),
            serialType = "2",
        )

    // ---- Departure plans (pre-condition before you leave). Found in the official app,
    // NOT confirmed on a car, and the exact "weeks" format is not documented.

    fun addDeparturePlan(vehicleId: String, startTime: String, weeks: String, planType: Int = 1, type: Int = 1, isValid: Int = 1): String =
        signedCommand(
            CMD_DEPARTURE_ADD, vehicleId,
            linkedMapOf(
                "command" to "COMMAND_TRAVELPLAN_ADD", "isValid" to isValid, "planType" to planType,
                "startTime" to startTime, "type" to type, "weeks" to weeks,
            ),
        )

    fun modifyDeparturePlan(vehicleId: String, planId: Int, startTime: String, weeks: String, planType: Int = 1, type: Int = 1, isValid: Int = 1): String =
        signedCommand(
            CMD_DEPARTURE_MODIFY, vehicleId,
            linkedMapOf(
                "command" to "COMMAND_TRAVELPLAN_MODIFY_PLAN", "isValid" to isValid, "planId" to planId,
                "planType" to planType, "startTime" to startTime, "type" to type, "weeks" to weeks,
            ),
        )

    fun deleteDeparturePlan(vehicleId: String, planId: Int): String =
        signedCommand(CMD_DEPARTURE_DELETE, vehicleId, linkedMapOf("command" to "COMMAND_TRAVELPLAN_DELETE", "planId" to planId))

    fun setDeparturePlanValid(vehicleId: String, planId: Int, enabled: Boolean): String =
        signedCommand(
            CMD_DEPARTURE_VALIDITY, vehicleId,
            linkedMapOf("command" to "COMMAND_TRAVELPLAN_MODIFY_VALIDITY", "enabled" to enabled, "planId" to planId),
        )

    /** Start or stop a departure plan right now. */
    fun startDeparturePlanNow(vehicleId: String, planId: Int, enabled: Boolean): String =
        signedCommand(
            CMD_DEPARTURE_ENABLED, vehicleId,
            linkedMapOf("command" to "COMMAND_TRAVELPLAN_STARTSTOPPINGPLANNOW", "enabled" to enabled, "planId" to planId),
        )

    fun commandResult(vehicleId: String, commandId: String): CommandResult {
        val data = request(CMD_RESULT, mapOf("vehicleId" to vehicleId, "commandId" to commandId), auth = true)
        return CommandResult.from(data as? JSONObject ?: JSONObject())
    }

    /** Exchange the remote-control PIN for an rcToken. */
    fun checkControlPin(pin: String): String {
        val status = request(SECURITY_CODE_STATUS, emptyMap(), auth = true) as? JSONObject
        val remaining = status?.let { asInt(it.raw("retryQuantity")) }
        if (remaining != null && remaining <= 0) {
            throw DeepalRateLimitException("No PIN attempts left. Wait for the lockout to end or reset the PIN in the official app.")
        }
        val data = request(CHECK_CONTROL_CODE, mapOf("safeCode" to DeepalCrypto.encryptRequestValue(pin)), auth = true) as? JSONObject
        val token = data?.text("rcToken") ?: throw DeepalCommandAuthException("The PIN check did not return a token.")
        rcToken = token
        return token
    }

    private fun seatPayload(command: String, driver: Boolean, level: Int): LinkedHashMap<String, Any?> {
        // Turning a seat off sends switch 0 without a level (a zero level is rejected).
        val p = linkedMapOf<String, Any?>("command" to command)
        if (driver) {
            p["masterSwitch"] = if (level > 0) 1 else 0
            if (level > 0) p["masterLevel"] = level
        } else {
            p["copilotSwitch"] = if (level > 0) 1 else 0
            if (level > 0) p["copilotLevel"] = level
        }
        return p
    }

    internal fun signedCommand(
        path: String,
        vehicleId: String,
        payload: LinkedHashMap<String, Any?>,
        serialType: String = "1",
        pin: String? = null,
        needsPin: Boolean = false,
    ): String {
        val privatePem = session?.privateKeyPem
            ?: throw DeepalCommandNotReadyException("No command-signing key. Log out and log in again.")
        var reusedToken = false
        if (needsPin) {
            if (rcToken != null) reusedToken = true
            else if (!pin.isNullOrBlank()) checkControlPin(pin)
            else throw DeepalCommandNotReadyException("This command needs your remote-control PIN (set it in Settings).")
        }
        fun build(): LinkedHashMap<String, Any?> {
            val serial = DeepalCrypto.decryptSerial(getSerialData(serialType), privatePem)
            val body = LinkedHashMap(payload)
            body["seriralNo"] = serial // sic: the API's own spelling
            body["vehicleId"] = vehicleId
            if (needsPin) body["rcToken"] = rcToken
            body["sign"] = DeepalCrypto.sign(body, privatePem)
            return body
        }
        val data = try {
            request(path, build(), auth = true)
        } catch (e: DeepalRateLimitException) {
            throw e
        } catch (e: DeepalException) {
            // A cached rcToken expires (the app asks for the PIN about weekly);
            // the server only says so by rejecting a command. Re-exchange once.
            if (!(needsPin && reusedToken && !pin.isNullOrBlank())) throw e
            rcToken = null
            checkControlPin(pin!!)
            request(path, build(), auth = true)
        }
        val commandId = (data as? JSONObject)?.text("commandId")
            ?: throw DeepalException("The car did not accept the command (no command id).")
        return commandId
    }

    private fun getSerialData(serialType: String): String {
        val data = request(SERIAL_NO, mapOf("type" to serialType), auth = true)
        return data as? String ?: throw DeepalException("Unexpected serial-number response.")
    }

    // ---------------------------------------------------------------- plumbing

    private fun ensurePubKey(): String {
        val s = session
        s?.publicKey?.let { return it }
        s?.privateKeyPem?.let { return DeepalCrypto.publicKeyBodyFromPrivate(it) }
        pendingKeypair?.let { return it.second }
        val pair = DeepalCrypto.generateLoginKeypair()
        pendingKeypair = pair
        return pair.second
    }

    /** A keypair generated for a login that has not completed yet. */
    private var pendingKeypair: Pair<String, String>? = null

    private fun storeTokens(data: Any?): Session {
        val o = data as? JSONObject
        val token = o?.text("token") ?: throw DeepalAuthException("Login did not return an access token.")
        val previous = session
        val privatePem = previous?.privateKeyPem ?: pendingKeypair?.first
        val publicKey = previous?.publicKey ?: pendingKeypair?.second
        val s = Session(
            accessToken = token,
            refreshToken = o.text("refreshToken"),
            cacToken = o.text("cacToken"),
            userId = o.text("userId"),
            caUserId = o.text("caUserId"),
            cacUserId = o.text("cacUserId"),
            privateKeyPem = privatePem,
            publicKey = publicKey,
        )
        pendingKeypair = null
        rcToken = null
        updateSession(s)
        return s
    }

    private fun updateSession(s: Session?) {
        session = s
        onSessionChanged?.invoke(s)
    }

    internal fun headers(): Map<String, String> {
        val h = linkedMapOf(
            "appid" to environment.appId,
            "language" to language,
            "appversion" to APP_VERSION,
            "apptype" to "Android",
            "devicetype" to DEVICE_TYPE,
            "deviceid" to deviceId,
            "selectcountry" to country,
            "x-os-version" to OS_VERSION,
            "accept-language" to language,
            "content-type" to "application/json; charset=UTF-8",
            "user-agent" to USER_AGENT,
        )
        session?.let { s ->
            h["authorization"] = if (s.cacToken != null && "|" !in s.accessToken) "${s.accessToken}|${s.cacToken}" else s.accessToken
            h["X-Tsp-User-Token"] = s.accessToken
            h["X-VCS-User-Token"] = s.accessToken
        }
        return h
    }

    /** POST to the gateway and return the envelope's "data" (JSONObject, JSONArray, String, ... or null). */
    internal fun request(path: String, body: Map<String, Any?>, auth: Boolean = false): Any? {
        if (auth && session == null) throw DeepalAuthException("Not logged in.")
        var p = path
        if (environment.pathPrefix != "/intl-app-gw" && p.startsWith("/intl-app-gw")) {
            p = environment.pathPrefix + p.removePrefix("/intl-app-gw")
        }
        val (status, text) = try {
            transport.post(environment.baseUrl + p, headers(), Json.encode(body))
        } catch (e: IOException) {
            throw DeepalConnectionException("Could not reach the Changan cloud: ${e.message}", e)
        }
        if (status == 429) throw DeepalRateLimitException("The Changan cloud asked us to slow down (HTTP 429).")
        if (status == 401 || status == 403) throw DeepalAuthException("Login expired (HTTP $status).")
        val payload = try {
            JSONObject(text)
        } catch (e: Exception) {
            throw DeepalException("Unexpected response from the Changan cloud (HTTP $status).", httpStatus = status)
        }
        if (payload.opt("success") == false) {
            val code = payload.text("code")
            val msg = payload.text("msg") ?: payload.text("message") ?: "HTTP $status"
            when {
                code == "CAC_1_1_01_033" -> throw DeepalRateLimitException("Too many requests ($code). Try again later.", code)
                code == "HW_1_1_01_047" -> throw DeepalRateLimitException(
                    "Too many wrong PIN attempts ($code). Wait, or reset the PIN in the official app.", code,
                )
                code == "HW_1_1_01_073" -> throw DeepalCommandAuthException("Your remote-control PIN has expired. Reset it in the official app.", code)
                code == "HW_1_1_01_074" -> throw DeepalCommandAuthException("No remote-control PIN is set. Create one in the official app.", code)
                code == "COMMON_1_1_01_001" && p.endsWith("/serial-no/get") ->
                    throw DeepalCommandAuthException("Command signing was rejected. Log out and log in again.", code)
                isAuthFailure(code, msg) -> throw DeepalAuthException("Login expired or ended elsewhere ($code $msg).", code)
            }
            throw DeepalException("Changan cloud error: ${listOfNotNull(code, msg).joinToString(" ")}", code, status)
        }
        if (status !in 200..299) throw DeepalException("Changan cloud error (HTTP $status).", payload.text("code"), status)
        return payload.raw("data")
    }

    companion object {
        const val APP_VERSION = "V1.12.0"
        const val DEVICE_TYPE = "samsung"
        const val OS_VERSION = "9"
        const val USER_AGENT = "okhttp/4.12.0"

        private const val AUTH = "/intl-app-gw/intl-app-auth/api"
        private const val CTRL = "/intl-app-gw/intl-app-car-control/api"
        const val EMAIL_SEND_CODE = "$AUTH/login/email-send-auth-code"
        const val EMAIL_LOGIN = "$AUTH/login/email-code-in"
        const val SMS_SEND_CODE = "$AUTH/login/send-auth-code"
        const val SMS_LOGIN = "$AUTH/login/login-by-mobile-code"
        const val LOGOUT = "$AUTH/logout"
        const val REFRESH_TOKEN = "$AUTH/auth/refresh-token"
        const val MY_CARS = "/intl-app-gw/intl-app-user/api/car/vehicles"
        const val CONDITION = "/intl-app-gw/intl-app-car-condition/api/vehicle/condition"
        const val SERIAL_NO = "$CTRL/serial-no/get"
        const val CHECK_CONTROL_CODE = "$CTRL/security-code/check-code"
        const val SECURITY_CODE_STATUS = "$CTRL/security-code/get-status"
        const val CMD_AIR_CONDITIONER = "$CTRL/control/air-conditioner"
        const val CMD_CONDITION_INQUIRY = "$CTRL/control/condition-inquiry"
        const val CMD_RESULT = "$CTRL/control/control-result"
        const val CMD_DOORS = "$CTRL/control/doors"
        const val CMD_WINDOWS = "$CTRL/control/windows"
        const val CMD_TRUNK = "$CTRL/control/trunk"
        const val CMD_FLASH_HONK = "$CTRL/control/flashing-honking"
        const val CMD_CHARGE_LIMIT = "$CTRL/charge/percentage"
        const val CMD_SEATS_HEAT = "$CTRL/control/seats/heat"
        const val CMD_SEATS_WIND = "$CTRL/control/seats/wind"
        const val CMD_STEERING_HEAT = "$CTRL/control/steering-wheel/heat"
        const val CMD_DEFROST = "$CTRL/control/defrost"
        const val CMD_CHARGE_MODIFY_PLAN = "$CTRL/charge/modify-plan"
        const val CMD_CHARGE_ADD_PLAN = "$CTRL/charge/add-plan"
        const val CMD_CHARGE_DELETE_PLAN = "$CTRL/charge/delete-plan"
        const val CMD_CHARGE_VALIDITY = "$CTRL/charge/validity"
        const val CMD_DEPARTURE_ADD = "$CTRL/departure-plans/add-plan"
        const val CMD_DEPARTURE_MODIFY = "$CTRL/departure-plans/modify-plan"
        const val CMD_DEPARTURE_DELETE = "$CTRL/departure-plans/delete"
        const val CMD_DEPARTURE_VALIDITY = "$CTRL/departure-plans/validity"
        const val CMD_DEPARTURE_ENABLED = "$CTRL/departure-plans/enabled"

        /** The phone's current UTC offset in the app's "GMT+HH:MM" form. */
        fun gmtOffset(): String {
            val total = java.time.ZonedDateTime.now().offset.totalSeconds
            val sign = if (total < 0) "-" else "+"
            val abs = Math.abs(total) / 60
            return "GMT%s%02d:%02d".format(sign, abs / 60, abs % 60)
        }

        private val AUTH_CODES = setOf(
            "APP_1_1_02_003", "APP_1_1_02_004", "APP_1_1_02_005", "APP_1_1_02_006", "CAC_1_1_01_045", "46000",
        )

        internal fun isAuthFailure(code: String?, msg: String?): Boolean {
            if (code != null && ("AUTH" in code.uppercase() || code.startsWith("401") || code in AUTH_CODES)) return true
            val m = msg?.lowercase() ?: return false
            if ("rctoken" in m) return false
            return "token" in m && listOf("invalid", "invalidated", "expired", "caduc").any { it in m }
        }

        fun newDeviceId(): String {
            val bytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
            return bytes.joinToString("") { "%02x".format(it) }
        }

        fun jwtExpiry(token: String?): Long? {
            if (token == null || token.count { it == '.' } < 2) return null
            return try {
                val part = token.split(".")[1]
                val json = String(Base64.getUrlDecoder().decode(part.padEnd((part.length + 3) / 4 * 4, '=')))
                asLong(JSONObject(json).raw("exp"))
            } catch (e: Exception) {
                null
            }
        }

        private fun normalizeDialCode(code: String): String {
            val c = code.trim().trimStart('+')
            require(c.isNotEmpty() && c.all { it.isDigit() }) { "The country dial code must be digits only, for example 356 for Malta." }
            return c
        }

        private fun normalizePhone(phone: String): String {
            val p = phone.trim().replace(" ", "")
            require(p.isNotEmpty()) { "Enter your phone number." }
            require(!p.startsWith("+")) { "Enter the phone number without the country prefix." }
            return p
        }
    }
}
