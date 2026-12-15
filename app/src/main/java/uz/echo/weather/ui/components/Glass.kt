package uz.echo.weather.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import uz.echo.weather.ui.theme.LocalGlass

/** Frosted glass surface: translucent fill, light-catching edge and a soft specular highlight. */
fun Modifier.glass(shape: Shape = RoundedCornerShape(26.dp)): Modifier = composed {
    val g = LocalGlass.current
    this
        .clip(shape)
        .background(g.fill)
        .drawBehind {
            drawCircle(
                Brush.radialGradient(listOf(g.highlight, Color.Transparent), center = Offset(size.width * 0.15f, 0f), radius = size.maxDimension * 0.7f),
                radius = size.maxDimension * 0.7f, center = Offset(size.width * 0.15f, 0f),
            )
        }
        .border(1.dp, g.border, shape)
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val g = LocalGlass.current
    Column(modifier.glass().padding(padding)) {
        if (title != null) {
            Text(title.uppercase(), style = MaterialTheme.typography.labelSmall, color = g.secondary)
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(g.divider))
            Spacer(Modifier.height(10.dp))
        }
        content()
    }
}

/** Gentle iOS-like shrink while pressed. */
fun Modifier.pressable(onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, spring(stiffness = Spring.StiffnessMediumLow), label = "press")
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = null, onClick = onClick)
}

/** Staggered fade-and-rise entrance, played once per [key] for the lifetime of [played]. */
fun Modifier.appear(key: Any, index: Int, played: MutableSet<Any>): Modifier = composed {
    val already = key in played
    val progress = remember { Animatable(if (already) 1f else 0f) }
    LaunchedEffect(key) {
        if (!already) {
            played += key
            delay(index * 70L)
            progress.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow))
        }
    }
    graphicsLayer {
        alpha = progress.value.coerceIn(0f, 1f)
        translationY = (1f - progress.value) * 48.dp.toPx()
        val s = 0.96f + 0.04f * progress.value
        scaleX = s; scaleY = s
    }
}

@Composable
fun GlassIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.size(42.dp).glass(CircleShape).pressable(onClick), contentAlignment = Alignment.Center) { content() }
}

/** Temperature → colour, used by the range bars (cold blue … hot red). */
fun temperatureColor(t: Double): Color {
    val stops = listOf(
        -20.0 to Color(0xFF7B6CFF), -10.0 to Color(0xFF5E8BFF), 0.0 to Color(0xFF5CC8F5),
        10.0 to Color(0xFF7ED88A), 20.0 to Color(0xFFF5D547), 30.0 to Color(0xFFF79A3E), 40.0 to Color(0xFFEE4B3A),
    )
    if (t <= stops.first().first) return stops.first().second
    if (t >= stops.last().first) return stops.last().second
    val i = stops.indexOfLast { it.first <= t }
    val (t0, c0) = stops[i]
    val (t1, c1) = stops[i + 1]
    val f = ((t - t0) / (t1 - t0)).toFloat()
    return androidx.compose.ui.graphics.lerp(c0, c1, f)
}

/** Apple-style temperature range bar: the day's min…max inside the week's min…max. */
@Composable
fun RangeBar(weekMin: Double, weekMax: Double, dayMin: Double, dayMax: Double, current: Double?, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    Canvas(modifier.height(6.dp)) {
        val span = (weekMax - weekMin).coerceAtLeast(1.0)
        val r = size.height / 2
        drawRoundRect(g.track, cornerRadius = androidx.compose.ui.geometry.CornerRadius(r))
        val start = ((dayMin - weekMin) / span).toFloat() * size.width
        val end = ((dayMax - weekMin) / span).toFloat() * size.width
        drawRoundRect(
            Brush.horizontalGradient(listOf(temperatureColor(dayMin), temperatureColor(dayMax)), startX = start, endX = end),
            topLeft = Offset(start, 0f), size = Size((end - start).coerceAtLeast(size.height), size.height),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(r),
        )
        if (current != null) {
            val x = (((current - weekMin) / span).toFloat() * size.width).coerceIn(r, size.width - r)
            drawCircle(if (g.isDark) Color(0xFF0B1224) else Color.White, r * 1.7f, Offset(x, r))
            drawCircle(Color.White, r * 1.15f, Offset(x, r))
        }
    }
}

/** Ring gauge for a probability, sweeping in when first shown. */
@Composable
fun ChanceRing(label: String, percent: Int, color: Color, modifier: Modifier = Modifier, ringSize: Dp = 76.dp) {
    val g = LocalGlass.current
    val anim = remember { Animatable(0f) }
    LaunchedEffect(percent) { anim.animateTo(percent / 100f, tween(1100, easing = FastOutSlowInEasing)) }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(ringSize), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(ringSize)) {
                val stroke = 8.dp.toPx()
                val inset = stroke / 2
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(g.track, -90f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                drawArc(
                    Brush.sweepGradient(listOf(color.copy(alpha = 0.55f), color, color.copy(alpha = 0.55f))),
                    -90f, 360f * anim.value, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
            Text("${(anim.value * 100).toInt()}%", color = g.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(6.dp))
        Text(label, color = g.secondary, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
    }
}

@Composable
fun StatRow(label: String, value: String, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    Row(modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = g.secondary, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(value, color = g.text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}
