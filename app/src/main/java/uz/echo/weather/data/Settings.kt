package uz.echo.weather.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** App language. SYSTEM follows the phone (English when the phone language isn't supported). */
enum class AppLanguage(val tag: String?) { SYSTEM(null), EN("en"), RU("ru"), UZ("uz") }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    /** Selected city id, or null for "my location". */
    val cityId: String? = null,
    /** How often the forecast is refreshed in the background. */
    val refreshMinutes: Int = 60,
    val animations: Boolean = true,
    val language: AppLanguage = AppLanguage.SYSTEM,
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsStore(private val context: Context) {
    private object Keys {
        val THEME = intPreferencesKey("theme")
        val CITY = stringPreferencesKey("city")
        val REFRESH = intPreferencesKey("refresh_minutes")
        val ANIMATIONS = booleanPreferencesKey("animations")
        val LANGUAGE = intPreferencesKey("language")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            theme = ThemeMode.entries.getOrElse(p[Keys.THEME] ?: 0) { ThemeMode.SYSTEM },
            cityId = p[Keys.CITY]?.takeIf { it.isNotEmpty() },
            refreshMinutes = p[Keys.REFRESH] ?: 60,
            animations = p[Keys.ANIMATIONS] ?: true,
            language = AppLanguage.entries.getOrElse(p[Keys.LANGUAGE] ?: 0) { AppLanguage.SYSTEM },
        )
    }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setTheme(mode: ThemeMode) = context.dataStore.edit { it[Keys.THEME] = mode.ordinal }
    suspend fun setCity(id: String?) = context.dataStore.edit { it[Keys.CITY] = id ?: "" }
    suspend fun setRefreshMinutes(minutes: Int) = context.dataStore.edit { it[Keys.REFRESH] = minutes }
    suspend fun setAnimations(on: Boolean) = context.dataStore.edit { it[Keys.ANIMATIONS] = on }
    suspend fun setLanguage(lang: AppLanguage) = context.dataStore.edit { it[Keys.LANGUAGE] = lang.ordinal }
}
