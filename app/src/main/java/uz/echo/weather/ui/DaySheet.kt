package uz.echo.weather.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import uz.echo.weather.R
import uz.echo.weather.data.DayForecast
import uz.echo.weather.data.HourForecast
import uz.echo.weather.data.WeatherCode
import uz.echo.weather.data.WeatherData
import uz.echo.weather.ui.components.GlassCard
import uz.echo.weather.ui.components.StatRow
import uz.echo.weather.ui.components.WeatherIcon
import uz.echo.weather.ui.theme.LocalGlass
import uz.echo.weather.ui.theme.skyColors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaySheet(data: WeatherData, day: DayForecast, onDismiss: () -> Unit) {
    val g = LocalGlass.current
    val sky = skyColors(WeatherCode.sky(day.weatherCode), isDay = true, dark = g.isDark)
    val hours = data.hoursOf(day.date)
    val res = LocalContext.current.resources
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = sky.top,
        dragHandle = { Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(40.dp, 5.dp).background(g.tertiary, MaterialTheme.shapes.extraLarge)) },
    ) {
        Column(
            Modifier
                .background(Brush.verticalGradient(listOf(sky.top, sky.middle, sky.bottom)))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
        ) {
            Text(
                Format.dayTitle(day.date, data.current.time.toLocalDate(), res),
                color = g.text, style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                WeatherIcon(day.weatherCode, true, Modifier.size(64.dp), animated = true)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(stringResource(WeatherCode.description(day.weatherCode)), color = g.text, style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.hi_lo, Format.temp(day.tempMax), Format.temp(day.tempMin)),
                        color = g.secondary, style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            ChancesCard(
                stringResource(R.string.chance), day.rainChance, day.snowChance, day.sunChance,
                stringResource(R.string.sunshine_day, Format.duration(day.sunshineSeconds, res), Format.duration(day.daylightSeconds, res)),
            )
            if (hours.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                GlassCard(title = stringResource(R.string.temp_and_precip)) { TemperatureChart(hours) }
                Spacer(Modifier.height(12.dp))
                GlassCard(title = stringResource(R.string.hourly)) { HourTable(hours) }
            }
            Spacer(Modifier.height(12.dp))
            GlassCard(title = stringResource(R.string.details)) {
                StatRow(
                    stringResource(R.string.precipitation),
                    Format.mm(day.precipitationSum, res) +
                        if (day.precipitationHours > 0) " · " + stringResource(R.string.hours_count, day.precipitationHours.roundToInt()) else "",
                )
                if (day.snowfallSumCm >= 0.1) StatRow(stringResource(R.string.snow), Format.cm(day.snowfallSumCm, res))
                StatRow(stringResource(R.string.wind), stringResource(R.string.up_to, Format.wind(day.windSpeedMax, res)) + ", " + Format.windDir(day.windDirection, res))
                StatRow(stringResource(R.string.gusts), stringResource(R.string.up_to, Format.wind(day.windGustsMax, res)))
                StatRow(stringResource(R.string.uv_index), "${day.uvIndexMax.roundToInt()} — ${Format.uvLabel(day.uvIndexMax, res)}")
                StatRow(stringResource(R.string.sunrise), Format.hour(day.sunrise))
                StatRow(stringResource(R.string.sunset), Format.hour(day.sunset))
                StatRow(stringResource(R.string.daylight), Format.duration(day.daylightSeconds, res))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun TemperatureChart(hours: List<HourForecast>) {
    val g = LocalGlass.current
    val measurer = rememberTextMeasurer()
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) { reveal.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    val min = hours.minOf { it.temperature }
    val max = hours.maxOf { it.temperature }
    val labelStyle = TextStyle(color = g.secondary, fontSize = 11.sp)
    Canvas(Modifier.fillMaxWidth().height(170.dp)) {
        val top = 18.dp.toPx()
        val chartBottom = size.height - 46.dp.toPx()
        val barsTop = size.height - 36.dp.toPx()
        val barsBottom = size.height - 18.dp.toPx()
        val span = (max - min).coerceAtLeast(1.0)
        val step = size.width / (hours.size - 1).coerceAtLeast(1)
        fun y(t: Double) = (chartBottom - (t - min) / span * (chartBottom - top)).toFloat()
        val pts = hours.mapIndexed { i, h -> Offset(i * step, y(h.temperature)) }

        val line = Path().apply {
            moveTo(pts.first().x, pts.first().y)
            for (i in 1 until pts.size) {
                val p0 = pts[i - 1]; val p1 = pts[i]
                val cx = (p0.x + p1.x) / 2
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }
        val fill = Path().apply {
            addPath(line); lineTo(pts.last().x, chartBottom); lineTo(pts.first().x, chartBottom); close()
        }
        val visibleW = size.width * reveal.value
        drawContext.canvas.save()
        drawContext.canvas.clipRect(0f, 0f, visibleW, size.height)
        drawPath(fill, Brush.verticalGradient(listOf(temperatureFill(max).copy(alpha = 0.45f), Color.Transparent), startY = top, endY = chartBottom))
        drawPath(
            line,
            Brush.verticalGradient(listOf(uz.echo.weather.ui.components.temperatureColor(max), uz.echo.weather.ui.components.temperatureColor(min)), startY = top, endY = chartBottom),
            style = Stroke(3.dp.toPx(), cap = StrokeCap.Round),
        )
        // precipitation probability bars
        hours.forEachIndexed { i, h ->
            val hgt = (barsBottom - barsTop) * h.precipitationProbability / 100f
            if (hgt > 0) {
                drawRoundRect(
                    (if (h.snowChance > h.rainChance) g.snow else g.rain).copy(alpha = 0.85f),
                    topLeft = Offset(i * step - step * 0.3f, barsBottom - hgt), size = Size(step * 0.6f, hgt),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                )
            }
        }
        drawContext.canvas.restore()

        // min / max markers
        val iMax = hours.indexOfFirst { it.temperature == max }
        val iMin = hours.indexOfFirst { it.temperature == min }
        listOf(iMax to true, iMin to false).forEach { (i, isMax) ->
            val p = pts[i]
            drawCircle(g.text, 3.5.dp.toPx(), p)
            val layout = measurer.measure(Format.temp(hours[i].temperature), labelStyle.copy(color = g.text, fontWeight = FontWeight.SemiBold))
            val tx = (p.x - layout.size.width / 2).coerceIn(0f, size.width - layout.size.width)
            val ty = if (isMax) p.y - layout.size.height - 4.dp.toPx() else p.y + 4.dp.toPx()
            drawText(layout, topLeft = Offset(tx, ty.coerceIn(0f, chartBottom)))
        }
        // hour labels
        hours.forEachIndexed { i, h ->
            if (h.time.hour % 6 == 0) {
                val layout = measurer.measure(Format.hour(h.time), labelStyle)
                val x = (i * step - layout.size.width / 2).coerceIn(0f, size.width - layout.size.width)
                drawText(layout, topLeft = Offset(x, size.height - layout.size.height))
            }
        }
    }
}

private fun temperatureFill(t: Double) = uz.echo.weather.ui.components.temperatureColor(t)

@Composable
private fun HourTable(hours: List<HourForecast>) {
    val g = LocalGlass.current
    val res = LocalContext.current.resources
    val header = TextStyle(color = g.secondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    val cell = TextStyle(color = g.text, fontSize = 14.sp, textAlign = TextAlign.Center)
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(R.string.col_time), style = header, maxLines = 1, modifier = Modifier.width(46.dp))
        Spacer(Modifier.width(26.dp))
        Text(stringResource(R.string.col_temp), style = header, maxLines = 1, modifier = Modifier.weight(1f))
        Text(stringResource(R.string.rain), style = header.copy(color = g.rain), maxLines = 1, modifier = Modifier.weight(1f))
        Text(stringResource(R.string.snow), style = header.copy(color = g.snow), maxLines = 1, modifier = Modifier.weight(1f))
        Text(stringResource(R.string.sun), style = header.copy(color = g.sun), maxLines = 1, modifier = Modifier.weight(1f))
        Text(stringResource(R.string.wind), style = header, maxLines = 1, modifier = Modifier.weight(1f))
    }
    hours.forEach { h ->
        Box(Modifier.fillMaxWidth().height(1.dp).background(g.divider))
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(Format.hour(h.time), style = cell.copy(fontWeight = FontWeight.Medium), modifier = Modifier.width(46.dp))
            WeatherIcon(h.weatherCode, h.isDay, Modifier.size(26.dp))
            Text(Format.temp(h.temperature), style = cell.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
            Text("${h.rainChance}%", style = cell.copy(color = if (h.rainChance >= 30) g.rain else g.secondary), modifier = Modifier.weight(1f))
            Text("${h.snowChance}%", style = cell.copy(color = if (h.snowChance >= 30) g.snow else g.secondary), modifier = Modifier.weight(1f))
            Text(h.sunChance?.let { "$it%" } ?: "—", style = cell.copy(color = g.secondary), modifier = Modifier.weight(1f))
            Text("${h.windSpeed.roundToInt()} ${Format.windDir(h.windDirection, res)}", style = cell.copy(fontSize = 12.sp), modifier = Modifier.weight(1f))
        }
    }
}
