package app.cadans

import app.cadans.app.GoalProblem
import app.cadans.app.PlanState
import app.cadans.model.Equipment
import app.cadans.model.Workout
import app.cadans.social.Move
import app.cadans.store.Days
import app.cadans.text.Texts
import app.cadans.training.Aim
import app.cadans.training.PlannedState
import app.cadans.training.Programme
import app.cadans.training.ProgrammeTurn
import app.cadans.training.Programmes
import kotlinx.datetime.isoDayNumber
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A programme that builds up to one goal, week by week. */
class GoalTest {
    private val now = TestNow()
    private val core = core(now)
    private val training = core.training
    private val goals = training.goals

    private fun make(aim: Aim, able: Double, target: Double, days: Int = 3, exercise: String? = null): Programme =
        assertNotNull(goals.propose(aim, exercise?.let(training::exercise), able, target, setOf(1, 3, 5, 6).take(days).toSet()).programme)

    /** Does the next training as it is written, or a [part] of it. A test gives [result]. */
    private fun train(part: Double = 1.0, result: Int? = null, days: Int = 2): Workout {
        val routine = training.routine(goals.programme()!!.id)!!
        val workout = training.start(routine, routine.name)
        now.time += 20 * 60_000
        val exercises = workout.exercises.mapIndexed { i, e ->
            e.copy(
                sets = e.sets.map { set ->
                    val test = i == 0 && result != null
                    if (e.timed == true) set.copy(done = true, seconds = if (test) result else (set.seconds!! * part).toInt()) else set.copy(done = true, reps = if (test) result else (set.reps!! * part).toInt())
                },
            )
        }
        val done = training.finish(workout.copy(exercises = exercises), null)!!.workout
        now.time += days * 86_400_000L
        return done
    }

    /** Trains until the goal, always with just what is asked. */
    private fun until(limit: Int): Int {
        repeat(limit) { count ->
            val next = goals.progress()!!
            if (next.reached) return count
            train(result = if (next.next.test) maxOf(next.next.expected.toInt(), 1) else null)
        }
        return limit
    }

    @Test
    fun everyGoalBuildsUpEvenlyAndEndsAtIt() {
        for ((aim, able, target) in listOf(
            Triple(Aim.PushUps, 12.0, 50.0), Triple(Aim.PushUps, 0.0, 20.0), Triple(Aim.PullUps, 0.0, 1.0), Triple(Aim.PullUps, 3.0, 10.0),
            Triple(Aim.Plank, 40.0, 180.0), Triple(Aim.Squats, 0.0, 100.0), Triple(Aim.PushUps, 48.0, 50.0),
        )) {
            val programme = make(aim, able, target)
            assertEquals(target, programme.target, "$aim")
            assertTrue(programme.weeks in 3..Programmes.LONGEST, "$aim $able $target: ${programme.weeks}")
            assertTrue(programme.levels.zipWithNext().all { (a, b) -> b >= a }, "$aim ${programme.levels}")
            val steps = Programmes.steps(programme)
            assertEquals(programme.weeks * 3, steps.size)
            assertTrue(steps.last().test)
            assertEquals(target, steps.last().expected)
            for (step in steps) {
                assertTrue(step.work.isNotEmpty())
                for (work in step.work) {
                    assertNotNull(training.exercise(work.exerciseId), work.exerciseId)
                    assertEquals(training.exercise(work.exerciseId)!!.timed, work.timed, work.exerciseId)
                }
            }
        }
    }

    @Test
    fun aHandfulOfWeeksForWhoIsHalfwayAndMoreForWhoStarts() {
        assertTrue(make(Aim.PushUps, 30.0, 50.0).weeks in 4..7)
        assertTrue(make(Aim.PushUps, 10.0, 50.0).weeks in 10..15)
        assertEquals(8, make(Aim.PullUps, 0.0, 1.0).weeks)
        assertTrue(make(Aim.Plank, 60.0, 180.0).weeks in 8..12)
    }

    @Test
    fun whoDoesWhatIsAskedGetsThere() {
        for ((aim, able, target) in listOf(Triple(Aim.PushUps, 12.0, 30.0), Triple(Aim.PullUps, 0.0, 1.0), Triple(Aim.Plank, 60.0, 120.0), Triple(Aim.Squats, 20.0, 50.0))) {
            goals.start(make(aim, able, target))
            val programme = goals.programme()!!
            val count = until(100)
            assertTrue(goals.progress()!!.reached, "$aim")
            assertTrue(count <= programme.weeks * 3, "$aim: $count of ${programme.weeks * 3}")
            assertNull(training.routine(programme.id))
            assertTrue(training.routines().isEmpty())
        }
    }

    @Test
    fun aWeightGrowsInPlatesAndEndsWithOneHeavyRepetition() {
        val programme = make(Aim.Weight, 80.0, 100.0, 2, "barbell-bench-press-medium-grip")
        assertEquals("barbell-bench-press-medium-grip", programme.exerciseId)
        val steps = Programmes.steps(programme)
        assertTrue(steps.dropLast(1).all { step -> !step.test && step.work.all { it.kg!! % 2.5 == 0.0 && it.kg < 100 } })
        // Nobody can do sets of five with what is their limit for one.
        assertTrue(steps.first().work.single().kg!! in 60.0..64.0)
        assertEquals(100.0, steps.last().work.single().kg)
        goals.start(programme)
        assertEquals(62.5, training.start(training.routine(programme.id), "x").exercises.single().sets.first().weightKg)
        training.discard(training.activeWorkout()!!.id)
        until(80)
        val progress = goals.progress()!!
        assertTrue(progress.reached)
        assertEquals(100.0, progress.state.best)
        // The heavy day starts with lighter sets to warm up.
        assertTrue(training.history().first().exercises.single().sets.size > 1)
    }

    @Test
    fun tooMuchTwiceGoesBackAWeek() {
        goals.start(make(Aim.PushUps, 20.0, 50.0))
        repeat(4) { train(result = goals.progress()!!.next.takeIf { it.test }?.expected?.toInt()) }
        val at = goals.progress()!!.state.at
        assertEquals(4, at)
        train(part = 0.4)
        assertEquals(ProgrammeTurn.Again, goals.progress()!!.state.turn)
        assertEquals(at, goals.progress()!!.state.at)
        train(part = 0.4)
        assertEquals(ProgrammeTurn.Easier, goals.progress()!!.state.turn)
        assertEquals(at - 3, goals.progress()!!.state.at)
    }

    @Test
    fun aTestThatFallsShortGivesTheSameWeekAgain() {
        goals.start(make(Aim.PushUps, 20.0, 50.0))
        while (!goals.progress()!!.next.test) train()
        val week = goals.progress()!!.week
        train(result = 15)
        assertEquals(week, goals.progress()!!.week)
        assertEquals(ProgrammeTurn.Again, goals.progress()!!.state.turn)
        assertEquals(0, goals.progress()!!.next.day)
    }

    @Test
    fun whoCanDoMoreSkipsAPart() {
        goals.start(make(Aim.PushUps, 15.0, 50.0))
        now.time += 60_000
        training.addAttempt(Move.PushUps, 32, byCamera = true)
        val progress = goals.progress()!!
        assertEquals(ProgrammeTurn.Ahead, progress.state.turn)
        assertTrue(progress.programme.levels[progress.week - 1] <= 32 && progress.programme.levels[progress.week] > 32)
        // And who reaches the goal along the way is there, also without a training of the programme.
        now.time += 60_000
        training.addAttempt(Move.PushUps, 51, byCamera = false)
        assertTrue(goals.progress()!!.reached)
        assertFalse(training.hasSchedule())
    }

    @Test
    fun afterALongBreakItStartsLighter() {
        goals.start(make(Aim.Squats, 30.0, 100.0))
        repeat(5) { train(result = goals.progress()!!.next.takeIf { it.test }?.expected?.toInt()) }
        val at = goals.progress()!!.state.at
        now.time += 15 * 86_400_000L
        assertEquals(at - 3, goals.progress()!!.state.at)
        assertEquals(ProgrammeTurn.Rested, goals.progress()!!.state.turn)
    }

    @Test
    fun theTrainingsStandInTheWeekEachWithItsOwnWork() {
        val programme = make(Aim.PushUps, 20.0, 50.0)
        goals.start(programme)
        val first = generateSequence(now.today()) { Days.shift(it, 1) }.first { it.dayOfWeek.isoDayNumber in programme.weekdays }
        val coming = training.planned(now.today(), Days.shift(now.today(), 13))
        assertEquals(6, coming.size)
        assertEquals(first, coming.first().day)
        val steps = goals.progress()!!.weeks.flatMap { it.steps }
        assertEquals(steps.take(6).map { it.work }, coming.map { it.routine.exercises })
        // Later weeks know what happens before them.
        assertEquals(steps[3].work, training.planned(Days.shift(now.today(), 7), Days.shift(now.today(), 13)).first().routine.exercises)
        // Nothing is planned after the last training.
        val all = training.planned(now.today(), Days.shift(now.today(), 300))
        assertEquals(steps.size, all.size)
        assertEquals(goals.progress()!!.ends, all.last().day)
    }

    @Test
    fun aDayThatIsDoneShowsWhatWasDone() {
        goals.start(make(Aim.Plank, 40.0, 120.0))
        while (training.planToday().state != PlanState.Open) now.time += 86_400_000L
        val work = train(days = 0)
        val day = training.plannedToday().single()
        assertEquals(PlannedState.Done, day.state)
        assertEquals(work.exercises.map { it.sets.size }, day.routine.exercises.map { it.sets })
        assertEquals(PlanState.Done, training.planToday().state)
        assertEquals(goals.progress()!!.next.work, training.nextPlanned()!!.routine.exercises)
    }

    @Test
    fun aNewOneTakesThePlaceAndOtherRoutinesStay() {
        val own = training.newRoutine("Legs").copy(exercises = listOf(training.planned(training.exercise("barbell-squat")!!)))
        training.saveRoutine(own)
        goals.start(make(Aim.PushUps, 20.0, 50.0))
        goals.start(make(Aim.Plank, 30.0, 60.0))
        assertEquals(Aim.Plank, goals.programme()?.aim)
        assertEquals(2, training.routines().size)
        assertTrue(goals.leads(training.routines().first().id))
        val item = core.trash.items().single()
        assertTrue("50" in item.title, item.title)
        // Deleting its routine stops it, and another plan leaves it alone.
        training.acceptPlan(app.cadans.training.TrainingPlan(app.cadans.training.Split.FullBody, emptyList()), replace = true)
        assertEquals(listOf(Aim.Plank), training.routines().map { goals.programme()!!.aim })
        training.deleteRoutine(goals.programme()!!.id)
        assertNull(goals.progress())
        assertTrue(training.routines().isEmpty())
    }

    @Test
    fun itSaysWhatStandsInTheWay() {
        fun problem(aim: Aim, able: Double?, target: Double?) = goals.propose(aim, null, able, target, goals.days(aim))
        assertEquals(GoalProblem.Missing, problem(Aim.PushUps, null, 50.0).problem)
        assertEquals(GoalProblem.Missing, problem(Aim.Weight, 80.0, 100.0).problem)
        assertEquals(GoalProblem.AlreadyThere, problem(Aim.PushUps, 50.0, 50.0).problem)
        assertEquals(GoalProblem.TooMuch, problem(Aim.PushUps, 50.0, 5000.0).problem)
        val far = problem(Aim.PullUps, 0.0, 30.0)
        assertEquals(GoalProblem.TooFar, far.problem)
        assertNull(problem(Aim.PullUps, 0.0, far.reach).problem)
    }

    @Test
    fun itKnowsWhatSomebodyCanDo() {
        assertNull(goals.now(Aim.PushUps, null))
        training.addAttempt(Move.PushUps, 24, byCamera = true)
        assertEquals(24.0, goals.now(Aim.PushUps, null))
        assertEquals(listOf(30.0, 50.0, 75.0, 100.0), goals.targets(Aim.PushUps, 24.0))
        val bench = training.exercise("barbell-bench-press-medium-grip")!!
        training.addLift(bench, 80.0, 5, now.today())
        assertTrue(goals.now(Aim.Weight, bench.id)!! in 90.0..94.0)
        assertTrue(goals.targets(Aim.Weight, 92.0).all { it > 92 && it % 5 == 0.0 })
        assertTrue(goals.targets(Aim.Weight, null).isEmpty())
    }

    @Test
    fun theDaysAreSpreadAndStayWithinReason() {
        for (aim in Aim.entries) {
            var days = goals.days(aim)
            assertTrue(days.size in aim.days)
            for (day in 1..7) days = goals.toggle(aim, days + emptySet(), day).also { assertTrue(it.size in aim.days) }
        }
        val taken = training.newRoutine("Legs").copy(exercises = listOf(training.planned(training.exercise("barbell-squat")!!)), schedule = app.cadans.model.Schedule(now.today(), setOf(1, 3)))
        training.saveRoutine(taken)
        assertTrue(goals.days(Aim.PushUps).none { it == 1 || it == 3 })
    }

    @Test
    fun aBandOrAPulleyHelpsWithTheFirstPullUp() {
        val profile = lifter()
        for ((owned, helper) in listOf(setOf(Equipment.Bands) to "band-assisted-pull-up", setOf(Equipment.Cable) to "wide-grip-lat-pulldown", emptySet<Equipment>() to null)) {
            core.profiles.save(profile.copy(equipment = owned))
            assertEquals(helper, make(Aim.PullUps, 0.0, 1.0).helper)
        }
    }

    @Test
    fun everythingHasWordsInEveryLanguage() {
        for (language in Texts.SUPPORTED) {
            val t = Texts(language, now)
            for (aim in Aim.entries) {
                assertTrue(t.of(aim).isNotBlank())
                assertTrue(t.goal(aim, 60.0, "Squat").contains(if (aim == Aim.Plank) "1" else "60"))
            }
            for (turn in ProgrammeTurn.entries) assertTrue(t.of(turn).isNotBlank())
        }
        val t = Texts("nl", now)
        assertEquals("Je eerste pull-up", t.goal(Aim.PullUps, 1.0, ""))
        assertEquals("50 push-ups op rij", t.goal(Aim.PushUps, 50.0, ""))
        assertEquals("3 min planken", t.goal(Aim.Plank, 180.0, ""))
        val step = goals.preview(make(Aim.PushUps, 20.0, 50.0)).weeks.first().steps.first()
        assertTrue(step.work.first().let { t.plan(it) }.startsWith("5 × 11"), step.work.first().let { t.plan(it) })
    }
}
