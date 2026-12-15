package uz.echo.weather.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import uz.echo.weather.data.Sky
import uz.echo.weather.ui.theme.skyColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Living sky: a gradient that follows the weather and time of day, slowly drifting light glows,
 * and rain, snow, lightning or stars. Everything is drawn on one Canvas per layer and only the
 * draw phase is invalidated each frame; with [animate] = false it is a single static frame.
 */
@Composable
fun SkyBackground(sky: Sky, isDay: Boolean, dark: Boolean, animate: Boolean, modifier: Modifier = Modifier) {
    val colors = skyColors(sky, isDay, dark)
    val spec = tween<Color>(1200)
    val top by animateColorAsState(colors.top, spec, label = "top")
    val middle by animateColorAsState(colors.middle, spec, label = "mid")
    val bottom by animateColorAsState(colors.bottom, spec, label = "bottom")
    val glow by animateColorAsState(colors.glow, spec, label = "glow")
    val glow2 by animateColorAsState(colors.glow2, spec, label = "glow2")

    val transition = rememberInfiniteTransition(label = "sky")
    val drift = if (animate) transition.animateFloat(0f, 1f, infiniteRepeatable(tween(40_000, easing = LinearEasing)), label = "drift") else null

    Box(modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(0f to top, 0.55f to middle, 1f to bottom))
            val a = (drift?.value ?: 0.1f) * 2 * PI.toFloat()
            val w = size.width
            val h = size.height
            val c1 = Offset(w * (0.78f + 0.10f * cos(a)), h * (0.10f + 0.05f * sin(a)))
            drawCircle(Brush.radialGradient(listOf(glow, Color.Transparent), center = c1, radius = w * 0.95f), w * 0.95f, c1)
            val c2 = Offset(w * (0.15f + 0.12f * sin(a)), h * (0.55f + 0.08f * cos(a)))
            drawCircle(Brush.radialGradient(listOf(glow2, Color.Transparent), center = c2, radius = w * 0.8f), w * 0.8f, c2)
        }
        when (sky) {
            Sky.RAIN, Sky.DRIZZLE, Sky.THUNDER, Sky.SLEET -> RainLayer(heavy = sky == Sky.RAIN || sky == Sky.THUNDER, animate = animate)
            Sky.SNOW -> SnowLayer(animate)
            Sky.CLEAR, Sky.PARTLY -> if (!isDay) StarsLayer(animate, dark)
            else -> Unit
        }
        if (sky == Sky.SLEET) SnowLayer(animate, count = 25)
        if (sky == Sky.THUNDER && animate) LightningLayer()
    }
}

private class Particle(val x: Float, val y: Float, val speed: Int, val size: Float, val alpha: Float, val phase: Float)

private fun particles(count: Int, seed: Int) = Random(seed).let { r ->
    List(count) { Particle(r.nextFloat(), r.nextFloat(), 1 + r.nextInt(2), 0.5f + r.nextFloat(), 0.25f + r.nextFloat() * 0.5f, r.nextFloat()) }
}

@Composable
private fun RainLayer(heavy: Boolean, animate: Boolean) {
    val drops = remember(heavy) { particles(if (heavy) 90 else 50, 7) }
    val t = if (animate) rememberInfiniteTransition(label = "rain").animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "t") else null
    Canvas(Modifier.fillMaxSize()) {
        val time = t?.value ?: 0f
        val len = size.height * 0.035f
        drops.forEach { p ->
            val y = ((p.y + time * p.speed) % 1f) * (size.height + len) - len
            val x = p.x * size.width + y * 0.06f
            drawLine(
                Color.White.copy(alpha = p.alpha * 0.55f), Offset(x, y), Offset(x - len * 0.18f, y + len * p.size),
                strokeWidth = 1.6f * density, cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun SnowLayer(animate: Boolean, count: Int = 70) {
    val flakes = remember(count) { particles(count, 11) }
    val t = if (animate) rememberInfiniteTransition(label = "snow").animateFloat(0f, 1f, infiniteRepeatable(tween(14_000, easing = LinearEasing)), label = "t") else null
    Canvas(Modifier.fillMaxSize()) {
        val time = t?.value ?: 0f
        flakes.forEach { p ->
            val y = ((p.y + time * p.speed) % 1f) * size.height
            val x = p.x * size.width + sin((time * 3 + p.phase) * 2 * PI).toFloat() * 14f * density
            drawCircle(Color.White.copy(alpha = p.alpha + 0.2f), p.size * 2.6f * density, Offset(x, y))
        }
    }
}

@Composable
private fun StarsLayer(animate: Boolean, dark: Boolean) {
    val stars = remember { particles(60, 3) }
    val t = if (animate) rememberInfiniteTransition(label = "stars").animateFloat(0f, 1f, infiniteRepeatable(tween(8000, easing = LinearEasing)), label = "t") else null
    Canvas(Modifier.fillMaxSize()) {
        val time = t?.value ?: 0f
        stars.forEach { p ->
            val twinkle = 0.5f + 0.5f * sin((time * p.speed + p.phase) * 2 * PI).toFloat()
            val a = p.alpha * (0.4f + 0.6f * twinkle) * if (dark) 1f else 0.7f
            drawCircle(Color.White.copy(alpha = a), p.size * 1.3f * density, Offset(p.x * size.width, p.y * size.height * 0.6f))
        }
    }
}

@Composable
private fun LightningLayer() {
    val t = rememberInfiniteTransition(label = "lightning").animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "t")
    Canvas(Modifier.fillMaxSize()) {
        val v = t.value
        val a = when {
            v < 0.012f -> 0.35f
            v < 0.02f -> 0.05f
            v < 0.032f -> 0.25f
            else -> 0f
        }
        if (a > 0f) drawRect(Color.White.copy(alpha = a))
    }
}
