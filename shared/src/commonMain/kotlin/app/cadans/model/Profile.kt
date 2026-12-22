package app.cadans.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearsUntil
import kotlinx.serialization.Serializable

@Serializable
enum class GoalType {
    BuildMuscle, GetStronger, LoseFat, GeneralHealth, SleepBetter, CardioFitness,
    RunFurther, CycleFurther, Mobility, Recover, BuildHabit,
}

@Serializable
data class Milestone(val title: String, val reachedOn: LocalDate? = null)

/** Goals are ranked by their position in [Profile.goals]; the first one matters most. */
@Serializable
data class Goal(
    val type: GoalType,
    val deadline: LocalDate? = null,
    val milestones: List<Milestone> = emptyList(),
)

@Serializable
enum class Experience { Beginner, Intermediate, Advanced }

@Serializable
enum class EnergySex { Female, Male, Unspecified }

@Serializable
enum class UnitSystem { Metric, Imperial }

@Serializable
enum class Equipment { Bodyweight, Dumbbell, Barbell, Kettlebell, Cable, Machine, Bands, Bench, PullUpBar }

@Serializable
enum class FoodPattern { Everything, Pescatarian, Vegetarian, Vegan }

@Serializable
enum class Allergen { Gluten, Milk, Eggs, Nuts, Peanuts, Fish, Shellfish, Soy, Sesame }

@Serializable
enum class ActivityLevel(val factor: Double) {
    Seated(1.35), LightlyActive(1.5), Active(1.7), VeryActive(1.9),
}

@Serializable
data class Profile(
    val birthDate: LocalDate,
    val displayName: String = "",
    val energySex: EnergySex = EnergySex.Unspecified,
    val heightCm: Double? = null,
    val units: UnitSystem = UnitSystem.Metric,
    val goals: List<Goal> = emptyList(),
    val experience: Experience = Experience.Beginner,
    val activityLevel: ActivityLevel = ActivityLevel.LightlyActive,
    val activities: List<ActivityType> = emptyList(),
    val trainingDaysPerWeek: Int = 3,
    val sessionMinutes: Int = 60,
    val equipment: Set<Equipment> = setOf(Equipment.Bodyweight),
    val foodPattern: FoodPattern = FoodPattern.Everything,
    val allergens: Set<Allergen> = emptySet(),
    val pregnantOrNursing: Boolean = false,
) {
    fun ageOn(day: LocalDate): Int = birthDate.yearsUntil(day)

    fun ageBandOn(day: LocalDate): AgeBand = AgeBand.of(ageOn(day))
}

/**
 * Belgium sets the age of digital consent at 13, other EU states go up to 16. Below 16 an account
 * needs a parent where national law says so; below 13 the app does not create an account at all.
 */
enum class AgeBand {
    Child, YoungTeen, Teen, Adult;

    val isMinor: Boolean get() = this != Adult

    companion object {
        fun of(age: Int): AgeBand = when {
            age < 13 -> Child
            age < 16 -> YoungTeen
            age < 18 -> Teen
            else -> Adult
        }
    }
}

/** Separate switches, because consent under the GDPR has to be specific. All start off. */
@Serializable
enum class CoachPermission { Training, Nutrition, Sleep, Recovery, Health, Memory, Proactive }

@Serializable
data class ConsentEntry(val permission: CoachPermission, val granted: Boolean, val atEpochMs: Long)

/** Keeps every decision, so the app can show when a permission was given or withdrawn. */
@Serializable
data class ConsentLog(val entries: List<ConsentEntry> = emptyList()) {
    fun allows(permission: CoachPermission): Boolean =
        entries.lastOrNull { it.permission == permission }?.granted ?: false

    fun record(permission: CoachPermission, granted: Boolean, atEpochMs: Long): ConsentLog =
        if (allows(permission) == granted) this else copy(entries = entries + ConsentEntry(permission, granted, atEpochMs))

    val granted: Set<CoachPermission> get() = CoachPermission.entries.filter(::allows).toSet()
}
