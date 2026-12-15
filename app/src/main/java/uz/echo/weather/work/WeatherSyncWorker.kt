package uz.echo.weather.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import uz.echo.weather.data.WeatherRepository
import uz.echo.weather.widget.WeatherWidget
import java.util.concurrent.TimeUnit

/**
 * Keeps the forecast and the widget fresh while the app is closed.
 *
 * Energy: WorkManager batches this with other apps' jobs (JobScheduler), runs only with a
 * network connection and not on low battery, and never keeps a service or wake lock alive.
 * Location in the background uses only the cached fused-location fix — no GPS wake-ups.
 */
class WeatherSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val repo = WeatherRepository(applicationContext)
        return try {
            val (place, _) = repo.resolvePlace(allowFreshFix = false)
            repo.fetch(place)
            WeatherWidget.refreshAll(applicationContext)
            Result.success()
        } catch (e: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val PERIODIC = "weather-sync"
        private const val ONE_SHOT = "weather-sync-now"

        private val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()

        /** @param replace true when the user changed the interval. */
        fun schedule(context: Context, minutes: Int, replace: Boolean = false) {
            val interval = minutes.coerceAtLeast(15).toLong()
            val request = PeriodicWorkRequestBuilder<WeatherSyncWorker>(interval, TimeUnit.MINUTES, interval / 4, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC,
                if (replace) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }

        fun runOnce(context: Context) {
            val request = OneTimeWorkRequestBuilder<WeatherSyncWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(ONE_SHOT, ExistingWorkPolicy.KEEP, request)
        }
    }
}
