package uz.echo.weather.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import uz.echo.weather.R
import uz.echo.weather.data.AppLanguage
import uz.echo.weather.data.AppSettings
import uz.echo.weather.data.locale
import uz.echo.weather.data.ThemeMode
import uz.echo.weather.data.UzCities
import uz.echo.weather.ui.components.GlassCard
import uz.echo.weather.ui.components.LocationArrow
import uz.echo.weather.ui.components.glass
import uz.echo.weather.ui.components.pressable
import uz.echo.weather.ui.theme.LocalGlass

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GlassSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val g = LocalGlass.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (g.isDark) Color(0xFF0E1526) else Color(0xFFEFF4FA),
        dragHandle = { Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(40.dp, 5.dp).background(g.tertiary, RoundedCornerShape(50))) },
    ) { content() }
}

@Composable
fun CityPickerSheet(selectedId: String?, onSelect: (String?) -> Unit, onDismiss: () -> Unit) {
    val g = LocalGlass.current
    var query by remember { mutableStateOf("") }
    GlassSheet(onDismiss) {
        Column(Modifier.fillMaxHeight(0.9f).padding(horizontal = 16.dp)) {
            Text(stringResource(R.string.cities), color = g.text, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().glass(RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Search, null, tint = g.secondary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text(stringResource(R.string.search_city), color = g.tertiary, fontSize = 17.sp)
                    BasicTextField(
                        query, { query = it }, singleLine = true,
                        textStyle = TextStyle(color = g.text, fontSize = 17.sp), cursorBrush = SolidColor(g.text),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            val locale = LocalContext.current.resources.locale
            val q = query.trim()
            // Search in every language, so "Toshkent", "Tashkent" and "Ташкент" all work.
            val cities = UzCities.all.filter { c ->
                q.isEmpty() || listOf(c.names.en, c.names.ru, c.names.uz, c.region.get(locale)).any { it.contains(q, ignoreCase = true) }
            }
            LazyColumn(Modifier.navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (query.isBlank()) {
                    item {
                        CityRow(stringResource(R.string.my_location), stringResource(R.string.detected_automatically), selectedId == null, arrow = true) { onSelect(null) }
                    }
                }
                items(cities, key = { it.id }) { c ->
                    CityRow(c.names.get(locale), c.region.get(locale), selectedId == c.id) { onSelect(c.id) }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun CityRow(title: String, subtitle: String, selected: Boolean, arrow: Boolean = false, onClick: () -> Unit) {
    val g = LocalGlass.current
    Row(
        Modifier.fillMaxWidth().glass(RoundedCornerShape(18.dp)).pressable(onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (arrow) {
            LocationArrow(g.rain, Modifier.size(16.dp))
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = g.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = g.secondary, fontSize = 13.sp)
        }
        if (selected) Icon(Icons.Filled.Check, null, tint = g.rain)
    }
}

@Composable
fun SettingsSheet(
    settings: AppSettings,
    onTheme: (ThemeMode) -> Unit,
    onRefresh: (Int) -> Unit,
    onAnimations: (Boolean) -> Unit,
    onLanguage: (AppLanguage) -> Unit,
    onDismiss: () -> Unit,
) {
    val g = LocalGlass.current
    GlassSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding()) {
            Text(stringResource(R.string.settings), color = g.text, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(16.dp))
            GlassCard(title = stringResource(R.string.language)) {
                // Language names are shown in their own language, as is customary.
                val languages = listOf(AppLanguage.UZ to "Oʻzbekcha", AppLanguage.RU to "Русский", AppLanguage.EN to "English")
                Segmented(
                    languages.map { it.second },
                    languages.indexOfFirst { it.first == settings.language },
                ) { onLanguage(languages[it].first) }
            }
            Spacer(Modifier.height(12.dp))
            GlassCard(title = stringResource(R.string.appearance)) {
                val themes = listOf(ThemeMode.LIGHT to stringResource(R.string.theme_light), ThemeMode.DARK to stringResource(R.string.theme_dark))
                Segmented(
                    themes.map { it.second },
                    themes.indexOfFirst { it.first == settings.theme },
                ) { onTheme(themes[it].first) }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.sky_animation), color = g.text, fontSize = 17.sp)
                        Text(stringResource(R.string.sky_animation_desc), color = g.secondary, fontSize = 13.sp)
                    }
                    Switch(
                        settings.animations, onAnimations,
                        colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF34C759), checkedThumbColor = Color.White),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            GlassCard(title = stringResource(R.string.background_refresh)) {
                val options = listOf(30, 60, 180)
                Segmented(listOf(stringResource(R.string.refresh_30), stringResource(R.string.refresh_60), stringResource(R.string.refresh_180)), options.indexOf(settings.refreshMinutes).coerceAtLeast(0)) {
                    onRefresh(options[it])
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    stringResource(R.string.refresh_desc),
                    color = g.secondary, style = MaterialTheme.typography.labelMedium,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.data_source),
                color = g.tertiary, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val g = LocalGlass.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(g.track).padding(3.dp),
    ) {
        options.forEachIndexed { i, label ->
            val active = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) (if (g.isDark) Color.White.copy(alpha = 0.22f) else Color.White) else Color.Transparent)
                    .pressable { onSelect(i) }
                    .padding(vertical = 8.dp, horizontal = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = g.text, fontSize = 13.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
            }
        }
    }
}
