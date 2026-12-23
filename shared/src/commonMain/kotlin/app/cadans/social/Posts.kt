package app.cadans.social

import kotlinx.datetime.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ReactionKind {
    @SerialName("bravo")
    Bravo,

    @SerialName("strong")
    Strong,

    @SerialName("heart")
    Heart,
}

@Serializable
enum class CardKind {
    @SerialName("workout")
    Workout,

    @SerialName("record")
    Record,

    @SerialName("milestone")
    Milestone,
}

/** Something from the app that a person chose to show with a post. Empty fields were left out by that person. */
@Serializable
data class PostCard(
    val kind: CardKind,
    val title: String,
    val day: LocalDate? = null,
    val minutes: Int? = null,
    val sets: Int? = null,
    @SerialName("volume_kg") val volumeKg: Double? = null,
    @SerialName("weight_kg") val weightKg: Double? = null,
    val reps: Int? = null,
    @SerialName("distance_km") val distanceKm: Double? = null,
    // Of a whole week. Apps from before that show the other numbers only.
    val workouts: Int? = null,
    /** Minutes a night on average. */
    val sleep: Int? = null,
    /** Days on which food was written down. */
    val logged: Int? = null,
    val met: Int? = null,
    val asked: Int? = null,
)

@Serializable
data class Post(
    val id: String,
    val person: String,
    val name: String,
    val body: String = "",
    val card: PostCard? = null,
    val media: String? = null,
    val video: Boolean = false,
    val width: Int? = null,
    val height: Int? = null,
    val at: String,
    @SerialName("circle") val group: String? = null,
    val challenge: String? = null,
    /** Whether this person may remove it: their own, or as an organizer of the group. */
    @SerialName("mine") val removable: Boolean = false,
    val reactions: Map<ReactionKind, Int> = emptyMap(),
    val reacted: ReactionKind? = null,
    val comments: Int = 0,
    /** Only when one post was opened. */
    val talk: List<Comment> = emptyList(),
)

@Serializable
data class Comment(val id: Long, val person: String, val name: String, val body: String, val at: String, @SerialName("mine") val removable: Boolean = false)

/** Where a post goes: to all friends, or to one group or challenge. */
data class Audience(val group: String? = null, val challenge: String? = null)

/** A JPEG or MP4 without any information about place or device. The apps make it that way before they pass it on. */
class MediaFile(val bytes: ByteArray, val video: Boolean, val width: Int, val height: Int) {
    companion object {
        const val MOST_BYTES = 25 * 1024 * 1024
        const val LONGEST_SIDE = 1600
        const val LONGEST_VIDEO_SECONDS = 30
    }
}
