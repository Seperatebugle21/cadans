package app.cadans.app

import app.cadans.health.Comparison
import app.cadans.health.PatternKind
import app.cadans.health.Patterns
import app.cadans.model.CoachPermission
import app.cadans.model.Nutrient
import app.cadans.store.Days
import app.cadans.store.RecordStore
import app.cadans.store.Shelves
import kotlinx.datetime.LocalDate
import kotlin.math.abs

/** Compares days with each other over the past year: sleep, training, food and how somebody felt. */
class PatternBook internal constructor(
    private val store: RecordStore,
    private val shelves: Shelves,
    private val training: TrainingBook,
    private val nutrition: NutritionBook,
    private val health: HealthBook,
    private val profiles: ProfileBook,
) {
    /** Everything that can be compared, first what goes together. */
    @Throws(Exception::class)
    fun comparisons(): List<Comparison> = comparisons { true }

    /** The same without the areas that the coach may not see. */
    @Throws(Exception::class)
    fun comparisons(allowed: (CoachPermission) -> Boolean): List<Comparison> {
        val today = store.now.today()
        val from = Days.shift(today, -365)
        // Minors get no energy figures anywhere in the app.
        val adult = profiles.profile()?.ageBandOn(today)?.isMinor == false
        val sleep by lazy { health.nights(from, today).associate { it.day to it.asleepMinutes.toDouble() } }
        val form by lazy { training.form(from) }
        val food by lazy { eaten(from, Days.shift(today, -1)) }
        return PatternKind.entries.filter { kind -> kind.needs.all(allowed) && (adult || (kind != PatternKind.SleepAndFood && kind != PatternKind.FoodAndTraining)) }.map { kind ->
            when (kind) {
                PatternKind.SleepAndTraining -> Patterns.compare(kind, sleep, form)
                PatternKind.SleepAndEnergy ->
                    Patterns.compare(kind, sleep, store.between(shelves.checkIns, from, today).mapNotNull { c -> c.energy?.let { c.day to it.toDouble() } }.toMap())
                PatternKind.SleepAndFood -> Patterns.compare(kind, sleep, food)
                PatternKind.FoodAndTraining -> Patterns.compare(kind, food, form, lagDays = 1)
                PatternKind.TrainingAndSleep -> Patterns.compare(kind, trained(from, Days.shift(today, -1)), sleep, lagDays = 1)
            }
        }.sortedWith(compareBy({ it.pattern == null }, { -(it.pattern?.link?.rho?.let(::abs) ?: 0.0) }, { -it.days }))
    }

    /** Days on which hardly anything was written down say nothing about what somebody ate. Today is still going on. */
    private fun eaten(from: LocalDate, to: LocalDate): Map<LocalDate, Double> {
        val days = nutrition.trend(Nutrient.Energy, from, to)
        val usual = days.map { it.value }.sorted().let { if (it.isEmpty()) 0.0 else it[it.size / 2] }
        return days.filter { it.value > 0 && it.value >= usual / 2 }.associate { it.day to it.value }
    }

    /** 1 for a day with training and 0 for one without, from the first training on. */
    private fun trained(from: LocalDate, to: LocalDate): Map<LocalDate, Double> {
        val days = training.trainedDays(from, to) + health.activities(from, to).filter { it.minutes >= SHORT }.map { it.day }
        val first = days.minOrNull() ?: return emptyMap()
        return generateSequence(first) { Days.shift(it, 1) }.takeWhile { it <= to }.associateWith { if (it in days) 1.0 else 0.0 }
    }

    private companion object {
        /** Walking to the shop is no training. */
        const val SHORT = 20
    }
}
