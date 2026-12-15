package uz.echo.weather

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import android.content.res.Configuration
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.echo.weather.data.LocalizedContext
import uz.echo.weather.data.LocationProvider
import uz.echo.weather.data.locale
import uz.echo.weather.data.ThemeMode
import uz.echo.weather.ui.MainViewModel
import uz.echo.weather.ui.SettingsSheet
import uz.echo.weather.ui.WeatherScreen
import uz.echo.weather.ui.theme.EchoTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val locator = LocationProvider(applicationContext)

        setContent {
            val state by vm.state.collectAsStateWithLifecycle()
            val dark = when (state.settings.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            var askedOnce by rememberSaveable { mutableStateOf(false) }
            val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
                vm.refresh()
            }
            val requestPermission = {
                askedOnce = true
                permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }

            // First launch: ask for location right away (only when "my location" is selected).
            LaunchedEffect(state.settingsLoaded) {
                if (!state.settingsLoaded) return@LaunchedEffect
                if (state.settings.cityId == null && !locator.hasPermission() && !askedOnce) requestPermission()
                else vm.refreshIfStale()
            }
            LifecycleResumeEffect(Unit) {
                if (state.settingsLoaded) vm.onResume()
                onPauseOrDispose { }
            }

            // In-app language: swap the resources Compose reads, without restarting the activity.
            val baseContext = LocalContext.current
            val baseConfig = LocalConfiguration.current
            val localized = remember(state.settings.language, baseConfig) {
                state.settings.language.locale()?.let { locale ->
                    val config = Configuration(baseConfig).apply { setLocale(locale) }
                    LocalizedContext(baseContext, baseContext.createConfigurationContext(config).resources)
                }
            }

            CompositionLocalProvider(
                LocalContext provides (localized ?: baseContext),
                LocalConfiguration provides (localized?.resources?.configuration ?: baseConfig),
            ) {
            EchoTheme(dark) {
                WeatherScreen(
                    state = state,
                    onRefresh = vm::refresh,
                    onSelectCity = { vm.selectCity(it) },
                    onOpenLocationSettings = { startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) },
                    onRequestPermission = {
                        when {
                            locator.hasPermission() -> vm.refresh()
                            // Android stops showing the dialog after two refusals: open app settings instead.
                            askedOnce && !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION) ->
                                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
                            else -> requestPermission()
                        }
                    },
                    settingsSheet = { onDismiss ->
                        SettingsSheet(
                            state.settings,
                            onTheme = { vm.setTheme(it) },
                            onRefresh = { vm.setRefreshMinutes(it) },
                            onAnimations = { vm.setAnimations(it) },
                            onLanguage = { vm.setLanguage(it) },
                            onDismiss = onDismiss,
                        )
                    },
                )
            }
            }
        }
    }
}
