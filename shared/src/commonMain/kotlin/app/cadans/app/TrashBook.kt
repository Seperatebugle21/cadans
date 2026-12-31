package app.cadans.app

import app.cadans.store.RecordStore
import app.cadans.store.Shelf
import app.cadans.store.Shelves
import app.cadans.store.StoredRecord
import app.cadans.text.T
import app.cadans.text.Texts
import app.cadans.text.cm

data class TrashItem(val collection: String, val id: String, val title: String, val kind: String, val deletedAtMs: Long)

/** Deleted items with a readable name. Kinds that make no sense on their own are left out. */
class TrashBook internal constructor(private val store: RecordStore, private val shelves: Shelves, private val texts: () -> Texts) {
    @Throws(Exception::class)
    fun items(): List<TrashItem> {
        val t = texts()
        return store.trash().mapNotNull { record ->
            val (title, kind) = describe(record, t) ?: return@mapNotNull null
            TrashItem(record.collection, record.id, title, t[kind], record.deletedAt ?: 0)
        }
    }

    fun restore(item: TrashItem) = store.restore(item.collection, item.id)

    private fun describe(record: StoredRecord, t: Texts): Pair<String, T>? {
        fun <V : Any> read(shelf: Shelf<V>): V? = store.read(shelf, record)
        return when (record.collection) {
            shelves.workouts.name -> read(shelves.workouts)?.let { "${it.name}, ${t.relative(store.now.dayOf(it.startedAtMs))}" to T.WorkoutDefaultName }
            shelves.routines.name -> read(shelves.routines)?.let { it.name to T.Routines }
            shelves.exercises.name -> read(shelves.exercises)?.let { it.name to T.ExerciseLibrary }
            shelves.foodLogs.name -> read(shelves.foodLogs)?.let { "${it.food.name}, ${t.relative(it.day)}" to T.TabFood }
            shelves.foods.name -> read(shelves.foods)?.let { it.name to T.FoodSource_Custom }
            shelves.recipes.name -> read(shelves.recipes)?.let { it.name to T.Recipes }
            shelves.savedMeals.name -> read(shelves.savedMeals)?.let { it.name to T.SavedMeals }
            shelves.measurements.name -> read(shelves.measurements)?.let { "${t.metric(it.metric, it.value)}, ${t.relative(it.day)}" to T.Measurements }
            shelves.nights.name -> read(shelves.nights)?.let { "${t.duration(it.asleepMinutes)}, ${t.relative(it.day)}" to T.SleepTitle }
            shelves.activities.name -> read(shelves.activities)?.let { "${t.of(it.type)}, ${t.relative(it.day)}" to T.Activities }
            shelves.attempts.name -> read(shelves.attempts)?.let { "${t.attempt(it)}, ${t.relative(it.day)}" to T.Bests }
            shelves.lifts.name -> read(shelves.lifts)?.let { "${it.name}, ${t.lift(it.kg, it.reps)}, ${t.relative(it.day)}" to T.Bests }
            shelves.feats.name -> read(shelves.feats)?.let { "${it.name}, ${if (it.timed) t.held(it.amount) else t.with(T.RepsCount, it.amount)}, ${t.relative(it.day)}" to T.Bests }
            shelves.girths.name -> read(shelves.girths)?.let { "${t.of(it.spot)}, ${t.cm(it.cm)}, ${t.relative(it.day)}" to T.Girths }
            shelves.extras.name -> read(shelves.extras)?.let { "${t.done(it)}, ${t.relative(it.day)}" to T.DayAlso }
            shelves.programmes.name -> read(shelves.programmes)?.let { t.name(it) to T.AimTitle }
            shelves.milestones.name -> read(shelves.milestones)?.let { t.title(it) to T.Card_Milestones }
            shelves.memories.name -> read(shelves.memories)?.let { it.text to T.CoachNotes }
            else -> null
        }
    }
}
