package uz.echo.weather.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import uz.echo.weather.data.Sky
import uz.echo.weather.data.WeatherCode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Vector weather icon drawn on Canvas. With [animated] the sun turns, clouds drift and
 * rain/snow fall. Animation only invalidates the draw phase (no recomposition), and stops by
 * itself whenever the screen is not visible.
 */
@Composable
fun WeatherIcon(code: Int, isDay: Boolean, modifier: Modifier = Modifier, animated: Boolean = false) {
    val sky = WeatherCode.sky(code)
    val phase: State<Float>? = if (animated) {
        rememberInfiniteTransition(label = "icon").animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "phase",
        )
    } else null
    Canvas(modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        drawWeather(sky, isDay, phase?.value ?: 0.2f, animated)
    }
}

private val sunCore = Brush.radialGradient(listOf(Color(0xFFFFE680), Color(0xFFFFB800)))
private val rayColor = Color(0xFFFFB31A)
private val cloudLight = Color.White to Color(0xFFDCE5F1)
private val cloudGrey = Color(0xFFC9D2DF) to Color(0xFFA9B5C6)
private val cloudRain = Color(0xFFD9E0EA) to Color(0xFFA8B4C5)
private val cloudStorm = Color(0xFF9EA9BA) to Color(0xFF6D798C)
private val dropColor = Color(0xFF3D94FF)
private val flakeColor = Color(0xFFE3F2FF)

fun DrawScope.drawWeather(sky: Sky, isDay: Boolean, t: Float, animated: Boolean) {
    val u = size.minDimension
    val left = (size.width - u) / 2
    val top = (size.height - u) / 2
    translate(left, top) {
        val wave = sin(t * 2 * PI).toFloat()
        when (sky) {
            Sky.CLEAR -> if (isDay) sun(u, 0.5f, 0.5f, 0.2f, t) else moon(u, 0.5f, 0.5f, 0.27f, t, stars = true)
            Sky.PARTLY -> {
                if (isDay) sun(u, 0.37f, 0.36f, 0.15f, t) else moon(u, 0.38f, 0.36f, 0.19f, t, stars = false)
                cloud(u, 0.22f + wave * 0.015f, 0.40f, 0.72f, cloudLight)
            }
            Sky.CLOUDY -> {
                cloud(u, 0.40f - wave * 0.02f, 0.17f, 0.54f, cloudGrey)
                cloud(u, 0.05f + wave * 0.02f, 0.30f, 0.84f, cloudLight)
            }
            Sky.FOG -> {
                cloud(u, 0.12f + wave * 0.015f, 0.08f, 0.76f, cloudGrey)
                for (i in 0..2) {
                    val y = 0.66f + i * 0.11f
                    val shift = (if (i % 2 == 0) wave else -wave) * 0.04f
                    drawLine(
                        Color(0xFFB4BFCD), Offset((0.16f + shift + i * 0.04f) * u, y * u),
                        Offset((0.80f + shift + i * 0.04f) * u, y * u), strokeWidth = 0.055f * u, cap = StrokeCap.Round,
                    )
                }
            }
            Sky.DRIZZLE -> { precipitationCloud(u, wave, cloudRain); drops(u, t, animated, count = 5, length = 0.04f, width = 0.035f) }
            Sky.RAIN -> { precipitationCloud(u, wave, cloudRain); drops(u, t, animated, count = 4, length = 0.10f, width = 0.04f) }
            Sky.SNOW -> { precipitationCloud(u, wave, cloudLight); flakes(u, t, animated) }
            Sky.SLEET -> { precipitationCloud(u, wave, cloudRain); drops(u, t, animated, count = 2, length = 0.09f, width = 0.04f); flakes(u, t, animated, count = 2) }
            Sky.THUNDER -> {
                precipitationCloud(u, wave, cloudStorm)
                drops(u, t, animated, count = 2, length = 0.09f, width = 0.04f)
                bolt(u, if (!animated) 1f else flash(t))
            }
        }
    }
}

private fun flash(t: Float): Float {
    val local = (t * 2) % 1f // two flashes per loop
    return when {
        local < 0.05f -> 1f
        local < 0.09f -> 0.45f
        local < 0.13f -> 1f
        else -> 0.72f
    }
}

private fun DrawScope.precipitationCloud(u: Float, wave: Float, colors: Pair<Color, Color>) =
    cloud(u, 0.1f + wave * 0.015f, 0.08f, 0.8f, colors)

private fun DrawScope.sun(u: Float, cx: Float, cy: Float, r: Float, t: Float) {
    val c = Offset(cx * u, cy * u)
    val pulse = 1f + 0.06f * sin(t * 4 * PI).toFloat()
    drawCircle(
        Brush.radialGradient(listOf(Color(0x66FFD54A), Color.Transparent), center = c, radius = r * u * 2.3f * pulse),
        radius = r * u * 2.3f * pulse, center = c,
    )
    rotate(t * 45f, pivot = c) {
        for (i in 0 until 8) {
            rotate(i * 45f, pivot = c) {
                drawLine(
                    rayColor, Offset(c.x, c.y - r * u * 1.38f), Offset(c.x, c.y - r * u * 1.8f),
                    strokeWidth = r * u * 0.22f, cap = StrokeCap.Round,
                )
            }
        }
    }
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF0A0), Color(0xFFFFB800)), center = c - Offset(r * u * 0.3f, r * u * 0.3f), radius = r * u * 1.6f), r * u, c)
}

private fun DrawScope.moon(u: Float, cx: Float, cy: Float, r: Float, t: Float, stars: Boolean) {
    if (stars) {
        listOf(Triple(0.16f, 0.2f, 0f), Triple(0.84f, 0.3f, 0.33f), Triple(0.78f, 0.82f, 0.66f)).forEach { (x, y, ph) ->
            val a = 0.45f + 0.55f * abs(sin((t + ph) * 2 * PI).toFloat())
            sparkle(Offset(x * u, y * u), 0.045f * u, Color(0xFFFFF4C8).copy(alpha = a))
        }
    }
    val c = Offset(cx * u, cy * u)
    drawCircle(Brush.radialGradient(listOf(Color(0x40FFF1C2), Color.Transparent), center = c, radius = r * u * 1.8f), r * u * 1.8f, c)
    // crescent: draw a disc, then cut a second disc out of it (needs the offscreen layer of the Canvas)
    drawContext.canvas.saveLayer(Rect(c, r * u * 1.1f), androidx.compose.ui.graphics.Paint())
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF8DE), Color(0xFFEAD89A)), center = c, radius = r * u), r * u, c)
    drawCircle(Color.Black, r * u * 0.82f, c + Offset(r * u * 0.55f, -r * u * 0.42f), blendMode = BlendMode.Clear)
    drawContext.canvas.restore()
}

private fun DrawScope.sparkle(c: Offset, s: Float, color: Color) {
    val p = Path().apply {
        moveTo(c.x, c.y - s); quadraticTo(c.x, c.y, c.x + s, c.y); quadraticTo(c.x, c.y, c.x, c.y + s)
        quadraticTo(c.x, c.y, c.x - s, c.y); quadraticTo(c.x, c.y, c.x, c.y - s); close()
    }
    drawPath(p, color)
}

/** Cloud of width [w] (height ≈ 0.62·w) with its top-left corner at ([x], [y]), all in icon units. */
private fun DrawScope.cloud(u: Float, x: Float, y: Float, w: Float, colors: Pair<Color, Color>) {
    val ox = x * u
    val oy = y * u
    val s = w * u
    fun circle(cx: Float, cy: Float, r: Float) = Path().apply {
        addOval(Rect(Offset(ox + cx * s, oy + cy * s), r * s))
    }
    val base = Path().apply {
        addRoundRect(RoundRect(Rect(ox + 0.08f * s, oy + 0.34f * s, ox + 0.92f * s, oy + 0.62f * s), CornerRadius(0.14f * s)))
    }
    var shape = Path.combine(PathOperation.Union, base, circle(0.30f, 0.38f, 0.20f))
    shape = Path.combine(PathOperation.Union, shape, circle(0.56f, 0.28f, 0.27f))
    shape = Path.combine(PathOperation.Union, shape, circle(0.78f, 0.42f, 0.17f))
    translate(0f, 0.035f * s) { drawPath(shape, Color.Black.copy(alpha = 0.10f)) }
    drawPath(shape, Brush.verticalGradient(listOf(colors.first, colors.second), startY = oy, endY = oy + 0.62f * s))
}

private fun DrawScope.drops(u: Float, t: Float, animated: Boolean, count: Int, length: Float, width: Float) {
    for (i in 0 until count) {
        val x = 0.28f + i * (0.46f / (count - 1).coerceAtLeast(1))
        val p = if (animated) (t * 3 + i * 0.29f) % 1f else 0.25f + (i % 2) * 0.35f
        val y = 0.64f + p * 0.26f
        val alpha = if (animated) sin(p * PI).toFloat().coerceIn(0f, 1f) else 1f
        drawLine(
            dropColor.copy(alpha = alpha), Offset(x * u, y * u), Offset((x - length * 0.35f) * u, (y + length) * u),
            strokeWidth = width * u, cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.flakes(u: Float, t: Float, animated: Boolean, count: Int = 4) {
    for (i in 0 until count) {
        val x0 = 0.3f + i * (0.42f / (count - 1).coerceAtLeast(1))
        val p = if (animated) (t * 1.5f + i * 0.31f) % 1f else 0.2f + (i % 2) * 0.4f
        val sway = if (animated) sin((p * 2 + i * 0.5f) * PI).toFloat() * 0.025f else 0f
        val y = 0.66f + p * 0.26f
        val alpha = if (animated) sin(p * PI).toFloat().coerceIn(0f, 1f) else 1f
        drawCircle(flakeColor.copy(alpha = alpha), 0.04f * u, Offset((x0 + sway) * u, y * u))
        drawCircle(Color(0xFF9CC4EC).copy(alpha = alpha * 0.6f), 0.04f * u, Offset((x0 + sway) * u, y * u), style = androidx.compose.ui.graphics.drawscope.Stroke(0.008f * u))
    }
}

private fun DrawScope.bolt(u: Float, alpha: Float) {
    val p = Path().apply {
        moveTo(0.55f * u, 0.56f * u); lineTo(0.40f * u, 0.76f * u); lineTo(0.50f * u, 0.76f * u)
        lineTo(0.43f * u, 0.95f * u); lineTo(0.64f * u, 0.70f * u); lineTo(0.53f * u, 0.70f * u)
        lineTo(0.62f * u, 0.56f * u); close()
    }
    drawPath(p, Brush.verticalGradient(listOf(Color(0xFFFFE680), Color(0xFFFFB300)), startY = 0.56f * u, endY = 0.95f * u), alpha = alpha)
}

/** Apple-style "location.fill" arrow. */
@Composable
fun LocationArrow(color: Color, modifier: Modifier = Modifier) {
    val path = remember { Path() }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        path.reset()
        path.moveTo(0.92f * w, 0.08f * h)
        path.lineTo(0.08f * w, 0.46f * h)
        path.lineTo(0.50f * w, 0.52f * h)
        path.lineTo(0.56f * w, 0.92f * h)
        path.close()
        drawPath(path, color)
    }
}
