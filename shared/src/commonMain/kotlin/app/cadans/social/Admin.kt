package app.cadans.social

import app.cadans.app.SharedFoods
import app.cadans.model.Food
import app.cadans.model.FoodSource
import app.cadans.model.Nutrients
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What waits for the people who run the app. It is only read by an admin and never stored on the phone. */
@Serializable
data class AdminState(
    val reports: List<OpenReport> = emptyList(),
    val appeals: List<OpenAppeal> = emptyList(),
    val feedback: List<OpenFeedback> = emptyList(),
    val numbers: ServerNumbers = ServerNumbers(),
)

/** What is wrong with the server, as far as an app can see that. */
enum class ServerProblem {
    /** It answered several times in a row that it has a problem. */
    Down,

    /** A file of backend/migrations was not run yet. */
    Old,
    DataFull,
    FilesFull,
}

/** Everything that waits for an admin now. */
class Waiting(val reports: Int, val appeals: Int, val feedback: Int, val products: Int, val problems: List<ServerProblem>) {
    val total: Int get() = reports + appeals + feedback + products
    val nothing: Boolean get() = total == 0 && problems.isEmpty()
}

/** A product that somebody typed over from the label. [per100] uses the names of the app's own list of nutrients. */
@Serializable
data class AskedProduct(val id: Long, val code: String, val name: String, val brand: String? = null, val per100: Map<String, Double> = emptyMap(), val serving: Double? = null, val at: String) {
    val nutrients: Nutrients get() = SharedFoods.nutrients(per100)
    val food: Food get() = Food(code, name, brand, FoodSource.Custom, nutrients, serving)
}

/** [name] is what the person was called at the time of the report. */
@Serializable
data class OpenReport(
    val id: Long,
    val name: String,
    @SerialName("name_now") val nameNow: String? = null,
    val reason: ReportReason,
    val note: String = "",
    val minor: Boolean = false,
    val at: String,
    /** What was reported, as it was at that moment. */
    val quote: String? = null,
    val media: String? = null,
    /** Whether it is about a message or a comment that can be taken away. */
    val removable: Boolean = false,
    val earlier: Int = 0,
    val decisions: Int = 0,
    val gone: Boolean = false,
) {
    val video: Boolean get() = media?.endsWith(".mp4") == true

    /** What an admin can decide about it. */
    val choices: List<DecisionKind> get() = when {
        gone -> emptyList()
        removable -> listOf(DecisionKind.Removal, DecisionKind.Warning, DecisionKind.Rename, DecisionKind.Suspension)
        else -> listOf(DecisionKind.Warning, DecisionKind.Rename, DecisionKind.Suspension)
    }
}

@Serializable
data class OpenAppeal(
    val id: Long,
    val kind: DecisionKind,
    val reason: String,
    val until: String? = null,
    val appeal: String,
    val at: String,
    val quote: String? = null,
    val media: String? = null,
) {
    val video: Boolean get() = media?.endsWith(".mp4") == true
}

/** [email] is only there when the person wants an answer. */
@Serializable
data class OpenFeedback(val id: Long, val kind: FeedbackKind, val message: String, val about: String, val at: String, val email: String? = null)

/** [fresh] made an account and [active] used the app in the last seven days. */
@Serializable
data class ServerNumbers(
    val people: Int = 0,
    val fresh: Int = 0,
    val active: Int = 0,
    val members: Int = 0,
    val posts: Int = 0,
    val challenges: Int = 0,
    val files: Int = 0,
    @SerialName("file_bytes") val fileBytes: Long = 0,
    @SerialName("data_bytes") val dataBytes: Long = 0,
)

/** Somebody with an account, as far as the server knows. What they keep in the app is encrypted and not in here. */
@Serializable
data class Member(
    val id: String,
    val email: String? = null,
    /** The name for friends. Null for who takes no part in that. */
    val name: String? = null,
    val minor: Boolean? = null,
    val since: String,
    val seen: String? = null,
    val confirmed: Boolean = false,
    val ways: List<String> = emptyList(),
    val devices: Int = 0,
    /** There is encrypted data, which needs a code on a new phone. */
    val locked: Boolean = false,
    /** A code by e-mail opens it, because the server keeps the key. Otherwise only the recovery code does. */
    val kept: Boolean = false,
    val bytes: Long = 0,
    /** Until when this person is kept out of the part with friends. */
    val paused: String? = null,
    val helper: Boolean = false,
    val reports: Int = 0,
) {
    /** Somebody who signs in with Google has no password here. */
    val hasPassword: Boolean get() = email != null && "email" in ways
}
