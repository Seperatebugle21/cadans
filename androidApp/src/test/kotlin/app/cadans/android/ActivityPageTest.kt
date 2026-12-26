package app.cadans.android

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.cadans.android.platform.DevicePreferences
import app.cadans.android.platform.MapTile
import app.cadans.android.platform.MapTiles
import app.cadans.android.ui.CadansRoot
import app.cadans.android.ui.Route
import app.cadans.android.ui.health.LocalMapTiles
import app.cadans.android.ui.health.LocalTrack
import app.cadans.health.ActivityTrack
import app.cadans.health.Beat
import app.cadans.health.TrackPoint
import app.cadans.model.Activity
import app.cadans.model.ActivityType
import app.cadans.text.T
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What opens after a touch on an activity: the way on a map, the word of the coach, and everything that was measured. */
class ActivityPageTest : AppTest() {
    private fun Harness.run(): Activity = core.health.activities(now.today().minus(9, DateTimeUnit.DAY), now.today()).first { it.type == ActivityType.Running }

    /** Once around a park and a little further, slower on the hill, with a heart that climbs along. */
    private fun around(run: Activity): ActivityTrack {
        val all = run.minutes * 60 / 5
        val way = (0..all).map { i ->
            val turn = i / all.toDouble() * 2.15 * PI
            val far = 1 + 0.22 * sin(3 * turn) + 0.09 * sin(7 * turn)
            TrackPoint(run.startMs + i * 5000L, 50.811 + 0.0088 * far * sin(turn), 4.376 + 0.0128 * far * cos(turn), 74 + 26 * sin(turn * 1.5))
        }
        return ActivityTrack(way, (0..all step 3).map { Beat(run.startMs + it * 5000L, (118 + 44 * it / all + 9 * sin(it / 25.0)).toInt()) }, 7420)
    }

    /** Streets, a park and water, in the colours of the real map. */
    private fun street(tile: MapTile): ByteArray {
        val picture = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(picture)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        fun box(color: String, left: Float, top: Float, right: Float, bottom: Float) = canvas.drawRect(left, top, right, bottom, paint.also { it.color = Color.parseColor(color) })
        canvas.drawColor(Color.parseColor("#F2EFE9"))
        for (i in 0..3) for (j in 0..3) box("#D9D0C9", i * 64f + 14, j * 64f + 14, i * 64f + 48, j * 64f + 44)
        if ((tile.x + tile.y) % 3 == 0) box("#ADD19E", 40f, 40f, 256f, 190f)
        if ((tile.x + tile.y) % 5 == 1) box("#AAD3DF", 0f, 150f, 256f, 215f)
        for (i in 0..3) {
            box("#BBBBBB", 0f, i * 64f, 256f, i * 64f + 9)
            box("#FFFFFF", 0f, i * 64f + 1, 256f, i * 64f + 8)
            box("#BBBBBB", i * 64f, 0f, i * 64f + 9, 256f)
            box("#FFFFFF", i * 64f + 1, 0f, i * 64f + 8, 256f)
        }
        box("#F9B29C", 120f, 0f, 140f, 256f)
        paint.color = Color.parseColor("#333333")
        paint.textSize = 13f
        canvas.drawText("Parklaan", 20f, 124f, paint)
        return ByteArrayOutputStream().also { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }

    private fun Harness.open(activity: Activity, track: ActivityTrack?, tiles: MapTiles? = null): Harness {
        ui.setContent { CompositionLocalProvider(LocalTrack provides track, LocalMapTiles provides tiles) { CadansRoot(core, device, Route.Activity(activity.id)) } }
        ui.waitForIdle()
        return this
    }

    private fun folder() = File(System.getProperty("java.io.tmpdir"), "map-${System.nanoTime()}")

    @Test
    fun aTouchOnAnActivityOpensItsPage() {
        val app = Harness().apply { fill() }.show(Route.Activities)
        val t = app.core.texts()
        tap(t.of(ActivityType.Running))
        ui.onNodeWithText(t.distance(7400.0)).assertIsDisplayed()
        // It was typed in, so there is no way, and the page says why.
        ui.onNodeWithContentDescription("${t[T.MapOfWay]}. ${t.of(ActivityType.Running)}").assertDoesNotExist()
        reach(hasText(t[T.TrackManual]))
    }

    @Test
    fun theWayTheCoachAndEverythingMeasured() {
        val app = Harness().apply { fill() }
        val run = app.run()
        val asked = mutableListOf<MapTile>()
        app.open(run, around(run), MapTiles(folder(), { tile -> synchronized(asked) { asked += tile }; street(tile) }))
        val t = app.core.texts()
        val map = "${t[T.MapOfWay]}. ${t.of(ActivityType.Running)}"
        shoot("activity-before")
        assertTrue(asked.isEmpty(), "no map before somebody chose it")
        reach(hasText(t[T.MapShow]))
        tap(t[T.MapShow])
        ui.waitUntil(10_000) { synchronized(asked) { asked.size >= 4 } }
        assertTrue(app.device.showsMaps)
        ui.waitForIdle()
        reach(hasContentDescription(map))
        shoot("activity")
        val report = app.core.health.activityReport(run, around(run))
        val note = assertNotNull(app.core.talk.activity(report))
        reach(hasText(note.title))
        shoot("activity-coach")
        for ((label, _) in t.measures(report)) reach(hasText(label))
        reach(hasText(t[T.LapsTitle]))
        shoot("activity-laps")
        for (part in listOf(T.SpeedTitle, T.HeightTitle, T.ZonesTitle)) reach(hasText(t[part]))
        shoot("activity-zones")
        reach(hasContentDescription(map))
        ui.onNodeWithContentDescription(map).performClick()
        ui.waitForIdle()
        shoot("activity-map")
        tapIcon(t[T.Close])
    }

    /** It once stood only under Training, and somebody who looked for it here did not find it. */
    @Test
    fun aTrainingOfTheAppStandsBetweenTheActivities() {
        val app = Harness().apply { fill() }
        val t = app.core.texts()
        val workout = app.core.training.history().first()
        app.show(Route.Activities)
        ui.onNodeWithText(t.of(ActivityType.Running)).assertExists()
        ui.onNodeWithText(t.facts(workout)).assertIsDisplayed()
        shoot("activities")
        tap(t.facts(workout))
        reach(hasText(workout.exercises.first().name))
        reach(hasText(t[T.RepeatWorkout]))
    }

    @Test
    fun thePageOfHealthDataSaysWhenItReads() {
        val app = Harness().apply { fill(); device.healthConnected = true }
        val t = app.core.texts()
        DevicePreferences(ui.activity).healthReadAt = app.now.ms() - 5 * 60_000
        app.show(Route.HealthData)
        ui.onNodeWithText(t[T.HealthByItself]).assertIsDisplayed()
        ui.onNodeWithText(t.lastRead(app.now.ms() - 5 * 60_000)).assertIsDisplayed()
        shoot("health-reads")
    }

    /** Nobody measures how far a strength training goes. With one before it, that once closed the app. */
    @Test
    fun aStrengthTrainingOpensToo() {
        val app = Harness().apply { fill() }
        val t = app.core.texts()
        for (back in listOf(1, 8, 15, 22, 29)) app.now.today().minus(back, DateTimeUnit.DAY).let { day -> app.core.health.addActivity(ActivityType.Gym, day, app.now.at(day, 18 * 60), 75 - back, null, 7, "") }
        val gym = app.core.health.activities(app.now.today().minus(9, DateTimeUnit.DAY), app.now.today()).first { it.type == ActivityType.Gym }
        val track = ActivityTrack(beats = (0..gym.minutes * 4).map { Beat(gym.startMs + it * 15_000L, (112 + 26 * sin(it / 7.0) + 8 * sin(it / 2.0)).toInt()) })
        app.open(gym, track)
        val report = app.core.health.activityReport(gym, track)
        reach(hasText(assertNotNull(app.core.talk.activity(report)).title))
        shoot("activity-gym")
        for ((label, _) in t.measures(report)) reach(hasText(label))
        reach(hasText(t[T.ZonesTitle]))
        ui.onNodeWithText(t[T.LapsTitle]).assertDoesNotExist()
    }

    @Test
    fun withoutInternetTheWayIsStillThere() {
        val app = Harness().apply { fill(); device.showsMaps = true }
        val run = app.run()
        app.open(run, around(run), MapTiles(folder(), { throw IOException() }))
        val t = app.core.texts()
        reach(hasText(t[T.MapMissing]))
        ui.onNodeWithContentDescription("${t[T.MapOfWay]}. ${t.of(ActivityType.Running)}").assertExists()
    }

    @Test
    fun aSquareIsAskedOnce() = runBlocking {
        val home = folder()
        var asked = 0
        val tile = MapTile(14, 8391, 5485)
        assertNotNull(MapTiles(home, { asked++; street(it) }).load(tile))
        assertNotNull(MapTiles(home, { throw IOException() }).load(tile))
        assertEquals(1, asked)
        assertNull(MapTiles(home, { throw IOException() }).load(MapTile(14, 1, 1)))
    }

    @Test
    fun deletingAsksFirst() {
        val app = Harness().apply { fill() }.show(Route.Activities)
        val t = app.core.texts()
        val run = app.run()
        tap(t.of(ActivityType.Running))
        tapIcon("${t[T.Delete]}: ${t.of(ActivityType.Running)}")
        assertNotNull(app.core.health.activity(run.id))
        tap(t[T.Delete])
        ui.waitForIdle()
        assertNull(app.core.health.activity(run.id))
    }
}
