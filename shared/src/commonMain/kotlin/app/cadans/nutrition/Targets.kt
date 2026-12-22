package app.cadans.nutrition

import app.cadans.model.AgeBand
import app.cadans.model.EnergyAim
import app.cadans.model.EnergySex
import app.cadans.model.GoalType
import app.cadans.model.NutritionTarget
import app.cadans.model.Profile
import kotlinx.datetime.LocalDate
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/** Why a target looks the way it does, or why there is none. Shown next to the numbers. */
enum class TargetNote {
    MinorNoEnergyTarget, PregnancyNoDeficit, UnderweightNoDeficit, MissingMeasurements,
    DeficitCapped, FloorApplied, SexUnspecifiedAverage,
}

data class TargetProposal(val target: NutritionTarget, val restingKcal: Int?, val maintenanceKcal: Int?, val notes: Set<TargetNote>)

/**
 * Energy and macro targets for adults. What the app calculates keeps to these limits:
 * - the deficit never exceeds 15 %, and the target never drops below resting energy use;
 * - no deficit when underweight, pregnant or nursing.
 *
 * An adult can still choose less after reading why it is not advised. Some limits stay closed: minors get no
 * calorie target at all, nobody who is underweight, pregnant or nursing goes below resting energy use, and
 * nobody goes below [FLOOR], because doctors only do that with supervision.
 */
object Targets {
    const val MAX_DEFICIT = 0.15
    const val SURPLUS = 0.08
    const val UNDERWEIGHT_BMI = 18.5

    /** NICE NG246 calls 800 to 1,200 kcal a low-energy diet, for a specialist service and at most twelve weeks. */
    const val FLOOR = 1200

    /** More than anybody eats day after day. A higher number is a typing mistake. */
    private const val CEILING = 10_000

    fun bmi(weightKg: Double, heightCm: Double): Double = weightKg / (heightCm / 100).let { it * it }

    /** Mifflin-St Jeor. Without a stated sex the mean of both constants is used, and the app says so. */
    fun restingEnergy(weightKg: Double, heightCm: Double, age: Int, sex: EnergySex): Double {
        val constant = when (sex) {
            EnergySex.Male -> 5.0
            EnergySex.Female -> -161.0
            EnergySex.Unspecified -> -78.0
        }
        return 10 * weightKg + 6.25 * heightCm - 5 * age + constant
    }

    fun aimFor(profile: Profile): EnergyAim = when (profile.goals.firstOrNull { it.type in ENERGY_GOALS }?.type) {
        GoalType.LoseFat -> EnergyAim.Lose
        GoalType.BuildMuscle -> EnergyAim.Gain
        else -> EnergyAim.Maintain
    }

    fun propose(profile: Profile, weightKg: Double?, today: LocalDate, wanted: EnergyAim = aimFor(profile)): TargetProposal {
        val water = 2000
        if (profile.ageBandOn(today) != AgeBand.Adult) {
            return TargetProposal(NutritionTarget(EnergyAim.Maintain, waterMl = water), null, null, setOf(TargetNote.MinorNoEnergyTarget))
        }
        val height = profile.heightCm
        if (weightKg == null || height == null) {
            return TargetProposal(NutritionTarget(EnergyAim.Maintain, waterMl = water), null, null, setOf(TargetNote.MissingMeasurements))
        }
        val notes = mutableSetOf<TargetNote>()
        if (profile.energySex == EnergySex.Unspecified) notes += TargetNote.SexUnspecifiedAverage
        val resting = restingEnergy(weightKg, height, profile.ageOn(today), profile.energySex)
        val maintenance = resting * profile.activityLevel.factor

        var aim = wanted
        if (aim == EnergyAim.Lose && profile.pregnantOrNursing) {
            aim = EnergyAim.Maintain
            notes += TargetNote.PregnancyNoDeficit
        }
        if (aim == EnergyAim.Lose && bmi(weightKg, height) < UNDERWEIGHT_BMI) {
            aim = EnergyAim.Maintain
            notes += TargetNote.UnderweightNoDeficit
        }
        var energy = when (aim) {
            EnergyAim.Lose -> {
                notes += TargetNote.DeficitCapped
                maintenance * (1 - MAX_DEFICIT)
            }
            EnergyAim.Maintain -> maintenance
            EnergyAim.Gain -> maintenance * (1 + SURPLUS)
        }
        if (energy < resting) {
            energy = resting
            notes += TargetNote.FloorApplied
        }
        return TargetProposal(macros(aim, energy, weightKg, height, water), resting.roundToInt(), maintenance.roundToInt(), notes)
    }

    private fun macros(aim: EnergyAim, energy: Double, weightKg: Double, heightCm: Double, water: Int): NutritionTarget {
        // Protein follows body weight, capped at the weight for a BMI of 27 so that it does not
        // climb with body fat.
        val reference = minOf(weightKg, 27 * (heightCm / 100) * (heightCm / 100))
        val protein = reference * when (aim) {
            EnergyAim.Lose -> 1.8
            EnergyAim.Gain -> 1.7
            EnergyAim.Maintain -> 1.4
        }
        val fat = max(energy * 0.30 / 9, weightKg * 0.6)
        val carbs = max(0.0, (energy - protein * 4 - fat * 9) / 4)
        return NutritionTarget(
            aim = aim,
            energyKcal = (energy / 10).roundToInt() * 10,
            proteinG = protein.roundToInt(),
            carbsG = carbs.roundToInt(),
            fatG = fat.roundToInt(),
            fiberG = (energy / 1000 * 14).roundToInt(),
            waterMl = water,
        )
    }

    /** With [mayInsist] it is advice, and somebody can choose the number anyway. The others are a firm no. */
    enum class ManualProblem(val mayInsist: Boolean = false) {
        NotForMinors, TooHigh, MissingMeasurements, Pregnant, Underweight, FarTooLow, BelowResting(true), DeficitTooLarge(true)
    }

    /** Checks a number the user typed against the limits for calculated targets, and against the ones that never move. */
    fun check(energyKcal: Int, profile: Profile, weightKg: Double?, today: LocalDate): ManualProblem? {
        if (profile.ageBandOn(today).isMinor) return ManualProblem.NotForMinors
        if (energyKcal > CEILING) return ManualProblem.TooHigh
        val height = profile.heightCm
        // Without a height and a weight nobody can tell what is safe.
        if (weightKg == null || height == null) return if (energyKcal < 1500) ManualProblem.MissingMeasurements else null
        val resting = restingEnergy(weightKg, height, profile.ageOn(today), profile.energySex)
        return when {
            energyKcal >= lowest(resting, profile) -> null
            profile.pregnantOrNursing -> ManualProblem.Pregnant
            bmi(weightKg, height) < UNDERWEIGHT_BMI -> ManualProblem.Underweight
            energyKcal < minOf(FLOOR.toDouble(), resting - 5) -> ManualProblem.FarTooLow
            energyKcal < resting - 5 -> ManualProblem.BelowResting
            else -> ManualProblem.DeficitTooLarge
        }
    }

    private fun lowest(resting: Double, profile: Profile): Double = max(resting - 5, resting * profile.activityLevel.factor * 0.75)

    /** The lowest number that passes without a warning, rounded up to tens. Null when it cannot be calculated. */
    fun lowestAdvised(profile: Profile, weightKg: Double?, today: LocalDate): Int? {
        val height = profile.heightCm
        if (weightKg == null || height == null || profile.ageBandOn(today).isMinor) return null
        return ceil(lowest(restingEnergy(weightKg, height, profile.ageOn(today), profile.energySex), profile) / 10).toInt() * 10
    }

    private val ENERGY_GOALS = setOf(GoalType.LoseFat, GoalType.BuildMuscle)
}
