package app.cadans.android.ui.health

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.contracts.ExerciseRouteRequestContract
import app.cadans.android.platform.HealthReader
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.coach.CoachSays
import app.cadans.android.ui.live
import app.cadans.android.ui.parts.Chart
import app.cadans.android.ui.parts.Fitted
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
import app.cadans.android.ui.parts.rememberGrowth
import app.cadans.health.ActivityReport
import app.cadans.health.ActivityTrack
import app.cadans.health.Vital
import app.cadans.model.DataSource
import app.cadans.text.ChartScale
import app.cadans.text.T
import app.cadans.text.Texts
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A way, a heart and steps that a test gives, because there is no Health Connect in a test. */
val LocalTrack = staticCompositionLocalOf<ActivityTrack?> { null }

/** Everything about one activity: the way, what the coach thinks of it, the figures, and how speed, height and heart went. */
@Composable
fun ActivityScreen(go: Navigator, id: String) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val context = LocalContext.current
    val given = LocalTrack.current
    // Only as long as this page is open. A way tells where somebody lives, so the app keeps it nowhere.
    var track by remember { mutableStateOf(given) }
    var asks by remember { mutableStateOf(false) }
    val data = live(id to track) { core -> listOfNotNull(core.health.activity(id)?.let { core.health.activityReport(it, track) }?.let { it to core.talk.activity(it) }) }
    val reader = remember { HealthReader(context, core.store.now) }

    suspend fun look() {
        if (given != null || reader.status != HealthReader.Status.Ready) return
        try {
            val found = withContext(Dispatchers.IO) { core.health.activity(id)?.let { reader.track(it) } }
            track = found?.track?.takeUnless { it.isEmpty }
            asks = found?.asks == true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Health Connect can be busy, updating or no longer have this activity. The page then shows what the app knows.
        }
    }
    LaunchedEffect(id) { look() }
    val ask = rememberLauncherForActivityResult(ExerciseRouteRequestContract()) { route ->
        if (route != null) {
            track = ActivityTrack(HealthReader.points(route), track?.beats.orEmpty(), track?.steps)
            asks = false
        }
    }
    val report = data?.firstOrNull()?.first
    Screen(report?.let { t.of(it.activity.type) } ?: t[T.Activities], go::back, actions = {
        report?.activity?.let { activity ->
            Trash(t.of(activity.type)) {
                core.health.deleteActivity(activity.id)
                go.back()
            }
        }
    }) {
        val (_, note) = (data ?: return@Screen).firstOrNull() ?: return@Screen item { Quiet(t[T.ActivitiesEmpty]) }
        val activity = report!!.activity
        item {
            Column(Modifier.padding(bottom = 8.dp), Arrangement.spacedBy(4.dp)) {
                Headline(t.headline(report))
                Quiet("${t.relative(activity.day)} · ${t.time(activity.startMs)} · ${t.of(activity.source)}")
            }
        }
        if (report.route.size > 1) item { RouteMap(report.route, "${t[T.MapOfWay]}. ${t.of(activity.type)}", Modifier.padding(vertical = 8.dp)) }
        if (note != null) item { CoachSays(note, Modifier.padding(vertical = 8.dp)) }
        item {
            Column(Modifier.padding(top = 8.dp)) {
                t.measures(report).forEachIndexed { i, (label, value) ->
                    if (i > 0) Rule()
                    Line(label, value)
                }
            }
        }
        if (activity.note.isNotEmpty()) item { Section(t[T.NoteLabel]) { Text(activity.note) } }
        if (report.laps.size > 1) item { Section(t[T.LapsTitle]) { Laps(report) } }
        charts(report, t)
        if (report.zones.isNotEmpty()) item {
            Section(t[T.ZonesTitle]) {
                report.zones.asReversed().forEach { zone ->
                    Column(Modifier.padding(vertical = 8.dp).semantics(mergeDescendants = true) { }, Arrangement.spacedBy(6.dp)) {
                        Row {
                            Text(t.name(zone), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                            Text(t.percent(zone.share * 100), style = MaterialTheme.typography.titleMedium)
                        }
                        Meter(zone.share, 1.0, "")
                        Quiet(t.about(zone))
                    }
                }
                Quiet(t[T.ZonesNote])
            }
        }
        item {
            Column(Modifier.padding(vertical = 12.dp), Arrangement.spacedBy(10.dp)) {
                if (asks) SoftButton({ activity.externalId?.let(ask::launch) }) { Text(t[T.TrackRead]) }
                else if (activity.source == DataSource.HealthConnect) ReadMore(T.TrackRead, track == null) { look() }
                if (track == null) Quiet(t[if (activity.source == DataSource.Manual) T.TrackManual else T.TrackNone])
            }
        }
    }
}

private fun LazyListScope.charts(report: ActivityReport, t: Texts) {
    val way = report.along
    if (way.any { it.metresPerSecond != null }) item {
        Section(t[T.SpeedTitle]) { Chart(way.map { Point(it.metres, t.distance(it.metres), it.metresPerSecond) }, { t.pace(report.activity.type, it) }, t[T.SpeedTitle], scale = ChartScale.Tenths) }
    }
    if (way.any { it.altitudeM != null } && (report.ascentM ?: 0) >= 10) item {
        Section(t[T.HeightTitle]) { Chart(way.map { Point(it.metres, t.distance(it.metres), it.altitudeM) }, { "${t.number(it)} m" }, t[T.HeightTitle]) }
    }
    if (report.beats.size > 2) item {
        Section(t[T.AverageHeart]) { Chart(report.beats.map { Point(it.atMs / 60_000.0, t.time(it.atMs), it.beats?.toDouble()) }, { t.vital(Vital.HeartAverage, it) }, t[T.AverageHeart]) }
    }
}

/** Every kilometre as a bar: the longer, the faster. The fastest one stands out. */
@Composable
private fun Laps(report: ActivityReport) {
    val t = LocalTexts.current
    val ground = LocalGround.current
    val fastest = report.laps.maxOf { it.metresPerSecond }
    // A short piece at the end is often a sprint, so it does not count as the fastest.
    val best = report.laps.filter { it.whole }.maxByOrNull { it.metresPerSecond }?.number
    val grown = rememberGrowth(report.activity.id)
    report.laps.forEach { lap ->
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(vertical = 3.dp).semantics(mergeDescendants = true) { }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Fitted(t.name(lap, report), Modifier.width(56.dp), MaterialTheme.typography.bodyMedium)
            Canvas(Modifier.weight(1f).height(26.dp)) {
                val long = (size.width * (lap.metresPerSecond / fastest).toFloat() * grown()).coerceAtLeast(size.height)
                drawRoundRect(if (lap.number == best) ground.pop else ground.mark, size = Size(long, size.height), cornerRadius = CornerRadius(size.height / 2))
            }
            Column(Modifier.width(128.dp), horizontalAlignment = Alignment.End) {
                Text(t.pace(report.activity.type, lap.metresPerSecond), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End)
                val more = t.about(lap)
                if (more.isNotEmpty()) Quiet(more, align = TextAlign.End)
            }
        }
    }
}
