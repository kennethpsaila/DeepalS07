package com.deepalhome.app.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.deepalhome.app.data.CarRepository
import java.util.concurrent.TimeUnit

/**
 * Checks the car every 15 minutes (Android's minimum for background work), even
 * when the app is closed, so alerts and the home-screen widget stay current.
 */
class StatusWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        CarRepository.init(applicationContext)
        if (!CarRepository.state.value.loggedIn) return Result.success()
        CarRepository.refreshStatus(askCar = false)
        return Result.success()
    }

    companion object {
        private const val NAME = "car_status"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<StatusWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(NAME)
        }
    }
}
