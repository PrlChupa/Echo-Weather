package uz.echo.weather.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

enum class LocationNotice { NONE, NO_PERMISSION, LOCATION_OFF, OUTSIDE_REGION, UNAVAILABLE }

/**
 * Single source of truth for the forecast. The last response is kept on disk, so the app and the
 * widget open instantly and work offline; the network is touched only when data is stale.
 */
class WeatherRepository(context: Context) {
    private val appContext = context.applicationContext
    private val cacheFile = File(appContext.filesDir, "forecast_cache.json")
    private val settings = SettingsStore(appContext)
    private val locator = LocationProvider(appContext)

    suspend fun loadCached(): WeatherData? = withContext(Dispatchers.IO) {
        lock.withLock {
            runCatching {
                if (!cacheFile.exists()) return@runCatching null
                val root = JSONObject(cacheFile.readText())
                val p = root.getJSONObject("place")
                val place = Place(
                    p.getString("name"), p.getDouble("lat"), p.getDouble("lon"), p.optBoolean("device", false),
                    p.optString("city").takeIf { it.isNotEmpty() }, p.optBoolean("near", false),
                )
                WeatherApi.parse(
                    place, root.getLong("fetchedAt"), root.getString("forecast"),
                    root.optString("air").takeIf { it.isNotEmpty() },
                )
            }.getOrNull()
        }
    }

    /** Works out which place to show: the selected city or the device location. */
    suspend fun resolvePlace(allowFreshFix: Boolean): Pair<Place, LocationNotice> {
        val s = settings.current()
        UzCities.byId(s.cityId)?.let { return it.toPlace() to LocationNotice.NONE }

        return when (val r = locator.locate(allowFreshFix, s.language.locale() ?: java.util.Locale.getDefault())) {
            is LocationResult.Found -> r.place to LocationNotice.NONE
            is LocationResult.OutsideRegion -> r.fallback to LocationNotice.OUTSIDE_REGION
            LocationResult.NoPermission -> lastDevicePlace() to LocationNotice.NO_PERMISSION
            LocationResult.LocationOff -> lastDevicePlace() to LocationNotice.LOCATION_OFF
            LocationResult.Unavailable -> lastDevicePlace() to LocationNotice.UNAVAILABLE
        }
    }

    /** Last place from a location fix, so a missing fix doesn't jump the user to another city. */
    private suspend fun lastDevicePlace(): Place =
        loadCached()?.place?.takeIf { it.isDeviceLocation } ?: UzCities.default.toPlace()

    suspend fun fetch(place: Place): WeatherData = coroutineScope {
        val air = async { WeatherApi.fetchAirJson(place.latitude, place.longitude) }
        val forecast = WeatherApi.fetchForecastJson(place.latitude, place.longitude)
        val airJson = air.await()
        val now = System.currentTimeMillis()
        val data = WeatherApi.parse(place, now, forecast, airJson)
        save(place, now, forecast, airJson)
        data
    }

    private suspend fun save(place: Place, fetchedAt: Long, forecast: String, air: String?) = withContext(Dispatchers.IO) {
        val json = JSONObject()
            .put("fetchedAt", fetchedAt)
            .put("place", JSONObject().put("name", place.name).put("lat", place.latitude)
                .put("lon", place.longitude).put("device", place.isDeviceLocation)
                .put("city", place.cityId ?: "").put("near", place.nearCity))
            .put("forecast", forecast)
            .put("air", air ?: "")
        lock.withLock {
            val tmp = File(cacheFile.parentFile, cacheFile.name + ".tmp")
            tmp.writeText(json.toString())
            tmp.renameTo(cacheFile)
        }
    }

    companion object {
        private val lock = Mutex()
    }
}
