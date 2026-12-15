package uz.echo.weather.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uz.echo.weather.R
import uz.echo.weather.data.AppLanguage
import uz.echo.weather.data.AppSettings
import uz.echo.weather.data.LocationNotice
import uz.echo.weather.data.SettingsStore
import uz.echo.weather.data.ThemeMode
import uz.echo.weather.data.WeatherData
import uz.echo.weather.data.WeatherRepository
import uz.echo.weather.widget.WeatherWidget
import uz.echo.weather.work.WeatherSyncWorker

data class UiState(
    val data: WeatherData? = null,
    val refreshing: Boolean = false,
    /** String resource of the error to show, if any. */
    val error: Int? = null,
    val notice: LocationNotice = LocationNotice.NONE,
    val settings: AppSettings = AppSettings(),
    val settingsLoaded: Boolean = false,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = WeatherRepository(app)
    private val store = SettingsStore(app)
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()
    private var refreshJob: Job? = null

    init {
        viewModelScope.launch {
            val cached = repo.loadCached()
            _state.update { it.copy(data = cached ?: it.data) }
        }
        viewModelScope.launch {
            store.settings.collect { s -> _state.update { it.copy(settings = s, settingsLoaded = true) } }
        }
    }

    /**
     * When the app comes back to the foreground: retry at once if the location was missing
     * (the user may just have turned it on or granted access), otherwise refresh only stale data.
     */
    fun onResume() {
        val s = _state.value
        if (s.settings.cityId == null && s.notice != LocationNotice.NONE && s.notice != LocationNotice.OUTSIDE_REGION) refresh()
        else refreshIfStale()
    }

    /** Called on start: refresh only when the data is old. */
    fun refreshIfStale() {
        val data = _state.value.data
        if (data == null || System.currentTimeMillis() - data.fetchedAt > STALE_MS) refresh()
    }

    fun refresh() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            _state.update { it.copy(refreshing = true, error = null) }
            try {
                val (place, notice) = repo.resolvePlace(allowFreshFix = true)
                val data = repo.fetch(place)
                _state.update { it.copy(data = data, notice = notice, refreshing = false) }
                WeatherWidget.refreshAll(getApplication())
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        refreshing = false,
                        error = if (it.data != null) R.string.error_offline_cached else R.string.error_load,
                    )
                }
            }
        }
    }

    fun selectCity(id: String?) = viewModelScope.launch {
        store.setCity(id)
        refreshJob?.cancel()
        refresh()
    }

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { store.setTheme(mode) }
    fun setAnimations(on: Boolean) = viewModelScope.launch { store.setAnimations(on) }

    /** Also re-fetches, so the place name from the geocoder comes back in the new language. */
    fun setLanguage(lang: AppLanguage) = viewModelScope.launch {
        store.setLanguage(lang)
        WeatherWidget.refreshAll(getApplication())
        refreshJob?.cancel()
        refresh()
    }
    fun setRefreshMinutes(minutes: Int) = viewModelScope.launch {
        store.setRefreshMinutes(minutes)
        WeatherSyncWorker.schedule(getApplication(), minutes, replace = true)
    }

    private companion object {
        const val STALE_MS = 10 * 60 * 1000L
    }
}
