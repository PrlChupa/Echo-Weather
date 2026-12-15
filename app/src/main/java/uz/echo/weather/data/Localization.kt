package uz.echo.weather.data

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import uz.echo.weather.R
import java.util.Locale

fun AppLanguage.locale(): Locale? = tag?.let { Locale.forLanguageTag(it) }

/** A context whose resources use [lang]; the phone's language when it is SYSTEM. */
fun Context.withLanguage(lang: AppLanguage): Context {
    val locale = lang.locale() ?: return this
    val config = Configuration(resources.configuration).apply { setLocale(locale) }
    return LocalizedContext(this, createConfigurationContext(config).resources)
}

/**
 * Keeps the original context (so an Activity can still be found through it) but answers with
 * resources in another language. Used for the in-app language switch and the widget.
 */
class LocalizedContext(base: Context, private val localized: Resources) : ContextWrapper(base) {
    override fun getResources(): Resources = localized
}

val Resources.locale: Locale get() = configuration.locales[0]

/** Place name in the language of [res]. */
fun Place.displayName(res: Resources): String {
    val city = UzCities.byId(cityId) ?: return name
    val cityName = city.names.get(res.locale)
    return if (nearCity) res.getString(R.string.near_city, cityName) else cityName
}
