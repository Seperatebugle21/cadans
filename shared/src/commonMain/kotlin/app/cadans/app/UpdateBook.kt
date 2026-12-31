package app.cadans.app

import app.cadans.store.RecordStore
import app.cadans.text.Texts
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** The newest version of the app, as tools/release.py writes it next to the files to install. [own] is what is only new on one kind of phone. */
@Serializable
internal data class Release(val version: String, val build: Int, val page: String, val news: Map<String, List<String>> = emptyMap(), val own: Map<String, Map<String, List<String>>> = emptyMap())

/** A version of the app, with what is new in it. [page] is where everybody can download it. */
data class Version(val name: String, val page: String, val news: List<String>)

/** What came of asking which version is the newest. */
enum class UpdateAnswer { Newer, Newest, Failed }

/**
 * Knows whether there is a newer version. The app is not in a store, so nobody else would tell.
 *
 * It reads one public file on GitHub, at most twice a day. GitHub sees the address of the phone on the internet, as every
 * site does, and nothing about who asks or what is in the app.
 */
class UpdateBook internal constructor(private val store: RecordStore, engine: HttpClientEngine, private val app: ThisApp, private val platform: String, private val texts: () -> Texts) {
    private val json = Json { ignoreUnknownKeys = true }
    private val http by lazy {
        HttpClient(engine) {
            install(HttpTimeout) { requestTimeoutMillis = 20_000 }
            expectSuccess = false
        }
    }

    /** Somebody can turn this off in the settings. */
    var looks: Boolean
        get() = store.setting(LOOKS) != "no"
        set(value) = store.putSetting(LOOKS, if (value) null else "no")

    /** The version that runs now. */
    val now: Version get() = Version(app.version, PAGE, texts().news(app.version, platform))

    /** Whether it ever got to see which version is the newest. Until then nobody can say that this is the one. */
    val looked: Boolean get() = app.build <= 1 || known() != null

    /** The newest version, when that is not the one that runs. */
    fun newer(): Version? {
        val release = known()?.takeIf { it.build > app.build && app.build > 1 } ?: return null
        val language = texts().language
        fun of(all: Map<String, List<String>>) = all[language] ?: all["en"].orEmpty()
        return Version(release.version, release.page, of(release.news) + of(release.own[platform].orEmpty()))
    }

    /** From time to time and without a word: being offline is normal. */
    @Throws(CancellationException::class)
    suspend fun keepUp() {
        val before = store.setting(LOOKED)?.toLongOrNull() ?: 0
        if (looks && store.now.ms() - before !in 0 until PAUSE_MS) look()
    }

    @Throws(CancellationException::class)
    suspend fun look(): UpdateAnswer {
        // A version from a desk is not one of those that are given out.
        if (app.build <= 1) return UpdateAnswer.Newest
        val text = withContext(Dispatchers.Default) {
            try {
                http.get(ADDRESS).takeIf { it.status.isSuccess() }?.bodyAsText()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
        val release = text?.let(::read) ?: return UpdateAnswer.Failed
        store.putSetting(LOOKED, store.now.ms().toString())
        if (release != known()) {
            store.putSetting(RELEASE, text)
            store.tell()
        }
        return if (newer() == null) UpdateAnswer.Newest else UpdateAnswer.Newer
    }

    /** What is new, once after somebody put a newer version on the phone. */
    fun news(): Version? = now.takeIf { store.setting(SEEN) != app.version && it.news.isNotEmpty() }

    fun seen() = store.putSetting(SEEN, app.version)

    private fun known(): Release? = store.setting(RELEASE)?.let(::read)

    private fun read(text: String): Release? = try {
        // Only a real address on the internet ever becomes a button.
        json.decodeFromString(Release.serializer(), text).takeIf { it.page.startsWith("https://") }
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    companion object {
        /** Works for everybody, also when the page for friends is not there. */
        const val PAGE = "https://github.com/Seperatebugle21/cadans/releases/latest"
        const val ADDRESS = "$PAGE/download/cadans.json"
        internal const val RELEASE = "release"
        private const val LOOKS = "release-looks"
        private const val LOOKED = "release-looked"
        private const val SEEN = "release-seen"
        private const val PAUSE_MS = 12 * 3_600_000L
    }
}
