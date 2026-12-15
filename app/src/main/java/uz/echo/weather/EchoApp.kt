package uz.echo.weather

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import uz.echo.weather.data.SettingsStore
import uz.echo.weather.work.WeatherSyncWorker

class EchoApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            WeatherSyncWorker.schedule(this@EchoApp, SettingsStore(this@EchoApp).current().refreshMinutes)
        }
    }
}
