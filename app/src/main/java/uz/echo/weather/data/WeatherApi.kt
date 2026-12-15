package uz.echo.weather.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

/**
 * Open-Meteo client (free, no API key). Open-Meteo blends national weather models
 * (ECMWF, DWD ICON, NOAA GFS…) at 1–11 km resolution — "best_match" picks the most accurate
 * model for the location. Plain HttpURLConnection + org.json keep the app small:
 * gzip is negotiated automatically and a full refresh is ~30 KB.
 */
object WeatherApi {
    private const val FORECAST = "https://api.open-meteo.com/v1/forecast"
    private const val AIR = "https://air-quality-api.open-meteo.com/v1/air-quality"

    private const val CURRENT = "temperature_2m,relative_humidity_2m,apparent_temperature,dew_point_2m,is_day," +
        "precipitation,weather_code,cloud_cover,pressure_msl,wind_speed_10m,wind_direction_10m,wind_gusts_10m," +
        "visibility,uv_index"
    private const val HOURLY = "temperature_2m,apparent_temperature,relative_humidity_2m,precipitation_probability," +
        "precipitation,rain,showers,snowfall,weather_code,cloud_cover,wind_speed_10m,wind_direction_10m,uv_index,is_day"
    private const val DAILY = "weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,daylight_duration," +
        "sunshine_duration,uv_index_max,precipitation_sum,rain_sum,showers_sum,snowfall_sum," +
        "precipitation_probability_max,precipitation_hours,wind_speed_10m_max,wind_gusts_10m_max," +
        "wind_direction_10m_dominant"

    suspend fun fetchForecastJson(lat: Double, lon: Double): String {
        val url = String.format(
            Locale.US,
            "%s?latitude=%.4f&longitude=%.4f&current=%s&hourly=%s&daily=%s" +
                "&timezone=auto&forecast_days=7&wind_speed_unit=ms",
            FORECAST, lat, lon, CURRENT, HOURLY, DAILY,
        )
        return get(url)
    }

    /** Air quality is optional: a failure here must never break the forecast. */
    suspend fun fetchAirJson(lat: Double, lon: Double): String? = runCatching {
        get(String.format(Locale.US, "%s?latitude=%.4f&longitude=%.4f&current=us_aqi,pm2_5,pm10&timezone=auto", AIR, lat, lon))
    }.getOrNull()

    private suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("Accept", "application/json")
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    // ---------------------------------------------------------------- parsing

    fun parse(place: Place, fetchedAt: Long, forecastJson: String, airJson: String?): WeatherData {
        val root = JSONObject(forecastJson)
        val c = root.getJSONObject("current")
        val current = CurrentWeather(
            time = LocalDateTime.parse(c.getString("time")),
            temperature = c.optDouble("temperature_2m", 0.0),
            feelsLike = c.optDouble("apparent_temperature", 0.0),
            humidity = c.optInt("relative_humidity_2m", 0),
            dewPoint = c.optDouble("dew_point_2m", 0.0),
            isDay = c.optInt("is_day", 1) == 1,
            precipitation = c.optDouble("precipitation", 0.0),
            weatherCode = c.optInt("weather_code", 0),
            cloudCover = c.optInt("cloud_cover", 0),
            pressureHpa = c.optDouble("pressure_msl", 1013.0),
            windSpeed = c.optDouble("wind_speed_10m", 0.0),
            windGusts = c.optDouble("wind_gusts_10m", 0.0),
            windDirection = c.optInt("wind_direction_10m", 0),
            visibilityMeters = c.optDouble("visibility", 10_000.0),
            uvIndex = c.optDouble("uv_index", 0.0),
        )

        val h = root.getJSONObject("hourly")
        val hTime = h.getJSONArray("time")
        val hourly = List(hTime.length()) { i ->
            HourForecast(
                time = LocalDateTime.parse(hTime.getString(i)),
                temperature = h.d("temperature_2m", i),
                feelsLike = h.d("apparent_temperature", i),
                humidity = h.i("relative_humidity_2m", i),
                precipitationProbability = h.i("precipitation_probability", i),
                precipitation = h.d("precipitation", i),
                rain = h.d("rain", i) + h.d("showers", i),
                snowfallCm = h.d("snowfall", i),
                weatherCode = h.i("weather_code", i),
                cloudCover = h.i("cloud_cover", i),
                windSpeed = h.d("wind_speed_10m", i),
                windDirection = h.i("wind_direction_10m", i),
                uvIndex = h.d("uv_index", i),
                isDay = h.i("is_day", i, 1) == 1,
            )
        }

        val d = root.getJSONObject("daily")
        val dTime = d.getJSONArray("time")
        val daily = List(dTime.length()) { i ->
            val date = LocalDate.parse(dTime.getString(i))
            DayForecast(
                date = date,
                weatherCode = d.i("weather_code", i),
                tempMax = d.d("temperature_2m_max", i),
                tempMin = d.d("temperature_2m_min", i),
                sunrise = d.t("sunrise", i) ?: date.atTime(7, 0),
                sunset = d.t("sunset", i) ?: date.atTime(17, 30),
                daylightSeconds = d.d("daylight_duration", i),
                sunshineSeconds = d.d("sunshine_duration", i),
                uvIndexMax = d.d("uv_index_max", i),
                precipitationSum = d.d("precipitation_sum", i),
                rainSum = d.d("rain_sum", i) + d.d("showers_sum", i),
                snowfallSumCm = d.d("snowfall_sum", i),
                precipitationProbability = d.i("precipitation_probability_max", i),
                precipitationHours = d.d("precipitation_hours", i),
                windSpeedMax = d.d("wind_speed_10m_max", i),
                windGustsMax = d.d("wind_gusts_10m_max", i),
                windDirection = d.i("wind_direction_10m_dominant", i),
            )
        }

        val air = airJson?.let { json ->
            runCatching {
                val a = JSONObject(json).getJSONObject("current")
                if (a.isNull("us_aqi")) null
                else AirQuality(
                    usAqi = a.getInt("us_aqi"),
                    pm25 = a.optDouble("pm2_5").takeUnless { it.isNaN() },
                    pm10 = a.optDouble("pm10").takeUnless { it.isNaN() },
                )
            }.getOrNull()
        }

        return WeatherData(place, fetchedAt, current, hourly, daily, air, root.optInt("utc_offset_seconds", 5 * 3600))
    }

    private fun JSONObject.arr(key: String): JSONArray? = optJSONArray(key)

    private fun JSONObject.d(key: String, i: Int): Double {
        val a = arr(key) ?: return 0.0
        return if (i >= a.length() || a.isNull(i)) 0.0 else a.optDouble(i, 0.0)
    }

    private fun JSONObject.i(key: String, i: Int, default: Int = 0): Int {
        val a = arr(key) ?: return default
        return if (i >= a.length() || a.isNull(i)) default else a.optInt(i, default)
    }

    private fun JSONObject.t(key: String, i: Int): LocalDateTime? {
        val a = arr(key) ?: return null
        return if (i >= a.length() || a.isNull(i)) null else runCatching { LocalDateTime.parse(a.getString(i)) }.getOrNull()
    }
}
