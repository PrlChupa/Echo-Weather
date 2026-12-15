package uz.echo.weather.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import android.content.res.Resources
import uz.echo.weather.R
import uz.echo.weather.data.DayForecast
import uz.echo.weather.data.HourForecast
import uz.echo.weather.data.WeatherData
import uz.echo.weather.ui.components.ChanceRing
import uz.echo.weather.ui.components.GlassCard
import uz.echo.weather.ui.components.RangeBar
import uz.echo.weather.ui.components.WeatherIcon
import uz.echo.weather.ui.components.pressable
import uz.echo.weather.ui.theme.LocalGlass
import java.time.Duration
import java.time.LocalDateTime
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

// ------------------------------------------------------------------ hourly

private sealed interface HourItem {
    data class Hour(val h: HourForecast, val isNow: Boolean) : HourItem
    data class SunEvent(val time: LocalDateTime, val sunrise: Boolean) : HourItem
}

private fun hourItems(data: WeatherData): List<HourItem> {
    val from = data.localNow()
    val hours = data.upcomingHours(25, from)
    if (hours.isEmpty()) return emptyList()
    val events = data.daily.flatMap { listOf(HourItem.SunEvent(it.sunrise, true), HourItem.SunEvent(it.sunset, false)) }
        .filter { !it.time.isBefore(hours.first().time) && it.time.isBefore(hours.last().time) }
    val out = mutableListOf<HourItem>()
    hours.forEachIndexed { i, h ->
        out += HourItem.Hour(h, i == 0)
        events.filter { it.time.withMinute(0) == h.time }.forEach { out += it }
    }
    return out
}

fun summary(data: WeatherData, res: Resources): String {
    val next = data.upcomingHours(12, data.localNow())
    val wet = next.firstOrNull { it.precipitationProbability >= 50 }
    val first = when {
        wet != null -> res.getString(
            if (wet.snowChance > wet.rainChance) R.string.summary_snow_at else R.string.summary_rain_at,
            Format.hour(wet.time), wet.precipitationProbability,
        )
        next.any { it.precipitationProbability >= 25 } -> res.getString(R.string.summary_light)
        else -> res.getString(R.string.summary_dry)
    }
    val gusts = data.current.windGusts
    val wind = if (gusts >= 10) res.getString(R.string.summary_gusts, Format.wind(gusts, res)) else ""
    return first + wind
}

@Composable
fun HourlyCard(data: WeatherData, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    GlassCard(modifier, padding = 0.dp) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp)) {
            Text(summary(data, LocalContext.current.resources), color = g.text, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(g.divider))
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(hourItems(data)) { item ->
                when (item) {
                    is HourItem.Hour -> HourCell(item.h, item.isNow)
                    is HourItem.SunEvent -> SunCell(item)
                }
            }
        }
    }
}

@Composable
private fun HourCell(h: HourForecast, isNow: Boolean) {
    val g = LocalGlass.current
    Column(Modifier.width(54.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (isNow) stringResource(R.string.now) else Format.hour(h.time), color = g.text, fontSize = 13.sp,
            fontWeight = if (isNow) FontWeight.Bold else FontWeight.Medium,
        )
        Spacer(Modifier.height(6.dp))
        WeatherIcon(h.weatherCode, h.isDay, Modifier.size(30.dp))
        Text(
            if (h.precipitationProbability >= 10) "${h.precipitationProbability}%" else " ",
            color = if (h.snowChance > h.rainChance) g.snow else g.rain, fontSize = 11.sp, fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(2.dp))
        Text(Format.temp(h.temperature), color = g.text, fontSize = 17.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SunCell(e: HourItem.SunEvent) {
    val g = LocalGlass.current
    Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(Format.hour(e.time), color = g.text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        SunHorizonGlyph(e.sunrise, Modifier.size(30.dp))
        Text(" ", fontSize = 11.sp)
        Spacer(Modifier.height(2.dp))
        Text(stringResource(if (e.sunrise) R.string.sunrise_short else R.string.sunset_short), color = g.text, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun SunHorizonGlyph(rising: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val c = Offset(w / 2, w * 0.62f)
        drawArc(Color(0xFFFFB800), 180f, 180f, true, Offset(c.x - w * 0.22f, c.y - w * 0.22f), Size(w * 0.44f, w * 0.44f))
        for (i in 0..4) {
            rotate(-90f + (i - 2) * 38f, pivot = c) {
                drawLine(Color(0xFFFFB31A), Offset(c.x + w * 0.30f, c.y), Offset(c.x + w * 0.40f, c.y), 2.2f * density, StrokeCap.Round)
            }
        }
        drawLine(Color(0xFFFFB31A), Offset(w * 0.08f, c.y), Offset(w * 0.92f, c.y), 2f * density, StrokeCap.Round)
        val dir = if (rising) -1f else 1f
        val ay = w * 0.86f
        drawLine(Color(0xFFFFB31A), Offset(c.x, ay - dir * w * 0.06f), Offset(c.x, ay + dir * w * 0.06f), 2f * density, StrokeCap.Round)
    }
}

// ------------------------------------------------------------------ daily

@Composable
fun DailyCard(data: WeatherData, onDayClick: (DayForecast) -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val weekMin = data.daily.minOfOrNull { it.tempMin } ?: 0.0
    val weekMax = data.daily.maxOfOrNull { it.tempMax } ?: 1.0
    val today = data.current.time.toLocalDate()
    val res = LocalContext.current.resources
    GlassCard(modifier, title = stringResource(R.string.forecast_days, data.daily.size)) {
        data.daily.forEachIndexed { i, d ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(g.divider))
            Row(
                Modifier.fillMaxWidth().pressable { onDayClick(d) }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (d.date == today) stringResource(R.string.today) else Format.weekdayShort(d.date, res),
                    maxLines = 1,
                    color = g.text, fontSize = 17.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(78.dp),
                )
                Column(Modifier.width(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    WeatherIcon(d.weatherCode, true, Modifier.size(28.dp))
                    if (d.precipitationProbability >= 20) {
                        Text(
                            "${d.precipitationProbability}%", fontSize = 11.sp, fontWeight = FontWeight.Bold,
                            color = if (d.snowChance > d.rainChance) g.snow else g.rain,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(Format.temp(d.tempMin), color = g.secondary, fontSize = 17.sp, modifier = Modifier.width(40.dp), textAlign = TextAlign.End)
                RangeBar(
                    weekMin, weekMax, d.tempMin, d.tempMax,
                    current = if (d.date == today) data.current.temperature else null,
                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                )
                Text(Format.temp(d.tempMax), color = g.text, fontSize = 17.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(36.dp), textAlign = TextAlign.End)
            }
        }
    }
}

// ------------------------------------------------------------------ chances

@Composable
fun ChancesCard(title: String, rain: Int, snow: Int, sun: Int, caption: String?, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    GlassCard(modifier, title = title) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            ChanceRing(stringResource(R.string.rain), rain, g.rain)
            ChanceRing(stringResource(R.string.snow), snow, g.snow)
            ChanceRing(stringResource(R.string.sun), sun, g.sun)
        }
        if (caption != null) {
            Spacer(Modifier.height(10.dp))
            Text(caption, color = g.secondary, style = MaterialTheme.typography.labelMedium)
        }
    }
}

// ------------------------------------------------------------------ detail tiles

@Composable
fun Tile(title: String, modifier: Modifier = Modifier, caption: String? = null, body: @Composable ColumnScope.() -> Unit) {
    val g = LocalGlass.current
    GlassCard(modifier.height(176.dp), title = title, padding = 14.dp) {
        Column(Modifier.weight(1f).fillMaxWidth()) { body() }
        if (caption != null) Text(caption, color = g.text, style = MaterialTheme.typography.labelMedium, maxLines = 2)
    }
}

@Composable
fun BigValue(text: String) {
    Text(text, color = LocalGlass.current.text, fontSize = 32.sp, fontWeight = FontWeight.Normal)
}

@Composable
fun FeelsLikeTile(data: WeatherData, modifier: Modifier) {
    val c = data.current
    val caption = when {
        c.feelsLike < c.temperature - 1.5 -> stringResource(R.string.feels_colder)
        c.feelsLike > c.temperature + 1.5 -> stringResource(R.string.feels_warmer)
        else -> stringResource(R.string.feels_same)
    }
    Tile(stringResource(R.string.feels_like), modifier, caption) { BigValue(Format.temp(c.feelsLike)) }
}

@Composable
fun UvTile(data: WeatherData, modifier: Modifier) {
    val g = LocalGlass.current
    val uv = data.current.uvIndex
    val res = LocalContext.current.resources
    Tile(stringResource(R.string.uv_index), modifier, stringResource(R.string.uv_max_today, data.today?.uvIndexMax?.roundToInt() ?: 0)) {
        BigValue("${uv.roundToInt()}")
        Text(Format.uvLabel(uv, res), color = g.text, fontSize = 17.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(8.dp))
        GradientScale(
            listOf(Color(0xFF4CD964), Color(0xFFFFD60A), Color(0xFFFF9500), Color(0xFFFF3B30), Color(0xFFAF52DE)),
            (uv / 11.0).toFloat(),
        )
    }
}

@Composable
private fun GradientScale(colors: List<Color>, position: Float) {
    val g = LocalGlass.current
    Canvas(Modifier.fillMaxWidth().height(6.dp)) {
        val r = size.height / 2
        drawRoundRect(Brush.horizontalGradient(colors), cornerRadius = androidx.compose.ui.geometry.CornerRadius(r))
        val x = (position.coerceIn(0f, 1f) * size.width).coerceIn(r, size.width - r)
        drawCircle(if (g.isDark) Color(0xFF0B1224) else Color.White, r * 1.8f, Offset(x, r))
        drawCircle(Color.White, r * 1.2f, Offset(x, r))
    }
}

@Composable
fun WindTile(data: WeatherData, modifier: Modifier) {
    val g = LocalGlass.current
    val c = data.current
    val res = LocalContext.current.resources
    Tile(stringResource(R.string.wind), modifier, stringResource(R.string.gusts_up_to, Format.wind(c.windGusts, res))) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(96.dp)) {
                val r = size.minDimension / 2
                val center = Offset(r, r)
                for (i in 0 until 72) {
                    rotate(i * 5f, center) {
                        val long = i % 18 == 0
                        drawLine(
                            g.tertiary, Offset(r, if (long) 2f else 4f), Offset(r, if (long) 12f else 9f),
                            strokeWidth = if (long) 2f * density else 1f * density,
                        )
                    }
                }
                // Meteorological direction is where the wind comes FROM: the arrow points downwind.
                rotate(c.windDirection + 180f, center) {
                    val arrow = Path().apply {
                        moveTo(r, 6f); lineTo(r - 7f * density, 18f * density); lineTo(r + 7f * density, 18f * density); close()
                    }
                    val gap = r * 0.46f // keep the centre clear for the speed label
                    drawLine(g.text, Offset(r, size.height - 10f), Offset(r, r + gap), 2.5f * density, StrokeCap.Round)
                    drawLine(g.text, Offset(r, r - gap), Offset(r, 14f * density), 2.5f * density, StrokeCap.Round)
                    drawPath(arrow, g.text)
                    drawCircle(g.text, 4f * density, Offset(r, size.height - 10f), style = Stroke(2f * density))
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${c.windSpeed.roundToInt()}", color = g.text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                Text("${stringResource(R.string.unit_ms)} · ${Format.windDir(c.windDirection, res)}", color = g.secondary, fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun HumidityTile(data: WeatherData, modifier: Modifier) {
    Tile(stringResource(R.string.humidity), modifier, stringResource(R.string.dew_point, Format.temp(data.current.dewPoint))) {
        BigValue("${data.current.humidity}%")
    }
}

@Composable
fun VisibilityTile(data: WeatherData, modifier: Modifier) {
    val v = data.current.visibilityMeters
    val caption = when {
        v >= 20_000 -> stringResource(R.string.vis_excellent)
        v >= 10_000 -> stringResource(R.string.vis_good)
        v >= 4_000 -> stringResource(R.string.vis_haze)
        v >= 1_000 -> stringResource(R.string.vis_dust)
        else -> stringResource(R.string.vis_fog)
    }
    Tile(stringResource(R.string.visibility), modifier, caption) { BigValue(Format.visibility(v, LocalContext.current.resources)) }
}

@Composable
fun PressureTile(data: WeatherData, modifier: Modifier) {
    val g = LocalGlass.current
    val mm = Format.mmHg(data.current.pressureHpa)
    Tile(stringResource(R.string.pressure), modifier, stringResource(R.string.unit_hpa, data.current.pressureHpa.roundToInt())) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(92.dp)) {
                val stroke = 6.dp.toPx()
                val arcSize = Size(size.width - stroke, size.height - stroke)
                val tl = Offset(stroke / 2, stroke / 2)
                drawArc(g.track, 135f, 270f, false, tl, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                val f = ((mm - 730) / 50f).coerceIn(0f, 1f)
                drawArc(g.text, 135f + 270f * f - 1.5f, 3f, false, tl, arcSize, style = Stroke(stroke * 1.8f, cap = StrokeCap.Round))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$mm", color = g.text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.unit_mmhg), color = g.secondary, fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun SunTile(data: WeatherData, modifier: Modifier) {
    val g = LocalGlass.current
    val now = data.localNow()
    val today = data.daily.firstOrNull { it.date == now.toLocalDate() } ?: data.daily.firstOrNull() ?: return
    val tomorrow = data.daily.firstOrNull { it.date == now.toLocalDate().plusDays(1) }
    val rise = stringResource(R.string.sunrise)
    val set = stringResource(R.string.sunset)
    val (title, time, other) = when {
        now.isBefore(today.sunrise) -> Triple(rise, today.sunrise, stringResource(R.string.label_value, set, Format.hour(today.sunset)))
        now.isBefore(today.sunset) -> Triple(set, today.sunset, stringResource(R.string.label_value, rise, Format.hour(today.sunrise)))
        else -> Triple(rise, tomorrow?.sunrise ?: today.sunrise, stringResource(R.string.label_value, set, Format.hour(today.sunset)))
    }
    val dayLen = Duration.between(today.sunrise, today.sunset).seconds.toFloat().coerceAtLeast(1f)
    val progress = (Duration.between(today.sunrise, now).seconds / dayLen)
    Tile(title, modifier, other) {
        BigValue(Format.hour(time))
        Canvas(Modifier.fillMaxWidth().weight(1f).padding(top = 4.dp)) {
            val horizon = size.height * 0.62f
            val amp = size.height * 0.5f
            val curve = Path()
            val steps = 48
            for (i in 0..steps) {
                val x = i / steps.toFloat()
                // one sine period: below the horizon at night, above in daylight
                val y = horizon - amp * sin((x * 2 - 0.5f) * PI).toFloat()
                if (i == 0) curve.moveTo(x * size.width, y) else curve.lineTo(x * size.width, y)
            }
            drawPath(curve, g.tertiary, style = Stroke(2f * density))
            drawLine(g.divider, Offset(0f, horizon), Offset(size.width, horizon), 1.5f * density)
            // map day progress (0..1) onto the rising half of the curve (x in 0.25..0.75)
            val px = when {
                progress < 0f -> 0.25f + progress.coerceAtLeast(-1f) * 0.25f
                progress > 1f -> 0.75f + ((progress - 1f) * 0.25f).coerceAtMost(0.25f)
                else -> 0.25f + progress * 0.5f
            }
            val py = horizon - amp * sin((px * 2 - 0.5f) * PI).toFloat()
            val up = progress in 0f..1f
            drawCircle(if (up) Color(0xFFFFC93C).copy(alpha = 0.35f) else Color.Transparent, 9f * density, Offset(px * size.width, py))
            drawCircle(if (up) Color(0xFFFFC93C) else g.tertiary, 5f * density, Offset(px * size.width, py))
        }
    }
}

@Composable
fun PrecipitationTile(data: WeatherData, modifier: Modifier) {
    val today = data.today
    val tomorrow = data.daily.getOrNull(1)
    val res = LocalContext.current.resources
    val caption = when {
        tomorrow == null -> null
        tomorrow.precipitationSum >= 0.1 -> stringResource(R.string.tomorrow_precip, Format.mm(tomorrow.precipitationSum, res))
        else -> stringResource(R.string.tomorrow_dry)
    }
    Tile(stringResource(R.string.precipitation), modifier, caption) {
        BigValue(Format.mm(today?.precipitationSum ?: 0.0, res))
        Text(stringResource(R.string.for_today), color = LocalGlass.current.secondary, fontSize = 15.sp)
        if ((today?.snowfallSumCm ?: 0.0) >= 0.1) {
            Text(stringResource(R.string.label_value, stringResource(R.string.snow), Format.cm(today!!.snowfallSumCm, res)), color = LocalGlass.current.text, fontSize = 15.sp)
        }
    }
}

@Composable
fun AirTile(data: WeatherData, modifier: Modifier) {
    val g = LocalGlass.current
    val air = data.air ?: return
    val res = LocalContext.current.resources
    GlassCard(modifier, title = stringResource(R.string.air_quality)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${air.usAqi}", color = g.text, fontSize = 32.sp)
            Spacer(Modifier.width(10.dp))
            Text(Format.aqiLabel(air.usAqi, res), color = g.text, fontSize = 17.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 6.dp))
        }
        Spacer(Modifier.height(10.dp))
        GradientScale(
            listOf(Color(0xFF4CD964), Color(0xFFFFD60A), Color(0xFFFF9500), Color(0xFFFF3B30), Color(0xFFAF52DE), Color(0xFF8E3A59)),
            (air.usAqi / 300f),
        )
        Spacer(Modifier.height(10.dp))
        val parts = listOfNotNull(
            air.pm25?.let { res.getString(R.string.unit_ugm3, "PM2.5", it.roundToInt()) },
            air.pm10?.let { res.getString(R.string.unit_ugm3, "PM10", it.roundToInt()) },
        )
        if (parts.isNotEmpty()) Text(parts.joinToString("  ·  "), color = g.secondary, style = MaterialTheme.typography.labelMedium)
    }
}
