package uz.echo.weather.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import uz.echo.weather.MainActivity
import uz.echo.weather.R
import android.content.res.Resources
import uz.echo.weather.data.SettingsStore
import uz.echo.weather.data.WeatherCode
import uz.echo.weather.data.displayName
import uz.echo.weather.data.withLanguage
import uz.echo.weather.data.WeatherData
import uz.echo.weather.data.WeatherRepository
import uz.echo.weather.ui.Format
import uz.echo.weather.work.WeatherSyncWorker
import java.time.LocalDateTime

/**
 * Glass home-screen widget. White frosted glass in light mode, smoked glass in dark mode
 * (drawable / drawable-night), so it follows the system theme automatically.
 * It only renders the cached forecast — updates are pushed by [WeatherSyncWorker], so the
 * widget itself never wakes the device.
 */
class WeatherWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(setOf(SMALL, MEDIUM, LARGE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = WeatherRepository(context).loadCached()
        // The widget runs outside the activity, so apply the in-app language here too.
        val res = context.withLanguage(SettingsStore(context).current().language).resources
        provideContent { WidgetBody(data, res) }
    }

    companion object {
        private val SMALL = DpSize(110.dp, 110.dp)
        private val MEDIUM = DpSize(250.dp, 110.dp)
        private val LARGE = DpSize(250.dp, 250.dp)

        suspend fun refreshAll(context: Context) = WeatherWidget().updateAll(context)
    }
}

class WeatherWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeatherWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WeatherSyncWorker.runOnce(context)
    }
}

private val textPrimary = ColorProvider(R.color.widget_text)
private val textSecondary = ColorProvider(R.color.widget_text_secondary)

private fun style(size: TextUnit, weight: FontWeight = FontWeight.Normal, secondary: Boolean = false) =
    TextStyle(color = if (secondary) textSecondary else textPrimary, fontSize = size, fontWeight = weight)

@Composable
private fun WidgetBody(data: WeatherData?, res: Resources) {
    val size = LocalSize.current
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_glass))
            .cornerRadius(26.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(14.dp),
    ) {
        if (data == null) {
            Text(text = res.getString(R.string.widget_open_app), style = style(13.sp, secondary = true))
            return@Box
        }
        val wide = size.width >= 240.dp
        val tall = size.height >= 220.dp
        Column(modifier = GlanceModifier.fillMaxSize()) {
            if (wide) {
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Vertical.Top) {
                    Now(data, res, modifier = GlanceModifier.defaultWeight())
                    Hours(data, res)
                }
            } else {
                Now(data, res, modifier = GlanceModifier.fillMaxWidth())
            }
            if (tall) {
                Spacer(GlanceModifier.height(10.dp))
                Days(data, res)
            }
        }
    }
}

@Composable
private fun Now(data: WeatherData, res: Resources, modifier: GlanceModifier) {
    val c = data.current
    val today = data.today
    Column(modifier = modifier) {
        Text(
            text = (if (data.place.isDeviceLocation) "➤ " else "") + data.place.displayName(res),
            style = style(13.sp, FontWeight.Bold), maxLines = 1,
        )
        Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
            Text(text = Format.temp(c.temperature), style = style(38.sp, FontWeight.Normal))
            Spacer(GlanceModifier.width(4.dp))
            Image(
                provider = ImageProvider(WeatherCode.iconRes(c.weatherCode, c.isDay)),
                contentDescription = res.getString(WeatherCode.description(c.weatherCode)),
                modifier = GlanceModifier.size(30.dp),
            )
        }
        Text(text = res.getString(WeatherCode.description(c.weatherCode)), style = style(12.sp, FontWeight.Medium), maxLines = 1)
        if (today != null) {
            Text(
                text = res.getString(R.string.hi_lo, Format.temp(today.tempMax), Format.temp(today.tempMin)),
                style = style(11.sp, secondary = true), maxLines = 1,
            )
        }
    }
}

@Composable
private fun Hours(data: WeatherData, res: Resources) {
    val from = data.localNow()
    Row {
        data.upcomingHours(5, from).forEachIndexed { i, h ->
            Column(
                modifier = GlanceModifier.width(38.dp),
                horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
            ) {
                Text(text = if (i == 0) res.getString(R.string.now) else Format.hour(h.time), maxLines = 1, style = style(11.sp, secondary = true))
                Spacer(GlanceModifier.height(4.dp))
                Image(
                    provider = ImageProvider(WeatherCode.iconRes(h.weatherCode, h.isDay)),
                    contentDescription = null,
                    modifier = GlanceModifier.size(22.dp),
                )
                Text(
                    text = if (h.precipitationProbability >= 20) "${h.precipitationProbability}%" else " ",
                    style = TextStyle(color = ColorProvider(R.color.widget_rain), fontSize = 9.sp, fontWeight = FontWeight.Bold),
                )
                Text(text = Format.temp(h.temperature), style = style(13.sp, FontWeight.Medium))
            }
        }
    }
}

@Composable
private fun Days(data: WeatherData, res: Resources) {
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        data.daily.take(5).forEachIndexed { i, d ->
            Row(
                modifier = GlanceModifier.fillMaxWidth().padding(vertical = 3.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Text(
                    text = if (i == 0) res.getString(R.string.today) else Format.weekdayShort(d.date, res),
                    maxLines = 1,
                    style = style(13.sp, FontWeight.Medium), modifier = GlanceModifier.width(70.dp),
                )
                Image(
                    provider = ImageProvider(WeatherCode.iconRes(d.weatherCode, true)),
                    contentDescription = null, modifier = GlanceModifier.size(22.dp),
                )
                Text(
                    text = if (d.precipitationProbability >= 20) " ${d.precipitationProbability}%" else "",
                    style = TextStyle(color = ColorProvider(R.color.widget_rain), fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    modifier = GlanceModifier.defaultWeight(),
                )
                Text(text = Format.temp(d.tempMin), style = style(13.sp, secondary = true))
                Spacer(GlanceModifier.width(10.dp))
                Text(text = Format.temp(d.tempMax), style = style(13.sp, FontWeight.Bold))
            }
        }
    }
}
