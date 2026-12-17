package com.deepalhome.app

import android.app.Application
import com.deepalhome.app.data.CarRepository
import com.deepalhome.app.notify.Alerts
import com.deepalhome.app.work.StatusWorker

class DeepalApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CarRepository.init(this)
        Alerts.createChannel(this)
        if (CarRepository.state.value.loggedIn) StatusWorker.schedule(this)
    }
}
