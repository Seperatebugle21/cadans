package app.cadans.coach

import app.cadans.health.Confidence
import app.cadans.health.Pattern
import app.cadans.health.PatternKind
import app.cadans.health.RecoveryBand
import app.cadans.health.RecoveryEstimate
import app.cadans.health.SleepSummary
import app.cadans.model.AgeBand
import app.cadans.model.CoachPermission
import app.cadans.model.ConsentLog
import app.cadans.model.EnergyAim
import app.cadans.model.Muscle
import app.cadans.model.NutritionTarget
import app.cadans.model.Routine
import app.cadans.training.LoadState
import app.cadans.training.NextTarget
import app.cadans.training.ProgressStep
import kotlinx.serialization.Serializable

enum class InsightKind(val needs: Set<CoachPermission>) {
    RecoveryLow(setOf(CoachPermission.Recovery)),
    LoadSpike(setOf(CoachPermission.Training)),
    EatingTooLittle(setOf(CoachPermission.Nutrition)),
    LosingTooFast(setOf(CoachPermission.Health)),
    SleepShort(setOf(CoachPermission.Sleep)),
    BedtimeVaries(setOf(CoachPermission.Sleep)),
    ReadyToProgress(setOf(CoachPermission.Training)),
    Stalled(setOf(CoachPermission.Training)),
    MuscleBehind(setOf(CoachPermission.Training)),
    ProteinLow(setOf(CoachPermission.Nutrition)),
    FiberLow(setOf(CoachPermission.Nutrition)),

    /** Every pattern has its own needs, see [Pattern]. */
    Together(emptySet()),
    OnARoll(setOf(CoachPermission.Training)),
}

enum class Amount { Minutes, Kilograms, Grams, Kilocalories, Count, Percent, Score, Five, Name }

/** One number the advice rests on. The app shows these under "Why am I seeing this?". */
data class Fact(val label: String, val amount: Amount, val value: Double = 0.0, val name: String = "", val pattern: Pattern? = null)

data class Insight(val kind: InsightKind, val facts: List<Fact>, val proposal: ProposedChange? = null)

/** A change the coach may suggest. It does nothing until the user approves it. */
@Serializable
sealed interface ProposedChange {
    @Serializable
    data class NewTarget(val before: NutritionTarget, val after: NutritionTarget) : ProposedChange

    @Serializable
    data class NewRoutine(val before: Routine, val after: Routine) : ProposedChange
}

@Serializable
enum class ProposalStatus { Open, Approved, Declined }

@Serializable
data class Proposal(
    val id: String,
    val kind: String,
    val change: ProposedChange,
    val createdAtMs: Long,
    val status: ProposalStatus = ProposalStatus.Open,
    val decidedAtMs: Long? = null,
)

/** Something the coach remembers. Always visible to the user, who can edit or delete it. */
@Serializable
data class CoachMemory(val id: String, val text: String, val createdAtMs: Long, val byUser: Boolean)

data class IntakeWeek(val loggedDays: Int, val energy: Double, val protein: Double, val fiber: Double?)

data class ExerciseProgress(
    val exerciseId: String,
    val name: String,
    val primary: List<Muscle>,
    val next: NextTarget?,
    val weeksFlat: Int,
    val routine: Routine? = null,
)

/** Everything the coach may look at. Parts the user did not allow are left out before it is built. */
data class CoachInput(
    val age: AgeBand,
    val consents: ConsentLog,
    val recovery: RecoveryEstimate? = null,
    val load: LoadState? = null,
    val sleep: SleepSummary? = null,
    val sleepGoalMinutes: Int = 480,
    val intake: IntakeWeek? = null,
    val target: NutritionTarget? = null,
    val restingKcal: Int? = null,
    val weightKg: Double? = null,
    val weightChangePerWeek: Double? = null,
    val exercises: List<ExerciseProgress> = emptyList(),
    val musclesBehind: List<Pair<Muscle, Double>> = emptyList(),
    val weeksOnTrack: Int = 0,
    val pattern: Pattern? = null,
)

/**
 * Turns data into advice with fixed rules. It is not a language model and is never presented as
 * one: every insight comes from a threshold below and carries the numbers behind it.
 */
object Coach {
    const val MIN_NIGHTS = 4
    const val MIN_LOGGED_DAYS = 4
    const val SPIKE_RATIO = 1.4
    const val STALL_WEEKS = 3

    fun insights(input: CoachInput): List<Insight> = InsightKind.entries
        .filter { kind -> kind.needs.all(input.consents::allows) }
        .mapNotNull { rule(it, input) }

    private fun rule(kind: InsightKind, i: CoachInput): Insight? = when (kind) {
        InsightKind.RecoveryLow -> i.recovery?.takeIf { it.band == RecoveryBand.Low && it.confidence != Confidence.Low }?.let { r ->
            Insight(kind, listOf(Fact("recovery_score", Amount.Score, r.score.toDouble())))
        }
        InsightKind.LoadSpike -> i.load?.ratio?.takeIf { it > SPIKE_RATIO }?.let {
            Insight(kind, listOf(Fact("load_vs_usual", Amount.Percent, it * 100)))
        }
        InsightKind.EatingTooLittle -> eatingTooLittle(i)
        InsightKind.LosingTooFast -> losingTooFast(i)
        InsightKind.SleepShort -> i.sleep?.takeIf { it.nights >= MIN_NIGHTS && it.averageMinutes < i.sleepGoalMinutes - 60 }?.let {
            Insight(kind, listOf(Fact("average_sleep", Amount.Minutes, it.averageMinutes.toDouble()), Fact("nights", Amount.Count, it.nights.toDouble())))
        }
        InsightKind.BedtimeVaries -> i.sleep?.bedtimeSpreadMinutes?.takeIf { it > 60 }?.let {
            Insight(kind, listOf(Fact("bedtime_spread", Amount.Minutes, it.toDouble())))
        }
        InsightKind.ReadyToProgress -> i.exercises.filter { it.next?.step == ProgressStep.AddWeight }.takeIf { it.isNotEmpty() }?.let { ready ->
            Insight(kind, ready.take(3).map { Fact("next_weight", Amount.Kilograms, it.next?.weightKg ?: 0.0, it.name) })
        }
        InsightKind.Stalled -> i.exercises.filter { it.weeksFlat >= STALL_WEEKS }.maxByOrNull { it.weeksFlat }?.let {
            Insight(kind, listOf(Fact("weeks_flat", Amount.Count, it.weeksFlat.toDouble(), it.name)))
        }
        InsightKind.MuscleBehind -> i.musclesBehind.minByOrNull { it.second }?.let { (muscle, sets) ->
            Insight(kind, listOf(Fact("sets_per_week", Amount.Count, sets, muscle.name)), addSet(i, muscle))
        }
        InsightKind.ProteinLow -> {
            val goal = i.target?.proteinG
            i.intake?.takeIf { goal != null && it.loggedDays >= MIN_LOGGED_DAYS && it.protein < goal * 0.8 }?.let {
                Insight(kind, listOf(Fact("average_protein", Amount.Grams, it.protein), Fact("target_protein", Amount.Grams, goal!!.toDouble())))
            }
        }
        InsightKind.FiberLow -> {
            val goal = i.target?.fiberG
            i.intake?.takeIf { goal != null && it.loggedDays >= MIN_LOGGED_DAYS && it.fiber != null && it.fiber < goal * 0.7 }?.let {
                Insight(kind, listOf(Fact("average_fiber", Amount.Grams, it.fiber!!), Fact("target_fiber", Amount.Grams, goal!!.toDouble())))
            }
        }
        InsightKind.Together -> i.pattern?.let { Insight(kind, together(it)) }
        InsightKind.OnARoll -> i.weeksOnTrack.takeIf { it >= 3 }?.let { Insight(kind, listOf(Fact("weeks_on_track", Amount.Count, it.toDouble()))) }
    }

    /** Never shown to minors as a number, because the app gives them no energy figures at all. */
    private fun eatingTooLittle(i: CoachInput): Insight? {
        val resting = i.restingKcal ?: return null
        val week = i.intake ?: return null
        if (i.age.isMinor || week.loggedDays < 5 || week.energy >= resting * 0.9) return null
        return Insight(InsightKind.EatingTooLittle, listOf(Fact("average_energy", Amount.Kilocalories, week.energy), Fact("resting_energy", Amount.Kilocalories, resting.toDouble())))
    }

    /** Losing more than 1 % of body weight a week costs muscle; the proposal eats part of the deficit back. */
    private fun losingTooFast(i: CoachInput): Insight? {
        val weight = i.weightKg ?: return null
        val change = i.weightChangePerWeek ?: return null
        if (i.age.isMinor || change > -0.01 * weight) return null
        val target = i.target
        val proposal = if (target?.energyKcal != null && target.aim == EnergyAim.Lose && CoachPermission.Nutrition in i.consents.granted) {
            ProposedChange.NewTarget(target, target.copy(energyKcal = target.energyKcal + 200, carbsG = target.carbsG?.plus(50)))
        } else {
            null
        }
        return Insight(InsightKind.LosingTooFast, listOf(Fact("weight_per_week", Amount.Kilograms, change)), proposal)
    }

    /** Adds one set to an exercise the user already does for this muscle. */
    private fun addSet(i: CoachInput, muscle: Muscle): ProposedChange? {
        val candidate = i.exercises.firstOrNull { it.routine != null && muscle in it.primary } ?: return null
        val routine = candidate.routine ?: return null
        val after = routine.copy(exercises = routine.exercises.map { if (it.exerciseId == candidate.exerciseId && it.sets < 5) it.copy(sets = it.sets + 1) else it })
        return if (after == routine) null else ProposedChange.NewRoutine(routine, after)
    }

    private fun together(pattern: Pattern): List<Fact> {
        val amount = when (pattern.kind) {
            PatternKind.SleepAndTraining, PatternKind.FoodAndTraining -> Amount.Percent
            PatternKind.SleepAndEnergy -> Amount.Five
            PatternKind.SleepAndFood -> Amount.Kilocalories
            PatternKind.TrainingAndSleep -> Amount.Minutes
        }
        return listOf(
            Fact("pattern_low", amount, pattern.low, pattern = pattern),
            Fact("pattern_high", amount, pattern.high, pattern = pattern),
            Fact("link_strength", Amount.Name, pattern.link.rho, pattern.link.strength.name),
            Fact("days_compared", Amount.Count, pattern.link.days.toDouble()),
        )
    }
}
