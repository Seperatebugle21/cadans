package app.cadans.app

import app.cadans.social.FeedbackKind
import app.cadans.store.RecordStore
import app.cadans.sync.CloudException
import app.cadans.sync.CloudProblem
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** The version of the app that runs, and on what. A [build] of 1 or less was made on a desk and never given to anybody. */
data class ThisApp(val version: String = "", val build: Int = 0, val phone: String = "") {
    /** What the people behind the app need to know about it. */
    val words: String get() = "Cadans $version ($build), $phone".take(200)
}

/**
 * Something that went wrong, for the people behind the app: which error, on which page and where in the code.
 *
 * Never what somebody filled in. That is why the words of the error itself are left out, because they can hold what was
 * typed: only its name goes along.
 */
@Serializable
data class Trouble(
    val about: String,
    val what: String,
    val place: String? = null,
    val lines: List<String> = emptyList(),
    /** Whether it closed the app. Otherwise it was one page, or something in the background. */
    val stopped: Boolean = true,
) {
    /** What is sent. It is for who makes the app, so it is the same in every language. */
    val message: String
        get() {
            val head = listOfNotNull((if (stopped) STOPPED else BROKE) + what, place?.let { PLACE + it }).joinToString("\n")
            return lines.fold("$head\n") { text, line -> if (text.length + line.length < MOST) "$text\n$line" else text }.trim()
        }

    fun toJson(): String = Json.encodeToString(serializer(), this)

    companion object {
        private const val STOPPED = "[stopped] "
        private const val BROKE = "[broke] "
        private const val PLACE = "Page: "

        /** The server takes 2000 characters. */
        private const val MOST = 1900
        private const val OWN = 16

        // "at app.cadans.health.ActivityNote.of(ActivityNote.kt:31)" and
        // "at 4   Cadans   0x104f2b1c4   kfun:app.cadans.health.ActivityNote#of(){} + 512 (/ActivityNote.kt:31:9)".
        private val jvm = Regex("""^\s*at ([\w.$<>/@-]+\([\w.$ -]*(?::\d+)?\))$""")
        private val native = Regex("""^\s*(?:at )?\d+\s+(\S+)\s+0x[0-9a-fA-F]+\s+(.+?)(?: \+ \d+)?(?: \([^()]*\))?$""")
        private val signals = mapOf(4 to "SIGILL", 5 to "SIGTRAP", 6 to "SIGABRT", 7 to "SIGBUS", 8 to "SIGFPE", 10 to "SIGBUS", 11 to "SIGSEGV")

        fun of(error: Throwable, place: String?, about: String, stopped: Boolean): Trouble {
            val chain = generateSequence(error) { it.cause }.take(4).toList()
            // The error under the others is where it began.
            return Trouble(about, chain.joinToString(" < ") { it::class.simpleName ?: "Error" }, place, frames(chain.last().stackTraceToString().lines()), stopped)
        }

        /** From the names that iOS itself gives when something other than the shared code stops the app. */
        fun ofFrames(what: String, frames: List<String>, place: String?, about: String): Trouble = Trouble(about, what, place, frames(frames))

        /**
         * What the app wrote down while it stopped. Either a whole one, or what a phone can still write when nothing else
         * works: "signal 5", then "place Today", then where it was.
         */
        fun read(file: String, about: String): Trouble? {
            val lines = file.lines()
            if (file.startsWith("{")) return try { Json.decodeFromString(serializer(), file) } catch (_: SerializationException) { null } catch (_: IllegalArgumentException) { null }
            val signal = lines.firstOrNull()?.removePrefix("signal ")?.trim()?.toIntOrNull() ?: return null
            val place = lines.getOrNull(1)?.takeIf { it.startsWith("place ") }?.removePrefix("place ")?.trim()?.ifEmpty { null }
            return ofFrames(signals[signal] ?: "Signal $signal", lines.drop(1), place, about)
        }

        /** From what an admin gets. Null when somebody wrote the message. */
        fun ofMessage(message: String, about: String): Trouble? {
            val lines = message.lines()
            val stopped = lines.first().startsWith(STOPPED)
            if (!stopped && !lines.first().startsWith(BROKE)) return null
            val place = lines.getOrNull(1)?.takeIf { it.startsWith(PLACE) }?.removePrefix(PLACE)
            return Trouble(about, lines.first().removePrefix(STOPPED).removePrefix(BROKE), place, lines.drop(if (place == null) 1 else 2).filter { it.isNotBlank() }, stopped)
        }

        /** The two places where it went wrong, and from there on only the code of the app itself. */
        private fun frames(lines: List<String>): List<String> {
            val all = lines.mapNotNull { line -> jvm.find(line)?.let { it.groupValues[1] } ?: native.find(line)?.let { "${it.groupValues[1]} ${it.groupValues[2]}" } }
                .filterNot { it.contains("#<init>") || it.contains("#ThrowNull") || it.contains("ThrowIllegal") || it.contains("processUnhandledException") }
            val own = all.filterIndexed { index, line -> index < 2 || line.contains("app.cadans.") || line.startsWith("Cadans") }.take(OWN)
            return own.map { it.replace("Cadans kfun:", "").replace("Cadans.debug.dylib kfun:", "").replace("app.cadans.", "").take(150) }
        }
    }
}

/**
 * Asks once about what went wrong the last time, and sends it when somebody says yes. Nothing leaves the phone before that,
 * and the same fault in the same version is not asked about twice.
 */
class TroubleBook internal constructor(private val store: RecordStore, private val app: ThisApp, private val social: SocialBook?) {
    /** What stopped the app the last time, until somebody decided about it. */
    val waiting: Trouble? get() = store.setting(WAITING)?.let { Trouble.read(it, app.words) }

    /** Whether it can go to the people behind the app at once. Otherwise somebody chooses who gets it. */
    val canSend: Boolean get() = social?.signedIn == true

    /** Takes in what the phone wrote down while the app stopped. */
    fun put(file: String) {
        val trouble = Trouble.read(file, app.words) ?: return
        if (mark(trouble) !in known()) store.putSetting(WAITING, trouble.toJson())
    }

    /** A page, or something in the background, that did not work while the app went on. */
    fun broke(error: Throwable, place: String?): Trouble = Trouble.of(error, place, app.words, stopped = false)

    @Throws(CloudException::class, CancellationException::class)
    suspend fun send(trouble: Trouble) {
        (social ?: throw CloudException(CloudProblem.SignedOut)).feedback(FeedbackKind.Problem, trouble.message, trouble.about, reply = false)
        settle(trouble)
    }

    /** After a yes, a no or when somebody shared it: this one does not come back. */
    fun settle(trouble: Trouble) {
        store.putSetting(KNOWN, (listOf(mark(trouble)) + known()).distinct().take(12).joinToString("\n"))
        if (waiting?.let(::mark) == mark(trouble)) store.putSetting(WAITING, null)
    }

    private fun known(): List<String> = store.setting(KNOWN)?.lines().orEmpty()

    /** The same fault in the same version. */
    private fun mark(trouble: Trouble) = "${app.build}-${(trouble.what + trouble.lines.joinToString()).hashCode()}"

    private companion object {
        const val WAITING = "trouble"
        const val KNOWN = "trouble-known"
    }
}
