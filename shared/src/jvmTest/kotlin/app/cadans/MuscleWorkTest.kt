package app.cadans

import app.cadans.app.DayCall
import app.cadans.app.LogDraft
import app.cadans.model.ActivityType
import app.cadans.model.Muscle
import app.cadans.model.Routine
import app.cadans.model.Schedule
import app.cadans.model.Workout
import app.cadans.store.Days
import app.cadans.text.about
import app.cadans.text.name
import app.cadans.training.MuscleWork
import app.cadans.training.WorkLevel
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Which muscles worked on a day, how much, and which can work today. */
class MuscleWorkTest {
    private val now = TestNow()
    private val core = core(now, TestPlatform(lang = "nl")).apply { profiles.save(lifter()) }
    private val training = core.training
    private val muscles = core.muscles
    private val logs = core.logs
    private val today = now.today()

    private fun exercise(id: String) = checkNotNull(training.exercise(id))

    private fun List<MuscleWork>.of(muscle: Muscle) = firstOrNull { it.muscle == muscle }

    private fun draft(day: LocalDate, id: String, sets: Int, count: Int, kg: Double?): LogDraft = logs.blank(day).named(id).changed(logs.line(exercise(id)).withSets(sets).withCount(count).withKg(kg))

    private fun did(day: LocalDate, id: String, sets: Int, count: Int, kg: Double?, effort: Int? = null): Workout = assertNotNull(logs.save(draft(day, id, sets, count, kg).rated(effort))).workout

    private fun routine(name: String, vararg ids: String, days: Set<Int> = emptySet()): Routine =
        training.newRoutine(name).copy(exercises = ids.map { training.planned(exercise(it)) }, schedule = Schedule(Days.shift(today, -14), days).takeIf { days.isNotEmpty() }).also(training::saveRoutine)

    @Test
    fun aDayTellsWhatEveryMuscleDid() {
        did(today, "barbell-squat", 4, 8, 80.0, 8)
        val work = muscles.work(today, today)
        val quads = assertNotNull(work.of(Muscle.Quads))
        assertEquals(4.0, quads.sets)
        assertEquals(4 * 8 * 80.0, quads.kg)
        assertEquals(80.0, quads.top?.weightKg)
        assertEquals(8, quads.effort)
        assertEquals(WorkLevel.Solid, quads.level)
        val helper = assertNotNull(work.firstOrNull { it.muscle !in exercise("barbell-squat").primary }, "Something helps")
        assertEquals(2.0, helper.sets, "What helps counts half")
        assertEquals(0.0, helper.kg)
        assertNull(helper.top)
        assertNull(work.of(Muscle.Chest))
        assertEquals(Muscle.Quads, work.first().muscle)
        val t = core.texts()
        assertEquals("4 sets · 2.560 kg getild · zwaarste 80 kg × 8 · inspanning 8 op 10".lowercase(), t.about(quads).lowercase().replace('\u00a0', ' '))
        assertTrue("(helpt mee)" in t.name(helper.parts.single()))
        assertEquals(emptyList(), muscles.work(Days.shift(today, -1), Days.shift(today, -1)))
    }

    @Test
    fun whatIsStillBeingFilledInShowsAlready() {
        val work = muscles.work(logs.preview(draft(today, "pushups", 3, 20, null)))
        assertEquals(3.0, work.of(Muscle.Chest)?.sets)
        assertEquals(emptyList(), training.history())
        val pointed = muscles.work(logs.preview(logs.blank(today).named("Push day").tapped(Muscle.Chest)))
        assertTrue(pointed.single().pointed)
        assertEquals("Zelf aangetikt", core.texts().about(pointed.single()))
        assertEquals("Push day", pointed.single().parts.single().name)
        assertEquals(emptyList(), muscles.work(logs.preview(logs.blank(today))))
    }

    @Test
    fun everythingOfTheDayCounts() {
        did(today, "pushups", 3, 10, null)
        training.extras.add(exercise("pushups"), 60, false, null, today)
        core.health.addActivity(ActivityType.Running, today, now.at(today, 600), 60, null, 6, "")
        val work = muscles.work(today, today)
        val chest = assertNotNull(work.of(Muscle.Chest))
        assertTrue(chest.sets > 3.0, "${chest.sets}")
        assertEquals(1, chest.parts.size, "The same exercise stands there once")
        val calves = assertNotNull(work.of(Muscle.Calves), "Running trains the legs")
        assertEquals(0.0 to 60, calves.sets to calves.minutes, "Running has no sets")
        assertEquals("1 u · inspanning 6 op 10", core.texts().about(calves).lowercase().replace('\u00a0', ' '))
        assertEquals("1 u", core.texts().about(calves.parts.single()).replace('\u00a0', ' '))
        assertEquals(6, calves.effort)
    }

    @Test
    fun moreWeeksAreJudgedByTheWeek() {
        val from = muscles.since(4)
        assertEquals(Days.shift(today, -27), from)
        did(today, "barbell-squat", 9, 8, 60.0)
        assertEquals(WorkLevel.Heavy, muscles.work(today, today).of(Muscle.Quads)?.level)
        assertEquals(WorkLevel.Light, muscles.work(from, today).of(Muscle.Quads)?.level, "Nine sets in four weeks is little")
    }

    @Test
    fun aRestedBodyCanDoTheNextSchedule() {
        val legs = routine("Leg day", "barbell-squat", "leg-press")
        val advice = muscles.today()
        assertEquals(legs.id, advice.routine?.id)
        assertEquals(emptyList(), advice.tired)
        assertTrue(Muscle.Quads in advice.ready)
        assertEquals(emptyList(), advice.others)
        assertTrue(advice.title.isNotEmpty() && advice.lines.isNotEmpty())
    }

    @Test
    fun whatIsStillTiredGivesWayToSomethingElse() {
        routine("Leg day", "barbell-squat", "leg-press")
        now.advanceDays(1)
        val push = routine("Push day", "barbell-bench-press-medium-grip", "pushups")
        // Push was done long ago, and the legs yesterday outside a schedule, so the legs are in line but tired.
        val day = now.today()
        assertNotNull(logs.save(logs.of(push, Days.shift(day, -9)).let { d -> d.lines.fold(d) { all, line -> all.changed(line.withCount(8)) } }))
        did(Days.shift(day, -1), "barbell-squat", 12, 8, 100.0, 9)
        val advice = muscles.today()
        assertEquals("Vandaag past Push day beter", advice.title)
        assertEquals(push.id, advice.routine?.id)
        assertTrue("Leg day" in advice.lines.first() && "quadriceps" in advice.lines.first().lowercase(), advice.lines.first())
        assertEquals(listOf("Leg day" to false), advice.others.map { it.routine.name to it.ready })
        assertTrue(advice.tired.any { it.muscle == Muscle.Quads })
        assertFalse(Muscle.Quads in advice.ready)
    }

    @Test
    fun aPlannedTrainingStaysButSaysWhatIsTired() {
        val legs = routine("Leg day", "barbell-squat", "leg-press", days = setOf(today.dayOfWeek.isoDayNumber))
        did(Days.shift(today, -1), "barbell-squat", 12, 8, 100.0, 9)
        val advice = muscles.today()
        assertEquals(legs.id, advice.routine?.id)
        assertTrue(advice.lines.last().startsWith("Nog moe: "), "${advice.lines}")
    }

    @Test
    fun whoTrainedAlreadyIsDone() {
        routine("Leg day", "barbell-squat")
        did(today, "pushups", 3, 10, null)
        assertEquals(DayCall.Done, core.talk.day()?.call ?: DayCall.Done)
        val advice = muscles.today()
        assertNull(advice.routine)
        assertEquals(emptyList(), advice.others)
    }

    @Test
    fun earlierWeeksShowWhatWasDone() {
        val old = Days.shift(today, -14)
        assertFalse(training.hasBefore(today))
        did(old, "barbell-squat", 3, 8, 60.0)
        assertTrue(training.hasBefore(today))
        assertFalse(training.hasBefore(old))
        val week = training.weekOf(old)
        assertEquals(7, week.size)
        assertEquals(listOf(old), week.filter { it.trained }.map { it.day })
        assertEquals(1, week.first().day.dayOfWeek.isoDayNumber)
        val t = core.texts()
        assertTrue(t.spoken(week.first { it.trained }).endsWith("gedaan"), t.spoken(week.first { it.trained }))
        assertEquals(training.plannedWeek(), training.weekOf(today))
    }
}
