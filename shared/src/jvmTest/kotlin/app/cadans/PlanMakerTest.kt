package app.cadans

import app.cadans.model.Equipment
import app.cadans.model.Exercise
import app.cadans.model.Experience
import app.cadans.model.Goal
import app.cadans.model.GoalType
import app.cadans.model.Muscle
import app.cadans.model.Workout
import app.cadans.store.Days
import app.cadans.text.T
import app.cadans.text.Texts
import app.cadans.text.daysWhy
import app.cadans.text.effort
import app.cadans.text.notes
import app.cadans.text.of
import app.cadans.training.MuscleFocus
import app.cadans.training.PlanIntensity
import app.cadans.training.PlanNote
import app.cadans.training.PlanProposal
import app.cadans.training.PlanWish
import app.cadans.training.VolumeGuide
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlanMakerTest {
    private val now = TestNow()
    private val platform = TestPlatform()
    private val core = core(now, platform)
    private val library = core.training.exercises().associateBy { it.id }
    private val gym = Equipment.entries.toSet()

    private fun person(experience: Experience = Experience.Intermediate, born: Int = 1995, goal: GoalType = GoalType.BuildMuscle) =
        core.profiles.save(lifter().copy(birthDate = Days.of(born, 1, 1), experience = experience, goals = listOf(Goal(goal))))

    private fun ask(wish: PlanWish, chosen: Set<Int>? = null, replace: Boolean = true) = assertNotNull(core.training.propose(wish, chosen, replace, core.texts()))

    private fun PlanProposal.exercises(): List<Exercise> = sessions.flatMap { it.routine.exercises }.map { library.getValue(it.exerciseId) }

    private fun PlanProposal.sets(muscle: Muscle): Double = sessions.flatMap { it.routine.exercises }.sumOf { row ->
        library.getValue(row.exerciseId).let { if (muscle in it.primary) row.sets.toDouble() else if (muscle in it.secondary) row.sets / 2.0 else 0.0 }
    }

    private fun show(proposal: PlanProposal) = proposal.sessions.joinToString("\n") { s ->
        "${s.weekday} ${s.routine.name} ${s.minutes} min: " + s.routine.exercises.joinToString("; ") { "${it.name} ${it.sets}x${it.reps.low}-${it.reps.high}/${it.restSeconds}" }
    } + "\n" + proposal.notes.joinToString("\n") { "  - " + core.texts().of(it) }

    @Test
    fun everyWishGivesAPlanThatKeepsToWhatWasAsked() {
        val wishes = listOf(emptySet(), setOf(MuscleFocus.Chest, MuscleFocus.Triceps), setOf(MuscleFocus.Back, MuscleFocus.Quads, MuscleFocus.Core), setOf(MuscleFocus.Glutes, MuscleFocus.Hamstrings)) + MuscleFocus.entries.map(::setOf)
        for (experience in Experience.entries) {
            person(experience)
            val most = VolumeGuide.range(experience).last
            for (focus in wishes) for (owned in listOf(emptySet(), setOf(Equipment.Dumbbell), gym)) for (intensity in PlanIntensity.entries) for ((days, minutes) in listOf(1 to 90, 2 to 45, 3 to 20, 4 to 60, 6 to 120)) {
                val wish = PlanWish(focus, intensity, minutes, days, owned)
                val plan = ask(wish)
                val about = "$experience $wish\n${show(plan)}"
                assertTrue(plan.sessions.size in 1..minOf(days, plan.most), about)
                assertEquals(plan.sessions.size, plan.weekdays.size, about)
                for (session in plan.sessions) {
                    val exercises = session.routine.exercises.map { library.getValue(it.exerciseId) }
                    assertEquals(exercises.size, exercises.distinct().size, about)
                    assertTrue(exercises.all { it.equipment == null || it.equipment == Equipment.Bodyweight || it.equipment in owned }, about)
                    assertTrue(exercises.all { it.level <= experience || it.level == Experience.Beginner }, about)
                    assertTrue(session.minutes <= minutes + 3 || exercises.size == 1, about)
                    if (focus.isNotEmpty()) assertTrue(exercises.all { e -> focus.any { f -> f.muscles.any { it in e.primary + e.secondary } } }, about)
                    assertEquals(setOf(session.weekday), session.routine.schedule?.weekdays, about)
                }
                for (muscle in VolumeGuide.trackedMuscles) {
                    val direct = plan.sessions.flatMap { it.routine.exercises }.filter { muscle in library.getValue(it.exerciseId).primary }.sumOf { it.sets }
                    assertTrue(direct <= most, "$muscle $direct\n$about")
                }
                assertTrue(plan.notes.none { it is PlanNote.NoRest || it is PlanNote.Busy }, about)
            }
        }
    }

    @Test
    fun whatSomebodyChoosesIsTrained() {
        person()
        for (focus in MuscleFocus.entries) {
            val plan = ask(PlanWish(setOf(focus), days = 2, equipment = gym))
            assertTrue(focus.muscles.maxOf { plan.sets(it) } >= VolumeGuide.range(Experience.Intermediate).first, "$focus\n${show(plan)}")
            assertTrue(plan.exercises().all { e -> focus.muscles.any { it in e.primary } }, "$focus\n${show(plan)}")
        }
        // For the whole body everything large gets work of its own in a week.
        val whole = ask(PlanWish(days = 3, equipment = gym))
        for (muscle in listOf(Muscle.Chest, Muscle.Lats, Muscle.Shoulders, Muscle.Quads, Muscle.Hamstrings, Muscle.Glutes, Muscle.Abs)) assertTrue(whole.sets(muscle) >= 3, "$muscle\n${show(whole)}")
        // Without any equipment there is no exercise for the biceps alone, and the plan says so.
        val home = ask(PlanWish(setOf(MuscleFocus.Biceps), days = 2, minutes = 30))
        assertTrue(home.sets(Muscle.Biceps) > 0)
        assertContains(home.notes, PlanNote.Along(listOf(MuscleFocus.Biceps)))
    }

    @Test
    fun harderMeansMoreWeightMoreSetsAndMoreRest() {
        person(goal = GoalType.GetStronger)
        val (light, normal, hard) = PlanIntensity.entries.map { ask(PlanWish(intensity = it, equipment = gym)).sessions.first().routine.exercises.first() }
        assertTrue(light.sets < normal.sets && normal.sets < hard.sets)
        assertTrue(light.reps.low > normal.reps.low && normal.reps.low > hard.reps.low)
        assertTrue(light.restSeconds < normal.restSeconds && normal.restSeconds < hard.restSeconds)
        assertEquals(3, hard.reps.low)
        // Somebody who starts, or is under 18, never gets fewer than six repetitions.
        for ((experience, born) in listOf(Experience.Beginner to 1990, Experience.Intermediate to 2011)) {
            person(experience, born, GoalType.GetStronger)
            val plan = ask(PlanWish(intensity = PlanIntensity.Hard, equipment = gym))
            assertTrue(plan.sessions.flatMap { it.routine.exercises }.all { it.reps.low >= 6 }, show(plan))
            assertContains(plan.notes, PlanNote.Careful)
        }
    }

    @Test
    fun moreThanThreeDaysDivideTheMuscles() {
        person()
        val names = { days: Int, focus: Set<MuscleFocus> -> ask(PlanWish(focus, days = days, equipment = gym)).sessions.map { it.routine.name } }
        assertEquals(listOf("Full body A", "Full body B", "Full body C"), names(3, emptySet()))
        assertEquals(listOf("Upper body A", "Lower body A", "Upper body B", "Lower body B"), names(4, emptySet()))
        assertEquals(listOf("Push A", "Pull A", "Legs A", "Push B", "Pull B", "Legs B"), names(6, emptySet()))
        assertEquals(listOf("Chest, triceps"), names(1, setOf(MuscleFocus.Triceps, MuscleFocus.Chest)))
        assertEquals(listOf("Chest A", "Back, abs A", "Chest B", "Back, abs B"), names(4, setOf(MuscleFocus.Core, MuscleFocus.Back, MuscleFocus.Chest)))
        // Muscles that work together need a day in between.
        val chest = ask(PlanWish(setOf(MuscleFocus.Chest), days = 5, equipment = gym))
        assertEquals(listOf(1, 3, 5), chest.sessions.map { it.weekday })
        assertContains(chest.notes, PlanNote.FewerDays(3))
        assertContains(chest.notes, PlanNote.Enough)
    }

    @Test
    fun daysThatSomebodyPicksAreKept() {
        person()
        val plan = ask(PlanWish(days = 3, equipment = gym), setOf(7, 1))
        assertEquals(listOf(1, 7), plan.sessions.map { it.weekday })
        assertContains(plan.notes, PlanNote.NoRest(listOf(1)), "Monday comes right after Sunday")
        assertFalse(plan.usual)
        assertEquals(5, ask(PlanWish(days = 1, equipment = gym), setOf(1, 2, 3, 5, 6)).sessions.size)
    }

    @Test
    fun aSecondPlanGoesAroundTheFirst() {
        person()
        core.training.accept(ask(PlanWish(days = 3, equipment = gym)), replace = true, fixedDays = true)
        val names = core.training.routines().map { it.name }
        val wish = PlanWish(setOf(MuscleFocus.Core, MuscleFocus.Biceps), days = 2, minutes = 20, equipment = gym)
        val more = ask(wish, replace = false)
        assertTrue(more.weekdays.none { it in setOf(1, 3, 5) }, show(more))
        assertTrue(ask(wish, replace = true).weekdays.any { it in setOf(1, 3, 5) })
        assertContains(ask(wish, setOf(1, 4), replace = false).notes, PlanNote.Busy(1, listOf("Full body A")))
        core.training.accept(more, replace = false, fixedDays = true)
        assertEquals(5, core.training.routines().size)
        assertTrue(core.training.routines().map { it.name }.containsAll(names))
        assertEquals(5, core.training.routines().flatMap { it.schedule!!.weekdays }.distinct().size)
    }

    @Test
    fun replacingKeepsTheOldOnesInTheTrash() {
        person()
        val wish = PlanWish(days = 2, equipment = gym)
        core.training.accept(ask(wish), replace = false, fixedDays = true)
        core.training.accept(ask(wish), replace = false, fixedDays = false)
        assertEquals(listOf("Full body A", "Full body A 2", "Full body B", "Full body B 2"), core.training.routines().map { it.name }.sorted())
        assertEquals(2, core.training.routines().count { it.schedule == null }, "without fixed days it waits for a moment that suits")
        core.training.accept(ask(wish), replace = true, fixedDays = true)
        assertEquals(listOf("Full body A", "Full body B"), core.training.routines().map { it.name })
        assertEquals(4, core.trash.items().size)
    }

    @Test
    fun theDaysOfTheLastWeeksCount() {
        person()
        val monday = Days.startOfWeek(now.today())
        for (week in 1..4) for (day in listOf(1, 3, 5)) {
            val start = now.at(Days.shift(monday, day - 7 * week), 18 * 60)
            core.training.saveWorkout(Workout("$week$day", "Gym", start, start + 3_600_000))
        }
        val plan = ask(PlanWish(days = 3, equipment = gym))
        assertEquals(setOf(2, 4, 6), plan.weekdays, show(plan))
        assertTrue(plan.usual)
        assertEquals("Suggested: days on which you often train, with enough rest for your muscles.", core.texts().daysWhy(plan))
    }

    @Test
    fun aWishStartsWithTheProfileAndSurvivesTheTrip() {
        assertNull(core.training.planWish())
        assertNull(core.training.propose(PlanWish(), null, true, core.texts()))
        core.profiles.save(lifter().copy(trainingDaysPerWeek = 4, sessionMinutes = 150))
        val wish = assertNotNull(core.training.planWish())
        assertEquals(PlanWish(days = 4, minutes = 120, equipment = lifter().equipment), wish)
        val asked = wish.copy(focus = setOf(MuscleFocus.Back, MuscleFocus.Calves), intensity = PlanIntensity.Hard, minutes = 40)
        assertEquals(asked, PlanWish.of(asked.asText()))
    }

    @Test
    fun everythingAboutAPlanCanBeSaidInEveryLanguage() {
        val notes = listOf(
            PlanNote.FewerDays(3), PlanNote.Careful, PlanNote.Enough, PlanNote.NoMoreExercises, PlanNote.Along(listOf(MuscleFocus.Biceps, MuscleFocus.Glutes)),
            PlanNote.NoTime(listOf(MuscleFocus.Calves)), PlanNote.NoRest(listOf(1, 2)), PlanNote.Busy(3, listOf("Push A")),
        )
        for (language in Texts.SUPPORTED) {
            platform.lang = language
            val t = core.texts()
            val said = notes.map(t::of) + MuscleFocus.entries.map(t::of) + PlanIntensity.entries.flatMap { listOf(t.of(it), t.effort(it)) }
            assertTrue(said.none { it.isBlank() || '{' in it }, "$language $said")
        }
        platform.lang = "nl"
        assertEquals("Geen plaats voor kuiten. Kies meer minuten of een dag extra.", core.texts().of(PlanNote.NoTime(listOf(MuscleFocus.Calves))))
        assertEquals("Geen eigen oefening, maar je traint ze mee met de andere: biceps en bilspieren.", core.texts().of(notes[4]))
        person()
        assertEquals("Borst, triceps A", ask(PlanWish(setOf(MuscleFocus.Chest, MuscleFocus.Triceps), days = 2, equipment = gym)).sessions.first().routine.name)
        assertEquals("Jouw schema", core.texts()[T.PlanTitle])
    }
}
