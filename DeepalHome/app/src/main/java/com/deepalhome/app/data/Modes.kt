package com.deepalhome.app.data

/**
 * Summer Mode and Winter Mode: several remote commands sent one after the other.
 * Which optional steps are included comes from Settings.
 */
object Modes {
    const val COLDEST_C = 18.0
    const val HOTTEST_C = 32.0

    fun summer(s: AppSettings): List<SceneStep> = buildList {
        add(SceneStep("Air conditioning to max cold (${COLDEST_C.toInt()} °C)") { c, id, _ -> c.setClimate(id, true, COLDEST_C, s.modeMinutes) })
        add(SceneStep("Driver's seat cooling to max") { c, id, _ -> c.setSeatVent(id, driver = true, level = 3) })
        if (s.modePassengerSeat) add(SceneStep("Passenger seat cooling to max") { c, id, _ -> c.setSeatVent(id, driver = false, level = 3) })
        if (s.modeWindows) add(SceneStep("Windows down", needsPin = true) { c, id, pin -> c.setWindows(id, true, pin) })
        if (s.modeUnlock) add(SceneStep("Unlock doors", needsPin = true) { c, id, pin -> c.setDoors(id, unlock = true, pin = pin) })
    }

    fun winter(s: AppSettings): List<SceneStep> = buildList {
        add(SceneStep("Heating to max hot (${HOTTEST_C.toInt()} °C)") { c, id, _ -> c.setClimate(id, true, HOTTEST_C, s.modeMinutes) })
        add(SceneStep("Front demister on") { c, id, _ -> c.setFrontDefrost(id, true) })
        add(SceneStep("Driver's seat heating to max") { c, id, _ -> c.setSeatHeat(id, driver = true, level = 3) })
        if (s.modePassengerSeat) add(SceneStep("Passenger seat heating to max") { c, id, _ -> c.setSeatHeat(id, driver = false, level = 3) })
        add(SceneStep("Steering wheel heating on") { c, id, _ -> c.setSteeringWheelHeat(id, true) })
        if (s.modeUnlock) add(SceneStep("Unlock doors", needsPin = true) { c, id, pin -> c.setDoors(id, unlock = true, pin = pin) })
    }

    const val LOCK_ALL = "Locking the car"

    /** Lock button: close the windows and the boot first (a car may refuse to lock with the boot open), then lock. */
    fun lockAll(): List<SceneStep> = listOf(
        SceneStep("Close all windows", needsPin = true) { c, id, pin -> c.setWindows(id, false, pin) },
        SceneStep("Close the boot", needsPin = true) { c, id, pin -> c.setTrunk(id, false, pin) },
        SceneStep("Lock the doors", needsPin = true) { c, id, pin -> c.setDoors(id, unlock = false, pin = pin) },
    )
}
