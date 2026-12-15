package uz.echo.weather.data

import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.roundToInt

/**
 * A place the forecast is for. [isDeviceLocation] is true when it came from GPS/network location.
 * [cityId] links to a known city so its name can be shown in the current language;
 * [nearCity] means "near that city" (no geocoder name was available).
 */
data class Place(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val isDeviceLocation: Boolean,
    val cityId: String? = null,
    val nearCity: Boolean = false,
)

data class CurrentWeather(
    val time: LocalDateTime,
    val temperature: Double,
    val feelsLike: Double,
    val humidity: Int,
    val dewPoint: Double,
    val isDay: Boolean,
    val precipitation: Double,
    val weatherCode: Int,
    val cloudCover: Int,
    val pressureHpa: Double,
    val windSpeed: Double,
    val windGusts: Double,
    val windDirection: Int,
    val visibilityMeters: Double,
    val uvIndex: Double,
)

data class HourForecast(
    val time: LocalDateTime,
    val temperature: Double,
    val feelsLike: Double,
    val humidity: Int,
    val precipitationProbability: Int,
    val precipitation: Double,
    val rain: Double,
    val snowfallCm: Double,
    val weatherCode: Int,
    val cloudCover: Int,
    val windSpeed: Double,
    val windDirection: Int,
    val uvIndex: Double,
    val isDay: Boolean,
) {
    private val snowShare: Double get() = snowShare(rain, snowfallCm, temperature)

    /** Chance of rain, %: the precipitation probability split by the expected precipitation type. */
    val rainChance: Int get() = (precipitationProbability * (1 - snowShare)).roundToInt()

    /** Chance of snow, %. */
    val snowChance: Int get() = (precipitationProbability * snowShare).roundToInt()

    /** Chance of seeing the sun, % (clear part of the sky). Null at night. */
    val sunChance: Int? get() = if (isDay) (100 - cloudCover).coerceIn(0, 100) else null
}

data class DayForecast(
    val date: LocalDate,
    val weatherCode: Int,
    val tempMax: Double,
    val tempMin: Double,
    val sunrise: LocalDateTime,
    val sunset: LocalDateTime,
    val daylightSeconds: Double,
    val sunshineSeconds: Double,
    val uvIndexMax: Double,
    val precipitationSum: Double,
    val rainSum: Double,
    val snowfallSumCm: Double,
    val precipitationProbability: Int,
    val precipitationHours: Double,
    val windSpeedMax: Double,
    val windGustsMax: Double,
    val windDirection: Int,
) {
    private val snowShare: Double
        get() = snowShare(rainSum, snowfallSumCm, (tempMax + tempMin) / 2)

    val rainChance: Int get() = (precipitationProbability * (1 - snowShare)).roundToInt()
    val snowChance: Int get() = (precipitationProbability * snowShare).roundToInt()

    /** Share of daylight with sunshine, % — "how sunny the day will be". */
    val sunChance: Int
        get() = if (daylightSeconds <= 0) 0
        else (sunshineSeconds / daylightSeconds * 100).roundToInt().coerceIn(0, 100)
}

data class AirQuality(val usAqi: Int, val pm25: Double?, val pm10: Double?)

data class WeatherData(
    val place: Place,
    val fetchedAt: Long,
    val current: CurrentWeather,
    val hourly: List<HourForecast>,
    val daily: List<DayForecast>,
    val air: AirQuality?,
    /** UTC offset of the forecast location. */
    val utcOffsetSeconds: Int = 5 * 3600,
) {
    /** Wall-clock time at the forecast location, whatever the phone's own time zone is. */
    fun localNow(): LocalDateTime =
        maxOf(LocalDateTime.now(java.time.ZoneOffset.ofTotalSeconds(utcOffsetSeconds)), current.time)

    /** Hours from the hour containing [from] onward. */
    fun upcomingHours(count: Int, from: LocalDateTime = current.time): List<HourForecast> {
        val now = from.withMinute(0).withSecond(0).withNano(0)
        return hourly.dropWhile { it.time.isBefore(now) }.take(count)
    }

    fun hoursOf(date: LocalDate): List<HourForecast> = hourly.filter { it.time.toLocalDate() == date }

    val today: DayForecast? get() = daily.firstOrNull { it.date == current.time.toLocalDate() } ?: daily.firstOrNull()
}

/**
 * Which part of the expected precipitation falls as snow (0..1).
 * Uses forecast amounts when there are any, otherwise the temperature.
 * Snowfall in cm is converted to water equivalent (≈ 1 cm snow → 0.7 mm water).
 */
internal fun snowShare(rainMm: Double, snowCm: Double, temperature: Double): Double {
    val snowWater = snowCm * 0.7
    val total = rainMm + snowWater
    if (total > 0.01) return (snowWater / total).coerceIn(0.0, 1.0)
    return when {
        temperature <= 0.0 -> 1.0
        temperature >= 3.0 -> 0.0
        else -> 1.0 - temperature / 3.0
    }
}
