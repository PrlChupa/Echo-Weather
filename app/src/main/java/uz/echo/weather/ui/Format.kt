package uz.echo.weather.ui

import android.content.res.Resources
import uz.echo.weather.R
import uz.echo.weather.data.locale
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import kotlin.math.roundToInt

/** Number and date formatting. Functions that take [Resources] use the app language. */
object Format {
    private val hourFmt = DateTimeFormatter.ofPattern("HH:mm")

    fun temp(value: Double): String {
        val r = value.roundToInt()
        return "${if (r == 0) 0 else r}°"
    }

    fun hour(t: LocalDateTime): String = t.format(hourFmt)

    fun weekdayShort(d: LocalDate, res: Resources): String =
        d.dayOfWeek.getDisplayName(TextStyle.SHORT, res.locale).cap(res)

    fun weekdayFull(d: LocalDate, res: Resources): String =
        d.dayOfWeek.getDisplayName(TextStyle.FULL, res.locale).cap(res)

    fun dayTitle(d: LocalDate, today: LocalDate, res: Resources): String {
        val name = when (d) {
            today -> res.getString(R.string.today)
            today.plusDays(1) -> res.getString(R.string.tomorrow)
            else -> weekdayFull(d, res)
        }
        return name + ", " + d.format(DateTimeFormatter.ofPattern("d MMMM", res.locale))
    }

    fun windDir(deg: Int, res: Resources): String {
        val dirs = res.getStringArray(R.array.wind_dirs)
        return dirs[(((deg % 360) + 360) % 360 + 22) / 45 % 8]
    }

    fun wind(ms: Double, res: Resources): String = "${ms.roundToInt()} ${res.getString(R.string.unit_ms)}"

    fun mmHg(hpa: Double): Int = (hpa * 0.750062).roundToInt()

    fun visibility(m: Double, res: Resources): String = when {
        m >= 10_000 -> res.getString(R.string.unit_km, "${(m / 1000).roundToInt()}")
        m >= 1000 -> res.getString(R.string.unit_km, decimal(m / 1000, res))
        else -> res.getString(R.string.unit_m, m.roundToInt())
    }

    fun mm(v: Double, res: Resources): String =
        res.getString(R.string.unit_mm, if (v < 0.1) "0" else decimal(v, res))

    fun cm(v: Double, res: Resources): String = res.getString(R.string.unit_cm, decimal(v, res))

    fun duration(seconds: Double, res: Resources): String {
        val m = (seconds / 60).roundToInt()
        return res.getString(R.string.duration, m / 60, m % 60)
    }

    fun uvLabel(uv: Double, res: Resources): String = res.getString(
        when {
            uv < 3 -> R.string.uv_low
            uv < 6 -> R.string.uv_moderate
            uv < 8 -> R.string.uv_high
            uv < 11 -> R.string.uv_very_high
            else -> R.string.uv_extreme
        },
    )

    fun aqiLabel(aqi: Int, res: Resources): String = res.getString(
        when {
            aqi <= 50 -> R.string.aqi_good
            aqi <= 100 -> R.string.aqi_moderate
            aqi <= 150 -> R.string.aqi_sensitive
            aqi <= 200 -> R.string.aqi_unhealthy
            aqi <= 300 -> R.string.aqi_very_unhealthy
            else -> R.string.aqi_hazardous
        },
    )

    fun updatedAgo(fetchedAt: Long, res: Resources, now: Long = System.currentTimeMillis()): String {
        val min = ((now - fetchedAt) / 60_000).toInt()
        return when {
            min < 1 -> res.getString(R.string.just_now)
            min < 60 -> res.getString(R.string.min_ago, min)
            min < 24 * 60 -> res.getString(R.string.h_ago, min / 60)
            else -> res.getString(R.string.d_ago, min / (24 * 60))
        }
    }

    private fun decimal(v: Double, res: Resources) = String.format(res.locale, "%.1f", v)

    private fun String.cap(res: Resources) = replaceFirstChar { it.titlecase(res.locale) }
}
