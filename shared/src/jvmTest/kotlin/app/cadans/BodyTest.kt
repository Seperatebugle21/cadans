package app.cadans

import app.cadans.model.ActivityType
import app.cadans.model.Muscle
import app.cadans.text.Texts
import app.cadans.training.BodyMap
import app.cadans.training.MuscleFatigue
import app.cadans.training.MuscleState
import app.cadans.training.Readiness
import app.cadans.training.Strain
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The muscle map: which muscles are tired, and the picture of them. */
class BodyTest {
    private val now = TestNow()
    private val hour = 3_600_000L

    private fun List<MuscleState>.of(muscle: Muscle) = single { it.muscle == muscle }
    private fun after(sets: Double, hours: Int) = MuscleFatigue.states(listOf(Strain(0, mapOf(Muscle.Chest to sets))), hours * hour).of(Muscle.Chest)

    @Test
    fun aMuscleRecoversInOneToThreeDays() {
        assertEquals(Readiness.Tired, after(3.0, 0).readiness)
        assertEquals(Readiness.Recovering, after(3.0, 12).readiness)
        assertEquals(Readiness.Ready, after(3.0, 36).readiness)
        assertEquals(Readiness.Tired, after(8.0, 24).readiness)
        assertEquals(Readiness.Recovering, after(8.0, 48).readiness)
        assertEquals(Readiness.Ready, after(8.0, 72).readiness)
        assertEquals(Readiness.Ready, after(0.8, 0).readiness, "One set of something that only helps does not tire")
        val much = after(20.0, 1)
        assertEquals(Readiness.Ready, after(20.0, ((much.readyAtMs!!) / hour).toInt()).readiness)
        assertNull(after(3.0, 36).readyAtMs)
        assertEquals(100, after(3.0, 500).percent)
        assertEquals(17, MuscleFatigue.states(emptyList(), 0).size)
    }

    @Test
    fun trainingActivitiesAndChallengesCount() {
        val core = core(now)
        core.profiles.save(lifter())
        assertTrue(core.training.muscles().all { it.readiness == Readiness.Ready && it.trainedAtMs == null })
        val bench = core.training.findExercises("bench press", null, null).first { Muscle.Chest in it.primary }
        val stretch = core.training.findExercises("hamstring stretch", null, null).first()
        val own = core.training.createExercise("Tire flip", null, listOf(Muscle.LowerBack), emptyList(), compound = true, timed = false)
        val routine = core.training.newRoutine("Push").copy(exercises = listOf(bench, stretch, own).map(core.training::planned))
        core.training.saveRoutine(routine)
        val workout = core.training.start(routine, "Push")
        core.training.finish(workout.copy(exercises = workout.exercises.map { e -> e.copy(sets = e.sets.map { it.copy(done = true) }) }), null)
        val states = core.training.muscles()
        assertEquals(Readiness.Tired, states.of(Muscle.Chest).readiness)
        assertEquals(Readiness.Tired, states.of(Muscle.LowerBack).readiness, "An own exercise counts as well")
        assertEquals(Readiness.Ready, states.of(Muscle.Hamstrings).readiness, "Stretching does not tire")
        assertTrue(states.of(Muscle.Triceps).tired in 0.1..<states.of(Muscle.Chest).tired)

        core.health.addActivity(ActivityType.Running, now.today(), now.ms() - hour, 60, null, null, "")
        assertEquals(Readiness.Tired, core.training.muscles().of(Muscle.Calves).readiness)
        now.advanceDays(4)
        assertTrue(core.training.muscles().all { it.readiness == Readiness.Ready })
    }

    @Test
    fun theLinesAreRightInEveryLanguage() {
        val states = MuscleFatigue.states(listOf(Strain(now.ms() - hour, mapOf(Muscle.Chest to 6.0, Muscle.Triceps to 2.5))), now.ms())
        val dutch = Texts("nl", now)
        assertEquals(listOf("Moe: borst", "Nog aan het herstellen: triceps"), dutch.tired(states))
        assertEquals("Müde: Brust", Texts("de", now).tired(states).first())
        for (language in Texts.SUPPORTED) {
            val t = Texts(language, now)
            assertEquals(1, t.tired(MuscleFatigue.states(emptyList(), now.ms())).size)
            for (state in states) assertTrue('{' !in t.about(state) && t.about(state).isNotBlank())
        }
    }

    @Test
    fun everyMuscleIsOnThePictureAndCanBeTouched() {
        assertEquals(Muscle.entries.toSet(), (BodyMap.front + BodyMap.back).map { it.muscle!! }.toSet())
        for (behind in listOf(false, true)) for (part in if (behind) BodyMap.back else BodyMap.front) {
            val xs = part.points.filterIndexed { i, _ -> i % 2 == 0 }
            val ys = part.points.filterIndexed { i, _ -> i % 2 == 1 }
            assertTrue(xs.all { it in 0.0..BodyMap.WIDTH } && ys.all { it in 0.0..BodyMap.HEIGHT })
            assertEquals(part.muscle, BodyMap.at(xs.average(), ys.average(), behind), "${part.muscle}")
            assertEquals(part.muscle, BodyMap.at(BodyMap.WIDTH - xs.average(), ys.average(), behind), "Both halves are the same")
            assertEquals(0, (part.curve.size - 2) % 6)
            assertTrue(abs(part.curve[0] - part.curve[part.curve.size - 2]) < 0.001, "The line closes")
        }
        assertNull(BodyMap.at(3.0, 20.0, false))
        assertNotNull(BodyMap.at(45.0, 48.0, false))
    }
}
