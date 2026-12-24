package app.cadans.app

import app.cadans.catalog.Catalog
import app.cadans.model.Ingredient
import app.cadans.nutrition.Kitchen
import app.cadans.nutrition.LineState
import app.cadans.nutrition.RecipePage
import app.cadans.nutrition.RecipeText
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import io.ktor.utils.io.readBuffer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.io.readByteArray

/** Why there is no recipe. */
enum class RecipeTrouble {
    /** Nothing answered. */
    Offline,

    /** The page is not there. */
    Gone,

    /** The site does not let an app read this page. */
    Refused,

    /** The page is there, but there are no ingredients on it. */
    Nothing,
}

/** An ingredient of a recipe that is being made. [text] is how the page wrote it, and [check] when the app had to guess. */
data class RecipePart(val ingredient: Ingredient, val text: String? = null, val check: Boolean = false)

/**
 * What the app made of a recipe. Nothing is stored yet.
 *
 * [missing] are the lines of which the app does not know the food, [left] what does not count, such as salt, and [kcal]
 * what the page itself says of one portion.
 */
data class RecipeDraft(val name: String?, val servings: Double?, val parts: List<RecipePart>, val missing: List<String>, val left: List<String>, val link: String?, val kcal: Double?)

data class RecipeRead(val trouble: RecipeTrouble?, val draft: RecipeDraft?)

/**
 * Makes a recipe of a link or of ingredients that somebody pasted. The page is opened by the phone itself, as a browser
 * does. The site gets no name, no account and nothing of what somebody eats.
 */
class RecipeLinks internal constructor(private val catalog: Catalog, engine: HttpClientEngine, private val language: () -> String) {
    private val http by lazy {
        HttpClient(engine) {
            install(HttpTimeout) {
                requestTimeoutMillis = 25_000
                connectTimeoutMillis = 10_000
            }
            expectSuccess = false
        }
    }
    private val kitchen by lazy { Kitchen(catalog.kitchen(), catalog::common) { catalog.search(it) } }

    /** Whether there is a link in what somebody typed. */
    fun isLink(typed: String): Boolean = RecipePage.link(typed) != null

    @Throws(CancellationException::class)
    suspend fun read(typed: String): RecipeRead = withContext(Dispatchers.Default) {
        val link = RecipePage.link(typed) ?: return@withContext RecipePage.pasted(typed)?.let { made(it, null) } ?: RecipeRead(RecipeTrouble.Nothing, null)
        val (trouble, page) = try {
            open(link)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            RecipeTrouble.Offline to null
        }
        if (page == null) RecipeRead(trouble, null) else RecipePage.read(page)?.let { made(it, link) } ?: RecipeRead(RecipeTrouble.Nothing, null)
    }

    private suspend fun open(link: String): Pair<RecipeTrouble?, String?> = http.prepareGet(link) {
        header(HttpHeaders.UserAgent, "Mozilla/5.0 (compatible; Cadans/1.0)")
        header(HttpHeaders.Accept, "text/html,application/xhtml+xml;q=0.9,*/*;q=0.5")
        header(HttpHeaders.AcceptLanguage, language())
    }.execute { response ->
        when {
            response.status.value in setOf(404, 410) -> RecipeTrouble.Gone to null
            !response.status.isSuccess() -> RecipeTrouble.Refused to null
            response.headers[HttpHeaders.ContentType]?.let { "html" !in it && "text" !in it && "xml" !in it } == true -> RecipeTrouble.Nothing to null
            else -> null to words(response)
        }
    }

    private suspend fun words(response: HttpResponse): String {
        // The recipe stands near the top, so the rest of a page without end can stay away.
        val bytes = response.bodyAsChannel().readBuffer(LARGEST).readByteArray()
        val said = response.headers[HttpHeaders.ContentType]?.let { CHARSET.find(it) } ?: CHARSET.find(bytes.decodeToString(0, minOf(bytes.size, 2048)))
        return readWords(bytes, said?.groupValues?.get(1))
    }

    private fun made(text: RecipeText, link: String?): RecipeRead {
        val lines = kitchen.read(text.lines.take(MOST), kitchen.language(text.lines, text.language))
        val parts = lines.mapNotNull { line ->
            val food = line.food ?: return@mapNotNull null
            val grams = line.grams?.takeIf { it > 0 } ?: return@mapNotNull null
            RecipePart(Ingredient(food, grams), line.text, line.state == LineState.Check)
        }
        val left = lines.filter { it.state == LineState.Nothing }.map { it.text }
        val missing = lines.filter { it.state != LineState.Nothing && (it.food == null || (it.grams ?: 0.0) <= 0) }.map { it.text }
        // Text without a single food in it is no recipe.
        if (parts.isEmpty()) return RecipeRead(RecipeTrouble.Nothing, null)
        return RecipeRead(null, RecipeDraft(text.name, text.servings, parts, missing, left, link, text.kcal))
    }

    internal companion object {
        private const val LARGEST = 4_000_000L
        private const val MOST = 100
        private val CHARSET = Regex("charset=[\"']?([\\w-]+)", RegexOption.IGNORE_CASE)

        /** Older pages are not in UTF-8. Those have one byte for each letter. */
        fun readWords(bytes: ByteArray, charset: String?): String {
            val old = charset?.lowercase()?.let { it.startsWith("iso-8859") || it.startsWith("windows-125") || it == "latin1" } == true
            if (!old) runCatching { bytes.decodeToString(throwOnInvalidSequence = charset == null) }.getOrNull()?.let { return it }
            return CharArray(bytes.size) { i -> (bytes[i].toInt() and 0xFF).let { if (it in 0x80..0x9F) WINDOWS[it - 0x80] else it.toChar() } }.concatToString()
        }

        private const val WINDOWS = "€\u0081‚ƒ„…†‡ˆ‰Š‹Œ\u008DŽ\u008F\u0090‘’“”•–—˜™š›œ\u009DžŸ"
    }
}
