package uz.echo.weather.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import uz.echo.weather.R
import uz.echo.weather.data.DayForecast
import uz.echo.weather.data.displayName
import uz.echo.weather.data.LocationNotice
import uz.echo.weather.data.Sky
import uz.echo.weather.data.WeatherCode
import uz.echo.weather.data.WeatherData
import uz.echo.weather.ui.components.GlassCard
import uz.echo.weather.ui.components.GlassIconButton
import uz.echo.weather.ui.components.LocationArrow
import uz.echo.weather.ui.components.SkyBackground
import uz.echo.weather.ui.components.WeatherIcon
import uz.echo.weather.ui.components.appear
import uz.echo.weather.ui.components.glass
import uz.echo.weather.ui.components.pressable
import uz.echo.weather.ui.theme.LocalGlass

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherScreen(
    state: UiState,
    onRefresh: () -> Unit,
    onSelectCity: (String?) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    settingsSheet: @Composable (onDismiss: () -> Unit) -> Unit,
) {
    val g = LocalGlass.current
    val data = state.data
    val sky = data?.let { WeatherCode.sky(it.current.weatherCode) } ?: Sky.CLEAR
    val isDay = data?.current?.isDay ?: true
    var showCities by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var openDay by remember { mutableStateOf<DayForecast?>(null) }
    val listState = rememberLazyListState()
    val played = remember { mutableSetOf<Any>() }

    Box(Modifier.fillMaxSize()) {
        SkyBackground(sky, isDay, g.isDark, animate = state.settings.animations)

        if (data == null) {
            EmptyState(state, onRefresh)
        } else {
            PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp, end = 16.dp,
                        bottom = WindowInsets.navigationBars.asPaddingValuesBottom() + 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "header") { Header(data, listState, state.settings.animations) }
                    if (state.notice != LocationNotice.NONE || state.error != null) {
                        item(key = "notice") { NoticeCard(state, onRequestPermission, onOpenLocationSettings, Modifier.appear("notice", 0, played)) }
                    }
                    item(key = "hourly") { HourlyCard(data, Modifier.appear("hourly", 1, played)) }
                    item(key = "daily") { DailyCard(data, { openDay = it }, Modifier.appear("daily", 2, played)) }
                    data.today?.let { today ->
                        item(key = "chances") {
                            ChancesCard(
                                stringResource(R.string.chance_today), today.rainChance, today.snowChance, today.sunChance,
                                stringResource(
                                    R.string.sunshine_today,
                                    Format.duration(today.sunshineSeconds, LocalContext.current.resources),
                                    Format.duration(today.daylightSeconds, LocalContext.current.resources),
                                ),
                                Modifier.appear("chances", 3, played),
                            )
                        }
                    }
                    if (data.air != null) item(key = "air") { AirTile(data, Modifier.fillMaxWidth().appear("air", 4, played)) }
                    item(key = "row1") {
                        TileRow(Modifier.appear("row1", 4, played), { FeelsLikeTile(data, it) }, { UvTile(data, it) })
                    }
                    item(key = "row2") { TileRow(Modifier.appear("row2", 5, played), { WindTile(data, it) }, { SunTile(data, it) }) }
                    item(key = "row3") { TileRow(Modifier.appear("row3", 6, played), { PrecipitationTile(data, it) }, { HumidityTile(data, it) }) }
                    item(key = "row4") { TileRow(Modifier.appear("row4", 7, played), { VisibilityTile(data, it) }, { PressureTile(data, it) }) }
                    item(key = "footer") {
                        Text(
                            stringResource(R.string.updated, Format.updatedAgo(data.fetchedAt, LocalContext.current.resources)),
                            color = g.tertiary, style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        )
                    }
                }
            }
            CompactBar(data, listState)
        }

        // Floating controls
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            GlassIconButton({ showCities = true }) { Icon(Icons.AutoMirrored.Filled.List, stringResource(R.string.cities), tint = g.text) }
            GlassIconButton({ showSettings = true }) { Icon(Icons.Filled.Settings, stringResource(R.string.settings), tint = g.text) }
        }
    }

    if (showCities) {
        CityPickerSheet(state.settings.cityId, onSelect = { onSelectCity(it); showCities = false }, onDismiss = { showCities = false })
    }
    if (showSettings) settingsSheet { showSettings = false }
    openDay?.let { day -> data?.let { DaySheet(it, day) { openDay = null } } }
}

@Composable
private fun WindowInsets.asPaddingValuesBottom() = with(LocalDensity.current) { getBottom(this).toDp() }

@Composable
private fun TileRow(
    modifier: Modifier,
    left: @Composable (Modifier) -> Unit,
    right: @Composable (Modifier) -> Unit,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        left(Modifier.weight(1f))
        right(Modifier.weight(1f))
    }
}

/** Big Apple-style header that fades and lifts away as the list scrolls. */
@Composable
private fun Header(data: WeatherData, listState: LazyListState, animate: Boolean) {
    val g = LocalGlass.current
    val c = data.current
    val today = data.today
    val collapse by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 600f).coerceIn(0f, 1f)
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = 44.dp, bottom = 12.dp)
            .graphicsLayer {
                alpha = 1f - collapse
                translationY = collapse * 120f
                val s = 1f - collapse * 0.12f
                scaleX = s; scaleY = s
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        WeatherIcon(c.weatherCode, c.isDay, Modifier.size(112.dp), animated = animate)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (data.place.isDeviceLocation) {
                LocationArrow(g.text, Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(data.place.displayName(LocalContext.current.resources), color = g.text, fontSize = 32.sp, fontWeight = FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (data.place.isDeviceLocation) {
            Text(stringResource(R.string.my_location), color = g.secondary, style = MaterialTheme.typography.labelMedium)
        }
        Text(Format.temp(c.temperature), color = g.text, style = MaterialTheme.typography.displayLarge, modifier = Modifier.padding(start = 24.dp))
        Text(stringResource(WeatherCode.description(c.weatherCode)), color = g.secondary, fontSize = 20.sp, fontWeight = FontWeight.Medium)
        if (today != null) {
            Text(
                stringResource(R.string.hi_lo_header, Format.temp(today.tempMax), Format.temp(today.tempMin)),
                color = g.text, fontSize = 20.sp, fontWeight = FontWeight.Medium,
            )
        }
    }
}

/** Slim glass bar that slides in once the big header has scrolled away. */
@Composable
private fun CompactBar(data: WeatherData, listState: LazyListState) {
    val g = LocalGlass.current
    val visible by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 520 } }
    val alpha by animateFloatAsState(if (visible) 1f else 0f, label = "bar")
    AnimatedVisibility(visible, enter = fadeIn() + slideInVertically { -it / 2 }, exit = fadeOut() + slideOutVertically { -it / 2 }) {
        Box(
            Modifier
                .fillMaxWidth()
                // Nearly opaque under the glass, so scrolled text doesn't show through the title.
                .background(
                    if (g.isDark) Color(0xF20B1224) else Color(0xF2EEF4FB),
                    RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp),
                )
                .glass(RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp))
                .statusBarsPadding()
                .padding(vertical = 14.dp)
                .graphicsLayer { this.alpha = alpha },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(data.place.displayName(LocalContext.current.resources), color = g.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "${Format.temp(data.current.temperature)} | ${stringResource(WeatherCode.description(data.current.weatherCode))}",
                    color = g.secondary, fontSize = 14.sp,
                )
            }
        }
    }
}

@Composable
private fun NoticeCard(state: UiState, onRequestPermission: () -> Unit, onOpenLocationSettings: () -> Unit, modifier: Modifier) {
    val g = LocalGlass.current
    val (text, action) = when {
        state.error != null -> stringResource(state.error) to null
        state.notice == LocationNotice.NO_PERMISSION -> stringResource(R.string.notice_permission) to stringResource(R.string.allow)
        state.notice == LocationNotice.LOCATION_OFF -> stringResource(R.string.notice_location_off) to stringResource(R.string.turn_on)
        state.notice == LocationNotice.OUTSIDE_REGION -> stringResource(R.string.notice_outside) to null
        else -> stringResource(R.string.notice_unavailable) to stringResource(R.string.retry)
    }
    GlassCard(modifier) {
        Text(text, color = g.text, style = MaterialTheme.typography.bodyMedium)
        if (action != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                action, color = g.rain, fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .pressable(if (state.notice == LocationNotice.LOCATION_OFF && state.error == null) onOpenLocationSettings else onRequestPermission)
                    .padding(vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun EmptyState(state: UiState, onRetry: () -> Unit) {
    val g = LocalGlass.current
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        if (state.error == null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = g.text, strokeWidth = 2.dp)
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.loading_weather), color = g.secondary)
            }
        } else {
            GlassCard {
                Text(stringResource(state.error), color = g.text, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.retry), color = g.rain, fontWeight = FontWeight.SemiBold, modifier = Modifier.pressable(onRetry))
            }
        }
    }
}
