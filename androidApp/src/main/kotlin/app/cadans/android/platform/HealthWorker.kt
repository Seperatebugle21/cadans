package app.cadans.android.platform

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.cadans.android.cadans
import app.cadans.android.widget.Widgets
import java.util.concurrent.TimeUnit

/** Reads Health Connect about every hour while the app is closed. Only for who connected it and allowed that too. */
class HealthWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        // Permission can be taken away at any moment.
        if (HealthReader(context).readsWhenClosed() != true) return Result.success()
        if (context.cadans.refreshHealth() > 0) Widgets.refresh(context)
        return Result.success()
    }

    companion object {
        private const val WORK = "health"

        suspend fun schedule(context: Context) {
            val work = WorkManager.getInstance(context)
            if (!DevicePreferences(context).healthConnected || HealthReader(context).readsWhenClosed() != true) {
                work.cancelUniqueWork(WORK)
                return
            }
            val request = PeriodicWorkRequestBuilder<HealthWorker>(1, TimeUnit.HOURS).setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build()).build()
            work.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
