package app.cadans.social

import app.cadans.model.Exercise
import app.cadans.model.RepRange
import app.cadans.model.Routine
import app.cadans.model.RoutineExercise
import app.cadans.training.Supersets
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/** A routine that a friend sent, as it stands on the server. What is in [body] comes from another phone, so [RoutineLetter] checks it. */
@Serializable
data class SentRoutine(val id: Long, val person: String, val name: String, val at: String, internal val body: JsonElement)

/** What goes to a friend: no days, no weights and nothing that was done. [own] are the exercises that the sender made, because the friend does not have those. */
@Serializable
internal data class RoutineLetter(val name: String, val exercises: List<RoutineExercise>, val own: List<Exercise> = emptyList()) {
    /** Another app can send anything. What is left of it can be shown and used, or it is null. */
    fun tidy(): RoutineLetter? {
        val own = own.take(MOST).mapNotNull { e -> line(e.name)?.takeIf { e.id.startsWith("own:") && e.primary.isNotEmpty() }?.let { e.copy(name = it, custom = true, seconds = e.seconds.coerceIn(0, 3600)) } }
        val list = exercises.take(MOST).mapNotNull { e ->
            val low = e.reps.low.coerceIn(1, 3600)
            line(e.name)?.let { e.copy(name = it, sets = e.sets.coerceIn(1, 20), reps = RepRange(low, e.reps.high.coerceIn(low, 3600)), restSeconds = e.restSeconds.coerceIn(0, 900)) }
        }
        return RoutineLetter(line(name) ?: return null, Supersets.tidy(list).ifEmpty { return null }, own)
    }

    private fun line(text: String): String? = text.filter { !it.isISOControl() }.trim().take(80).ifEmpty { null }

    companion object {
        const val MOST = 60
    }
}

/** A routine from [name] to look at. Nothing of it is stored until somebody takes it over. */
data class RoutineOffer(val id: Long, val person: String, val name: String, val at: String, val routine: Routine, internal val own: List<Exercise>)

/** A code to become friends. It works once, and until [untilMs]. */
data class FriendCode(val text: String, val untilMs: Long) {
    /** What stands in the QR code, so that the camera of a phone can open the app with it too. */
    val link: String get() = "$LINK$text"

    companion object {
        private const val LINK = "cadans://friend?code="
        const val LASTS_MS = 5 * 60_000L
        private const val LETTERS = "[2-9A-HJKMNP-TV-Z]{5}"
        private val WHOLE = Regex("$LETTERS$LETTERS")
        private val INSIDE = Regex("(?<![0-9A-Z])$LETTERS-$LETTERS(?![0-9A-Z])")

        /** The code in a link, in what somebody typed or in a whole message. Null when there is none in it. */
        fun find(text: String): String? {
            val plain = text.trim().uppercase()
            val alone = plain.removePrefix(LINK.uppercase()).filter { it.isLetterOrDigit() }
            return (alone.takeIf(WHOLE::matches) ?: INSIDE.find(plain)?.value?.replace("-", ""))?.chunked(5)?.joinToString("-")
        }
    }
}
