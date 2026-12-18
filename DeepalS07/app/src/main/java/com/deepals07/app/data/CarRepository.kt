package com.deepals07.app.data

import android.content.Context
import android.content.SharedPreferences
import com.deepals07.app.api.CommandResult
import com.deepals07.app.api.CommandState
import com.deepals07.app.api.DeepalAuthException
import com.deepals07.app.api.DeepalClient
import com.deepals07.app.api.DeepalCommandAuthException
import com.deepals07.app.api.DeepalConnectionException
import com.deepals07.app.api.DeepalException
import com.deepals07.app.api.Environment
import com.deepals07.app.api.Session
import com.deepals07.app.api.Vehicle
import com.deepals07.app.api.VehicleStatus
import com.deepals07.app.notify.Alerts
import com.deepals07.app.widget.StatusWidget
import com.deepals07.app.work.StatusWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

enum class LoginMethod { EMAIL, SMS }

enum class CommandPhase { SENDING, WAITING, DONE, FAILED }

data class CommandProgress(val label: String, val phase: CommandPhase, val message: String? = null)

/** One command in Summer or Winter Mode. */
class SceneStep(
    val label: String,
    val needsPin: Boolean = false,
    val block: (DeepalClient, String, String?) -> String,
)

enum class StepState { WAITING, RUNNING, DONE, FAILED, SKIPPED }

data class SceneStepStatus(val label: String, val state: StepState, val message: String? = null)

/** Progress of Summer or Winter Mode: every step and how it went. */
data class SceneProgress(val name: String, val steps: List<SceneStepStatus>, val finished: Boolean = false) {
    val doneCount get() = steps.count { it.state == StepState.DONE }
    val failedCount get() = steps.count { it.state == StepState.FAILED || it.state == StepState.SKIPPED }
}

/** Everything the screens show. */
data class CarState(
    val loggedIn: Boolean = false,
    val vehicle: Vehicle? = null,
    val status: VehicleStatus? = null,
    /** The car's last condition exactly as the cloud sent it (for the Telemetry section). */
    val raw: JSONObject? = null,
    val fetchedAtMs: Long? = null,
    val refreshing: Boolean = false,
    val askingCar: Boolean = false,
    val error: String? = null,
    val command: CommandProgress? = null,
    val scene: SceneProgress? = null,
    /** While the alarm runs: the time (ms) it stops. */
    val alarmUntilMs: Long? = null,
    val hasPin: Boolean = false,
    val environment: Environment = Environment.EUROPE,
    val country: String = "MT",
    val accountLabel: String? = null,
)

/**
 * The single place that talks to the Changan cloud. Used by the screens, the
 * background alert worker and the widget. Calls are serialized so a token
 * refresh never races another request.
 */
object CarRepository {

    private lateinit var appContext: Context
    private lateinit var secure: SecureStore
    private lateinit var prefs: SharedPreferences
    private val mutex = Mutex()
    private var client: DeepalClient? = null
    private var loginClient: DeepalClient? = null

    private val _state = MutableStateFlow(CarState())
    val state: StateFlow<CarState> = _state

    @Synchronized
    fun init(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        secure = SecureStore(appContext)
        prefs = appContext.getSharedPreferences("car", Context.MODE_PRIVATE)

        val env = runCatching { Environment.valueOf(prefs.getString("environment", null) ?: "EUROPE") }
            .getOrDefault(Environment.EUROPE)
        val country = prefs.getString("country", null) ?: "MT"
        val session = secure.get("session")?.let { runCatching { Session.fromJson(JSONObject(it)) }.getOrNull() }
        val vehicle = prefs.getString("vehicle", null)?.let { runCatching { Vehicle.fromJson(JSONObject(it)) }.getOrNull() }
        if (session != null) client = makeClient(env, country, session)

        _state.value = CarState(
            loggedIn = session != null && vehicle != null,
            vehicle = vehicle,
            status = vehicle?.let { loadStoredStatus(it) },
            raw = prefs.getString("statusRaw", null)?.let { runCatching { JSONObject(it) }.getOrNull() },
            fetchedAtMs = prefs.getLong("fetchedAt", 0L).takeIf { it > 0 },
            hasPin = secure.get("pin") != null,
            environment = env,
            country = country,
            accountLabel = prefs.getString("account", null),
        )
    }

    // ------------------------------------------------------------------ login

    suspend fun sendLoginCode(env: Environment, country: String, method: LoginMethod, id: String, dialCode: String) =
        withContext(Dispatchers.IO) {
            val c = makeClient(env, country.trim().uppercase(), null)
            loginClient = c
            when (method) {
                LoginMethod.EMAIL -> c.requestEmailCode(id)
                LoginMethod.SMS -> c.requestSmsCode(id, dialCode)
            }
        }

    suspend fun completeLogin(method: LoginMethod, id: String, dialCode: String, code: String) {
        withContext(Dispatchers.IO) {
            val c = loginClient ?: throw DeepalException("Send the code first.")
            when (method) {
                LoginMethod.EMAIL -> c.loginWithEmailCode(id, code)
                LoginMethod.SMS -> c.loginWithSmsCode(id, code, dialCode)
            }
            val vehicles = c.getVehicles()
            if (vehicles.isEmpty()) {
                throw DeepalException("This account has no cars. In the official app, share the car with this account and accept it.")
            }
            val vehicle = vehicles.firstOrNull { it.isS07 } ?: vehicles.first()
            prefs.edit()
                .putString("environment", c.environment.name)
                .putString("country", c.country)
                .putString("vehicle", vehicle.toJson().toString())
                .putString("account", maskAccount(id))
                .remove("statusRaw").remove("fetchedAt")
                .apply()
            client = c
            loginClient = null
            _state.value = CarState(
                loggedIn = true, vehicle = vehicle, hasPin = secure.get("pin") != null,
                environment = c.environment, country = c.country, accountLabel = maskAccount(id),
            )
        }
        StatusWorker.schedule(appContext)
        refreshStatus()
    }

    suspend fun logout() {
        withContext(Dispatchers.IO) {
            mutex.withLock { runCatching { client?.logout() } }
            client = null
            secure.clear()
            prefs.edit().remove("vehicle").remove("statusRaw").remove("fetchedAt").remove("account").apply()
            // Trips are car data too.
            runCatching { TripStore.get(appContext).deleteAll(); TripRecorder.reset(appContext) }
            runCatching { EnergyStore.get(appContext).deleteAll() }
            TripRecorder.changes.value += 1
            val s = _state.value
            _state.value = CarState(environment = s.environment, country = s.country)
        }
        StatusWorker.cancel(appContext)
        StatusWidget.updateAll(appContext)
    }

    // ------------------------------------------------------------------ status

    /**
     * Read the latest condition the cloud has. With [askCar], first ask the car
     * to upload fresh data and give it time to answer.
     */
    suspend fun refreshStatus(askCar: Boolean = false) {
        val vehicle = _state.value.vehicle ?: return
        if (!_state.value.loggedIn) return
        if (_state.value.refreshing && !askCar) return
        _state.update { it.copy(refreshing = true, askingCar = askCar, error = null) }
        try {
            if (askCar) {
                call { it.requestFreshCondition(vehicle.carId) }
                delay(15_000)
            }
            val raw = call { it.getConditionRaw(vehicle.carId) }
            applyStatus(raw, vehicle)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(error = friendly(e)) }
        } finally {
            _state.update { it.copy(refreshing = false, askingCar = false) }
        }
    }

    private suspend fun applyStatus(raw: JSONObject, vehicle: Vehicle) {
        val status = VehicleStatus.parse(raw, modelCodeOf(vehicle))
        val previous = _state.value.status
        val now = System.currentTimeMillis()
        prefs.edit().putString("statusRaw", raw.toString()).putLong("fetchedAt", now).apply()
        _state.update { it.copy(status = status, raw = raw, fetchedAtMs = now, error = null) }
        Alerts.evaluate(appContext, previous, status, AppSettings.load(appContext))
        withContext(Dispatchers.IO) {
            runCatching { TripRecorder.onStatus(appContext, status, now) }
            runCatching { EnergyStore.get(appContext).record(status, now) }
        }
        StatusWidget.updateAll(appContext)
    }

    private fun loadStoredStatus(vehicle: Vehicle): VehicleStatus? =
        prefs.getString("statusRaw", null)?.let {
            runCatching { VehicleStatus.parse(JSONObject(it), modelCodeOf(vehicle)) }.getOrNull()
        }

    private fun modelCodeOf(v: Vehicle): String? = when {
        v.isS07 -> v.modelCode?.takeIf { Vehicle.isS07Model(it) } ?: "S07"
        else -> v.modelCode ?: v.seriesCode
    }

    // ------------------------------------------------------------------ commands

    fun setPin(pin: String?) {
        secure.put("pin", pin?.takeIf { it.isNotBlank() })
        client?.rcToken = null
        _state.update { it.copy(hasPin = pin?.isNotBlank() == true) }
    }

    fun clearCommand() = _state.update { it.copy(command = null) }

    /**
     * Send a command, wait for the car to confirm it, then refresh.
     * [block] gets the client, the vehicle id and the stored PIN.
     */
    /**
     * Sends a command and waits for the car's answer. Returns DONE or FAILED.
     * [refreshAfter] re-reads the car's status a few seconds after it succeeds.
     */
    suspend fun runCommand(
        label: String,
        refreshAfter: Boolean = true,
        block: (DeepalClient, String, String?) -> String,
    ): CommandPhase {
        val vehicle = _state.value.vehicle ?: return CommandPhase.FAILED
        val pin = withContext(Dispatchers.IO) { secure.get("pin") }
        _state.update { it.copy(command = CommandProgress(label, CommandPhase.SENDING)) }
        try {
            val commandId = call { block(it, vehicle.carId, pin) }
            _state.update { it.copy(command = CommandProgress(label, CommandPhase.WAITING, "Waiting for the car…")) }
            var result: CommandResult? = null
            val deadline = System.currentTimeMillis() + 60_000
            while (System.currentTimeMillis() < deadline) {
                delay(3_000)
                val polled = call { it.commandResult(vehicle.carId, commandId) }
                result = polled
                if (polled.state != CommandState.PENDING) break
            }
            val r = result
            val progress = when {
                r == null || r.state == CommandState.PENDING -> CommandProgress(
                    label, CommandPhase.FAILED, "No answer from the car yet. It may still happen; check again in a minute.",
                )
                r.state == CommandState.SUCCESS -> CommandProgress(label, CommandPhase.DONE, "Done")
                r.state == CommandState.ALREADY_DONE -> CommandProgress(label, CommandPhase.DONE, "Already done")
                else -> CommandProgress(
                    label, CommandPhase.FAILED,
                    r.message?.let { "The car refused: $it" } ?: "The car refused the command (code ${r.code}).",
                )
            }
            _state.update { it.copy(command = progress) }
            if (progress.phase == CommandPhase.DONE && refreshAfter) {
                delay(5_000)
                refreshStatus()
            }
            return progress.phase
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is DeepalCommandAuthException) client?.rcToken = null
            _state.update { it.copy(command = CommandProgress(label, CommandPhase.FAILED, friendly(e))) }
            return CommandPhase.FAILED
        }
    }

    /**
     * Runs Summer or Winter Mode: each step one after the other, carrying on if one fails,
     * so as much as possible gets done. Steps that need the PIN are skipped if none is saved.
     */
    suspend fun runScene(name: String, steps: List<SceneStep>) {
        val hasPin = withContext(Dispatchers.IO) { secure.get("pin") } != null
        var statuses = steps.map { SceneStepStatus(it.label, StepState.WAITING) }
        fun publish(finished: Boolean = false) = _state.update { it.copy(scene = SceneProgress(name, statuses, finished)) }
        fun set(i: Int, st: StepState, msg: String? = null) {
            statuses = statuses.toMutableList().also { it[i] = SceneStepStatus(steps[i].label, st, msg) }
            publish()
        }
        publish()
        steps.forEachIndexed { i, step ->
            if (step.needsPin && !hasPin) {
                set(i, StepState.SKIPPED, "Needs your remote-control PIN (Settings)")
                return@forEachIndexed
            }
            set(i, StepState.RUNNING)
            val phase = runCommand("$name: ${step.label}", refreshAfter = false, block = step.block)
            val msg = _state.value.command?.message
            set(i, if (phase == CommandPhase.DONE) StepState.DONE else StepState.FAILED, if (phase == CommandPhase.DONE) null else msg)
            delay(1_500)
        }
        _state.update { it.copy(command = null) }
        publish(finished = true)
        delay(4_000)
        refreshStatus()
    }

    fun clearScene() = _state.update { it.copy(scene = null) }

    /**
     * Alarm: flashes the lights and sounds the horn together, over and over, for [seconds].
     * The car decides how long each burst lasts, so the app keeps sending the command until
     * the time is up (or the job is cancelled by "Stop alarm"). Stops early if the car refuses.
     */
    suspend fun runAlarm(seconds: Int = 30) {
        val until = System.currentTimeMillis() + seconds * 1000L
        _state.update { it.copy(alarmUntilMs = until) }
        try {
            while (System.currentTimeMillis() < until) {
                val phase = runCommand("Alarm", refreshAfter = false) { c, id, _ -> c.flashOrHonk(id, 3) }
                if (phase != CommandPhase.DONE) break
                delay(1_000)
            }
        } finally {
            _state.update { it.copy(alarmUntilMs = null, command = it.command?.takeIf { c -> c.phase == CommandPhase.FAILED }) }
        }
    }

    // ------------------------------------------------------------------ plumbing

    private suspend fun <T> call(block: (DeepalClient) -> T): T = withContext(Dispatchers.IO) {
        mutex.withLock {
            val c = client ?: throw DeepalAuthException("Not logged in.")
            if (c.accessTokenExpiresSoon()) {
                try { c.refreshTokens() } catch (e: DeepalAuthException) { loggedOut(); throw e } catch (ignored: DeepalException) { }
            }
            try {
                block(c)
            } catch (e: DeepalAuthException) {
                try {
                    c.refreshTokens()
                } catch (r: DeepalAuthException) {
                    loggedOut()
                    throw DeepalAuthException("Your login has expired or was ended by another device. Please log in again.")
                }
                try {
                    block(c)
                } catch (again: DeepalAuthException) {
                    loggedOut()
                    throw DeepalAuthException("Your login was ended by another device. Please log in again.")
                }
            }
        }
    }

    private fun loggedOut() {
        client = null
        secure.put("session", null)
        _state.update { it.copy(loggedIn = false, error = "Your login has expired. Please log in again.") }
    }

    private fun makeClient(env: Environment, country: String, session: Session?): DeepalClient {
        val deviceId = prefs.getString("deviceId", null)
            ?: DeepalClient.newDeviceId().also { prefs.edit().putString("deviceId", it).apply() }
        return DeepalClient(environment = env, country = country, deviceId = deviceId, session = session).also { c ->
            c.onSessionChanged = { s -> secure.put("session", s?.toJson()?.toString()) }
        }
    }

    private fun maskAccount(id: String): String {
        val t = id.trim()
        val at = t.indexOf('@')
        return if (at > 1) t.first() + "•••" + t.substring(at) else if (t.length > 4) "•••" + t.takeLast(3) else t
    }

    fun friendly(e: Throwable): String = when (e) {
        is DeepalConnectionException -> "Can't reach the Changan cloud. Check the tablet's internet connection."
        is DeepalException -> e.message ?: "Changan cloud error."
        is IllegalArgumentException -> e.message ?: "Please check what you entered."
        else -> "Something went wrong: ${e.message ?: e.javaClass.simpleName}"
    }
}
