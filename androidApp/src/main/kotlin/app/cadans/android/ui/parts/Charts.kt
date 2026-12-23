package app.cadans.android.ui.parts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.cadans.android.ui.Figure
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.text.T
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** One point of a chart. [x] places it, [label] names it. A null [value] is a gap, not a zero. */
data class Point(val x: Double, val label: String, val value: Double?)

data class Reference(val value: Double, val label: String)

private data class Ink(val mark: Color, val faint: Color, val pop: Color, val grid: Color, val text: Color, val labels: TextStyle)

@Composable
private fun ink() = LocalGround.current.let { Ink(it.mark, it.panel, it.pop, it.rule, it.quiet, MaterialTheme.typography.labelSmall.copy(color = it.quiet)) }

/** Round steps that cover the data: 0, 50, 100 instead of 0, 37, 74. */
internal fun ticks(low: Double, high: Double, count: Int = 3): List<Double> {
    if (high <= low) return listOf(low, low + 1)
    val raw = (high - low) / count
    val power = 10.0.pow(floor(log10(raw)))
    val step = listOf(1.0, 2.0, 2.5, 5.0, 10.0).first { it * power >= raw } * power
    val first = floor(low / step) * step
    return generateSequence(first) { it + step }.takeWhile { it < high + step * 0.999 }.toList()
}

/**
 * A chart of one series that draws itself. Touching or dragging picks a point, whose value is shown above the plot.
 * A screen reader hears the summary and can step through the points.
 */
@Composable
fun Chart(
    points: List<Point>,
    format: (Double) -> String,
    title: String,
    modifier: Modifier = Modifier,
    bars: Boolean = false,
    fromZero: Boolean = bars,
    reference: Reference? = null,
    caption: String? = null,
) {
    val known = points.indices.filter { points[it].value != null }
    if (known.isEmpty()) return
    var picked by remember(points) { mutableIntStateOf(known.last()) }
    val ink = ink()
    val measurer = rememberTextMeasurer()
    val shown = points[picked]
    val grown = rememberGrowth(points)
    val haptics = LocalHapticFeedback.current
    val t = LocalTexts.current
    fun step(by: Int): Boolean {
        val next = known.getOrNull(known.indexOf(picked) + by) ?: return false
        picked = next
        return true
    }
    Column(
        modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = listOfNotNull(title, caption, reference?.let { "${it.label}: ${format(it.value)}" }).joinToString(". ")
            stateDescription = "${shown.label}: ${shown.value?.let(format) ?: t[T.UnknownValue]}"
            customActions = listOf(CustomAccessibilityAction(t[T.Previous]) { step(-1) }, CustomAccessibilityAction(t[T.Continue]) { step(1) })
        },
    ) {
        Rolling(shown.value?.let(format) ?: "–", Figure.large)
        Quiet(shown.label)
        reference?.let {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(22.dp, 2.dp)) { dashes(ink.text, size.height / 2, size.width) }
                Quiet(it.label, Modifier.padding(start = 8.dp))
            }
        }
        var width by remember { mutableStateOf(1f) }
        fun pick(x: Float) {
            val target = points.first().x + (x / width) * (points.last().x - points.first().x)
            val near = if (bars) known.minBy { abs((it + 0.5f) / points.size * width - x) } else known.minBy { abs(points[it].x - target) }
            if (near != picked) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            picked = near
        }
        Canvas(
            Modifier.fillMaxWidth().height(220.dp).padding(top = 16.dp).picks(points) { x, whole ->
                width = whole - AXIS.toPx()
                pick(x)
            },
        ) {
            val values = known.map { points[it].value!! } + listOfNotNull(reference?.value)
            val scale = ticks(if (fromZero) 0.0 else values.min(), values.max())
            plot(points, known, picked, grown(), ink, measurer, scale, bars, reference, format)
        }
    }
}

/** Tells where a finger is on a chart, from the left, and how wide the chart is. */
fun Modifier.picks(key: Any?, onPick: Density.(x: Float, width: Float) -> Unit): Modifier = pointerInput(key) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        onPick(down.position.x, size.width.toFloat())
        var dragging = false
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            val moved = change.position - down.position
            // Sideways belongs to the chart, up and down to the page.
            if (!dragging && abs(moved.x) > viewConfiguration.touchSlop && abs(moved.x) > abs(moved.y)) dragging = true
            if (dragging) {
                change.consume()
                onPick(change.position.x, size.width.toFloat())
            }
        }
    }
}

private val AXIS = 44.dp
private val FOOT = 20.dp

private fun DrawScope.dashes(color: Color, y: Float, width: Float) =
    drawLine(color, Offset(0f, y), Offset(width, y), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))

private fun DrawScope.plot(
    points: List<Point>, known: List<Int>, picked: Int, grown: Float, ink: Ink, measurer: TextMeasurer,
    scale: List<Double>, bars: Boolean, reference: Reference?, format: (Double) -> String,
) {
    val width = size.width - AXIS.toPx()
    val height = size.height - FOOT.toPx()
    val low = scale.first()
    val high = scale.last()
    fun y(value: Double) = (height - (value - low) / (high - low) * height).toFloat()
    val firstX = points.first().x
    val span = (points.last().x - firstX).takeIf { it > 0 } ?: 1.0
    val inset = 9.dp.toPx()
    fun x(i: Int) = if (bars) (i + 0.5f) / points.size * width else inset + ((points[i].x - firstX) / span * (width - 2 * inset)).toFloat()

    scale.forEach { tick ->
        drawLine(ink.grid, Offset(0f, y(tick)), Offset(width, y(tick)), 1.dp.toPx())
        val text = measurer.measure(format(tick).substringBefore(' '), ink.labels)
        drawText(text, topLeft = Offset(size.width - text.size.width, (y(tick) - text.size.height / 2f).coerceAtLeast(0f)))
    }

    if (bars) {
        val thick = minOf(34.dp.toPx(), width / points.size * 0.74f).coerceAtLeast(2.dp.toPx())
        known.forEach { i ->
            val tall = (height - y(points[i].value!!)) * grown
            if (tall < 0.5f) return@forEach
            val box = Rect(Offset(x(i) - thick / 2, height - tall), Size(thick, tall))
            val round = CornerRadius(minOf(thick / 2, tall / 2))
            drawPath(Path().apply { addRoundRect(RoundRect(box, round)) }, if (i == picked) ink.pop else ink.mark)
        }
    } else {
        val spot = Offset(x(picked), y(points[picked].value!!))
        drawLine(ink.grid, Offset(spot.x, 0f), Offset(spot.x, height), 2.dp.toPx())
        if (known.size > 1) drawLineTo(known.map { Offset(x(it), y(points[it].value!!)) }, grown, ink.mark, 5.dp.toPx())
        val pop = grown.coerceIn(0f, 1.2f)
        drawCircle(ink.mark, 11.dp.toPx() * pop, spot)
        drawCircle(ink.pop, 6.dp.toPx() * pop, spot)
    }
    reference?.let { dashes(ink.text, y(it.value), width) }
    // Names only where they fit: the ends and, with room, a few between.
    val room = (width / 72.dp.toPx()).roundToInt().coerceIn(2, points.size.coerceAtLeast(2))
    val every = ceil((points.size - 1).toDouble() / (room - 1)).toInt().coerceAtLeast(1)
    val wanted = if (bars && points.size <= 8) points.indices.toList() else points.indices.filter { it % every == 0 || it == points.lastIndex }
    var end = -1f
    wanted.forEach { i ->
        val text = measurer.measure(points[i].label, ink.labels, maxLines = 1)
        val left = (x(i) - text.size.width / 2f).coerceIn(0f, (width - text.size.width).coerceAtLeast(0f))
        if (left > end) {
            drawText(text, topLeft = Offset(left, height + 5.dp.toPx()))
            end = left + text.size.width + 4.dp.toPx()
        }
    }
}
