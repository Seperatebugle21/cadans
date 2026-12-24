package app.cadans.nutrition

import app.cadans.coach.Questions
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** What a page says about its recipe. [kcal] is what the page itself says of one portion. */
internal data class RecipeText(val name: String?, val servings: Double?, val lines: List<String>, val language: String? = null, val kcal: Double? = null)

/**
 * Takes the recipe out of a web page, or out of text that somebody pasted. Most sites describe their recipe for search
 * engines in a fixed form (schema.org). Without that it looks for the list under the heading "Ingredients".
 */
internal object RecipePage {
    /** The first link in what somebody pasted, always over https. Null when there is none. */
    fun link(typed: String): String? {
        val word = typed.split(' ', '\n', '\t', '\r').firstOrNull { LINK.containsMatchIn(it) } ?: return null
        val bare = word.trim('(', ')', '<', '>', '"', '\'', ',', '.', ';')
        return "https://" + bare.replace(SCHEME, "")
    }

    fun read(html: String): RecipeText? {
        val page = html.take(LONGEST)
        val found = structured(page) ?: marked(page) ?: listed(page) ?: return null
        val language = tag(page, "<html")?.let { attribute(it, "lang") }?.lowercase()?.take(2)
        return found.copy(name = found.name ?: title(page), language = found.language ?: language)
    }

    /** Ingredients that somebody pasted, with or without the rest of the recipe around them. */
    fun pasted(text: String): RecipeText? {
        val lines = text.lines().map { it.replace(SPACES, " ").trim(*BULLETS) }.filter { it.isNotEmpty() }
        return section(lines) ?: lines.takeWhile { !STOP.containsMatchIn(it) }.filter { it.length <= WIDEST }.let { rest ->
            val counted = rest.firstNotNullOfOrNull(::people)
            RecipeText(null, counted, rest.filter { people(it) == null }).takeIf { it.lines.isNotEmpty() }
        }
    }

    // The fixed form for search engines

    @OptIn(ExperimentalSerializationApi::class)
    private val json = Json {
        isLenient = true
        ignoreUnknownKeys = true
        allowTrailingComma = true
        allowComments = true
    }

    private fun structured(page: String): RecipeText? {
        val found = mutableListOf<RecipeText>()
        var at = page.indexOf(LD, ignoreCase = true)
        while (at >= 0) {
            val start = page.indexOf('>', at) + 1
            if (start == 0) break
            val end = page.indexOf("</script", start, ignoreCase = true).let { if (it < 0) page.length else it }
            val text = page.substring(start, end).replace("<!--", "").replace("-->", "").replace(CDATA, "").trim().trimEnd(';')
            runCatching { json.parseToJsonElement(text) }.getOrNull()?.let { walk(it, found, 0) }
            at = page.indexOf(LD, end, ignoreCase = true)
        }
        return found.maxByOrNull { it.lines.size } ?: torn(page)
    }

    /** A page can hold a list of things of which one is the recipe, or a recipe inside something else. */
    private fun walk(element: JsonElement, found: MutableList<RecipeText>, depth: Int) {
        if (depth > DEEPEST) return
        when (element) {
            is JsonArray -> element.forEach { walk(it, found, depth + 1) }

            is JsonObject -> {
                val lines = texts(element["recipeIngredient"] ?: element["ingredients"]).flatMap(::split)
                if (lines.isNotEmpty() && texts(element["@type"]).any { it.substringAfterLast('/') == "Recipe" }) {
                    val calories = (element["nutrition"] as? JsonObject)?.get("calories")
                    found += RecipeText(
                        texts(element["name"]).firstOrNull()?.let(::clean)?.ifEmpty { null },
                        servings(texts(element["recipeYield"] ?: element["yield"])),
                        lines,
                        texts(element["inLanguage"]).firstOrNull()?.lowercase()?.take(2),
                        texts(calories).firstNotNullOfOrNull(::energy),
                    )
                } else element.values.forEach { if (it !is JsonPrimitive) walk(it, found, depth + 1) }
            }

            else -> Unit
        }
    }

    /** The words in a value, whether it is one or a list, and whether it is a text or something with a name. */
    private fun texts(element: JsonElement?): List<String> = when (element) {
        null -> emptyList()
        is JsonPrimitive -> listOfNotNull(element.contentOrNull)
        is JsonArray -> element.take(MOST).flatMap { if (it is JsonArray) emptyList() else texts(it) }
        is JsonObject -> listOfNotNull(listOf("name", "text", "@value", "value").firstNotNullOfOrNull { (element[it] as? JsonPrimitive)?.contentOrNull })
    }

    /** A whole script with one fault in it cannot be read, but the list of ingredients inside it often can. The data of a page can also stand in another script. */
    private fun torn(page: String): RecipeText? {
        val at = page.indexOf("recipeIngredient\"").takeIf { it >= 0 } ?: page.indexOf("recipeIngredient\\\"").takeIf { it >= 0 } ?: return null
        val part = page.substring(at, minOf(page.length, at + 20_000)).replace("\\\"", "\"")
        val open = part.indexOf('[')
        val close = part.indexOf(']', open + 1)
        if (open !in 0..30 || close < 0) return null
        val lines = texts(runCatching { json.parseToJsonElement(part.substring(open, close + 1).replace('\n', ' ')) }.getOrNull()).flatMap(::split)
        return RecipeText(null, null, lines).takeIf { lines.isNotEmpty() }
    }

    // Names that stand in the page itself

    private fun marked(page: String): RecipeText? {
        val lines = (items(page, "recipeIngredient") + items(page, "ingredients")).flatMap(::split)
        if (lines.isEmpty()) return null
        val from = page.indexOf("schema.org/Recipe", ignoreCase = true).coerceAtLeast(0)
        val name = items(page, "name", from, 1).firstOrNull()?.let(::clean)?.takeIf { it.length in 2..WIDEST }
        return RecipeText(name, servings(items(page, "recipeYield")), lines, null, items(page, "calories").firstNotNullOfOrNull(::energy))
    }

    /** The insides of everything that is called [name]. */
    private fun items(page: String, name: String, from: Int = 0, most: Int = MOST): List<String> {
        val found = mutableListOf<String>()
        var at = page.indexOf("itemprop", from, ignoreCase = true)
        while (at >= 0 && found.size < most) {
            val start = page.lastIndexOf('<', at)
            val end = page.indexOf('>', at)
            if (start < 0 || end < 0) break
            val tag = page.substring(start, end + 1)
            if (attribute(tag, "itemprop")?.split(' ')?.any { it.equals(name, ignoreCase = true) } == true) found += attribute(tag, "content") ?: inside(page, tag, end + 1)
            at = page.indexOf("itemprop", end, ignoreCase = true)
        }
        return found
    }

    /** What stands between a [tag] and its end, also when there are others of the same kind inside. */
    private fun inside(page: String, tag: String, start: Int): String {
        val kind = tag.drop(1).takeWhile { it.isLetterOrDigit() }
        var depth = 1
        var at = start
        while (at < page.length && at - start < 4000) {
            val next = page.indexOf('<', at)
            if (next < 0) break
            if (page.startsWith("</$kind", next, ignoreCase = true)) {
                if (--depth == 0) return page.substring(start, next)
            } else if (page.startsWith("<$kind", next, ignoreCase = true) && page.getOrNull(next + kind.length + 1)?.isLetterOrDigit() != true) depth++
            at = next + 1
        }
        return page.substring(start, minOf(page.length, start + WIDEST)).substringBefore("<$kind")
    }

    // The words on the page

    private fun listed(page: String): RecipeText? = section(text(page))

    /** The page as somebody sees it, line by line. */
    private fun text(page: String): List<String> {
        val out = StringBuilder()
        var at = 0
        while (at < page.length) {
            val open = page.indexOf('<', at)
            if (open < 0) {
                out.append(page, at, page.length)
                break
            }
            out.append(page.substring(at, open).replace('\n', ' '))
            val kind = page.substring(open + 1, minOf(page.length, open + 12)).takeWhile { it.isLetterOrDigit() || it == '/' || it == '!' }.lowercase()
            if (kind in HIDDEN) {
                val end = page.indexOf("</$kind", open, ignoreCase = true)
                at = if (end < 0) page.length else page.indexOf('>', end).let { if (it < 0) page.length else it + 1 }
                continue
            }
            val end = if (kind.startsWith("!")) page.indexOf(if (page.startsWith("<!--", open)) "-->" else ">", open) else page.indexOf('>', open)
            if (kind.trim('/') in BLOCKS) out.append('\n') else if (kind.trim('/') in CELLS) out.append(' ')
            at = if (end < 0) page.length else page.indexOf('>', end) + 1
        }
        return decode(out.toString()).lines().map { it.replace(SPACES, " ").trim(*BULLETS) }.filter { it.isNotEmpty() }
    }

    /** The lines under the heading "Ingredients". A page can have that word more than once, so the one with the most amounts wins. */
    private fun section(lines: List<String>): RecipeText? {
        val best = lines.indices.filter { lines[it].length <= HEADING && START.containsMatchIn(Questions.bare(lines[it])) }.map { at ->
            val under = mutableListOf<String>()
            var servings = people(lines[at]) ?: lines.subList(maxOf(0, at - 6), at).firstNotNullOfOrNull(::people)
            for (line in lines.drop(at + 1).take(MOST)) {
                if (STOP.containsMatchIn(Questions.bare(line)) || line.length > WIDEST) break
                val counted = people(line)
                val last = under.lastOrNull()
                when {
                    counted != null -> servings = servings ?: counted
                    // "200 g" and "flour" can stand in two boxes next to each other.
                    last != null && AMOUNT.matches(last) -> under[under.lastIndex] = "$last $line"
                    else -> under += line
                }
            }
            Triple(at, servings, under)
        }.maxByOrNull { (_, _, under) -> worth(under) } ?: return null
        val (at, servings, under) = best
        if (worth(under) <= 0) return null
        return RecipeText(lines.take(at).firstOrNull()?.takeIf { it.length in 3..HEADING && people(it) == null && at <= 4 }, servings, under)
    }

    /** A list of ingredients has many lines that begin with an amount, and a menu of the site has none. */
    private fun worth(lines: List<String>): Int = lines.count { it.first().isDigit() || it.first() in HALVES }.let { it * 5 - lines.size }

    private fun title(page: String): String? {
        var at = page.indexOf("og:title", ignoreCase = true)
        while (at >= 0) {
            val start = page.lastIndexOf('<', at)
            val end = page.indexOf('>', at)
            if (start >= 0 && end > start) attribute(page.substring(start, end + 1), "content")?.let { return shorter(clean(it)) }
            at = page.indexOf("og:title", at + 8, ignoreCase = true)
        }
        val start = page.indexOf("<title", ignoreCase = true).takeIf { it >= 0 } ?: return null
        val end = page.indexOf("</title", start, ignoreCase = true).takeIf { it >= 0 } ?: return null
        return shorter(clean(page.substring(page.indexOf('>', start) + 1, end)))
    }

    /** "Pancakes | The best recipes" is just pancakes. */
    private fun shorter(title: String): String? = title.split(" | ", " – ", " — ", " - ", " • ", " » ").first().trim().take(WIDEST).ifEmpty { null }

    // Small things

    private fun tag(page: String, start: String): String? {
        val at = page.indexOf(start, ignoreCase = true).takeIf { it >= 0 } ?: return null
        val end = page.indexOf('>', at).takeIf { it >= 0 } ?: return null
        return page.substring(at, end + 1)
    }

    private fun attribute(tag: String, name: String): String? {
        var at = tag.indexOf(name, ignoreCase = true)
        while (at >= 0) {
            val value = tag.substring(at + name.length).trimStart()
            if (tag.getOrNull(at - 1)?.isWhitespace() == true && value.startsWith('=')) {
                val rest = value.drop(1).trimStart()
                val quote = rest.firstOrNull() ?: return null
                return if (quote == '"' || quote == '\'') rest.drop(1).substringBefore(quote) else rest.takeWhile { !it.isWhitespace() && it != '>' }
            }
            at = tag.indexOf(name, at + 1, ignoreCase = true)
        }
        return null
    }

    /** One text can hold more lines than one. */
    private fun split(text: String): List<String> = decode(decode(text)).replace(BREAK, "\n").lines().map(::clean).filter { it.isNotEmpty() }

    private fun clean(text: String): String {
        val plain = StringBuilder()
        var inTag = false
        val decoded = decode(decode(text))
        decoded.forEachIndexed { index, c ->
            when {
                inTag -> if (c == '>') inTag = false

                // "< 5 g" is no tag.
                c == '<' && decoded.getOrNull(index + 1)?.let { it.isLetter() || it == '/' || it == '!' } == true -> {
                    inTag = true
                    plain.append(' ')
                }

                else -> plain.append(c)
            }
        }
        return plain.toString().replace(SPACES, " ").replace(" ,", ",").trim()
    }

    /** `&frac12;` and such as the sign itself. */
    internal fun decode(text: String): String {
        if ('&' !in text) return text
        val out = StringBuilder(text.length)
        var at = 0
        while (at < text.length) {
            val c = text[at]
            val end = if (c == '&') text.indexOf(';', at).takeIf { it in at + 2..at + 10 } else null
            val name = end?.let { text.substring(at + 1, it) }
            val sign = when {
                name == null -> null
                name.startsWith("#x", ignoreCase = true) -> name.drop(2).toIntOrNull(16)?.let(::sign)
                name.startsWith('#') -> name.drop(1).toIntOrNull()?.let(::sign)
                else -> NAMED[name] ?: accented(name)
            }
            if (sign == null) out.append(c) else out.append(sign)
            at = if (sign == null) at + 1 else end!! + 1
        }
        return out.toString()
    }

    private fun sign(code: Int): String? = when (code) {
        in 32..0xD7FF, in 0xE000..0xFFFD, 9, 10, 13 -> code.toChar().toString()
        in 0x10000..0x10FFFF -> charArrayOf((0xD800 + ((code - 0x10000) shr 10)).toChar(), (0xDC00 + ((code - 0x10000) and 0x3FF)).toChar()).concatToString()
        else -> null
    }

    private fun accented(name: String): String? = ACCENTS[name.drop(1)]?.let { (from, to) -> from.indexOf(name.first()).takeIf { it >= 0 }?.let { to[it].toString() } }

    /** For how many people, or how many pieces it makes. The first number of the text that speaks of people wins. */
    internal fun servings(texts: List<String>): Double? {
        val plain = texts.map(::clean)
        return plain.firstNotNullOfOrNull(::people) ?: plain.firstNotNullOfOrNull { text ->
            val number = FIRST.find(text)?.value?.toDoubleOrNull() ?: return@firstNotNullOfOrNull null
            (if ("dozen" in text.lowercase()) number * 12 else number).takeIf { it in 1.0..100.0 }
        }
    }

    /** "Voor 4 personen", "Serves 4-6", "4 porties". Null when a line says something else. */
    private fun people(text: String): Double? {
        if (text.length > HEADING) return null
        val match = PEOPLE.find(Questions.bare(text)) ?: return null
        return (match.groupValues[1].ifEmpty { match.groupValues[2] }).toDoubleOrNull()?.takeIf { it in 1.0..100.0 }
    }

    private fun energy(text: String): Double? {
        val number = NUMBER.find(text.replace(THOUSANDS, "$1$2"))?.value?.replace(',', '.')?.toDoubleOrNull() ?: return null
        val low = text.lowercase()
        return (if ("kj" in low && "kcal" !in low && "cal" !in low) number / 4.184 else number).takeIf { it in 1.0..5000.0 }
    }

    private const val LD = "application/ld+json"
    private const val LONGEST = 4_000_000
    private const val DEEPEST = 12
    private const val MOST = 120
    private const val WIDEST = 200
    private const val HEADING = 60

    private val SPACES = Regex("[\\s\\u00A0\\u2000-\\u200B\\u202F]+")
    private val LINK = Regex("^[(<\"']?(?:https?://|www\\.)\\S+\\.\\S+|^[(<\"']?[a-z0-9-]+(?:\\.[a-z0-9-]+)*\\.[a-z]{2,10}/\\S+", RegexOption.IGNORE_CASE)
    private val SCHEME = Regex("^https?://", RegexOption.IGNORE_CASE)
    private val CDATA = Regex("(?://|/\\*)?\\s*(?:<!\\[CDATA\\[|]]>)\\s*(?:\\*/)?")
    private val BREAK = Regex("<br\\s*/?>|</li>|</p>", RegexOption.IGNORE_CASE)
    private val FIRST = Regex("\\d+(?:\\.\\d+)?")
    private val NUMBER = Regex("\\d+(?:[.,]\\d+)?")
    private val THOUSANDS = Regex("(\\d)[.,](\\d{3})(?!\\d)")
    private val AMOUNT = Regex("[\\d\\s.,/½¼¾⅓⅔⅛-]+\\s*(?:g|gr|gram|kg|ml|cl|dl|l|el|tl|kl|tbsp|tsp|cups?|oz|lb|c\\. à [sc]\\.?)?\\.?", RegexOption.IGNORE_CASE)
    private val BULLETS = charArrayOf(' ', '-', '*', '•', '·', '▢', '☐')
    private const val HALVES = "½¼¾⅓⅔⅛"
    private const val WHO = "personen|persoon|pers|porties|portie|portions?|servings?|people|persons?|personnes?|couverts|convives|parts|portionen|gasten"
    private val PEOPLE = Regex("^(?:.{0,25}?\\b)?(\\d{1,3})(?:\\s*(?:-|a|tot|to|bis|of|ou|or)\\s*\\d{1,3})?\\s*(?:$WHO)\\b|^(?:serves|servings|makes|yield|yields|porties|portions|portionen|personen|personnes)\\s*:?\\s*(\\d{1,3})\\b")
    private val START = Regex("^(?:de |les |die |the )?(?:ingredienten|ingredients|zutaten|benodigdheden|boodschappen|wat heb je nodig|dit heb je nodig|what you need|you will need)\\b")
    private val STOP = Regex(
        "^(?:de |la |le |die |the |zo maak je|how to )?(?:bereiding\\w*|bereidingswijze|werkwijze|zo maak je\\w*|instructies|instructions?|directions?|method|methode|preparation|preparations|etapes?|realisation|recette pas a pas|zubereitung\\w*|anleitung|" +
            "steps?|stappen|stap 1|stappenplan|schritte|voedingswaarden?|nutrition\\w*|nahrwerte|valeurs nutritionnelles|materiel|ustensiles|equipment|notes|reacties|comments|commentaires|kommentare|tips|make it|make|cook mode)\\b",
        RegexOption.IGNORE_CASE,
    )
    private val HIDDEN = setOf("script", "style", "noscript", "svg", "head", "template")
    private val BLOCKS = setOf("p", "div", "li", "ul", "ol", "br", "br/", "h1", "h2", "h3", "h4", "h5", "h6", "tr", "table", "section", "article", "header", "footer", "dl", "dt", "dd", "main", "aside", "nav", "form", "label", "button", "hr", "blockquote", "figure", "option")
    private val CELLS = setOf("td", "th", "span")
    private val NAMED = mapOf(
        "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ", "ensp" to " ", "emsp" to " ", "thinsp" to " ", "shy" to "", "zwnj" to "", "frac12" to "½", "half" to "½", "frac14" to "¼", "frac34" to "¾",
        "frac13" to "⅓", "frac23" to "⅔", "frac18" to "⅛", "deg" to "°", "times" to "×", "ndash" to "–", "mdash" to "—", "rsquo" to "’", "lsquo" to "‘", "ldquo" to "“", "rdquo" to "”", "hellip" to "…", "bull" to "•", "middot" to "·", "frasl" to "/",
        "szlig" to "ß", "oelig" to "œ", "OElig" to "Œ", "aelig" to "æ", "sup1" to "¹", "sup2" to "²", "reg" to "", "trade" to "", "copy" to "©",
    )
    private val ACCENTS = mapOf(
        "acute" to ("aeiouyAEIOU" to "áéíóúýÁÉÍÓÚ"), "grave" to ("aeiouAEIOU" to "àèìòùÀÈÌÒÙ"), "circ" to ("aeiouAEIOU" to "âêîôûÂÊÎÔÛ"),
        "uml" to ("aeiouyAEIOU" to "äëïöüÿÄËÏÖÜ"), "tilde" to ("anoANO" to "ãñõÃÑÕ"), "cedil" to ("cC" to "çÇ"), "slash" to ("oO" to "øØ"), "ring" to ("aA" to "åÅ"),
    )
}
