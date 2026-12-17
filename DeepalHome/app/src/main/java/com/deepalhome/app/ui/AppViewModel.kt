package com.deepalhome.app.ui

import android.app.Application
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
import com.deepalhome.app.data.AppSettings
import com.deepalhome.app.data.CarRepository
import com.deepalhome.app.data.CarState
import com.deepalhome.app.data.LoginMethod
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AppViewModel(application: Application) : AndroidViewModel(application) {

    val car: StateFlow<CarState> = CarRepository.state

    private val _settings = MutableStateFlow(AppSettings.load(application))
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    var showSettings by mutableStateOf(false)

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
        viewModelScope.launch { CarRepository.runCommand(label, block) }
    }

    fun clearCommand() = CarRepository.clearCommand()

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
        _settings.value = s
        s.save(getApplication())
    }

    fun setPin(pin: String?) = CarRepository.setPin(pin)

    fun logout() {
        viewModelScope.launch {
            CarRepository.logout()
            showSettings = false
        }
    }
}
