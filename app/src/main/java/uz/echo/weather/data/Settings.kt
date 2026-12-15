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

/** App language. Uzbek by default. SYSTEM is kept only so older saved settings still load. */
enum class AppLanguage(val tag: String?) { SYSTEM(null), EN("en"), RU("ru"), UZ("uz") }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.DARK,
    /** Selected city id, or null for "my location". */
    val cityId: String? = null,
    /** How often the forecast is refreshed in the background. */
    val refreshMinutes: Int = 60,
    val animations: Boolean = true,
    val language: AppLanguage = AppLanguage.UZ,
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
            // Defaults: dark glass; the old "auto" choice now also means dark glass.
            theme = ThemeMode.entries.getOrElse(p[Keys.THEME] ?: ThemeMode.DARK.ordinal) { ThemeMode.DARK }
                .let { if (it == ThemeMode.SYSTEM) ThemeMode.DARK else it },
            cityId = p[Keys.CITY]?.takeIf { it.isNotEmpty() },
            refreshMinutes = p[Keys.REFRESH] ?: 60,
            animations = p[Keys.ANIMATIONS] ?: true,
            // Defaults: Uzbek; the old "system" choice now also means Uzbek.
            language = AppLanguage.entries.getOrElse(p[Keys.LANGUAGE] ?: AppLanguage.UZ.ordinal) { AppLanguage.UZ }
                .let { if (it == AppLanguage.SYSTEM) AppLanguage.UZ else it },
        )
    }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setTheme(mode: ThemeMode) = context.dataStore.edit { it[Keys.THEME] = mode.ordinal }
    suspend fun setCity(id: String?) = context.dataStore.edit { it[Keys.CITY] = id ?: "" }
    suspend fun setRefreshMinutes(minutes: Int) = context.dataStore.edit { it[Keys.REFRESH] = minutes }
    suspend fun setAnimations(on: Boolean) = context.dataStore.edit { it[Keys.ANIMATIONS] = on }
    suspend fun setLanguage(lang: AppLanguage) = context.dataStore.edit { it[Keys.LANGUAGE] = lang.ordinal }
}
