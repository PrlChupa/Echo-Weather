package uz.echo.weather.data

import uz.echo.weather.R

/** Visual family of a weather condition: drives icons, sky colours and particles. */
enum class Sky { CLEAR, PARTLY, CLOUDY, FOG, DRIZZLE, RAIN, SLEET, SNOW, THUNDER }

/** WMO weather interpretation codes, as returned by Open-Meteo. */
object WeatherCode {
    fun sky(code: Int): Sky = when (code) {
        0, 1 -> Sky.CLEAR
        2 -> Sky.PARTLY
        3 -> Sky.CLOUDY
        45, 48 -> Sky.FOG
        51, 53, 55 -> Sky.DRIZZLE
        56, 57, 66, 67 -> Sky.SLEET
        61, 63, 65, 80, 81, 82 -> Sky.RAIN
        71, 73, 75, 77, 85, 86 -> Sky.SNOW
        95, 96, 99 -> Sky.THUNDER
        else -> Sky.CLOUDY
    }

    /** Localized condition name (string resource). */
    fun description(code: Int): Int = when (code) {
        0 -> R.string.wmo_0
        1 -> R.string.wmo_1
        2 -> R.string.wmo_2
        3 -> R.string.wmo_3
        45 -> R.string.wmo_45
        48 -> R.string.wmo_48
        51 -> R.string.wmo_51
        53 -> R.string.wmo_53
        55 -> R.string.wmo_55
        56, 57 -> R.string.wmo_56
        61 -> R.string.wmo_61
        63 -> R.string.wmo_63
        65 -> R.string.wmo_65
        66, 67 -> R.string.wmo_66
        71 -> R.string.wmo_71
        73 -> R.string.wmo_73
        75 -> R.string.wmo_75
        77 -> R.string.wmo_77
        80 -> R.string.wmo_80
        81 -> R.string.wmo_81
        82 -> R.string.wmo_82
        85 -> R.string.wmo_85
        86 -> R.string.wmo_86
        95 -> R.string.wmo_95
        96, 99 -> R.string.wmo_96
        else -> R.string.wmo_other
    }

    /** Static drawable for the home-screen widget. */
    fun iconRes(code: Int, isDay: Boolean): Int = when (sky(code)) {
        Sky.CLEAR -> if (isDay) R.drawable.ic_w_clear_day else R.drawable.ic_w_clear_night
        Sky.PARTLY -> if (isDay) R.drawable.ic_w_partly_day else R.drawable.ic_w_partly_night
        Sky.CLOUDY -> R.drawable.ic_w_cloudy
        Sky.FOG -> R.drawable.ic_w_fog
        Sky.DRIZZLE -> R.drawable.ic_w_drizzle
        Sky.RAIN -> R.drawable.ic_w_rain
        Sky.SLEET -> R.drawable.ic_w_sleet
        Sky.SNOW -> R.drawable.ic_w_snow
        Sky.THUNDER -> R.drawable.ic_w_thunder
    }
}
