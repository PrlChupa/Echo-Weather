package uz.echo.weather.ui.theme

import androidx.compose.ui.graphics.Color
import uz.echo.weather.data.Sky

/** Gradient + glow colours of the animated sky behind the content. */
data class SkyColors(val top: Color, val middle: Color, val bottom: Color, val glow: Color, val glow2: Color)

private fun c(hex: Long) = Color(hex)

fun skyColors(sky: Sky, isDay: Boolean, dark: Boolean): SkyColors {
    val wet = sky == Sky.RAIN || sky == Sky.DRIZZLE || sky == Sky.SLEET
    val grey = sky == Sky.CLOUDY || sky == Sky.FOG
    return if (!dark) when {
        !isDay && (grey || wet || sky == Sky.THUNDER) -> SkyColors(c(0xFF7E879E), c(0xFFAEB5C7), c(0xFFE0E3EB), c(0x55FFFFFF), c(0x33C7BFFF))
        !isDay -> SkyColors(c(0xFF6B7BB8), c(0xFFA3AEDA), c(0xFFDDE2F4), c(0x66C9B8FF), c(0x44FFFFFF))
        sky == Sky.CLEAR -> SkyColors(c(0xFF7FBFFF), c(0xFFB9DCFF), c(0xFFEEF6FF), c(0x99FFE29A), c(0x55FFFFFF))
        sky == Sky.PARTLY -> SkyColors(c(0xFF8DB8E8), c(0xFFC3D9F2), c(0xFFF0F5FB), c(0x77FFE7B0), c(0x66FFFFFF))
        grey -> SkyColors(c(0xFFA7B4C4), c(0xFFCBD4DE), c(0xFFF0F2F5), c(0x66FFFFFF), c(0x44FFFFFF))
        sky == Sky.THUNDER -> SkyColors(c(0xFF7D869C), c(0xFFA9B0C2), c(0xFFDADDE6), c(0x44FFFFFF), c(0x33D8C8FF))
        sky == Sky.SNOW -> SkyColors(c(0xFFB8CCE0), c(0xFFDCE7F2), c(0xFFFAFCFE), c(0x88FFFFFF), c(0x55E6F2FF))
        else -> SkyColors(c(0xFF8E9DB2), c(0xFFB6C2D1), c(0xFFE3E8EF), c(0x55FFFFFF), c(0x339FD0FF))
    } else when {
        !isDay && (grey || wet || sky == Sky.THUNDER) -> SkyColors(c(0xFF070A12), c(0xFF141B2B), c(0xFF242E44), c(0x33586A8F), c(0x22000000))
        !isDay -> SkyColors(c(0xFF04070F), c(0xFF0C1530), c(0xFF1B2850), c(0x553B3F99), c(0x33264A8C))
        sky == Sky.CLEAR -> SkyColors(c(0xFF0B3A73), c(0xFF155DA8), c(0xFF2C7CC9), c(0x55FFC65C), c(0x332E9BFF))
        sky == Sky.PARTLY -> SkyColors(c(0xFF14345C), c(0xFF22507F), c(0xFF3A6C9E), c(0x44FFD08A), c(0x33FFFFFF))
        grey -> SkyColors(c(0xFF1E2733), c(0xFF2F3B4A), c(0xFF46536A), c(0x33FFFFFF), c(0x22FFFFFF))
        sky == Sky.THUNDER -> SkyColors(c(0xFF0E1018), c(0xFF1D2030), c(0xFF33364C), c(0x33A08CFF), c(0x22FFFFFF))
        sky == Sky.SNOW -> SkyColors(c(0xFF1C2938), c(0xFF2E4057), c(0xFF4A607A), c(0x44FFFFFF), c(0x33BFE0FF))
        else -> SkyColors(c(0xFF111A26), c(0xFF1F2C3C), c(0xFF2E3E52), c(0x334FA3FF), c(0x22FFFFFF))
    }
}
