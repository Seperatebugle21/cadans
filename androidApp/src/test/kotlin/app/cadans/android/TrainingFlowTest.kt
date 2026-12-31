package app.cadans.android

import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.provider.Settings
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import app.cadans.android.ui.CadansRoot
import app.cadans.android.ui.CadansTheme
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Route
import app.cadans.android.ui.training.CountDialog
import app.cadans.android.ui.training.HoldDialog
import app.cadans.android.ui.training.PlankDialog
import app.cadans.android.ui.training.See
import app.cadans.android.workout.Sounds
import app.cadans.coach.Coach
import app.cadans.model.Muscle
import app.cadans.model.Schedule
import app.cadans.session.SessionKind
import app.cadans.session.Side
import app.cadans.social.Move
import app.cadans.text.T
import app.cadans.training.BodyPoint
import app.cadans.training.BodySide
import app.cadans.training.CountedMove
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.AudioDeviceInfoBuilder
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Training and the coach, used like a person would: tap, type, look at the result and at what was stored. */
class TrainingFlowTest : AppTest() {
    /** Android 8 gives a focus that nobody wants back to the first field, and then the keyboard opens again. */
    @Test
    @Config(sdk = [26])
    fun theKeyboardLeavesWhenASetIsDoneOnAndroid8() {
        val app = Harness().apply { fill() }.show()
        val t = app.core.texts()
        tap(t[T.StartWorkout])
        val reps = ui.onAllNodes(hasContentDescription("${t[T.Reps]}, ${t.with(T.SetLabel, 1)}") and hasSetTextAction()).onFirst()
        reps.performClick().performTextReplacement("8")
        reps.assertIsFocused()
        ui.onAllNodes(hasContentDescription(t.with(T.MarkDone, 1))).onFirst().performClick()
        ui.onNodeWithText(t[T.SkipRest]).assertIsDisplayed()
        ui.onAllNodes(hasSetTextAction() and isFocused()).assertCountEquals(0)
    }

    @Test
    fun aWorkoutFromStartToSummary() {
        val app = Harness().apply { fill() }.show()
        val t = app.core.texts()
        val before = app.core.training.history().size
        tap(t[T.StartWorkout])
        val first = app.core.training.activeWorkout()!!.exercises.first()
        ui.onNodeWithText(first.name).assertIsDisplayed()

        val weight = ui.onAllNodes(hasContentDescription("${t[T.WeightKg]}, ${t.with(T.SetLabel, 1)}") and hasSetTextAction()).onFirst()
        weight.performTextReplacement("82.5")
        val reps = ui.onAllNodes(hasContentDescription("${t[T.Reps]}, ${t.with(T.SetLabel, 1)}") and hasSetTextAction()).onFirst()
        reps.performClick().performTextReplacement("8")
        reps.assertIsFocused()
        ui.onAllNodes(hasContentDescription(t.with(T.MarkDone, 1))).onFirst().performClick()
        reps.assertIsNotFocused() // or the keyboard stays open on top of the rest
        val stored = app.core.training.activeWorkout()!!.exercises.first().sets.first()
        assertEquals(82.5, stored.weightKg)
        assertEquals(8, stored.reps)
        assertTrue(stored.done)
        ui.onNodeWithText(t[T.SkipRest]).assertIsDisplayed()
        shoot("workout")
        tap(t[T.SkipRest])
        ui.onNodeWithText(t[T.SkipRest]).assertDoesNotExist()

        app.now.time += 45 * 60_000L
        tap(t[T.Done])
        shoot("workout-finish")
        ui.onNodeWithText(t[T.FinishWorkout]).performClick()
        ui.onNodeWithText(t[T.WorkoutDone]).assertIsDisplayed()
        ui.onNodeWithText(t[T.Records]).assertExists()
        shoot("workout-done")
        assertNull(app.core.training.activeWorkout())
        assertEquals(before + 1, app.core.training.history().size)
        assertEquals(1, app.core.training.history().first().workingSets)
        assertNull(app.core.training.history().first().effort, "Nobody said how hard it was")
    }

    @Test
    fun aPlankCountsInSecondsWithATimer() {
        val app = Harness().apply { fill() }
        val t = app.core.texts()
        val plank = app.core.training.exercise("plank")!!
        val routine = app.core.training.newRoutine("Core").copy(exercises = listOf(app.core.training.planned(plank)))
        app.core.training.start(routine, "Core")
        app.show(Route.ActiveWorkout)
        val seconds = hasContentDescription("${t[T.Seconds]}, ${t.with(T.SetLabel, 1)}") and hasSetTextAction()
        ui.onNode(seconds).assertIsDisplayed()
        assertEquals(0, ui.onAllNodes(hasContentDescription("${t[T.Reps]}, ${t.with(T.SetLabel, 1)}")).fetchSemanticsNodes().size)
        shoot("workout-plank")

        fun sets() = app.core.training.activeWorkout()!!.exercises.single().sets

        fun pass(seconds: Double) {
            app.now.time += (seconds * 1000).toLong()
            repeat(3) { ui.mainClock.advanceTimeBy(400) }
        }
        val rest = app.core.training.activeWorkout()!!.exercises.single().restSeconds
        val goal = sets().first().seconds!!
        tap(t.with(T.HoldStart, t.held(goal)))
        ui.onNodeWithText(t[T.HoldReady]).assertIsDisplayed()
        shoot("hold-ready")
        pass(5.1)
        ui.onNodeWithText(t.with(T.HoldGoal, t.held(goal))).assertIsDisplayed()
        pass(9.0)
        ui.onNodeWithText("${goal - 9}").assertIsDisplayed()
        shoot("hold-timer")
        assertFalse(sets().first().done)

        // The set is checked off and the pause starts, without a finger on the phone.
        pass(goal - 9.0)
        ui.onNodeWithText(t[T.HoldStop]).assertDoesNotExist()
        assertEquals(listOf(true, false), sets().take(2).map { it.done })
        assertEquals(goal, sets().first().seconds)
        ui.onNodeWithText(t[T.SkipRest]).assertIsDisplayed()
        ui.onNodeWithText(t[T.StartsItself]).assertIsDisplayed()
        shoot("hold-rest")

        // And after the pause the next one starts at once.
        pass(rest.toDouble())
        ui.onNodeWithText(t[T.HoldReady]).assertDoesNotExist()
        ui.onNodeWithText(t.with(T.HoldGoal, t.held(goal))).assertIsDisplayed()
        pass(12.0)
        tap(t[T.HoldStop])
        assertEquals(listOf(true, true), sets().take(2).map { it.done })
        assertTrue(sets()[1].seconds!! in 11..14, "It keeps what was held: ${sets()[1].seconds}")

        // Who skips the pause gets a moment to lie down, and can still change their mind.
        tap(t[T.SkipRest])
        ui.onNodeWithText(t[T.HoldReady]).assertIsDisplayed()
        tap(t[T.HoldStop])
        ui.onNodeWithText(t[T.HoldStop]).assertDoesNotExist()
        assertEquals(2, sets().count { it.done })
        assertNull(app.core.training.clock)
    }

    @Test
    fun aPlankCanAlsoCountRepetitions() {
        val app = Harness().apply { fill() }
        val t = app.core.texts()
        val plank = app.core.training.exercise("plank")!!
        app.core.training.start(app.core.training.newRoutine("Core").copy(exercises = listOf(app.core.training.planned(plank))), "Core")
        app.show(Route.ActiveWorkout)
        // The same exercise in repetitions, for whoever wants that today.
        tapIcon("${t[T.More]}: ${plank.name}")
        tap(t[T.CountInReps])
        ui.onNode(hasContentDescription("${t[T.Reps]}, ${t.with(T.SetLabel, 1)}") and hasSetTextAction()).assertIsDisplayed()
        assertTrue(app.core.training.activeWorkout()!!.exercises.single().sets.all { it.seconds == null && it.reps == 10 })
    }

    @Test
    fun aSessionGoesOnByItselfAndIsKept() {
        val app = Harness().apply { fill() }
        val t = app.core.texts()
        val before = app.core.health.activities(app.core.store.now.today(), app.core.store.now.today()).size
        app.show(Route.Session("StretchLegs"))
        tap(t.duration(5))
        tap(t[T.Session_Start])
        val session = app.core.sessions.make(SessionKind.StretchLegs, 5)
        fun pass(seconds: Int) = repeat(seconds) {
            ShadowSystemClock.advanceBy(Duration.ofSeconds(1))
            ui.mainClock.advanceTimeBy(200)
        }
        ui.onNodeWithText(session.steps[0].exercise.name).assertIsDisplayed()
        ui.onNodeWithText(t.with(T.Session_Next, session.steps[1].exercise.name)).assertExists()
        pass(12)
        ui.onNodeWithText("${session.steps[0].hold - 2}").assertIsDisplayed()

        // A pause holds the time.
        tapIcon(t[T.Session_Pause])
        pass(30)
        ui.onNodeWithText("${session.steps[0].hold - 2}").assertIsDisplayed()
        tapIcon(t[T.Session_Resume])

        val turn = session.steps.indexOfFirst { it.side == Side.Second }
        repeat(turn) { tapIcon(t[T.Session_NextOne]) }
        ui.onNodeWithText("${t.of(Side.Second)} · ${t[T.HoldReady]}").assertIsDisplayed()
        tapIcon(t[T.Session_BackOne])
        ui.onNodeWithText(t.of(Side.First), substring = true).assertIsDisplayed()

        pass(310)
        ui.onNodeWithText(t[T.Session_Done]).assertIsDisplayed()
        ui.onNodeWithText(t[T.Session_Saved]).assertIsDisplayed()
        shoot("session-done")
        val kept = app.core.health.activities(app.core.store.now.today(), app.core.store.now.today())
        assertEquals(before + 1, kept.size, "Once, and not twice")
        assertEquals(5, kept.maxBy { it.startMs }.minutes)
    }

    @Test
    fun aSessionThatIsStoppedKeepsWhatWasDone() {
        val app = Harness().apply { fill() }
        val t = app.core.texts()
        val before = app.core.health.activities(app.core.store.now.today(), app.core.store.now.today()).size
        app.show(Route.SessionRun("Yoga", 10, 1))
        repeat(125) {
            ShadowSystemClock.advanceBy(Duration.ofSeconds(1))
            ui.mainClock.advanceTimeBy(200)
        }
        tapIcon(t[T.Close])
        ui.onNodeWithText(t[T.Session_StopBody]).assertIsDisplayed()
        tap(t[T.HoldStop])
        val kept = app.core.health.activities(app.core.store.now.today(), app.core.store.now.today())
        assertEquals(before + 1, kept.size)
        assertEquals(2, kept.maxBy { it.startMs }.minutes)
    }

    @Test
    fun theSecondsBeforeAHoldTickAndTheIconTurnsThatOff() {
        val app = Harness().apply { fill() }
        val t = app.core.texts()
        val pool = Shadows.shadowOf(Sounds.of(app.context).pool)
        var used = 0
        var goal by mutableStateOf<Int?>(20)
        ui.setContent { key(goal) { CompositionLocalProvider(LocalCore provides app.core, LocalTexts provides t) { CadansTheme("light") { HoldDialog("Plank", goal, onDismiss = { }, onUse = { used = it }) } } } }
        fun pass(seconds: Int) = repeat(seconds) {
            ShadowSystemClock.advanceBy(Duration.ofSeconds(1))
            ui.mainClock.advanceTimeBy(200)
        }

        fun heard() = Sounds.Cue.entries.filter { pool.wasResourcePlayed(it.file) }.also { pool.clearPlayed() }
        pool.clearPlayed()
        pass(1)
        assertEquals(emptyList(), heard(), "Quiet until the last three seconds")
        pass(3)
        assertEquals(listOf(Sounds.Cue.Tick), heard())
        pass(1)
        assertEquals(listOf(Sounds.Cue.Go), heard())
        pass(19)
        assertEquals(emptyList(), heard(), "And quiet while somebody holds on")
        pass(1)
        assertEquals(listOf(Sounds.Cue.Done), heard())

        tapIcon(t[T.SoundOff])
        assertFalse(app.core.training.hasSounds)
        goal = 10
        ui.waitForIdle()
        pass(16)
        assertEquals(emptyList(), heard())
        ui.onNodeWithContentDescription(t[T.SoundOn]).assertIsDisplayed()
        shoot("hold-quiet")
        assertEquals(0, used)
    }

    @Test
    fun aPhoneOnSilentStaysSilentUnlessThereAreHeadphones() {
        val app = Harness()
        val sounds = Sounds(app.context)
        val pool = Shadows.shadowOf(sounds.pool)
        val audio = app.context.getSystemService(AudioManager::class.java)
        fun heard(): Boolean {
            pool.clearPlayed()
            sounds.play(app.core.training, Sounds.Cue.Go)
            return pool.wasResourcePlayed(Sounds.Cue.Go.file)
        }
        assertTrue(heard())
        audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE
        assertFalse(heard())
        Shadows.shadowOf(audio).setOutputDevices(listOf(AudioDeviceInfoBuilder.newBuilder().setType(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP).build()))
        assertTrue(heard())
        app.core.training.hasSounds = false
        assertFalse(heard())
    }

    @Test
    fun anExerciseInARoutineCanSwitchToSeconds() {
        val app = Harness().apply { fill() }
        val t = app.core.texts()
        val pushUps = app.core.training.exercise("pushups")!!
        val routine = app.core.training.newRoutine("Morning").copy(exercises = listOf(app.core.training.planned(pushUps)))
        app.core.training.saveRoutine(routine)
        app.show(Route.RoutineEditor(routine.id))
        reach(hasText(t[T.RepsFrom]))
        tap(t[T.Seconds])
        see(t[T.SecondsFrom])
        shoot("routine-seconds")
        tap(t[T.Save])
        val saved = app.core.training.routine(routine.id)!!.exercises.single()
        assertEquals(true, saved.timed)
        assertEquals("3 × 20–40 s", t.plan(saved))
    }

    @Test
    fun anOwnExerciseIsMadeInSeconds() {
        val app = Harness().apply { fill() }.show(Route.Exercises)
        val t = app.core.texts()
        tapIcon(t[T.NewExercise])
        type(t[T.NameLabel], "Bear hold")
        tap(t.of(Muscle.Abs))
        ui.onAllNodes(hasScrollToNodeAction()).onLast().performScrollToNode(hasText(t[T.Seconds]))
        tap(t[T.Seconds])
        shoot("exercise-new")
        tap(t[T.Save])
        val made = app.core.training.findExercises("bear hold", null, null).single()
        assertTrue(made.timed && made.custom)
    }

    @Test
    fun anExerciseShowsHowItIsDone() {
        val app = Harness().apply { fill() }
        val t = app.core.texts()
        val bench = app.core.training.exercise("barbell-bench-press-medium-grip")!!
        app.show(Route.ExerciseDetail(bench.id))
        ui.onNodeWithContentDescription(t.with(T.ExerciseDrawing, bench.name)).assertIsDisplayed()
        shoot("exercise")
        reach(hasText(t[T.Technique]))
    }

    @Test
    fun anExerciseOfADayOpensHowItIsDone() {
        val app = Harness().apply { fill() }
        val t = app.core.texts()
        val book = app.core.training
        val day = app.now.today()
        val own = book.createExercise("Bear hold", null, listOf(Muscle.Abs), emptyList(), compound = false, timed = true)
        val gone = book.createExercise("Old trick", null, listOf(Muscle.Abs), emptyList(), compound = false, timed = false)
        val bench = book.exercise("barbell-bench-press-medium-grip")!!
        book.saveRoutine(book.newRoutine("Morning").copy(exercises = listOf(bench, own, gone).map(book::planned), schedule = Schedule(day, setOf(day.dayOfWeek.isoDayNumber))))
        book.deleteExercise(gone.id)
        app.show(Route.Day(day.toString()))
        // An own exercise that was deleted still belongs to the routine, but there is nothing left to show.
        reach(hasText(gone.name))
        ui.onAllNodes(hasText(gone.name) and hasClickAction()).assertCountEquals(0)
        reach(hasText(bench.name))
        shoot("day-exercises")
        tap(bench.name)
        ui.onNodeWithContentDescription(t.with(T.ExerciseDrawing, bench.name)).assertIsDisplayed()
        reach(hasText(t[T.Technique]))
        tapIcon(t[T.Back])
        reach(hasText(own.name))
        tap(own.name)
        see(t[T.Technique])
    }

    @Test
    fun withoutMovementTheStartAndTheEndStandNextToEachOther() {
        val app = Harness().apply { fill() }
        Settings.Global.putFloat(RuntimeEnvironment.getApplication().contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        val squat = app.core.training.exercise("barbell-full-squat")!!
        app.show(Route.ExerciseDetail(squat.id))
        ui.onNodeWithContentDescription(app.core.texts().with(T.ExerciseDrawing, squat.name)).assertIsDisplayed()
        shoot("exercise-still")
    }

    @Test
    fun anOwnExerciseWithoutADrawingLooksAsBefore() {
        val app = Harness().apply { fill() }
        val t = app.core.texts()
        val own = app.core.training.createExercise("Bear hold", null, listOf(Muscle.Abs), emptyList(), compound = false, timed = true)
        app.core.training.discard(app.core.training.start(null, "Test").id)
        val workout = app.core.training.start(null, "Test")
        app.core.training.saveWorkout(workout.copy(exercises = listOf(app.core.training.added(own))))
        var route by mutableStateOf<Route>(Route.ExerciseDetail(own.id))
        ui.setContent { key(route) { CadansRoot(app.core, app.device, route) } }
        ui.waitForIdle()
        ui.onNodeWithContentDescription(t.with(T.ExerciseDrawing, own.name)).assertDoesNotExist()
        ui.onNodeWithText(t[T.Technique]).assertIsDisplayed()
        shoot("exercise-own")
        // Nor does it leave a hole in a workout.
        route = Route.ActiveWorkout
        ui.waitForIdle()
        ui.onNodeWithText(own.name).assertIsDisplayed()
        shoot("workout-own")
    }

    @Test
    fun ownPushUpsForAChallengeStandInTheTraining() {
        val app = Harness(social = true).apply { fill() }
        val t = app.core.texts()
        val work = app.core.training.challengeWork(app.now.today().minus(30, DateTimeUnit.DAY), app.now.today())
        val me = app.core.social!!.state.value!!.me!!.id
        val mine = app.core.social!!.state.value!!.challenges.filter { it.joined }.flatMap { c -> c.people.filter { it.id == me }.flatMap { p -> p.scores.map { "${c.id}:${it.day}" to it.extra } } }.toMap()
        assertTrue(work.isNotEmpty() && work.all { mine[it.id] == it.reps }, "Only what this person did")
        app.show(Route.Training)
        reach(hasText(t.done(work.first())))
        shoot("training-diary")
    }

    @Test
    fun aWorkoutShowsWhatElseWasDoneThatDay() {
        val app = Harness(social = true).apply { fill() }
        val t = app.core.texts()
        val today = app.now.today()
        val days = app.core.training.challengeWork(today.minus(30, DateTimeUnit.DAY), today).groupBy { it.day }
        val workout = app.core.training.history().first { app.now.dayOf(it.startedAtMs) in days }
        app.show(Route.WorkoutDetail(workout.id))
        reach(hasText(t.done(days.getValue(app.now.dayOf(workout.startedAtMs)).first())))
        ui.onNodeWithText(t[T.AlsoThatDay]).assertExists()
        shoot("workout-detail-challenge")
    }

    /** A joint in the middle of the picture, with everything else on one spot. */
    private fun knee(degrees: Double): BodySide {
        val a = degrees * PI / 180
        val other = BodyPoint(0.0, 0.0, 0.9)
        return BodySide(other, other, other, hip = BodyPoint(0.5, 0.2, 0.9), knee = BodyPoint(0.5, 0.5, 0.9), ankle = BodyPoint(0.5 + 0.3 * sin(a), 0.5 - 0.3 * cos(a), 0.9))
    }

    /** Somebody in a push-up position, from beside. [down] goes from 0 on straight arms to 1 with the chest on the floor. */
    private fun pushUp(down: Double): BodySide {
        fun at(x: Double, y: Double) = BodyPoint(x, y, 0.9)
        val high = 0.55 - 0.42 * down
        val out = sqrt(maxOf(0.0, 0.28 * 0.28 - high * high / 4))
        return BodySide(at(0.0, 1 - high), at(-out, 1 - high / 2), at(0.0, 1.0), at(0.5, 1 - high * 0.75), at(0.95, 1 - high * 0.4), at(1.35, 1 - high * 0.1))
    }

    private fun watch(app: Harness, content: @Composable (@Composable (Boolean, Modifier, See) -> Unit) -> Unit): See {
        var see: See = { _, _, _ -> }
        ui.setContent {
            CompositionLocalProvider(LocalCore provides app.core, LocalTexts provides app.core.texts()) { CadansTheme("light") { content { _, _, watch -> see = watch } } }
        }
        ui.waitForIdle()
        return { ms, left, right -> see(ms, left, right) }
    }

    @Test
    fun theCameraCountsRepetitionsAndThePersonDecides() {
        val app = Harness()
        val t = app.core.texts()
        var used = 0
        val see = watch(app) { picture -> CountDialog("Leg press", CountedMove.Knee, onDismiss = { }, onUse = { used = it }, picture) }
        ui.onNodeWithText(t[T.CountStepIntoView]).assertIsDisplayed()
        ui.onNodeWithText(t.with(T.CountUse, 0)).assertIsNotEnabled()
        var ms = 0L
        fun show(degrees: Double) = see(ms.also { ms += 50 }, null, knee(degrees))
        ui.runOnUiThread { repeat(3) { show(170.0) } }
        ui.onNodeWithText(t[T.CountGetReady]).assertIsDisplayed()
        ui.runOnUiThread {
            repeat(30) { show(170.0) }
            repeat(9) {
                for (i in 0..20) show(170.0 - i * 4)
                for (i in 0..20) show(90.0 + i * 4)
            }
        }
        ui.onNodeWithText(t[T.CountGoing]).assertIsDisplayed()
        ui.onNodeWithText("9").assertIsDisplayed()
        shoot("count")
        tapIcon("${t[T.Reps]} −1")
        tap(t.with(T.CountUse, 8))
        assertEquals(8, used)
    }

    @Test
    fun aPushUpThatIsNotDeepEnoughDoesNotCountAndSaysSo() {
        val app = Harness()
        val t = app.core.texts()
        val see = watch(app) { picture -> CountDialog("Push-ups", CountedMove.PushUp, onDismiss = { }, onUse = { }, picture) }
        var ms = 0L
        fun pushUps(depth: Double) {
            for (i in 0..20) see(ms.also { ms += 50 }, null, pushUp(depth * i / 20))
            for (i in 0..20) see(ms.also { ms += 50 }, null, pushUp(depth * (20 - i) / 20))
        }
        ui.runOnUiThread {
            repeat(30) { see(ms.also { ms += 50 }, null, pushUp(0.0)) }
            repeat(3) { pushUps(1.0) }
            pushUps(0.24)
        }
        ui.onNodeWithText(t[T.CountTooShallow]).assertIsDisplayed()
        ui.onNodeWithText("3").assertIsDisplayed()
        shoot("count-shallow")
        ui.runOnUiThread { pushUps(1.0) }
        ui.onNodeWithText(t[T.CountGoing]).assertIsDisplayed()
        ui.onNodeWithText("4").assertIsDisplayed()
    }

    @Test
    fun aPlankEndsWhenTheCameraSeesTheFloorBeingTouched() {
        val app = Harness()
        val t = app.core.texts()
        var used = 0
        ui.mainClock.autoAdvance = false
        val see = watch(app) { picture -> PlankDialog("Plank", { }, { used = it }, picture) }
        fun later(ms: Long) {
            ui.waitForIdle()
            ShadowSystemClock.advanceBy(Duration.ofMillis(ms))
            ui.mainClock.advanceTimeBy(ms)
            ui.waitForIdle()
        }
        ui.onNodeWithText(t[T.PlankReady]).assertIsDisplayed()
        tap(t[T.Begin])
        later(1200)
        ui.onNodeWithText("4").assertIsDisplayed()
        ui.onNodeWithText(t[T.PlankPosition]).assertIsDisplayed()
        repeat(9) { later(500) }
        var ms = 0L
        fun lie(high: Double, times: Int) = ui.runOnUiThread { repeat(times) { see(ms.also { ms += 50 }, null, pushUp(high)) } }
        lie(0.0, 20 * 12)
        later(100)
        ui.onNodeWithText(t[T.PlankHolding]).assertIsDisplayed()
        shoot("plank")
        lie(1.0, 60)
        later(100)
        ui.onNodeWithText(t[T.PlankOver]).assertIsDisplayed()
        shoot("plank-over")
        val held = ui.onAllNodes(hasText(t.with(T.BestSave, "").trim(), substring = true)).fetchSemanticsNodes().single().config[SemanticsProperties.Text].joinToString("").filter { it.isDigit() }.toInt()
        assertTrue(held in 10..12, "$held")
        tapIcon("${t[T.Seconds]} −1")
        later(100)
        tap(t.with(T.BestSave, t.held(held - 1)))
        assertEquals(held - 1, used)
    }

    @Test
    fun aRecordStandsOnThePageAboutProgressAndCanBeFilledIn() {
        val app = Harness().apply { fill() }.show(Route.Training)
        val t = app.core.texts()
        reach(hasText(t[T.Progress]))
        tap(t[T.Progress])
        tap(t[T.Records])
        val none = hasContentDescription("${t.of(Move.PushUps)}, ${t[T.BestNone]}")
        reach(none)
        shoot("progress-records-empty")
        ui.onNode(none).performClick()
        reach(hasText(t[T.LiftAdd]))
        tap(t[T.LiftAdd])
        ui.onNodeWithText(t[T.Save]).assertIsNotEnabled()
        ui.onNode(hasSetTextAction()).performTextReplacement("42")
        tap(t[T.Save])
        ui.onNodeWithText(t[T.BestNew]).assertIsDisplayed()
        assertEquals(42, app.core.training.best(Move.PushUps).best?.value)
        app.core.training.addAttempt(Move.PushUps, 30, byCamera = true)
        ui.waitForIdle()
        shoot("record")
        val delete = "${t[T.Delete]}: ${t.with(T.RepsCount, 42)}"
        reach(hasContentDescription(delete))
        tapIcon(delete)
        assertEquals(42, app.core.training.best(Move.PushUps).best?.value)
        tap(t[T.Delete])
        assertEquals(30, app.core.training.best(Move.PushUps).best?.value)
    }

    @Test
    fun theCoachChangesNothingWithoutApproval() {
        val app = Harness().apply { fill() }.show(Route.Coach)
        val t = app.core.texts()
        val insight = app.core.coach.insights().first { it.proposal != null }
        val before = app.core.training.routines()
        reach(hasText(t.change(insight.proposal!!)))
        assertEquals(before, app.core.training.routines())
        tap(t[T.Approve])
        assertTrue(app.core.training.routines() != before)
    }
}
