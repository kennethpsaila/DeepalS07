package com.deepalhome.app

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.deepalhome.app.data.AppLock
import com.deepalhome.app.data.CarRepository
import com.deepalhome.app.notify.Alerts
import com.deepalhome.app.work.StatusWorker

class DeepalApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CarRepository.init(this)
        Alerts.createChannel(this)
        if (CarRepository.state.value.loggedIn) StatusWorker.schedule(this)
        // Watch the whole app going to the background and coming back (rotating the screen doesn't count),
        // so the passcode lock can ask again after the chosen time.
        val app = this
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) = AppLock.onAppBackground()
            override fun onStart(owner: LifecycleOwner) = AppLock.onAppForeground(app)
        })
    }
}
