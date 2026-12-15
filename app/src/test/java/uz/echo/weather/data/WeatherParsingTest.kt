package uz.echo.weather.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherParsingTest {
    private val json = javaClass.classLoader!!.getResource("tashkent_forecast.json")!!.readText()
    private val place = UzCities.default.toPlace()

    @Test
    fun parsesRealResponse() {
        val data = WeatherApi.parse(place, 0L, json, null)
        assertEquals(7, data.daily.size)
        assertEquals(7 * 24, data.hourly.size)
        assertTrue(data.current.temperature in -40.0..55.0)
        assertTrue(data.daily.all { it.tempMax >= it.tempMin })
        assertTrue(data.daily.all { it.sunset.isAfter(it.sunrise) })
        assertTrue(data.upcomingHours(24).size == 24)
        assertTrue(data.hourly.all { it.rainChance + it.snowChance in 0..100 })
        assertTrue(data.daily.all { it.sunChance in 0..100 })
        assertNull(data.air)
    }

    @Test
    fun parsesAirQuality() {
        val air = """{"current":{"time":"2026-12-15T14:00","us_aqi":87,"pm2_5":29.4,"pm10":51.0}}"""
        val data = WeatherApi.parse(place, 0L, json, air)
        assertEquals(87, data.air?.usAqi)
    }

    @Test
    fun snowShareFollowsAmountsThenTemperature() {
        assertEquals(1.0, snowShare(rainMm = 0.0, snowCm = 2.0, temperature = 5.0), 1e-9)
        assertEquals(0.0, snowShare(rainMm = 3.0, snowCm = 0.0, temperature = -2.0), 1e-9)
        assertEquals(1.0, snowShare(0.0, 0.0, -1.0), 1e-9)
        assertEquals(0.0, snowShare(0.0, 0.0, 10.0), 1e-9)
    }

    @Test
    fun uzbekistanDetection() {
        assertTrue(UzCities.isLikelyInUzbekistan(39.65, 66.96)) // Samarkand
        assertTrue(!UzCities.isLikelyInUzbekistan(55.75, 37.62)) // Moscow
        assertEquals("nukus", UzCities.nearest(42.46, 59.6).first.id)
    }

    @Test
    fun cityNamesFollowLanguage() {
        val tashkent = UzCities.default.names
        assertEquals("Toshkent", tashkent.get(java.util.Locale.forLanguageTag("uz")))
        assertEquals("Ташкент", tashkent.get(java.util.Locale.forLanguageTag("ru")))
        assertEquals("Tashkent", tashkent.get(java.util.Locale.ENGLISH))
        assertEquals("Tashkent", tashkent.get(java.util.Locale.GERMAN)) // unsupported → English
    }
}
