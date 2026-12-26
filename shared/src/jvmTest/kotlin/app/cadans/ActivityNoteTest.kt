package app.cadans

import app.cadans.health.ActivityJudge
import app.cadans.health.ActivityRemark
import app.cadans.health.ActivityReport
import app.cadans.health.ActivityTrack
import app.cadans.health.Beat
import app.cadans.health.Rating
import app.cadans.health.TrackPoint
import app.cadans.health.Tracks
import app.cadans.model.Activity
import app.cadans.model.ActivityType
import app.cadans.store.SystemNow
import app.cadans.text.Texts
import kotlinx.datetime.LocalDate
import kotlin.math.abs
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ActivityNoteTest {
    private val day = LocalDate(2026, 12, 20)
    private val start = 1_797_000_000_000L
    private val week = 7 * 86_400_000L

    private fun run(id: String, metres: Double?, minutes: Int, ago: Long = 0, beats: Int? = null, type: ActivityType = ActivityType.Running) =
        Activity(id, type, day, start - ago, minutes, metres, averageHeartRate = beats)

    /** Straight to the north, a place every five seconds. [speed] is in metres a second for each kilometre. */
    private fun way(speed: List<Double>, height: (Double) -> Double = { 10.0 }): List<TrackPoint> {
        var metres = 0.0
        var at = start
        return buildList {
            while (metres < speed.size * 1000.0 + 20) {
                add(TrackPoint(at, 51.0 + metres / 111_195.0, 4.4, height(metres)))
                metres += speed[(metres / 1000).toInt().coerceAtMost(speed.lastIndex)] * 5
                at += 5000
            }
        }
    }

    private fun kinds(report: ActivityReport, past: List<Activity> = emptyList(), week: Int? = 60) =
        ActivityJudge.judge(report, past, week).let { note -> note.good.map { it.kind } to note.better.map { it.kind } }

    @Test
    fun aRouteBecomesKilometres() {
        val route = way(listOf(3.0, 3.0, 2.5))
        val report = Tracks.report(run("a", null, 19), ActivityTrack(route, route.map { Beat(it.atMs, 150) }), emptyList(), 30)
        assertEquals(3010.0, assertNotNull(report.metres), 15.0)
        assertEquals(listOf(333, 333, 400), report.laps.take(3).map { it.seconds.let { s -> if (abs(s - 333) <= 4) 333 else if (abs(s - 400) <= 5) 400 else s } })
        assertEquals(List(3) { true to 150 }, report.laps.map { it.whole to it.beats })
        assertEquals(0, report.ascentM)
        assertEquals(61, report.along.size)
        assertEquals(187, Tracks.highestFor(30))
        assertEquals(4, report.zones.single { it.share == 1.0 }.number)
    }

    @Test
    fun aMistakeOfTheSatellitesDoesNotCount() {
        val route = way(listOf(3.0, 3.0)).toMutableList()
        route[50] = route[50].copy(latitude = 52.0)
        assertEquals(2010.0, assertNotNull(Tracks.report(run("a", null, 12), ActivityTrack(route), emptyList(), null).metres), 20.0)
    }

    @Test
    fun standingStillIsNotMoving() {
        val route = way(listOf(3.0, 3.0))
        val half = route.size / 2
        val waited = route.take(half) + List(30) { route[half].copy(atMs = route[half].atMs + it * 5000L + 1) } + route.drop(half + 1).map { it.copy(atMs = it.atMs + 150_000) }
        val report = Tracks.report(run("a", null, 14), ActivityTrack(waited), emptyList(), null)
        assertEquals(670.0, report.movingSeconds!!.toDouble(), 25.0)
    }

    @Test
    fun aClimbCountsAndAFlatRoadDoesNot() {
        val hill = way(listOf(3.0, 3.0, 3.0, 3.0)) { 60 + 60 * sin(it / 4000 * 3.14 * 2 - 1.57) + 1.5 * sin(it) }
        assertEquals(120.0, assertNotNull(Tracks.report(run("a", null, 23), ActivityTrack(hill), emptyList(), null).ascentM).toDouble(), 12.0)
        val flat = way(listOf(3.0, 3.0, 3.0, 3.0)) { 10 + 1.4 * sin(it / 30) }
        assertEquals(0, Tracks.report(run("a", null, 23), ActivityTrack(flat), emptyList(), null).ascentM)
    }

    @Test
    fun theCoachSeesAFastStart() {
        val report = Tracks.report(run("a", null, 34), ActivityTrack(way(listOf(3.6, 3.0, 3.0, 2.9, 2.8, 2.8))), emptyList(), 30)
        val (_, better) = kinds(report)
        assertEquals(listOf(ActivityRemark.FastStart), better)
        assertEquals(Rating.Fair, ActivityJudge.judge(report, emptyList(), 60).rating)
    }

    @Test
    fun theCoachSeesAStrongFinishAndAnEvenPace() {
        assertTrue(ActivityRemark.StrongFinish in kinds(Tracks.report(run("a", null, 33), ActivityTrack(way(listOf(2.9, 2.9, 3.0, 3.1, 3.1, 3.2))), emptyList(), 30)).first)
        assertTrue(ActivityRemark.EvenPace in kinds(Tracks.report(run("a", null, 33), ActivityTrack(way(listOf(3.0, 3.0, 3.0, 3.0))), emptyList(), 30)).first)
    }

    @Test
    fun itComparesWithTheSamePersonAndTheSameKind() {
        val past = List(4) { run("p$it", 5000.0, 30, (it + 1) * week, beats = 150) } + run("ride", 60_000.0, 150, week, type = ActivityType.Cycling)
        val farther = Tracks.report(run("a", 8000.0, 49, beats = 151), null, past, 30)
        assertEquals(ActivityRemark.Longest, kinds(farther, past).first.first())
        assertEquals(listOf(ActivityRemark.BigStep), kinds(farther, past).second)
        val quicker = ActivityJudge.judge(Tracks.report(run("a", 5000.0, 27, beats = 150), null, past, 30), past, 60)
        assertEquals(ActivityRemark.Fastest, quicker.good.first().kind)
        assertTrue(quicker.strong)
        val tired = kinds(Tracks.report(run("a", 5000.0, 34, beats = 162), null, past, 30), past)
        assertEquals(listOf(ActivityRemark.Tired), tired.second)
        assertNull(Tracks.report(run("a", 5000.0, 27), null, past.take(2), 30).usual)
    }

    @Test
    fun withoutAnythingMeasuredThereIsStillSomethingGood() {
        val report = Tracks.report(run("a", null, 12, type = ActivityType.Racket), null, emptyList(), null)
        assertEquals(listOf(ActivityRemark.Moved) to emptyList(), kinds(report))
        assertTrue(report.route.isEmpty() && report.zones.isEmpty() && report.along.isEmpty() && report.metresPerSecond == null)
    }

    /** Nobody measures how far a strength training goes. */
    @Test
    fun aTrainingWithoutADistanceIsComparedWithTheOnesBefore() {
        val past = List(4) { run("p$it", null, 40, (it + 1) * week, beats = 110, type = ActivityType.Gym) }
        assertEquals(ActivityRemark.LongestTime, kinds(Tracks.report(run("a", null, 60, beats = 112, type = ActivityType.Gym), null, past, 30), past).first.first())
        assertEquals(listOf(ActivityRemark.GoodTime) to emptyList(), kinds(Tracks.report(run("a", null, 40, type = ActivityType.Gym), null, past.take(1), 30), past.take(1)))
    }

    /** Whatever a watch, another app or somebody themselves put in, the page about it has to open. */
    @Test
    fun everyKindOfActivityHasAPage() {
        val texts = Texts.SUPPORTED.map { Texts(it, SystemNow) }
        val route = way(listOf(3.0, 3.0, 2.8, 3.1))
        val heart = List(200) { Beat(start + it * 15_000L, 90 + it % 70) }
        val tracks = listOf(null, ActivityTrack(), ActivityTrack(beats = heart), ActivityTrack(beats = heart.take(1)), ActivityTrack(route), ActivityTrack(route.take(1)), ActivityTrack(route, heart, 4000, 35.0), ActivityTrack(steps = 0, ascentM = 0.0))
        val distances = listOf(null, 0.0, 40.0, 300.0, 5000.0)
        var pages = 0
        for (type in ActivityType.entries) {
            val pasts = distances.map { far -> List(4) { run("p$it", far, 1 + it * 20, (it + 1) * week, 120.takeIf { _ -> it % 2 == 0 }, type) } }
            for (past in listOf(emptyList<Activity>(), pasts.first().take(1), pasts.flatMap { it.take(1) }) + pasts) for (far in distances) for (minutes in listOf(1, 22, 200)) for (track in tracks) for (age in listOf(null, 30)) {
                val activity = run("a", far, minutes, type = type)
                val report = Tracks.report(activity, track, past, age)
                val note = ActivityJudge.judge(report, past, if (age == null) null else 200)
                val t = texts[pages++ % texts.size]
                val said = listOf(t.title(note), t.headline(report)) + (note.good + note.better).map { t.about(it, report) } + t.measures(report).flatMap { listOf(it.first, it.second) } +
                    report.laps.map { t.name(it, report) + t.pace(type, it.metresPerSecond) + t.about(it) } + report.zones.map { t.name(it) + t.about(it) }
                assertTrue(said.none { it.isBlank() || '{' in it || "NaN" in it } && note.good.isNotEmpty(), "$type, $far m in $minutes min: $said")
            }
        }
        assertTrue(pages > 20_000)
    }

    @Test
    fun everyRemarkHasItsWordsInEveryLanguage() {
        val report = Tracks.report(run("a", 5000.0, 27), null, emptyList(), 30)
        for (language in Texts.SUPPORTED) {
            val t = Texts(language, SystemNow)
            ActivityRemark.entries.forEach { kind ->
                val line = t.about(app.cadans.health.ActivityLine(kind, 3.0, 2.0), report)
                assertFalse('{' in line || line.isBlank(), "$language $kind: $line")
            }
            app.cadans.health.NightRemark.entries.forEach { kind ->
                val line = t.about(app.cadans.health.NightLine(kind, 300.0, 70.0))
                assertFalse('{' in line || line.isBlank(), "$language $kind: $line")
            }
            assertTrue(t.measures(report).size >= 2 && t.headline(report).isNotBlank())
        }
    }
}
