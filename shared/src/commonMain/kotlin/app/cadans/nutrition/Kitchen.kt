package app.cadans.nutrition

import app.cadans.coach.Questions
import app.cadans.model.Food
import app.cadans.model.Nutrient
import kotlin.math.abs
import kotlin.math.ln

/** How far the app came with one line of a recipe. */
enum class LineState {
    /** Both the food and the weight are clear. */
    Sure,

    /** A guess, so somebody has to look at it. */
    Check,

    /** No food in the app goes with it. */
    Unknown,

    /** Next to nothing, such as salt to taste. It does not count. */
    Nothing,
}

/** One line of a recipe, such as "2 el olijfolie": [text] as the recipe has it, and what the app makes of it. */
data class RecipeLine(val text: String, val food: Food?, val grams: Double?, val state: LineState)

/**
 * Reads the ingredients of a recipe in the four languages of the app. [table] is data/kitchen.tsv: what recipes call the
 * foods, and how much one of them weighs. [food] finds one by its code and [search] looks among the packaged products.
 */
internal class Kitchen(table: String, private val food: (String) -> Food?, private val search: (String) -> List<Food>) {
    /** One name of a food. [exact] when no other form of the word may match. */
    private class Name(val words: List<String>, val exact: Boolean)

    private class Entry(val code: String, val measures: Map<String, Pair<String?, Double>>, val names: List<List<Name>>) {
        val trivial = "z" in measures

        fun grams(unit: String): Double? = measures[unit]?.takeIf { it.first == null }?.second
    }

    private class Match(val entry: Entry, val start: Int, val end: Int, val weight: Int, val head: Boolean)

    private val entries = table.lines().filter { it.isNotEmpty() }.map { line ->
        val cells = line.split('\t')
        val measures = cells[1].split(' ').filter { it.isNotEmpty() }.associate { part ->
            val key = part.substringBefore('=')
            key.substringBefore('@') to (key.substringAfter('@', "").ifEmpty { null } to (part.substringAfter('=', "0").toDouble()))
        }
        Entry(cells[0], measures, cells.drop(2).map { cell -> cell.split(", ").filter { it.isNotEmpty() }.map { Name(it.removePrefix("=").split(' '), it.startsWith("=")) } })
    }

    /** The language of a recipe, going by the lines of which the food is known. What the page says only counts when it is about as good, because it can be wrong. */
    fun language(lines: List<String>, said: String? = null): String {
        val known = LANGUAGES.associateWith { lang -> lines.count { line -> parse(line, lang)?.let { match(it.name, lang)?.head } == true } }
        val best = known.maxBy { it.value }
        return said?.takeIf { (known[it] ?: -1) * 5 >= best.value * 4 } ?: best.key
    }

    /** All lines that say what goes in, without the headings between them. */
    fun read(lines: List<String>, language: String): List<RecipeLine> = lines.flatMap { line ->
        // "1 ei + 1 eidooier"
        val parts = line.split(" + ")
        if (parts.size > 1 && parts.all { it.trim().firstOrNull()?.isDigit() == true }) parts else listOf(line)
    }.mapNotNull { read(it, language) }

    /** Null for a heading, such as "Voor de saus:". */
    fun read(line: String, language: String): RecipeLine? {
        val text = line.replace(SPACES, " ").trim().trim('-', '*', '•', '·', '▢', '☐', ' ')
        val parsed = parse(text, language) ?: return null
        val others = LANGUAGES.filter { it != language }
        val here = match(parsed.name, language)
        val match = here?.takeIf { it.head } ?: others.firstNotNullOfOrNull { lang -> match(parsed.name, lang)?.takeIf { it.head } } ?: here
        // "2 kipfilets of 300 g tofu": the second one counts only when nobody knows the first.
        if (match == null && parsed.other != null) read(parsed.other, language)?.takeIf { it.food != null }?.let { return it.copy(text = text, state = LineState.Check) }
        if (match == null || !match.head) {
            product(parsed.name)?.let { found ->
                val grams = weight(parsed, match?.takeIf { it.head }?.entry, found.servingGrams)
                return RecipeLine(text, found, grams.first, LineState.Check)
            }
            if (match == null) return RecipeLine(text, null, weight(parsed, null, null).first.takeIf { parsed.amounts.any { it.unit in MASS || it.unit in VOLUME } }, LineState.Unknown)
        }
        val entry = match.entry
        if (entry.trivial && parsed.amounts.isEmpty()) return RecipeLine(text, null, null, LineState.Nothing)
        val main = parsed.amounts.firstOrNull()
        // "1 tl paprika" is the powder and "1 paprika" is not. A can of lentils is not dry.
        val key = if (parsed.lean && "lean" in entry.measures) "lean" else if (main?.unit in SPOONS) "spoon" else main?.unit ?: "piece"
        val instead = entry.measures[key]?.takeIf { main != null && it.first != null && (key == "can" || key == "lean" || parsed.amounts.none { a -> a.unit in MASS }) }
        val code = instead?.first ?: entry.code
        // The word of the recipe itself first, for a name that somebody here knows from the shop.
        val found = (if (code.startsWith("?")) product(parsed.name.subList(match.start, match.end), true) ?: product(code.drop(1).split(' '), false) else food("usda$code")) ?: return RecipeLine(text, null, null, LineState.Unknown)
        if (main != null && main.count == 0.0) return RecipeLine(text, null, null, LineState.Nothing)
        val (grams, clear) = if (instead != null && key != "spoon" && key != "lean") weight(parsed, entry, found.servingGrams, instead.second) else weight(parsed, entry, found.servingGrams)
        val sure = match.head && clear && !code.startsWith("?")
        return RecipeLine(text, found, grams, if (sure) LineState.Sure else LineState.Check)
    }

    /**
     * The product in the middle, because the first that comes along can be a light or a sweet one. For a name that is
     * known there have to be [several] that are called just that.
     */
    private fun product(name: List<String>, several: Boolean? = null): Food? {
        val words = if (several == null) name.filter { it !in EXTRAS && !it.first().isDigit() && it.length > 1 }.take(4) else name
        if (words.isEmpty() || words.all { it.length < 3 }) return null
        // What else stands in the name, next to these words and the brand.
        val found = search(words.joinToString(" ")).mapNotNull { food ->
            val has = Questions.plain(food.name).split(' ')
            val brand = Questions.plain(food.brand.orEmpty()).split(' ')
            if (food.per100g[Nutrient.Energy] == null || !words.all { word -> has.any { same(word, it) || it.startsWith(word) } }) null else food to has.count { it !in brand && words.none { word -> same(word, it) } }
        }.take(40)
        // Names with little else in them are the thing itself, and not a pizza with that on it.
        val least = found.minOfOrNull { it.second } ?: return null
        val plain = found.filter { it.second == least }.takeIf { it.size >= 3 } ?: if (several == true) return null else found.filter { it.second <= least + 1 }
        if (several == true && least > 0) return null
        val energies = plain.mapNotNull { it.first.per100g[Nutrient.Energy] }.sorted()
        val middle = energies[energies.size / 2]
        return plain.filter { it.second == least }.minByOrNull { abs((it.first.per100g[Nutrient.Energy] ?: 0.0) - middle) }?.first
    }

    // Which food it is

    private fun match(words: List<String>, language: String): Match? {
        val column = LANGUAGES.indexOf(language)
        // What comes after "in" or "voor" says something about the food and is not the food: "aardappelen in de schil".
        val tail = words.indexOfFirst { it in TAILS }.let { if (it <= 0) words.size else it }
        var best: Match? = null
        for (entry in entries) for (name in entry.names.getOrElse(column) { emptyList() }) {
            for (start in 0..words.size - name.words.size) {
                var weight = 0
                for ((i, wanted) in name.words.withIndex()) {
                    val word = words[start + i]
                    val fits = if (name.exact) word == wanted else same(word, wanted)
                    if (fits) {
                        // The form that is written there comes first: "peper" is not "pepertje".
                        weight += 100 + minOf(word.length, wanted.length) + if (word == wanted) 1 else 0
                    } else if (!name.exact && i == 0 && name.words.size == 1 && language in COMPOUNDS && wanted.length > 3 && ends(word, wanted)) {
                        weight += wanted.length
                    } else {
                        weight = 0
                        break
                    }
                }
                if (weight == 0) continue
                val end = start + name.words.size
                val rest = if (language == "fr") words.subList(0, start) else words.subList(end, maxOf(end, tail))
                val head = (start < tail || name.words.size > 1) && rest.all { it in EXTRAS || it.first().isDigit() }
                val old = best
                if (old == null || (head && !old.head) || (head == old.head && weight > old.weight)) best = Match(entry, start, end, weight, head)
            }
        }
        return best
    }

    // How much it weighs

    /** The weight in grams, and whether that is clear. */
    private fun weight(line: Parsed, entry: Entry?, serving: Double?, each: Double? = null): Pair<Double?, Boolean> {
        val main = line.amounts.firstOrNull()
        val density = entry?.grams("ml") ?: 1.0
        fun piece(unit: String): Double? = each ?: entry?.grams(unit) ?: when (unit) {
            "slice", "stalk", "bulb" -> entry?.grams("piece")
            "jar" -> entry?.grams("can")
            "sheet" -> entry?.grams("slice") ?: entry?.grams("piece")
            else -> null
        } ?: if (entry?.trivial == true && unit in BOXES) 15.0 else null
        if (main == null) {
            val some = entry?.grams("some")
            return (some ?: entry?.grams("piece")?.takeIf { it > 0 } ?: entry?.grams("ml")?.let { it * 15 } ?: serving ?: 100.0) to false
        }
        val size = if (main.unit in MASS || main.unit in VOLUME || entry?.code == EGG) 1.0 else line.size
        // A weight always says more than a cup or a piece, and grams say more than ounces.
        val exact = line.amounts.filter { it.unit in MASS }.let { all -> all.firstOrNull { it.unit in METRIC } ?: all.firstOrNull() }
        val volume = line.amounts.firstOrNull { it.unit in VOLUME }
        val told = exact?.let { it.count * MASS.getValue(it.unit!!) } ?: volume?.let { it.count * VOLUME.getValue(it.unit!!) * density }
        if (main.unit in MASS || main.unit in VOLUME) {
            // "2 x 125 g"
            val grams = told!! * (if (exact === main || exact == null) main.times else 1.0)
            return edible(entry, line.box.takeIf { !line.drained }, grams) to true
        }
        val key = main.unit ?: "piece"
        val typical = piece(key)
        if (told != null) {
            val count = main.count.coerceAtLeast(1.0)
            val perPiece = when {
                count == 1.0 -> false
                line.each || key in BOXES -> true
                typical == null -> false
                // "2 uien (175 g)" is the weight of both and "2 zalmfilets (150 g)" is that of one.
                else -> abs(ln(told / typical)) < abs(ln(told / (typical * count)))
            }
            return edible(entry, key.takeIf { it in BOXES }, told) * (if (perPiece) count else 1.0) to true
        }
        val one = typical ?: when (key) {
            "piece" -> serving?.takeIf { it in 3.0..400.0 }
            "bottle" -> 750 * density
            "pinch" -> 0.4
            "drop" -> 0.05
            "splash" -> 10 * density
            "cm" -> entry?.grams("thumb")?.let { it / 3 }
            "handful" -> 30.0
            else -> null
        }
        val known = typical != null || key in setOf("pinch", "drop", "splash") || (key == "cm" && one != null)
        return main.count * (one ?: DEFAULTS[key] ?: 100.0) * size to known
    }

    /** What is left of a can of beans without the water, or of mussels without the shell. */
    private fun edible(entry: Entry?, box: String?, grams: Double): Double {
        entry?.grams("shell")?.let { return grams * it }
        val can = entry?.measures?.get("can")?.second
        return if ((box == "can" || box == "jar") && can != null && can in 100.0..300.0 && grams >= can * 1.4 && grams < can * 2.2) grams * 0.6 else grams
    }

    // The parts of a line

    private class Amount(val count: Double, val unit: String?, val times: Double = 1.0)

    /** [box] is what it comes in, [each] when the weight is that of one of them, [other] is what somebody can take instead, [lean] is without fat, and [drained] is without the water of the can. */
    private class Parsed(val amounts: List<Amount>, val name: List<String>, val size: Double, val box: String?, val each: Boolean, val other: String?, val lean: Boolean, val drained: Boolean)

    private fun parse(line: String, language: String): Parsed? {
        var text = Questions.bare(line)
        FRACTIONS.forEach { (sign, value) -> text = text.replace(sign.toString(), " $value ") }
        // "1 kl. Dose" is a small one, and in Dutch "kl" is a spoon.
        if (language == "de") text = text.replace(" kl. ", " kleine ").replace(SHORT_BIG, " grosse ")
        text = text.replace('–', '-').replace('—', '-').replace('⁄', '/').replace('×', 'x').replace("’", " ").replace("'", " ")
        val asides = ASIDE.findAll(text).map { it.groupValues[1] }.toList()
        val clean = text.replace(ASIDE, " ").replace("(", " ").replace(")", " ")
        val tokens = tokens(clean)
        if (tokens.none { it.word != null }) return null
        if (line.trim().endsWith(':') && tokens.none { it.number != null }) return null
        val amounts = mutableListOf<Amount>()
        val name = mutableListOf<String>()
        var size = 1.0
        var box: String? = null
        var each = false
        var other: String? = null
        var lean = false
        var i = 0
        while (i < tokens.size) {
            val token = tokens[i]
            val word = token.word
            if (token.number != null) {
                val next = tokens.getOrNull(i + 1)
                if (next?.sign == "%") {
                    if (token.number < 3) lean = true
                    i += 2
                    continue
                }
                // "2 x 400 g" and "2 15 oz cans"
                val by = if (next?.word == "x" || (next?.word == "a" && language == "fr")) tokens.getOrNull(i + 2)?.number else next?.number
                if (by != null && amounts.isEmpty()) {
                    val at = if (next?.word != null) i + 3 else i + 2
                    val unit = unit(tokens, at)
                    if (unit != null && (unit.first in MASS || unit.first in VOLUME)) {
                        amounts += Amount(by, unit.first, token.number)
                        i = unit.second
                        continue
                    }
                }
                val unit = unit(tokens, i + 1)
                // A number inside a name, such as "bloem type 55", is not an amount.
                if (unit == null && (amounts.isNotEmpty() || name.lastOrNull() in KINDS)) {
                    i++
                    continue
                }
                amounts += Amount(token.number, unit?.first)
                i = unit?.second ?: (i + 1)
                continue
            }
            if (word == null) {
                // Behind a comma comes what to do with it. With nothing in front of it yet, it is the name after all.
                if (token.sign in setOf(",", ";", "+", ":") && name.any { it !in EXTRAS } && amounts.isNotEmpty()) break
                i++
                continue
            }
            if (word in OR.getValue(language) && name.isNotEmpty()) {
                other = tokens.drop(i + 1).joinToString(" ") { it.word ?: it.sign ?: it.number.toString() }.ifBlank { null }
                break
            }
            val number = NUMBERS[word]
            if (number != null && amounts.isEmpty() && (name.isEmpty() || name.last() in JOINERS || name.last() in SQUEEZED)) {
                // "een halve ui"
                val half = tokens.getOrNull(i + 1)?.word in HALF && word !in HALF
                val from = if (half) i + 2 else i + 1
                val unit = unit(tokens, from)
                amounts += Amount(if (half) number / 2 else number, unit?.first)
                i = unit?.second ?: from
                continue
            }
            // "klontje boter" without a number is one of them.
            val unit = if (name.isEmpty() || amounts.isNotEmpty()) unit(tokens, i) else null
            if (unit != null && unit.first !in MASS && unit.first !in VOLUME && unit.second < tokens.size) {
                when {
                    amounts.isEmpty() -> amounts += Amount(1.0, unit.first)
                    amounts.last().unit == null && name.isEmpty() -> amounts[amounts.lastIndex] = Amount(amounts.last().count, unit.first)
                    unit.first in BOXES -> box = unit.first
                    else -> name += word
                }
                if (unit.first in BOXES) box = unit.first
                i = unit.second
                continue
            }
            if (word in EACH && amounts.isNotEmpty()) each = true
            SIZES[word]?.let { size = it }
            if (word in LEAN) lean = true
            name += word
            i++
        }
        // "2 lime slices" and "2 limoenpartjes"
        if (amounts.size == 1 && amounts[0].unit == null && name.size > 1 && name.last() in PARTS) {
            amounts[0] = Amount(amounts[0].count, "slice")
            name.removeAt(name.lastIndex)
        }
        name.lastOrNull()?.let { last ->
            val part = PARTS.firstOrNull { language in COMPOUNDS && last.endsWith(it) && last.length > it.length + 2 } ?: return@let
            name[name.lastIndex] = last.removeSuffix(part)
            if (amounts.size == 1 && amounts[0].unit == null) amounts[0] = Amount(amounts[0].count, "slice")
        }
        if (amounts.firstOrNull()?.unit in BOXES) box = amounts.first().unit
        for (aside in asides) {
            val inside = tokens(aside)
            inside.forEachIndexed { at, token ->
                if (token.number != null) unit(inside, at + 1)?.let { if (it.first in MASS || it.first in VOLUME) amounts += Amount(token.number, it.first) else if (it.first in BOXES && box == null) box = it.first }
                token.word?.let { w ->
                    if (w in EACH) each = true
                    SIZES[w]?.let { size = it }
                }
            }
        }
        val words = name.dropWhile { it in JOINERS }.dropLastWhile { it in JOINERS }
        if (words.isEmpty()) return null
        return Parsed(amounts.filter { it.count >= 0 }, words, size, box, each, other, lean, DRAINED.any { it in text })
    }

    private class Token(val number: Double? = null, val word: String? = null, val sign: String? = null)

    private fun tokens(text: String): List<Token> {
        val out = mutableListOf<Token>()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                c.isDigit() -> {
                    val match = NUMBER.matchAt(text, i)!!
                    out += Token(number = number(match.value))
                    i = match.range.last + 1
                }
                c.isLetter() -> {
                    val start = i
                    while (i < text.length && text[i].isLetterOrDigit()) i++
                    out += Token(word = text.substring(start, i))
                }
                else -> {
                    if (!c.isWhitespace() && c != '.' && c != '-') out += Token(sign = c.toString())
                    i++
                }
            }
        }
        // "3 - 4", "3 a 4", "3 to 4": the one in the middle.
        val joined = mutableListOf<Token>()
        i = 0
        while (i < out.size) {
            val far = out.getOrNull(i + 2)?.number
            val low = out[i].number
            if (low != null && far != null && out[i + 1].word in RANGE && far > low) {
                joined += Token(number = (low + far) / 2)
                i += 3
            } else {
                joined += out[i++]
            }
        }
        return joined
    }

    /** "1 1/2", "1,5", "1.000", "2-3" and "1/2". */
    private fun number(text: String): Double {
        val parts = text.split(DASH).filter { it.isNotBlank() }
        val values = parts.map { part ->
            part.trim().split(' ').filter { it.isNotEmpty() && it != "and" && it != "en" && it != "et" && it != "und" }.sumOf { bit ->
                if ('/' in bit) {
                    val (top, bottom) = bit.split('/').map { it.toDoubleOrNull() ?: 0.0 }
                    if (bottom == 0.0) 0.0 else top / bottom
                } else {
                    val thousand = THOUSAND.matches(bit)
                    (if (thousand) bit.replace(".", "").replace(",", "") else bit.replace(',', '.')).toDoubleOrNull() ?: 0.0
                }
            }
        }
        // "2-1/2" is two and a half. "2-3" is something in the middle.
        return if (values.size == 2) (if (values[1] < values[0]) values[0] + values[1] else (values[0] + values[1]) / 2) else values.firstOrNull() ?: 0.0
    }

    /** The unit at [at], with the place behind it. Longer ones first, such as "cuillères à soupe de". */
    private fun unit(tokens: List<Token>, at: Int): Pair<String, Int>? {
        var start = at
        while (tokens.getOrNull(start)?.word in LOOSE) start++
        for (length in 4 downTo 1) {
            val words = (start until start + length).map { tokens.getOrNull(it)?.word ?: return@map null }
            if (words.any { it == null }) continue
            val unit = UNITS[words.joinToString(" ")] ?: continue
            val after = tokens.getOrNull(start + length)?.word
            // "noix" is a food as well, and "filet" too. Those are a measure only in front of butter or oil.
            if (words.first() in PICKY && (after !in JOINERS || tokens.getOrNull(start + length + 1)?.word !in PICKY.getValue(words.first()!!))) continue
            var end = start + length
            while (tokens.getOrNull(end)?.word in JOINERS) end++
            return unit to end
        }
        return null
    }

    companion object {
        val LANGUAGES = listOf("en", "nl", "fr", "de")
        private val COMPOUNDS = setOf("nl", "de")
        private const val EGG = "171287"

        private val SPACES = Regex("[\\s\\u00a0\\u2009\\u202f]+")
        private val ASIDE = Regex("[(\\[]([^()\\[\\]]*)[)\\]]")
        private val NUMBER = Regex("\\d+(?:[.,]\\d+)?(?:/\\d+)?(?: (?:and |en |et |und )?\\d+/\\d+)?(?: ?- ?\\d+(?:[.,]\\d+)?(?:/\\d+)?(?: \\d+/\\d+)?)?")
        private val SHORT_BIG = Regex("(?<=^\\d) gr\\. ")
        private val DASH = Regex(" ?- ?")
        private val THOUSAND = Regex("[1-9]\\d{0,2}[.,]\\d{3}")

        private val FRACTIONS = mapOf('½' to "1/2", '¼' to "1/4", '¾' to "3/4", '⅓' to "1/3", '⅔' to "2/3", '⅛' to "1/8", '⅜' to "3/8", '⅝' to "5/8", '⅞' to "7/8", '⅕' to "1/5", '⅖' to "2/5", '⅙' to "1/6")
        private val RANGE = setOf("a", "to", "tot", "bis", "or", "of", "ou", "oder", "tem")
        private val HALF = setOf("half", "halve", "demi", "demie", "halbe", "halber", "halbes", "halben")
        private val NUMBERS = mapOf(
            "een" to 1.0, "one" to 1.0, "a" to 1.0, "an" to 1.0, "un" to 1.0, "une" to 1.0, "ein" to 1.0, "eine" to 1.0, "einen" to 1.0, "einer" to 1.0, "half" to 0.5, "halve" to 0.5,
            "demi" to 0.5, "demie" to 0.5, "halbe" to 0.5, "halber" to 0.5, "halbes" to 0.5, "anderhalve" to 1.5, "twee" to 2.0, "two" to 2.0, "deux" to 2.0, "zwei" to 2.0, "drie" to 3.0,
            "three" to 3.0, "trois" to 3.0, "drei" to 3.0, "vier" to 4.0, "four" to 4.0, "quatre" to 4.0, "enkele" to 3.0, "paar" to 3.0, "quelques" to 3.0, "einige" to 3.0, "few" to 3.0,
        )

        /** What a small or a large one weighs, next to an ordinary one. */
        private val SIZES = mapOf(
            "large" to 1.25, "big" to 1.25, "grote" to 1.25, "groot" to 1.25, "grosse" to 1.25, "grosses" to 1.25, "gros" to 1.25, "grosser" to 1.25, "grosses" to 1.25, "grand" to 1.25, "grande" to 1.25,
            "small" to 0.7, "kleine" to 0.7, "klein" to 0.7, "petit" to 0.7, "petite" to 0.7, "petits" to 0.7, "petites" to 0.7, "kleiner" to 0.7, "kleines" to 0.7,
        )

        internal val MASS = mapOf("mg" to 0.001, "g" to 1.0, "kg" to 1000.0, "oz" to 28.35, "lb" to 453.6, "pond" to 500.0, "ons" to 100.0)
        private val METRIC = setOf("mg", "g", "kg")
        internal val VOLUME = mapOf("ml" to 1.0, "cl" to 10.0, "dl" to 100.0, "l" to 1000.0, "tbsp" to 15.0, "tsp" to 5.0, "dessert" to 10.0, "cup" to 240.0, "tas" to 225.0, "glass" to 200.0, "floz" to 29.6, "pint" to 473.0, "quart" to 946.0)
        private val SPOONS = setOf("tbsp", "tsp", "dessert", "pinch")
        private val BOXES = setOf("can", "jar", "pack", "bottle")
        private val SQUEEZED = setOf("saft", "schale", "abrieb")
        private val DRAINED = listOf("uitgelekt", "uitlek", "drained", "egoutt", "abgetropft", "abtropf")
        private val PARTS = setOf("slice", "slices", "wedge", "wedges", "schijfje", "schijfjes", "partje", "partjes", "scheiben", "spalten")
        private val DEFAULTS = mapOf("sheet" to 40.0, "slice" to 25.0, "can" to 400.0, "jar" to 200.0, "pack" to 200.0, "bunch" to 30.0, "stalk" to 10.0, "cube" to 10.0, "knob" to 10.0, "roll" to 250.0, "scoop" to 30.0, "lump" to 5.0, "square" to 10.0, "stick" to 100.0, "clove" to 4.0)

        private val UNITS: Map<String, String> = mapOf(
            "mg" to "mg",
            "g" to "g, gr, gram, grams, grammen, gramme, grammes, gramm",
            "kg" to "kg, kilo, kilos, kilogram, kilogramme, kilogramm, kilo s",
            "oz" to "oz, ounce, ounces",
            "lb" to "lb, lbs, pound, pounds",
            "pond" to "pond, pfund, livre, livres, pfd",
            "ons" to "ons",
            "ml" to "ml, milliliter, millilitre, millilitres, milliliters",
            "cl" to "cl, centiliter, centilitre, centilitres",
            "dl" to "dl, deciliter, decilitre, decilitres",
            "l" to "l, liter, liters, litre, litres, ltr",
            "tbsp" to "tbsp, tbsps, tbs, tablespoon, tablespoons, el, eetlepel, eetlepels, soeplepel, soeplepels, eetl, essloffel, c a s, c a soupe, cs, cas, cas de, cuillere a soupe, cuilleres a soupe, cuillere s a soupe, cuil a soupe, cuill a soupe, cuilleree a soupe",
            "tsp" to "tsp, tsps, teaspoon, teaspoons, tl, theelepel, theelepels, koffielepel, koffielepels, kl, theel, koffiel, teeloffel, c a c, c a cafe, cc, cac, c a the, cuillere a cafe, cuilleres a cafe, cuillere s a cafe, cuil a cafe, cuill a cafe, cuillere a the, cuilleres a the",
            "dessert" to "dessertlepel, dessertlepels, dessertspoon, dessertspoons, cuillere a dessert",
            "cup" to "cup, cups",
            "tas" to "tas, tasje, tassen, tasse, tasses, kop, koppen, kopje, kopjes, mok, mug",
            "glass" to "verre, verres, glas, glazen, glaser, glass, becher, beker",
            "floz" to "fl oz, fluid ounce, fluid ounces, floz",
            "pint" to "pint, pints",
            "quart" to "quart, quarts",
            "clove" to "teen, tenen, teentje, teentjes, clove, cloves, gousse, gousses, zehe, zehen",
            "slice" to "plak, plakken, plakje, plakjes, sneetje, sneetjes, snee, sneden, sneeen, slice, slices, tranche, tranches, scheibe, scheiben, rondelle, rondelles, schijf, schijfje, schijfjes, schijven, rasher, rashers, " +
                "blad, blaadje, blaadjes, bladeren, bladen, velletjes, feuille, feuilles, blatt, blatter, leaf, leaves, strips, strip, reepje",
            "piece" to "stuk, stuks, stukken, stukje, piece, pieces, stuck, stucke, bol, bollen, bolletje, bolletjes, ball, balls, kugel, kugeln, boule, boules, krop, kroppen, struik, struikje, stronk, stronken, stronkje, stronkjes, head, heads, tete, tetes, kopf, kopfe, ear, ears, epi, epis, nestje, nestjes, nest, nests",
            "can" to "blik, blikken, blikje, blikjes, can, cans, tin, tins, boite, boites, conserve, dose, dosen",
            "jar" to "pot, potten, potje, potjes, jar, jars, bocal, bocaux, bokaal",
            "sheet" to "sheet, sheets, vel, vellen",
            "pack" to "pak, pakken, pakje, pakjes, zak, zakken, zakje, zakjes, pack, packs, package, packages, packet, packets, bag, bags, sachet, sachets, paquet, paquets, packung, packungen, pkg, pck, pckg, pkt, packchen, paket, beutel, doos, doosje, doosjes, dozen, bak, bakje, bakjes, barquette, barquettes, brique, briques, briquette, brik, brikje, kuipje, tube, container, carton, netz, box, boxes, beutelchen",
            "bunch" to "bos, bosje, bosjes, bussel, busseltje, bunch, bunches, botte, bottes, bund, bouquet, bouquets, tuil, busje",
            "stalk" to "stengel, stengels, stangel, stangelchen, stengeltje, stengeltjes, takje, takjes, tak, takken, stalk, stalks, sprig, sprigs, rib, ribs, branche, branches, brin, brins, tige, tiges, stange, stangen, stiel, stiele, zweig, zweige, stengeln, halm, sprietjes, spriet",
            "cube" to "blok, blokje, blokjes, blokken, cube, cubes, wurfel, tablet, tabletten, tablette, tablettes",
            "handful" to "handvol, handje, handjes, handful, handfuls, poignee, poignees, handvoll, hand vol, flinke hand",
            "knob" to "klont, klontje, klontjes, nootje, knob, knobs, pat, pats, noix, noisette, stich, flockchen, stukje boter",
            "stick" to "stick, sticks",
            "bulb" to "bulb, bulbs, knolle, knollen, knol",
            "roll" to "rol, rollen, rolletje, roll, rolls, rouleau, rouleaux, rolle",
            "scoop" to "scoop, scoops, schep, scheppen, maatschep, maatschepje, schepje, scheplepel, dosette, dosettes, messloffel",
            "lump" to "klontjes suiker, suikerklontjes, morceaux de sucre, stuck wurfelzucker",
            "square" to "carre, carres, square, squares, rippe, rippen",
            "bottle" to "fles, flessen, flesje, flesjes, bottle, bottles, bouteille, bouteilles, flasche, flaschen",
            "pinch" to "snufje, snufjes, snuf, snuifje, snuif, mespunt, mespuntje, mespuntjes, pinch, pinches, pincee, pincees, prise, prisen, messerspitze, messerspitzen, msp, dash, dashes, toefje, tikje, pointe, vleugje",
            "drop" to "druppel, druppels, drops, drop, goutte, gouttes, tropfen",
            "splash" to "scheut, scheutje, scheutjes, splash, drizzle, schuss, filet, trait, kneepje, spritzer, geut, geutje, spray, glug",
            "cm" to "cm, centimeter, centimetre, inch, inches",
            "thumb" to "duim, duimpje, thumb",
        ).flatMap { (unit, words) -> words.split(", ").map { it to unit } }.toMap()

        /** Words that are a measure only in front of these foods. */
        private val PICKY = mapOf(
            "noix" to setOf("beurre", "margarine"), "noisette" to setOf("beurre", "margarine"), "filet" to setOf("huile", "jus", "vinaigre", "citron", "miel"),
            "pointe" to setOf("couteau", "vanille", "piment", "sel", "poivre"), "trait" to setOf("huile", "jus", "vinaigre"),
        )
        private val JOINERS = setOf("de", "d", "du", "des", "of", "van", "von", "vom", "la", "l", "le", "les", "the", "het")
        private val LOOSE = setOf("grote", "kleine", "volle", "flinke", "afgestreken", "heaped", "level", "rounded", "scant", "generous", "large", "small", "big", "heaping", "gestrichene", "gestrichener", "gehaufte", "gehaufter", "grosse", "grosser", "bombee", "bombees", "rase", "rases", "good", "bonne", "belle", "gute", "goede", "royale", "gestr", "geh", "gestrichen", "gehauft", "bombes", "bien", "remplies", "beaux", "beau", "belles", "petite", "petites", "grande", "grandes")
        private val OR = mapOf("en" to setOf("or", "plus"), "nl" to setOf("of", "plus"), "fr" to setOf("ou", "plus"), "de" to setOf("oder", "plus"))
        private val EACH = setOf("each", "elk", "chacun", "chacune", "jeweils", "je", "chaque", "stuk")
        private val LEAN = setOf("magere", "mager", "nonfat", "light", "maigre", "ecreme", "fettarm", "fettarmer", "fettarme", "allege", "0")
        private val KINDS = setOf("type", "typ", "t", "nr", "no", "maat", "size", "taille", "grosse", "categorie", "minimum", "min", "extra")

        /** Where the food ends and what somebody does with it begins. */
        private val TAILS = setOf(
            "in", "voor", "met", "zonder", "uit", "om", "naar", "op", "bij", "zoals", "for", "with", "without", "from", "to", "such", "as", "like", "at", "on", "about", "pour", "avec", "sans", "au", "aux", "a", "en", "comme", "selon", "par", "dans",
            "fur", "mit", "ohne", "aus", "zum", "zur", "nach", "im", "wie", "ca", "bijvoorbeeld", "bv", "eventueel", "evt", "optional", "optionnel", "facultatif", "and", "et", "und", "die", "that", "which", "plus", "from", "cut", "into", "per", "van", "von", "of", "zu",
        )

        /** Words that say something about a food without making it another one. */
        private val EXTRAS: Set<String> = (
            "vers verse fresh frais fraiche fraiches frische frischer frisches frischen fris gemalen gehakt gehakte fijngehakt fijngehakte fijngesneden gesneden gesnipperd gesnipperde versnipperd versnipperde geraspt geraspte geperst geperste gepeld gepelde " +
                "geschild geschilde gesmolten zacht zachte week weke koud koude warm warme lauwe lauw rijp rijpe grote grove groot kleine klein middelgrote middelgroot flinke dikke dunne halve hele heel bio biologische biologisch extra vierge vierges virgin light " +
                "fijn fijne grof ongezouten gezouten ongezoete ongezoet gezoete naturel natuur diepgevroren diepvries bevroren gedroogd gedroogde ontpit ontpitte gewassen uitgelekt uitgelekte geroosterd geroosterde gebakken rauw rauwe losgeklopt losgeklopte geklopt " +
                "smaak grammage ongeveer circa ca kwaliteit goede lekkere mooie vastkokend vastkokende kruimige bloemige kleurige beetje wat jonge oude gerookte zelfgemaakte blokjes reepjes plakjes stukjes partjes ringen helften filet filets fijngemalen poeder " +
                "chopped diced sliced minced grated shredded crushed ground halves half peeled melted softened cold warm hot ripe large small medium big whole halved quartered organic extra finely coarsely roughly freshly thinly thickly packed unsalted salted unsweetened plain raw " +
                "cooked frozen dried toasted roasted boneless skinless skin bone lean fat free low reduced sodium cubed cubes cube slices slice pieces piece fillet fillets florets leaves leaf cloves clove stalks stalk sprigs head heads good quality beaten drained rinsed " +
                "pitted seeded cored trimmed approx approximately heaping optional thick thin fine baby juice juiced hass meyer sifted uncooked instant pure natural canned tinned bunch bulb bulbs zest zested washed crumbled squeezed " +
                "hache haches hachee hachees rape rapee rapes rapees emince emincee eminces emincees coupe coupee coupes coupees fondu fondue mou mous molle pomade bio gros grosse grosses petit petite petits petites moyen moyenne moyens moyennes grand grande grands grandes " +
                "belle belles beau beaux bon bonne bonnes surgele surgelee surgeles surgelees seche sechee seches sechees moulu moulue moulus moulues entier entiere entiers entieres environ epluche epluchee epluches epluchees pele pelee peles pelees concasse concassee ecrase ecrasee " +
                "froid froide tiede chaud chaude mur mure murs mures nature liquide qualite jeune jeunes tranches tranche morceaux morceau cubes des dos pave paves filet filets feuilles feuille fraichement finement ferme fermes beaucoup peu d l de du la le les battu battus " +
                "gehackt gehackte gehackter gehacktes gerieben geriebene geriebener geriebenes gewurfelt gewurfelte geschnitten geschnittene geschalt geschalte gemahlen gemahlene gemahlener getrocknet getrocknete getrockneter geschmolzen geschmolzene weich weiche weicher zimmerwarm " +
                "zimmerwarme kalt kalte kalter kaltes warm warmer warmes lauwarm lauwarme reif reife reifer gross grosse grosser grosses klein kleine kleiner kleines mittelgross mittelgrosse mittelgrosser bio tk tiefgekuhlt tiefgekuhlte fein feine feiner grob grobe ganze ganzer ganzes " +
                "halbe halber halbes roh rohe roher gekocht mehligkochende festkochende gepresst gepresste gehobelt etwas ungefahr etwa gute guter entsteint entsteinte abgetropft scheiben stucke streifen fettarm fettarme ungesalzene ungesalzen gerostet gerostete optional evtl " +
                "about around some of a an the een het de deze die type typ t m l s xl n nr plus kcal circa ongebleekte witte white blanc blanche blancs weisse roma san marzano vet fett mg matieres grasses matiere grasse"
            ).split(' ').toSet()

        /** Two forms of the same word, such as "wortel" and "wortels" or "tomate" and "tomaten". */
        internal fun same(a: String, b: String): Boolean {
            if (a == b || (a == "d" && b == "de")) return true
            val (short, long) = if (a.length < b.length) a to b else b to a
            return short.length > 2 && long.length - short.length <= 4 && long.startsWith(short) && long.substring(short.length) in FORMS
        }

        private val FORMS = setOf("s", "n", "e", "en", "es", "x", "er", "je", "jes", "tje", "tjes", "ern", "nen")

        /** Whether [word] is a kind of [base]: "kerstomaten" are tomatoes, and "tomatensaus" is not. */
        private fun ends(word: String, base: String): Boolean = word.length > base.length + 1 && listOf("", "s", "n", "e", "en", "tjes", "jes").any { word.endsWith(base + it) }
    }
}
