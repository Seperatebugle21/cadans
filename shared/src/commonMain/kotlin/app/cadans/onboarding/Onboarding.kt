package app.cadans.onboarding

import app.cadans.model.ActivityLevel
import app.cadans.model.ActivityType
import app.cadans.model.AgeBand
import app.cadans.model.Allergen
import app.cadans.model.CoachPermission
import app.cadans.model.EnergySex
import app.cadans.model.Equipment
import app.cadans.model.Experience
import app.cadans.model.FoodPattern
import app.cadans.model.Goal
import app.cadans.model.GoalType
import app.cadans.model.Profile
import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearsUntil

enum class OnboardingStep { Welcome, Birthday, TooYoung, Goals, Activities, Experience, Schedule, Equipment, Food, Body, Import, Coach, Ready }

/** What the user has answered so far. Unanswered optional questions stay empty. */
data class OnboardingAnswers(
    val birthDate: LocalDate? = null,
    val goals: List<GoalType> = emptyList(),
    val activities: Set<ActivityType> = emptySet(),
    val experience: Experience? = null,
    val trainingDays: Int = 3,
    val sessionMinutes: Int = 60,
    val equipment: Set<Equipment> = emptySet(),
    val foodPattern: FoodPattern = FoodPattern.Everything,
    val allergens: Set<Allergen> = emptySet(),
    val heightCm: Double? = null,
    val weightKg: Double? = null,
    val energySex: EnergySex = EnergySex.Unspecified,
    val activityLevel: ActivityLevel = ActivityLevel.LightlyActive,
    val pregnantOrNursing: Boolean = false,
    val permissions: Set<CoachPermission> = emptySet(),
)

/** Decides which questions a person sees. Each answer can add or remove later steps. */
class Onboarding(private val today: LocalDate) {

    fun steps(a: OnboardingAnswers): List<OnboardingStep> = buildList {
        add(OnboardingStep.Welcome)
        add(OnboardingStep.Birthday)
        val birth = a.birthDate ?: return@buildList
        if (AgeBand.of(birth.yearsUntil(today)) == AgeBand.Child) {
            add(OnboardingStep.TooYoung)
            return@buildList
        }
        add(OnboardingStep.Goals)
        if (a.goals.isEmpty()) return@buildList
        add(OnboardingStep.Activities)
        if (trains(a)) {
            add(OnboardingStep.Experience)
            add(OnboardingStep.Schedule)
        }
        if (lifts(a)) add(OnboardingStep.Equipment)
        add(OnboardingStep.Food)
        // Body data is only asked when a calculation needs it, and never from minors.
        if (!isMinor(a) && usesEnergyTarget(a)) add(OnboardingStep.Body)
        add(OnboardingStep.Import)
        add(OnboardingStep.Coach)
        add(OnboardingStep.Ready)
    }

    fun next(current: OnboardingStep, a: OnboardingAnswers): OnboardingStep? = steps(a).let { it.getOrNull(it.indexOf(current) + 1) }

    fun previous(current: OnboardingStep, a: OnboardingAnswers): OnboardingStep? = steps(a).let { it.getOrNull(it.indexOf(current) - 1) }

    /** Share of the way through, for a progress bar. Grows even when answers add steps. */
    fun progress(current: OnboardingStep): Double = (current.ordinal.toDouble() / OnboardingStep.Ready.ordinal)

    fun canContinue(step: OnboardingStep, a: OnboardingAnswers): Boolean = when (step) {
        OnboardingStep.Birthday -> a.birthDate != null && a.birthDate.yearsUntil(today) in 0..120
        OnboardingStep.TooYoung -> false
        OnboardingStep.Goals -> a.goals.isNotEmpty()
        OnboardingStep.Experience -> a.experience != null
        OnboardingStep.Body -> (a.heightCm == null || a.heightCm in 100.0..250.0) && (a.weightKg == null || a.weightKg in 30.0..350.0)
        else -> true
    }

    fun profile(a: OnboardingAnswers): Profile = Profile(
        birthDate = requireNotNull(a.birthDate) { "A profile needs a birth date" },
        energySex = a.energySex,
        heightCm = a.heightCm,
        goals = a.goals.map { Goal(it) },
        experience = a.experience ?: Experience.Beginner,
        activityLevel = a.activityLevel,
        activities = a.activities.toList(),
        trainingDaysPerWeek = a.trainingDays,
        sessionMinutes = a.sessionMinutes,
        equipment = a.equipment + Equipment.Bodyweight,
        foodPattern = a.foodPattern,
        allergens = a.allergens,
        pregnantOrNursing = a.pregnantOrNursing,
    )

    fun isMinor(a: OnboardingAnswers): Boolean = a.birthDate?.let { AgeBand.of(it.yearsUntil(today)).isMinor } ?: true

    /** Losing weight is not offered as a goal to minors. */
    fun goalChoices(a: OnboardingAnswers): List<GoalType> = GoalType.entries.filter { it != GoalType.LoseFat || !isMinor(a) }

    fun trains(a: OnboardingAnswers): Boolean = lifts(a) || a.activities.isNotEmpty() || a.goals.any { it in SPORT_GOALS }

    fun lifts(a: OnboardingAnswers): Boolean = a.goals.any { it in LIFTING_GOALS } || ActivityType.Gym in a.activities || ActivityType.Calisthenics in a.activities

    private fun usesEnergyTarget(a: OnboardingAnswers): Boolean = a.goals.any { it in ENERGY_GOALS }

    private companion object {
        val LIFTING_GOALS = setOf(GoalType.BuildMuscle, GoalType.GetStronger, GoalType.LoseFat)
        val SPORT_GOALS = setOf(GoalType.CardioFitness, GoalType.RunFurther, GoalType.CycleFurther, GoalType.BuildHabit)
        val ENERGY_GOALS = setOf(GoalType.BuildMuscle, GoalType.LoseFat, GoalType.GeneralHealth, GoalType.GetStronger)
    }
}
