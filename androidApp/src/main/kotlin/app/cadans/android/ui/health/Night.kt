package app.cadans.android.ui.health

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import app.cadans.android.platform.HealthReader
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalDevice
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.coach.CoachSays
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Chart
import app.cadans.android.ui.parts.Headline
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.Meter
import app.cadans.android.ui.parts.Point
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.Trash
import app.cadans.android.ui.parts.picks
import app.cadans.android.ui.parts.rememberGrowth
import app.cadans.health.NightReport
import app.cadans.health.Phase
import app.cadans.health.PhaseSpan
import app.cadans.health.Vital
import app.cadans.model.DataSource
import app.cadans.text.T
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate

/** Everything about one night: the phases, the heart, and what else a watch measured, next to what is usual for this person. */
@Composable
fun NightScreen(go: Navigator, day: LocalDate) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val data = live(day) { core -> listOfNotNull(core.health.nightReport(day)?.let { it to core.talk.night(it) }) }
    Screen(t.nightOf(day), go::back, actions = {
        val night = data?.firstOrNull()?.first?.night
        if (night?.source == DataSource.Manual) Trash(t.duration(night.asleepMinutes)) { core.health.deleteNight(night) }
    }) {
        val (report, note) = (data ?: return@Screen).firstOrNull() ?: return@Screen item { Quiet(t[T.SleepEmpty]) }
        item { Column { NightHead(report) } }
        if (note != null) item { CoachSays(note, Modifier.padding(vertical = 12.dp)) }
        if (report.spans.isNotEmpty()) item { Section(t[T.NightPhases]) { PhaseChart(report) } }
        else if (report.parts.isEmpty()) item { Quiet(t[T.NightNoPhases], Modifier.padding(top = 16.dp)) }
        if (report.parts.isNotEmpty()) item {
            Column {
                report.parts.forEach { part ->
                    Column(Modifier.padding(vertical = 10.dp).semantics(mergeDescendants = true) { }, Arrangement.spacedBy(6.dp)) {
                        Row {
                            Text(t.of(part.phase), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                            Text(t.duration(part.minutes), style = MaterialTheme.typography.titleMedium)
                        }
                        Meter(part.share, 1.0, "")
                        Quiet(t.about(part))
                    }
                }
                Quiet(t[T.StagesNote])
            }
        }
        item {
            Column(Modifier.padding(top = 12.dp)) {
                t.figures(report).forEachIndexed { i, (label, value) ->
                    if (i > 0) Rule()
                    Line(label, value)
                }
            }
        }
        if (report.heart.count { it.beats != null } > 2) item {
            Section(t[T.NightHeart]) { Chart(report.heart.map { Point(it.atMs / 60_000.0, t.time(it.atMs), it.beats?.toDouble()) }, { t.vital(Vital.HeartAverage, it) }, t[T.NightHeart]) }
        }
        item {
            Section(t[T.NightVitals]) {
                report.vitals.forEachIndexed { i, sign ->
                    if (i > 0) Rule()
                    Line(t.of(sign.vital), t.vital(sign.vital, sign.value), t.about(sign, report))
                }
                Quiet(t[if (report.vitals.isEmpty()) T.NightNoVitals else if (report.vitals.any { it.state != null }) T.VitalsNote else T.VitalsLearning], Modifier.padding(top = 6.dp))
                ReadMore(T.NightRead, report.vitals.isEmpty())
            }
        }
    }
}

/** How long and from when to when, which is also the top of the page about sleep. */
@Composable
fun NightHead(report: NightReport) {
    val t = LocalTexts.current
    val night = report.night
    val goal = t.with(T.GoalValue, t.duration(report.goalMinutes))
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.spacedBy(4.dp)) {
        Headline(t.duration(night.asleepMinutes))
        Quiet("${t.time(night.startMs)} – ${t.time(night.endMs)} · ${t.of(night.source)}")
        Meter(night.asleepMinutes.toDouble(), report.goalMinutes.toDouble(), goal, Modifier.padding(top = 10.dp))
        Quiet(goal)
    }
}

/** Asks for what was not allowed before, and reads the last month again. With [empty] the button also stands there when everything is allowed. */
@Composable
internal fun ReadMore(label: T, empty: Boolean, onRead: suspend () -> Unit = {}) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val device = LocalDevice.current
    val context = LocalContext.current
    val reader = remember { HealthReader(context, core.store.now) }
    if (remember { reader.status } != HealthReader.Status.Ready) return
    val scope = rememberCoroutineScope()
    var asks by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { asks = reader.couldReadNight() }
    val ask = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        device.healthConnected = device.healthConnected || granted.isNotEmpty()
        scope.launch {
            busy = true
            message = try {
                if (withContext(Dispatchers.IO) { reader.update(core) } == 0) t[T.HealthNothingNew] else null
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Health Connect can be busy, updating or without permission. Trying again is always safe.
                t[T.HealthUnavailable]
            }
            onRead()
            asks = reader.couldReadNight()
            busy = false
        }
    }
    if (empty || asks) SoftButton({ ask.launch(reader.wanted()) }, Modifier.padding(top = 10.dp), enabled = !busy) { Text(t[if (busy) T.Loading else label]) }
    message?.let { Text(it, Modifier.padding(top = 8.dp)) }
}

/**
 * The phases of a night from left to right, awake at the top and deep sleep at the bottom. Touching or dragging picks one.
 * A screen reader hears the picked phase and can step through the others.
 */
@Composable
fun PhaseChart(report: NightReport, modifier: Modifier = Modifier) {
    val t = LocalTexts.current
    val ground = LocalGround.current
    val spans = report.spans
    val haptics = LocalHapticFeedback.current
    val measurer = rememberTextMeasurer()
    val grown = rememberGrowth(report.night.id)
    // It starts with the longest piece of deep sleep, or else the longest one of all.
    var picked by remember(report) { mutableIntStateOf(spans.indices.maxBy { spans[it].minutes + if (spans[it].phase == Phase.Deep) 10_000 else 0 }) }
    val now = t.of(spans[picked].phase)
    val start = report.night.startMs
    val whole = (report.night.endMs - start).coerceAtLeast(1).toFloat()
    val names = Phase.entries.map(t::of)
    val small = MaterialTheme.typography.labelSmall.copy(color = ground.quiet)
    val hours = remember(report) { hours(report, t::time) }
    fun pick(index: Int): Boolean {
        if (index !in spans.indices) return false
        if (index != picked) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        picked = index
        return true
    }
    Column(
        modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = (listOf(t[T.NightPhases]) + report.parts.map { "${t.of(it.phase)}: ${t.duration(it.minutes)}" }).joinToString(". ")
            stateDescription = "$now, ${t.at(spans[picked], report)}"
            customActions = listOf(CustomAccessibilityAction(t[T.Previous]) { pick(picked - 1) }, CustomAccessibilityAction(t[T.Continue]) { pick(picked + 1) })
        },
    ) {
        Headline(now, style = MaterialTheme.typography.headlineMedium)
        Quiet(t.at(spans[picked], report))
        // The names stand before the drawing, as wide as the longest one.
        val side = remember(names, small) { names.maxOf { measurer.measure(it, small, maxLines = 1).size.width } }
        Canvas(
            Modifier.fillMaxWidth().height(220.dp).padding(top = 14.dp).picks(report) { x, width ->
                val left = side + SPACE.toPx()
                val at = start + ((x - left) / (width - left) * whole).toLong()
                pick(spans.indices.minBy { maxOf(spans[it].startMs - at, at - spans[it].endMs, 0) })
            },
        ) {
            val left = side + SPACE.toPx()
            val foot = 20.dp.toPx()
            val row = (size.height - foot) / 4
            fun x(ms: Long) = left + (ms - start) / whole * (size.width - left)
            fun middle(phase: Phase) = (phase.ordinal + 0.5f) * row
            names.forEachIndexed { i, name ->
                val text = measurer.measure(name, small, maxLines = 1)
                drawText(text, topLeft = Offset(0f, (i + 0.5f) * row - text.size.height / 2f))
                drawLine(ground.rule, Offset(left, (i + 0.5f) * row), Offset(size.width, (i + 0.5f) * row), 1.dp.toPx())
            }
            hours.forEach { (ms, name) ->
                drawLine(ground.rule, Offset(x(ms), 0f), Offset(x(ms), row * 4), 1.dp.toPx())
                val text = measurer.measure(name, small, maxLines = 1)
                drawText(text, topLeft = Offset((x(ms) - text.size.width / 2f).coerceIn(left, size.width - text.size.width), size.height - foot + 5.dp.toPx()))
            }
            // Uncovers the night from left to right.
            clipRect(right = left + (size.width - left) * grown().coerceAtLeast(0f)) {
                val thick = row * 0.6f
                fun width(span: PhaseSpan) = (x(span.endMs) - x(span.startMs)).coerceAtLeast(2.dp.toPx())
                drawRect(ground.panel, Offset(x(spans[picked].startMs), 0f), Size(width(spans[picked]), row * 4))
                spans.zipWithNext().forEach { (one, next) ->
                    // Only between phases that follow each other. Over a gap nobody knows what happened.
                    if (one.endMs == next.startMs) drawLine(ground.outline, Offset(x(one.endMs), middle(one.phase)), Offset(x(one.endMs), middle(next.phase)), 1.5.dp.toPx())
                }
                spans.forEachIndexed { i, span ->
                    // The deeper, the stronger.
                    val color = if (i == picked) ground.pop else lerp(ground.field, ground.mark, 0.55f + span.phase.ordinal * 0.15f)
                    drawRoundRect(color, Offset(x(span.startMs), middle(span.phase) - thick / 2), Size(width(span), thick), CornerRadius(minOf(5.dp.toPx(), width(span) / 2)))
                }
            }
        }
    }
}

private val SPACE = 10.dp

/** Whole hours on the clock, every second one of them, or every third in a long night. */
private fun hours(report: NightReport, name: (Long) -> String): List<Pair<Long, String>> {
    val hour = 3_600_000L
    // A zone can be half an hour off, so the name of the time tells where an hour starts and not the number.
    val quarter = hour / 4
    val first = generateSequence((report.night.startMs / quarter + 1) * quarter) { it + quarter }.first { name(it).endsWith(":00") && it - report.night.startMs > quarter * 1.6 }
    val every = if (report.minutes > 600) 3 else 2
    return generateSequence(first) { it + every * hour }.takeWhile { it < report.night.endMs - 20 * 60_000 }.map { it to name(it) }.toList()
}
