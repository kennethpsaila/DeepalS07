package com.deepalhome.app.ui

import android.app.Application
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.deepalhome.app.api.DeepalAuthException
import com.deepalhome.app.api.DeepalClient
import com.deepalhome.app.api.DeepalConnectionException
import com.deepalhome.app.api.DeepalException
import com.deepalhome.app.api.DeepalRateLimitException
import com.deepalhome.app.api.Environment
import com.deepalhome.app.data.AppLock
import com.deepalhome.app.data.AppSettings
import com.deepalhome.app.data.BannerStore
import com.deepalhome.app.data.CarRepository
import com.deepalhome.app.data.CarState
import com.deepalhome.app.data.LoginMethod
import com.deepalhome.app.data.Modes
import com.deepalhome.app.data.SavedTrip
import com.deepalhome.app.data.TripRecorder
import com.deepalhome.app.data.TripStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppViewModel(application: Application) : AndroidViewModel(application) {

    val car: StateFlow<CarState> = CarRepository.state

    private val _settings = MutableStateFlow(AppSettings.load(application))
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    var page by mutableStateOf(Page.HOME)

    // Optional Home banner photo (stored on this tablet only)
    var banner by mutableStateOf<ImageBitmap?>(null)
        private set
    var bannerBusy by mutableStateOf(false)
        private set
    var bannerError by mutableStateOf<String?>(null)
        private set

    // App lock (passcode + fingerprint/face)
    var lockEnabled by mutableStateOf(AppLock.isEnabled(application))
        private set
    var lockBiometric by mutableStateOf(AppLock.biometricEnabled(application))
        private set
    var lockAfterSeconds by mutableStateOf(AppLock.lockAfterSeconds(application))
        private set
    /** True while the lock screen should cover the app. Starts locked after the app is opened. */
    var locked by mutableStateOf(AppLock.isEnabled(application))
        private set

    fun lockNow() { if (AppLock.isEnabled(getApplication())) locked = true }
    fun unlock() { locked = false }

    fun tryUnlock(code: String): AppLock.Result {
        val r = AppLock.check(getApplication(), code)
        if (r == AppLock.Result.Ok) locked = false
        return r
    }

    /** Checks the passcode without changing the lock screen (used before changing lock settings). */
    fun verifyPasscode(code: String): AppLock.Result = AppLock.check(getApplication(), code)

    fun setPasscode(code: String) {
        AppLock.setPasscode(getApplication(), code)
        lockEnabled = true
    }

    fun disableLock() {
        AppLock.clear(getApplication())
        lockEnabled = false
        lockBiometric = false
        lockAfterSeconds = 0
        locked = false
    }

    fun changeLockBiometric(on: Boolean) {
        AppLock.setBiometric(getApplication(), on)
        lockBiometric = AppLock.biometricEnabled(getApplication())
    }

    fun setLockAfter(seconds: Int) {
        AppLock.setLockAfter(getApplication(), seconds)
        lockAfterSeconds = seconds
    }

    fun forgotPasscode() {
        disableLock()
        logout()
    }

    // Recorded trips (newest first)
    var trips by mutableStateOf<List<SavedTrip>>(emptyList())
        private set

    private fun reloadTrips() {
        viewModelScope.launch {
            trips = withContext(Dispatchers.IO) { runCatching { TripStore.get(getApplication()).all() }.getOrDefault(emptyList()) }
        }
    }

    fun deleteTrip(id: Long) {
        viewModelScope.launch { withContext(Dispatchers.IO) { TripStore.get(getApplication()).delete(id) }; reloadTrips() }
    }

    fun deleteAllTrips() {
        viewModelScope.launch { withContext(Dispatchers.IO) { TripStore.get(getApplication()).deleteAll() }; reloadTrips() }
    }

    fun purgeTrips(days: Int) {
        viewModelScope.launch { withContext(Dispatchers.IO) { TripStore.get(getApplication()).purgeOlderThan(days) }; reloadTrips() }
    }

    /** Hides the Summer/Winter Mode sheet while it keeps running. */
    var sceneHidden by mutableStateOf(false)

    init {
        viewModelScope.launch { TripRecorder.changes.collect { reloadTrips() } }
        // Lock again when the app returns after the "Lock after" time.
        viewModelScope.launch {
            var first = true
            AppLock.relockRequests.collect { if (first) first = false else lockNow() }
        }
        viewModelScope.launch {
            banner = withContext(Dispatchers.IO) { BannerStore.load(getApplication())?.asImageBitmap() }
        }
    }

    fun setBanner(uri: Uri) {
        bannerBusy = true
        bannerError = null
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) { BannerStore.save(getApplication(), uri) }
            if (bmp != null) banner = bmp.asImageBitmap() else bannerError = "That picture couldn't be opened. Try another one."
            bannerBusy = false
        }
    }

    fun removeBanner() {
        BannerStore.remove(getApplication())
        banner = null
        bannerError = null
    }

    // Login screen state
    var loginBusy by mutableStateOf(false)
        private set
    var loginError by mutableStateOf<String?>(null)
        private set
    var codeSent by mutableStateOf(false)
        private set

    fun sendCode(env: Environment, country: String, method: LoginMethod, id: String, dialCode: String) {
        viewModelScope.launch {
            loginBusy = true
            loginError = null
            try {
                CarRepository.sendLoginCode(env, country, method, id, dialCode)
                codeSent = true
            } catch (e: Exception) {
                loginError = CarRepository.friendly(e)
            } finally {
                loginBusy = false
            }
        }
    }

    fun login(method: LoginMethod, id: String, dialCode: String, code: String) {
        viewModelScope.launch {
            loginBusy = true
            loginError = null
            try {
                CarRepository.completeLogin(method, id, dialCode, code)
                codeSent = false
            } catch (e: Exception) {
                loginError = CarRepository.friendly(e)
            } finally {
                loginBusy = false
            }
        }
    }

    fun resetLogin() {
        codeSent = false
        loginError = null
    }

    fun refresh(askCar: Boolean = false) {
        viewModelScope.launch { CarRepository.refreshStatus(askCar) }
    }

    fun command(label: String, block: (DeepalClient, String, String?) -> String) {
        viewModelScope.launch { CarRepository.runCommand(label, block = block) }
    }

    fun clearCommand() = CarRepository.clearCommand()

    /** Summer Mode (true) or Winter Mode (false). */
    fun runMode(summer: Boolean) {
        val steps = if (summer) Modes.summer(settings.value) else Modes.winter(settings.value)
        sceneHidden = false
        viewModelScope.launch { CarRepository.runScene(if (summer) "Summer Mode" else "Winter Mode", steps) }
    }

    /** Lock everything: windows closed, boot closed, doors locked (shown step by step). */
    fun lockAll() {
        sceneHidden = false
        viewModelScope.launch { CarRepository.runScene(com.deepalhome.app.data.Modes.LOCK_ALL, com.deepalhome.app.data.Modes.lockAll()) }
    }

    fun clearScene() = CarRepository.clearScene()

    // ------------------------------------------------------------------ Plan route

    /** Where the route goes: a name for the card and the point on the map. */
    data class RouteDestination(val label: String, val position: com.deepalhome.app.data.RoutePlanner.LatLon)

    var routeDestination by mutableStateOf<RouteDestination?>(null)
        private set
    var routePlan by mutableStateOf<com.deepalhome.app.data.RoutePlanner.Plan?>(null)
        private set
    /** Every charger found near the route (shown faintly on the map). */
    var routeChargers by mutableStateOf<List<com.deepalhome.app.data.RoutePlanner.RouteCharger>>(emptyList())
        private set
    /** What the planner is doing right now, or null when idle. */
    var routeBusy by mutableStateOf<String?>(null)
        private set
    var routeError by mutableStateOf<String?>(null)
        private set
    private var routeJob: kotlinx.coroutines.Job? = null

    /** Picks a destination and checks the trip from the car's current position. */
    fun planRoute(dest: RouteDestination) {
        routeDestination = dest
        routePlan = null
        routeChargers = emptyList()
        routeError = null
        routeJob?.cancel()
        val st = car.value.status
        val loc = st?.location
        val soc = st?.socPercent
        val range = st?.rangeKm
        if (loc == null) { routeError = "The car hasn't reported its position yet, so there's no starting point."; return }
        if (soc == null || range == null) { routeError = "The car hasn't reported its battery and range yet. Refresh and try again."; return }
        routeJob = viewModelScope.launch {
            val planner = com.deepalhome.app.data.RoutePlanner
            try {
                routeBusy = "Finding the best road route…"
                val route = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    planner.fetchRoute(com.deepalhome.app.data.RoutePlanner.LatLon(loc.latitude, loc.longitude), dest.position)
                }
                val direct = planner.plan(route, soc, range.toDouble(), emptyList())
                if (direct is com.deepalhome.app.data.RoutePlanner.Plan.Direct) {
                    routePlan = direct
                } else {
                    routeBusy = "Looking for chargers along the way…"
                    val chargers = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        planner.placeOnRoute(route, planner.fetchChargers(route))
                    }
                    routeChargers = chargers
                    routePlan = planner.plan(route, soc, range.toDouble(), chargers)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                routeError = (e as? com.deepalhome.app.data.RoutePlanner.RouteException)?.message
                    ?: "Couldn't plan the route. Check your internet connection and try again."
            } finally {
                routeBusy = null
            }
        }
    }

    fun clearRoute() {
        routeJob?.cancel()
        routeDestination = null; routePlan = null; routeChargers = emptyList(); routeError = null; routeBusy = null
    }

    private var alarmJob: kotlinx.coroutines.Job? = null

    /** Lights and horn together for 30 seconds. */
    fun startAlarm() {
        if (alarmJob?.isActive == true) return
        alarmJob = viewModelScope.launch { CarRepository.runAlarm(30) }
    }

    fun stopAlarm() {
        alarmJob?.cancel()
        alarmJob = null
    }

    /** Set by the Summer/Winter widget: true = Summer, false = Winter. The Home page shows the confirmation. */
    var modeRequest by mutableStateOf<Boolean?>(null)

    fun requestMode(summer: Boolean) {
        modeRequest = summer
        if (page != Page.CLIMATE) page = Page.HOME
    }

    /**
     * Charging schedule, the way that works on the S07 (per deepal_sdk's Home Assistant
     * integration): change the existing plan, or add one if there is none or the change is
     * rejected; to turn it off, switch the plan off, or delete it if that is rejected.
     */
    fun setChargeSchedule(start: String, end: String, enabled: Boolean) {
        val s = car.value.status
        val planId = s?.chargePlanId
        val tz = s?.chargePlanTimeZone ?: DeepalClient.gmtOffset()
        val label = if (enabled) "Charging schedule ${hhmm(start)}–${hhmm(end)}" else "Turn off charging schedule"
        command(label) { c, id, _ ->
            fun recoverable(e: DeepalException) =
                e !is DeepalAuthException && e !is DeepalRateLimitException && e !is DeepalConnectionException
            when {
                !enabled && planId == null -> throw DeepalException("There is no charging schedule to turn off.")
                !enabled -> try {
                    c.setChargePlanEnabled(id, planId!!, false)
                } catch (e: DeepalException) {
                    if (!recoverable(e)) throw e
                    c.deleteChargePlan(id, planId!!)
                }
                planId != null -> try {
                    c.modifyChargePlan(id, planId, start, end, true, tz)
                } catch (e: DeepalException) {
                    if (!recoverable(e)) throw e
                    c.addChargePlan(id, start, end, 1, tz)
                }
                else -> c.addChargePlan(id, start, end, 1, tz)
            }
        }
    }

    fun updateSettings(s: AppSettings) {
        if (!s.recordTrips && _settings.value.recordTrips) TripRecorder.reset(getApplication())
        _settings.value = s
        s.save(getApplication())
    }

    fun setPin(pin: String?) = CarRepository.setPin(pin)

    fun logout() {
        disableLock()
        viewModelScope.launch {
            CarRepository.logout()
            page = Page.HOME
        }
    }
}
