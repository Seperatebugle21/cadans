package app.cadans.app

import app.cadans.model.ActivityType
import app.cadans.model.Exercise
import app.cadans.model.Metric
import app.cadans.model.Milestone
import app.cadans.model.MilestoneKind
import app.cadans.nutrition.Targets
import app.cadans.store.Days
import app.cadans.store.RecordStore
import app.cadans.store.Shelves
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

enum class MilestonePace { Reached, OnCourse, Behind, Late, Open, NoData }

/** [share] runs from 0 at the start to 1 at the target. */
data class MilestoneProgress(val milestone: Milestone, val now: Double?, val share: Double, val pace: MilestonePace, val reachedOn: LocalDate?)

/** What the user wants to reach. Progress always comes from logged data; nobody has to tick anything off. */
class MilestoneBook internal constructor(
    private val store: RecordStore,
    private val shelves: Shelves,
    private val profiles: ProfileBook,
    private val training: TrainingBook,
    private val health: HealthBook,
) {
    enum class Problem { Number, AlreadyThere, PastDay, NotForMinors, NotNow, TooLight, TooFast }

    /** Body weight is no subject for a goal under 18. */
    fun kinds(): List<MilestoneKind> = MilestoneKind.entries.filter { it != MilestoneKind.Weight || !minor() }

    fun any(): Boolean = store.all(shelves.milestones).isNotEmpty()

    /** The open ones first, the nearest day on top. */
    @Throws(Exception::class)
    fun all(): List<MilestoneProgress> = store.all(shelves.milestones).filter { it.kind in kinds() }.map(::progress)
        .sortedWith(compareBy({ it.pace == MilestonePace.Reached }, { it.milestone.by ?: LocalDate(9999, 1, 1) }, { it.milestone.setOn }, { it.milestone.id }))

    fun delete(id: String) = store.delete(shelves.milestones, id)

    fun addWeight(kg: Double, by: LocalDate?): Problem? = add(Milestone(store.newId(), MilestoneKind.Weight, kg, today(), health.latest(Metric.Weight)?.value, by))

    fun addLift(exercise: Exercise, kg: Double, by: LocalDate?): Problem? =
        add(Milestone(store.newId(), MilestoneKind.Lift, kg, today(), lifts(exercise.id).maxOfOrNull { it.value }, by, exerciseId = exercise.id, exerciseName = exercise.name))

    fun addDistance(type: ActivityType, metres: Double, by: LocalDate?): Problem? =
        add(Milestone(store.newId(), MilestoneKind.Distance, metres, today(), distances(type, Days.shift(today(), -365)).maxOfOrNull { it.value }, by, activity = type))

    /** Saves it, or tells why it was refused. */
    private fun add(milestone: Milestone): Problem? = check(milestone) ?: null.also { store.save(shelves.milestones, milestone) }

    private fun check(m: Milestone): Problem? {
        val start = m.start
        return when {
            m.target !in sensible(m.kind) -> Problem.Number
            m.by != null && m.by <= m.setOn -> Problem.PastDay
            m.kind == MilestoneKind.Weight -> checkWeight(m)
            start != null && start >= m.target -> Problem.AlreadyThere
            else -> null
        }
    }

    private fun checkWeight(m: Milestone): Problem? {
        val profile = profiles.profile() ?: return Problem.Number
        val losing = m.start == null || m.target < m.start
        val bmi = profile.heightCm?.let { Targets.bmi(m.target, it) }
        return when {
            minor() -> Problem.NotForMinors
            m.start == m.target -> Problem.AlreadyThere
            losing && profile.pregnantOrNursing -> Problem.NotNow
            losing && bmi != null && bmi < Targets.UNDERWEIGHT_BMI -> Problem.TooLight
            m.start != null && m.by != null && perWeek(m.start, m) > MAX_WEEKLY_CHANGE -> Problem.TooFast
            else -> null
        }
    }

    private fun perWeek(start: Double, m: Milestone): Double = kotlin.math.abs(m.target - start) / start / (m.setOn.daysUntil(m.by!!) / 7.0)

    private fun progress(m: Milestone): MilestoneProgress {
        val values = values(m)
        val start = m.start ?: if (m.kind == MilestoneKind.Weight) values.firstOrNull()?.value else 0.0
        val down = start != null && m.target < start
        fun there(value: Double) = if (down) value <= m.target else value >= m.target
        // A weight goes both ways, so the newest counts. A lift or a distance stays done.
        val now = if (m.kind == MilestoneKind.Weight) values.lastOrNull()?.value ?: m.start else (values.map { it.value } + listOfNotNull(m.start)).maxOrNull()
        val reachedOn = values.firstOrNull { there(it.value) }?.day
        val share = when {
            reachedOn != null -> 1.0
            now == null || start == null || start == m.target -> 0.0
            else -> ((now - start) / (m.target - start)).coerceIn(0.0, 1.0)
        }
        val pace = when {
            reachedOn != null -> MilestonePace.Reached
            m.by != null && today() > m.by -> MilestonePace.Late
            now == null -> MilestonePace.NoData
            m.by == null -> MilestonePace.Open
            share >= m.setOn.daysUntil(today()).toDouble() / m.setOn.daysUntil(m.by) - SLACK -> MilestonePace.OnCourse
            else -> MilestonePace.Behind
        }
        return MilestoneProgress(m, now, share, pace, reachedOn)
    }

    /** One value for each day since it was set, oldest first. */
    private fun values(m: Milestone): List<DayValue> = when (m.kind) {
        MilestoneKind.Weight -> health.daily(Metric.Weight, m.setOn, today())
        MilestoneKind.Lift -> lifts(m.exerciseId.orEmpty()).filter { it.day >= m.setOn }
        MilestoneKind.Distance -> m.activity?.let { distances(it, m.setOn) }.orEmpty()
    }

    private fun lifts(exerciseId: String): List<DayValue> = training.history().asReversed().mapNotNull { workout ->
        val best = workout.exercises.filter { it.exerciseId == exerciseId }.flatMap { it.sets }.filter { it.countsAsWork && (it.reps ?: 0) > 0 }.mapNotNull { it.weightKg }.maxOrNull()
        best?.let { DayValue(store.now.dayOf(workout.startedAtMs), it) }
    }

    private fun distances(type: ActivityType, from: LocalDate): List<DayValue> =
        health.activities(from, today()).asReversed().mapNotNull { a -> a.distanceM?.takeIf { a.type == type }?.let { DayValue(a.day, it) } }

    private fun sensible(kind: MilestoneKind) = when (kind) {
        MilestoneKind.Weight -> health.sensible(Metric.Weight)
        MilestoneKind.Lift -> 1.0..600.0
        MilestoneKind.Distance -> 100.0..1_000_000.0
    }

    private fun today() = store.now.today()
    private fun minor() = profiles.profile()?.ageBandOn(today())?.isMinor ?: true

    private companion object {
        /** Losing more than this share of the body weight in a week costs muscle and is hard to keep. */
        const val MAX_WEEKLY_CHANGE = 0.01
        const val SLACK = 0.1
    }
}
