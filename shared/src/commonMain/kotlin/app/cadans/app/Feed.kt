package app.cadans.app

import app.cadans.model.MilestoneKind
import app.cadans.social.Audience
import app.cadans.social.CardKind
import app.cadans.social.Post
import app.cadans.social.PostCard
import app.cadans.store.Days
import app.cadans.training.RecordKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** The posts for one [audience], as far as they were loaded. What happens to a post on another screen shows here too. */
class Feed internal constructor(private val book: SocialBook, val audience: Audience, kept: List<Post>) {
    private val mutable = MutableStateFlow(kept)
    val posts: StateFlow<List<Post>> = mutable.asStateFlow()

    /** Null until the first page was loaded. */
    var hasOlder: Boolean? = null
        private set

    /** The first page again. What was loaded further down stays when it follows on that page. */
    @Throws(Exception::class)
    suspend fun load() {
        val page = book.posts(audience)
        val further = mutable.value.let { known -> known.drop(known.indexOfFirst { it.id == page.lastOrNull()?.id }.let { if (it < 0) known.size else it + 1 }) }
        val follows = page.size == PAGE && hasOlder != null && further.isNotEmpty()
        mutable.value = if (follows) page + further else page
        if (!follows) hasOlder = page.size == PAGE
    }

    @Throws(Exception::class)
    suspend fun older() {
        val last = mutable.value.lastOrNull() ?: return
        val page = book.posts(audience, last)
        hasOlder = page.size == PAGE
        mutable.update { known -> known + page.filter { new -> known.none { it.id == new.id } } }
    }

    internal fun put(post: Post) = mutable.update { list -> list.map { if (it.id == post.id) post.copy(talk = emptyList()) else it } }

    internal fun drop(id: String) = mutable.update { list -> list.filter { it.id != id } }

    private companion object {
        const val PAGE = 20
    }
}

/**
 * What somebody can show with a post: workouts, records and activities of the last two weeks and milestones that were
 * reached in that time, the newest first. Body weight is not one of them.
 */
fun AppCore.postCards(): List<PostCard> {
    val t = texts()
    val today = store.now.today()
    val from = Days.shift(today, -13)
    val lifted = training.history().map { store.now.dayOf(it.startedAtMs) to it }.filter { (day, _) -> day in from..today }.flatMap { (day, w) ->
        val records = training.records(w).filter { it.kind == RecordKind.HeaviestWeight }.map { record ->
            val best = w.exercises.filter { it.exerciseId == record.exerciseId }.flatMap { it.sets }.filter { it.weightKg == record.value }.maxOfOrNull { it.reps ?: 0 }
            PostCard(CardKind.Record, record.name, day, weightKg = record.value, reps = best?.takeIf { it > 0 })
        }
        records + PostCard(CardKind.Workout, w.name, day, w.minutes.takeIf { it > 0 }, w.workingSets.takeIf { it > 0 }, w.volumeKg.takeIf { it > 0 })
    }
    val moved = health.activities(from, today).map { PostCard(CardKind.Workout, t.of(it.type), it.day, it.minutes, distanceKm = it.distanceM?.div(1000)) }
    val reached = milestones.all().filter { it.milestone.kind != MilestoneKind.Weight && (it.reachedOn ?: from) > from }.mapNotNull { m -> m.reachedOn?.let { PostCard(CardKind.Milestone, t.title(m.milestone), it) } }
    return (reached + lifted + moved).sortedByDescending { it.day }.take(20)
}
