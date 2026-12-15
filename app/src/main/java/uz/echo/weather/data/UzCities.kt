package uz.echo.weather.data

import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** A name in each supported language. */
data class Names(val en: String, val ru: String, val uz: String) {
    fun get(locale: Locale): String = when (locale.language) {
        "ru" -> ru
        "uz" -> uz
        else -> en
    }
}

private object Region {
    val TASHKENT_CITY = Names("Tashkent city", "г. Ташкент", "Toshkent shahri")
    val TASHKENT = Names("Tashkent Region", "Ташкентская обл.", "Toshkent viloyati")
    val SAMARKAND = Names("Samarkand Region", "Самаркандская обл.", "Samarqand viloyati")
    val BUKHARA = Names("Bukhara Region", "Бухарская обл.", "Buxoro viloyati")
    val NAMANGAN = Names("Namangan Region", "Наманганская обл.", "Namangan viloyati")
    val ANDIJAN = Names("Andijan Region", "Андижанская обл.", "Andijon viloyati")
    val FERGANA = Names("Fergana Region", "Ферганская обл.", "Fargʻona viloyati")
    val KARAKALPAKSTAN = Names("Karakalpakstan", "Каракалпакстан", "Qoraqalpogʻiston")
    val KHOREZM = Names("Khorezm Region", "Хорезмская обл.", "Xorazm viloyati")
    val KASHKADARYA = Names("Kashkadarya Region", "Кашкадарьинская обл.", "Qashqadaryo viloyati")
    val SURKHANDARYA = Names("Surkhandarya Region", "Сурхандарьинская обл.", "Surxondaryo viloyati")
    val NAVOI = Names("Navoi Region", "Навоийская обл.", "Navoiy viloyati")
    val JIZZAKH = Names("Jizzakh Region", "Джизакская обл.", "Jizzax viloyati")
    val SYRDARYA = Names("Syrdarya Region", "Сырдарьинская обл.", "Sirdaryo viloyati")
}

data class City(val id: String, val names: Names, val region: Names, val latitude: Double, val longitude: Double) {
    fun toPlace() = Place(names.en, latitude, longitude, isDeviceLocation = false, cityId = id)
}

/** Cities the app offers. */
object UzCities {
    val all: List<City> = listOf(
        City("tashkent", Names("Tashkent", "Ташкент", "Toshkent"), Region.TASHKENT_CITY, 41.2995, 69.2401),
        City("chirchiq", Names("Chirchiq", "Чирчик", "Chirchiq"), Region.TASHKENT, 41.4689, 69.5822),
        City("angren", Names("Angren", "Ангрен", "Angren"), Region.TASHKENT, 41.0167, 70.1436),
        City("almalyk", Names("Almalyk", "Алмалык", "Olmaliq"), Region.TASHKENT, 40.8444, 69.5983),
        City("chimgan", Names("Chimgan", "Чимган", "Chimyon"), Region.TASHKENT, 41.5450, 70.0150),
        City("samarkand", Names("Samarkand", "Самарканд", "Samarqand"), Region.SAMARKAND, 39.6542, 66.9597),
        City("bukhara", Names("Bukhara", "Бухара", "Buxoro"), Region.BUKHARA, 39.7747, 64.4286),
        City("namangan", Names("Namangan", "Наманган", "Namangan"), Region.NAMANGAN, 40.9983, 71.6726),
        City("andijan", Names("Andijan", "Андижан", "Andijon"), Region.ANDIJAN, 40.7821, 72.3442),
        City("fergana", Names("Fergana", "Фергана", "Fargʻona"), Region.FERGANA, 40.3864, 71.7864),
        City("kokand", Names("Kokand", "Коканд", "Qoʻqon"), Region.FERGANA, 40.5286, 70.9425),
        City("margilan", Names("Margilan", "Маргилан", "Margʻilon"), Region.FERGANA, 40.4711, 71.7247),
        City("nukus", Names("Nukus", "Нукус", "Nukus"), Region.KARAKALPAKSTAN, 42.4531, 59.6103),
        City("muynak", Names("Muynak", "Муйнак", "Moʻynoq"), Region.KARAKALPAKSTAN, 43.7683, 59.0214),
        City("urgench", Names("Urgench", "Ургенч", "Urganch"), Region.KHOREZM, 41.5500, 60.6333),
        City("khiva", Names("Khiva", "Хива", "Xiva"), Region.KHOREZM, 41.3783, 60.3639),
        City("karshi", Names("Karshi", "Карши", "Qarshi"), Region.KASHKADARYA, 38.8606, 65.7891),
        City("shahrisabz", Names("Shahrisabz", "Шахрисабз", "Shahrisabz"), Region.KASHKADARYA, 39.0578, 66.8342),
        City("termez", Names("Termez", "Термез", "Termiz"), Region.SURKHANDARYA, 37.2242, 67.2783),
        City("denau", Names("Denau", "Денау", "Denov"), Region.SURKHANDARYA, 38.2667, 67.9000),
        City("navoi", Names("Navoi", "Навои", "Navoiy"), Region.NAVOI, 40.0844, 65.3792),
        City("zarafshan", Names("Zarafshan", "Зарафшан", "Zarafshon"), Region.NAVOI, 41.5667, 64.2000),
        City("jizzakh", Names("Jizzakh", "Джизак", "Jizzax"), Region.JIZZAKH, 40.1158, 67.8422),
        City("gulistan", Names("Gulistan", "Гулистан", "Guliston"), Region.SYRDARYA, 40.4897, 68.7842),
    )

    val default: City = all.first()

    fun byId(id: String?): City? = all.firstOrNull { it.id == id }

    fun nearest(lat: Double, lon: Double): Pair<City, Double> =
        all.map { it to distanceKm(lat, lon, it.latitude, it.longitude) }.minBy { it.second }

    /**
     * Rough check that a point is in the covered country when the geocoder can't tell:
     * inside its bounding box and within 120 km of one of its cities.
     */
    fun isLikelyInUzbekistan(lat: Double, lon: Double): Boolean {
        if (lat !in 37.17..45.59 || lon !in 55.99..73.15) return false
        return nearest(lat, lon).second < 120.0
    }

    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * r * asin(sqrt(a))
    }
}
