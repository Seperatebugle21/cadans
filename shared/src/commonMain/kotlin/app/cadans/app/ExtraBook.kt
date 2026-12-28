package app.cadans.app

import app.cadans.model.Equipment
import app.cadans.model.Exercise
import app.cadans.model.ExtraWork
import app.cadans.model.MovementPattern
import app.cadans.store.RecordStore
import app.cadans.store.Shelves
import kotlinx.datetime.LocalDate

/** What somebody did in between, without a training. It does not count for the plan or as a record, but the muscles did feel it. */
class ExtraBook internal constructor(private val store: RecordStore, private val shelves: Shelves, private val training: TrainingBook) {
    private val now get() = store.now

    /** Newest first. */
    @Throws(Exception::class)
    fun all(): List<ExtraWork> = store.all(shelves.extras).sorted()

    @Throws(Exception::class)
    fun between(from: LocalDate, to: LocalDate): List<ExtraWork> = store.between(shelves.extras, from, to).sorted()

    private fun List<ExtraWork>.sorted() = sortedWith(compareByDescending<ExtraWork> { it.day }.thenByDescending { it.atMs })

    /** What somebody most likely wants to add: what they added before, and after that what many people do in between. */
    @Throws(Exception::class)
    fun suggested(): List<Exercise> = (all().map { it.exerciseId } + USUAL).distinct().mapNotNull(training::exercise).take(SUGGESTED)

    /** Whether it makes sense to ask for a weight. */
    fun takesWeight(exercise: Exercise): Boolean =
        exercise.equipment !in WITHOUT_WEIGHT && exercise.movement != MovementPattern.Stretch && !(exercise.equipment == Equipment.Machine && exercise.movement == MovementPattern.Cardio)

    fun canKeep(amount: Int?, timed: Boolean, kg: Double?): Boolean = amount in 1..(if (timed) 12 * 3600 else 9999) && (kg == null || (kg > 0 && kg <= 1000))

    fun add(exercise: Exercise, amount: Int, timed: Boolean, kg: Double?, day: LocalDate): Boolean =
        keep(ExtraWork(store.newId(), day, exercise.id, exercise.name, amount, timed, kg, now.ms()), day)

    /** The exercise stays what it was. */
    fun change(extra: ExtraWork, amount: Int, timed: Boolean, kg: Double?, day: LocalDate): Boolean = keep(extra.copy(amount = amount, timed = timed, kg = kg), day)

    private fun keep(extra: ExtraWork, day: LocalDate): Boolean {
        if (!canKeep(extra.amount, extra.timed, extra.kg) || day > now.today()) return false
        // On another day the hour is not known, so it counts from the evening.
        val at = if (day == now.dayOf(extra.atMs)) extra.atMs else if (day == now.today()) now.ms() else now.at(day, 18 * 60)
        store.save(shelves.extras, extra.copy(day = day, atMs = at))
        return true
    }

    fun delete(id: String) = store.delete(shelves.extras, id)

    private companion object {
        const val SUGGESTED = 8
        val USUAL = listOf("pushups", "burpees", "bodyweight-squat", "crunches", "sit-up", "plank", "pullups", "jumping-jacks")
        val WITHOUT_WEIGHT = setOf(null, Equipment.Bodyweight, Equipment.Bands, Equipment.Bench, Equipment.PullUpBar)
    }
}
