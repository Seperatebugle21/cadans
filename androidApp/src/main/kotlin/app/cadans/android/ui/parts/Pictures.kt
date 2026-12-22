package app.cadans.android.ui.parts

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalReducedMotion
import app.cadans.android.ui.LocalTexts
import app.cadans.app.DayValue
import app.cadans.text.T
import kotlinx.datetime.LocalDate
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// Every picture shows something real: the plates that are on the bar, how full the day's plate is, how high the water stands.

@Composable
fun animated(value: Double): Float {
    val shown by animateFloatAsState(value.coerceIn(0.0, 1.0).toFloat(), if (LocalReducedMotion.current) snap() else settle(), label = "share")
    return shown
}

private val plateSizes = mapOf(25.0 to 1f, 20.0 to 0.96f, 15.0 to 0.82f, 10.0 to 0.68f, 5.0 to 0.52f, 2.5 to 0.42f, 1.25 to 0.34f)

/** A bar with these plates on each side, slid on one after the other. */
@Composable
fun Barbell(plates: List<Double>, modifier: Modifier = Modifier, color: Color = LocalGround.current.ink) {
    val grown = rememberGrowth(plates)
    Canvas(modifier.aspectRatio(2f)) {
        val middle = size.height / 2
        val part = grown()
        val thick = size.width * 0.07f
        drawLine(color, Offset(size.width * 0.02f, middle), Offset(size.width * 0.98f, middle), size.height * 0.06f, StrokeCap.Round)
        plates.take(5).forEachIndexed { i, kg ->
            val tall = size.height * (plateSizes[kg] ?: 0.5f)
            for (side in listOf(-1, 1)) {
                val rest = size.width / 2 + side * (size.width * 0.23f + i * thick * 1.18f)
                val x = rest + side * (1 - part) * size.width * (0.2f + i * 0.08f)
                drawRoundRect(color, Offset(x - thick / 2, middle - tall / 2), Size(thick, tall), CornerRadius(thick / 2))
            }
        }
    }
}

/** The day's plate: it fills up as the goal comes closer. */
@Composable
fun Ring(share: Double, label: String, modifier: Modifier = Modifier, line: Dp = 26.dp, color: Color = LocalGround.current.mark, track: Color = LocalGround.current.panel, inside: @Composable BoxScope.() -> Unit = {}) {
    val shown = animated(share)
    val grown = rememberGrowth()
    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics { contentDescription = label }) {
            val width = line.toPx()
            val corner = Offset(width / 2, width / 2)
            val box = Size(size.width - width, size.height - width)
            drawArc(track, 0f, 360f, false, corner, box, style = Stroke(width))
            val sweep = 360f * shown * grown()
            if (shown > 0.001f) drawArc(color, -90f, sweep.coerceIn(0.1f, 360f), false, corner, box, style = Stroke(width, cap = StrokeCap.Round))
        }
        inside()
    }
}

/** Food on a plate, for the card on Today. */
@Composable
fun FoodPlate(share: Double, modifier: Modifier = Modifier) {
    val ground = LocalGround.current
    val grown = rememberGrowth()
    val full = animated(share)
    Canvas(modifier.aspectRatio(1f)) {
        val r = size.minDimension / 2
        val pop = grown()
        drawCircle(if (ground.dark) ground.panel else Color.White, r * pop.coerceAtLeast(0f))
        drawCircle(Color(0xFFFF6540), r * 0.36f * pop.coerceAtLeast(0f), Offset(center.x - r * 0.32f, center.y - r * 0.28f))
        drawCircle(Color(0xFF2FBF71), r * 0.2f * pop.coerceAtLeast(0f), Offset(center.x - r * 0.12f, center.y + r * 0.42f))
        drawArc(ground.ink, 150f, 180f * pop, true, Offset(center.x + r * 0.02f, center.y - r * 0.3f), Size(r * 0.74f, r * 0.74f))
        drawArc(ground.mark, -90f, 360f * full * pop, false, Offset(r * 0.06f, r * 0.06f), Size(r * 1.88f, r * 1.88f), style = Stroke(r * 0.12f, cap = StrokeCap.Round))
    }
}

/** The moon stands as high as the night was long. */
@Composable
fun Moon(share: Double, modifier: Modifier = Modifier) {
    val ground = LocalGround.current
    val grown = rememberGrowth()
    val high = animated(share)
    val drift = rememberDrift(9000)
    Canvas(modifier.aspectRatio(1.3f)) {
        val r = size.height * 0.3f
        val sea = size.height * 0.72f
        val y = sea + r - (r * 2.2f + (sea - r * 2.2f) * 0.2f) * (0.35f + 0.65f * high) * grown()
        drawCircle(ground.pop, r, Offset(size.width * 0.56f, y))
        drawPath(wave(size.width, size.height, sea, size.height * 0.05f, drift()), ground.field)
        drawPath(crest(size.width, sea, size.height * 0.05f, drift()), ground.ink, style = Stroke(size.height * 0.055f, cap = StrokeCap.Round))
    }
}

/** Two people, and how far each of them is. */
@Composable
fun Together(mine: Double, theirs: Double, modifier: Modifier = Modifier) {
    val ground = LocalGround.current
    val grown = rememberGrowth()
    val a = animated(mine)
    val b = animated(theirs)
    Canvas(modifier.aspectRatio(1.62f)) {
        val r = size.height * 0.5f
        val apart = r * 0.62f * grown()
        for ((share, x, color) in listOf(Triple(a, center.x - apart, ground.ink), Triple(b, center.x + apart, if (ground.dark) ground.pop else Color.White))) {
            drawCircle(color.copy(alpha = 0.28f), r, Offset(x, center.y))
            drawCircle(color.copy(alpha = 0.88f), r * (0.3f + 0.7f * share), Offset(x, center.y))
        }
    }
}

/** A face that smiles as much as the mood of the day, from 1 to 5. */
@Composable
fun Face(mood: Int, modifier: Modifier = Modifier) {
    val ground = LocalGround.current
    val grown = rememberGrowth()
    val smile = animated((mood - 1) / 4.0)
    Canvas(modifier.aspectRatio(1f)) {
        val r = size.minDimension / 2
        val line = Stroke(r * 0.13f, cap = StrokeCap.Round)
        drawCircle(ground.pop, r * grown().coerceAtLeast(0f))
        for (side in listOf(-1, 1)) drawCircle(ground.onPop.takeIf { ground.dark } ?: ground.ink, r * 0.1f, Offset(center.x + side * r * 0.34f, center.y - r * 0.2f))
        val bend = (smile - 0.3f) * r * 0.6f * grown()
        val mouth = Path().apply {
            moveTo(center.x - r * 0.42f, center.y + r * 0.28f)
            quadraticTo(center.x, center.y + r * 0.28f + bend * 1.6f, center.x + r * 0.42f, center.y + r * 0.28f)
        }
        drawPath(mouth, ground.onPop.takeIf { ground.dark } ?: ground.ink, style = line)
    }
}

/** A few days next to each other, without numbers. The last one stands out. */
@Composable
fun Bars(values: List<Double>, modifier: Modifier = Modifier) {
    val ground = LocalGround.current
    val grown = rememberGrowth(values)
    val top = values.maxOrNull()?.takeIf { it > 0 } ?: return
    Canvas(modifier.aspectRatio(1.3f)) {
        val step = size.width / values.size
        values.forEachIndexed { i, value ->
            val tall = (size.height * (value / top).toFloat() * grown()).coerceAtLeast(step * 0.3f)
            drawRoundRect(if (i == values.lastIndex) ground.pop else ground.mark, Offset(i * step + step * 0.13f, size.height - tall), Size(step * 0.74f, tall), CornerRadius(step * 0.37f))
        }
    }
}

private fun crest(width: Float, level: Float, high: Float, drift: Float) = Path().apply {
    for (i in 0..40) {
        val x = width * i / 40
        val y = level + sin((i / 40f * 1.5f + drift) * 2 * PI).toFloat() * high
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
}

private fun wave(width: Float, height: Float, level: Float, high: Float, drift: Float) = crest(width, level, high, drift).apply {
    lineTo(width, height)
    lineTo(0f, height)
    close()
}

/** Colour that rises from below like water, up to [share] of the height. */
@Composable
fun Modifier.rising(share: Double, color: Color): Modifier {
    val level = animated(share)
    val drift = rememberDrift(keys = arrayOf(share))
    return drawBehind {
        if (level <= 0.001f) return@drawBehind
        // Full means full: the crest leaves the top when everything is done.
        val high = 10.dp.toPx()
        drawPath(wave(size.width, size.height, size.height * (1 - level) - high * (2 * level - 1), high, drift()), color)
    }
}

/** One upright glass for each amount. They fill up from below. */
@Composable
fun Tubes(items: List<Tube>, modifier: Modifier = Modifier) {
    val ground = LocalGround.current
    val ink = if (ground.dark) ground.onPop else Color(0xFF210600)
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
        items.forEachIndexed { index, tube ->
            val level = animated(tube.share ?: 0.0)
            val grown = rememberGrowth(order = index)
            Box(
                Modifier.weight(1f).heightIn(min = 180.dp).clip(RoundedCornerShape(30.dp)).background(ground.panel).drawBehind {
                    val high = size.height * (level * grown()).coerceIn(0f, 1f)
                    if (high > 1f) drawRoundRect(ground.pop, Offset(0f, size.height - high), Size(size.width, high + 30.dp.toPx()), CornerRadius(26.dp.toPx()))
                }.clearAndSetSemantics { contentDescription = tube.spoken },
            ) {
                val full = level > 0.86f
                Fitted(tube.name, Modifier.align(Alignment.TopStart).padding(14.dp, 16.dp), MaterialTheme.typography.labelLarge, if (full) ink else ground.ink)
                Column(Modifier.align(Alignment.BottomStart).padding(14.dp, 16.dp)) {
                    val low = level > 0.34f
                    Text(tube.amount, color = if (low) ink else ground.ink, style = MaterialTheme.typography.titleLarge, maxLines = 1, softWrap = false)
                    tube.goal?.let { Text(it, color = if (level > 0.16f) ink.copy(alpha = 0.72f) else ground.quiet, style = MaterialTheme.typography.bodyMedium) }
                }
            }
        }
    }
}

data class Tube(val name: String, val amount: String, val goal: String?, val share: Double?, val spoken: String)

/** The week as a rhythm: one bar a day, as tall as the time spent moving. Today stands out. */
@Composable
fun WeekRhythm(days: List<DayValue>, today: LocalDate, modifier: Modifier = Modifier, height: Dp = 124.dp) {
    val t = LocalTexts.current
    val ground = LocalGround.current
    val top = days.maxOf { it.value }.coerceAtLeast(45.0)
    val spoken = days.filter { it.value > 0 }.joinToString { "${t.weekday(it.day)} ${t.duration(it.value.toInt())}" }.ifEmpty { t[T.NothingLoggedYet] }
    Row(modifier.widthIn(max = 460.dp).fillMaxWidth().clearAndSetSemantics { contentDescription = spoken }, Arrangement.spacedBy(8.dp), Alignment.Bottom) {
        days.forEachIndexed { index, day ->
            val now = day.day == today
            val grown = rememberGrowth(day.value, order = index)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.fillMaxWidth().height(height).drawBehind {
                        val share = if (day.value > 0) (0.24 + 0.76 * day.value / top).toFloat() else 0.2f
                        val tall = (size.height * share * grown()).coerceAtLeast(6.dp.toPx())
                        val color = if (now) ground.pop else if (day.value > 0) ground.mark else ground.panel
                        drawRoundRect(color, Offset(0f, size.height - tall), Size(size.width, tall), CornerRadius(size.width / 2))
                    },
                )
                Text(t.weekdayLetters()[index], Modifier.padding(top = 8.dp), color = if (now) ground.ink else ground.quiet, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
            }
        }
    }
}

/** A small line that draws itself, without numbers. */
@Composable
fun Spark(values: List<Double>, modifier: Modifier = Modifier, color: Color = LocalGround.current.mark) {
    if (values.size < 2) return
    val grown = rememberGrowth(values.size)
    Canvas(modifier.fillMaxWidth().clearAndSetSemantics { }) {
        val low = values.min()
        val span = (values.max() - low).takeIf { it > 0 } ?: 1.0
        val inset = 6.dp.toPx()
        val points = values.mapIndexed { i, v -> Offset(inset + (size.width - 2 * inset) * i / (values.size - 1), (inset + (size.height - 2 * inset) * (1 - (v - low) / span)).toFloat()) }
        drawLineTo(points, grown(), color, 6.dp.toPx())
    }
}

/** The first [part] of a smooth line through [points], with a dot at its end. */
fun DrawScope.drawLineTo(points: List<Offset>, part: Float, color: Color, width: Float, dot: Color? = null) {
    val whole = smooth(points)
    val measure = androidx.compose.ui.graphics.PathMeasure().apply { setPath(whole, false) }
    val drawn = Path()
    val end = measure.length * part.coerceIn(0f, 1f)
    measure.getSegment(0f, end, drawn, true)
    drawPath(drawn, color, style = Stroke(width, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    if (dot != null && end > 0) drawCircle(dot, width * 1.5f, measure.getPosition(end))
}

/** Curves that never go beyond the points themselves, so the line shows no value that was not there. */
fun smooth(points: List<Offset>) = Path().apply {
    if (points.isEmpty()) return@apply
    moveTo(points[0].x, points[0].y)
    for (i in 1..points.lastIndex) {
        val a = points[i - 1]
        val b = points[i]
        val half = (b.x - a.x) / 2
        cubicTo(a.x + half, a.y, b.x - half, b.y, b.x, b.y)
    }
}

/** How far along something is. Beyond the goal the bar simply stays full; the text says by how much. */
@Composable
fun Meter(value: Double, goal: Double, label: String, modifier: Modifier = Modifier, color: Color = LocalGround.current.mark) {
    val share = if (goal > 0) (value / goal).coerceIn(0.0, 1.0) else 0.0
    val shown = animated(share)
    val grown = rememberGrowth()
    BoxWithConstraints(
        modifier.fillMaxWidth().height(16.dp).clip(CircleShape).background(LocalGround.current.panel).clearAndSetSemantics {
            contentDescription = label
            this[androidx.compose.ui.semantics.SemanticsProperties.ProgressBarRangeInfo] = androidx.compose.ui.semantics.ProgressBarRangeInfo(share.toFloat(), 0f..1f)
        },
    ) {
        val width = maxWidth
        if (share > 0) Box(Modifier.fillMaxSize().offset { androidx.compose.ui.unit.IntOffset((-(1 - (shown * grown()).coerceIn(0f, 1f)) * width.toPx()).toInt(), 0) }.fillMaxHeight().background(color, CircleShape))
    }
}
