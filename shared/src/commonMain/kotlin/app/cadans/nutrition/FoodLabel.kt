package app.cadans.nutrition

import app.cadans.model.Nutrient
import app.cadans.model.Nutrients
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.round
import kotlin.math.sin
import kotlin.reflect.KProperty

/**
 * A piece of text that the phone read on a photo: one line of it, or a part of a line. It runs from the middle of its
 * left edge to the middle of its right edge, with y going down, and [height] is that of the letters.
 */
data class LabelPiece(val text: String, val leftX: Double, val leftY: Double, val rightX: Double, val rightY: Double, val height: Double)

/** What stands on a label for 100 g. It is [sure] when "100 g" stands on it and the energy agrees with the rest: [off] is how far they are apart. */
data class LabelReading(val per100g: Nutrients, val sure: Boolean, internal val off: Double = 0.0) {
    val found: Boolean get() = Nutrient.Energy in per100g.amounts || per100g.amounts.size > 1
}

/**
 * Finds the nutrition values in the text of a photo. It knows the words of a label in the languages that stand on packs
 * here, finds the column for 100 g, and takes the numbers that together agree with the energy.
 */
object FoodLabel {
    private enum class Word { Energy, Fat, SaturatedFat, Carbs, Sugar, Fiber, Protein, Salt, Sodium, Other }

    private val words: Map<String, Word> = buildMap {
        fun add(word: Word, all: String) = all.split(' ').forEach { put(it, word) }
        add(Word.Energy, "energie energy energia energetique energetische energiewaarde energiegehalte brennwert energetico calories calorieen kalorien")
        add(Word.Fat, "vet vetten vetgehalte fat fats fett fette graisses grasses lipides grassi grasas grasa lipidos lipidi gordura fedt matieresgrasses")
        add(Word.SaturatedFat, "verzadigd verzadigde verz saturated saturates satures sature gesattigte gesattigt gesattigten saturi saturadas saturados acidesgrassatures")
        add(Word.Carbs, "koolhydraten koolhydraat carbohydrate carbohydrates carbs glucides kohlenhydrate kohlenhydraten carboidrati hydrates hidratos carbone carbono carbohidratos kulhydrat")
        add(Word.Sugar, "suiker suikers sugar sugars sucre sucres zucker zuccheri azucares azucar acucares sukkerarter")
        add(Word.Fiber, "vezel vezels voedingsvezel voedingsvezels fibre fibres fiber fibers ballaststoffe ballaststoff fibra fibras kostfibre fibresalimentaires alimentaires")
        add(Word.Protein, "eiwit eiwitten protein proteins proteine proteines proteinen eiweiss eiweis proteinas")
        add(Word.Salt, "zout zoutgehalte salt sel salz sale sal")
        add(Word.Sodium, "natrium sodium sodio")
        add(
            Word.Other,
            "onverzadigd onverzadigde enkelvoudig meervoudig insatures monoinsatures polyinsatures ungesattigte unsaturated monounsaturates polyunsaturates monoinsaturi polinsaturi insaturadas monoinsaturadas " +
                "zetmeel amidon starke starch polyolen polyols polyalcoholen polyole mehrwertige vitamine vitamines vitamin vitaminen calcium kalzium magnesium kalium potassium omega ijzer fer eisen iron zink zinc jodium iode jod " +
                "fosfor phosphore phosphor cholesterol lactose cafeine caffeine linolenzuur water eau alcohol alcool transvetten taurine niacine biotine foliumzuur",
        )
    }

    private class Piece(val text: String, val x0: Double, val x1: Double, val y0: Double, val y1: Double, val height: Double) {
        fun x(at: Int): Double = if (text.isEmpty()) x0 else x0 + (x1 - x0) * at / text.length
    }

    /** A number on the label. [short] is what it is when its last 9 or 8 is the letter g, [joined] when a comma can be lost. */
    private class Number(val value: Double, val unit: String, val x: Double, val piece: Piece, val short: Double? = null, val nine: Boolean = false, val joined: Boolean = false)
    private class Mark(val word: Word, val x: Double, val piece: Piece)

    /** A value that a nutrient can have. The lower the [cost], the more likely it is. */
    private data class Option(val value: Double, val cost: Double, val from: Number)

    fun read(pieces: List<LabelPiece>): LabelReading {
        val page = Page(upright(pieces))
        page.pieces.forEach { piece ->
            // "fat 23" at the end of a line, and the "g" at the start of the next one.
            val next = if (piece.text.last().isDigit() && letters.containsMatchIn(piece.text)) page.pieces.filter { it !== piece && page.below(piece, it) in 0.7..2.4 && it.x0 < piece.x0 + 3 * piece.height }.minByOrNull { it.x0 } else null
            scan(piece, page, next?.let { firstUnit.find(it.text)?.value }.orEmpty())
        }
        val energy = page.energy()
        fun with(place: Place): LabelReading {
            val options = Word.entries.associateWith { mutableListOf<Option>() }
            for (mark in page.marks) if (mark.word != Word.Other && mark.word != Word.Energy) options.getValue(mark.word) += page.choices(mark, place)
            return solve(energy, options, page.heads.isNotEmpty())
        }
        // The order of the lines makes no difference. Where the number stands does, and the energy tells which way it is.
        var usual = with(Place.After)
        // On a jar the numbers can stand almost a line higher or lower than their words. The energy tells which line is theirs.
        if (usual.off > FITS) {
            val first = page.shift
            val better = SHIFTS.map { page.shift = first + it; with(Place.After) }.filter { it.off <= FITS / 3 && it.per100g.amounts.size >= usual.per100g.amounts.size }.minByOrNull { it.off - 0.01 * it.per100g.amounts.size }
            page.shift = first
            if (better != null) usual = better
        }
        // "12 g fat, 3 g salt" read the usual way misses the last one, so the right way finds more.
        return listOf(Place.Before, Place.Under).map(::with).filter { it.off <= FITS / 2 && it.off < max(usual.off, FITS / 3) }.maxByOrNull { it.per100g.amounts.size }?.takeIf { it.per100g.amounts.size > usual.per100g.amounts.size } ?: usual
    }

    /** The energy and the rest agree when they are not further apart than this. */
    private const val FITS = 0.1
    private val SHIFTS = listOf(-1.0, -0.7, -0.4, 0.4, 0.7, 1.0)

    /** Where a number stands: "fat 12 g", "12 g fat", or the numbers in a row below the words. */
    private enum class Place { After, Before, Under }

    // region The text as it stands on the pack

    /** Without accents, and with as many letters as before, because their places tell where a number stands. */
    private fun plain(text: String): String = text.lowercase().map { ACCENTS[it] ?: it }.joinToString("")

    /** Turns everything so that the lines are level. */
    private fun upright(pieces: List<LabelPiece>): List<Piece> {
        val real = pieces.filter { it.text.isNotBlank() && it.height > 0 }
        val turns = real.filter { hypot(it.rightX - it.leftX, it.rightY - it.leftY) > 2.5 * it.height }.map { atan2(it.rightY - it.leftY, it.rightX - it.leftX) to hypot(it.rightX - it.leftX, it.rightY - it.leftY) }.sortedBy { it.first }
        val half = turns.sumOf { it.second } / 2
        var sum = 0.0
        val turn = turns.firstOrNull { sum += it.second; sum >= half }?.first ?: 0.0
        val c = cos(-turn)
        val s = sin(-turn)
        return real.map { Piece(plain(it.text), it.leftX * c - it.leftY * s, it.rightX * c - it.rightY * s, it.leftX * s + it.leftY * c, it.rightX * s + it.rightY * c, it.height) }.filter { it.x1 >= it.x0 }
    }

    private val ACCENTS = buildMap {
        for ((plain, all) in listOf('a' to "àáâãäå", 'e' to "èéêë", 'i' to "ìíîïı", 'o' to "òóôõöø", 'u' to "ùúûü", 'c' to "ç", 'n' to "ñ", 's' to "ß", 'g' to "ģ")) all.forEach { put(it, plain) }
    }
    private val amount = Regex("""(?<![\da-z])(?<!\d[.,])([<≤>~]? ?)(\d[\doli|]{0,3}(?: ?[.,] ?[\doli|]{1,3})?|[oil|][.,][\doli|]{1,3}|o(?= ?g\b))(?![\d]) ?(kj|kcal|kca|cal|mg|ug|µg|ml|gr?\b|%)?""")
    private val hundred = Regex("""100 ?(?:g|ml|gr|gram|9)\b""")
    private val units = Regex("""\b(?:kj|kcal|g)\b""")
    private val both = Regex("""(kj ?/ ?kcal|kcal ?/ ?kj)[^\da-z]*([\d.,]+ ?/ ?)?$""")
    private val otherUnit = Regex("""\d ?(kj|kcal) ?/ ?$""")
    private val thousand = Regex("""(?<!\d)([1-8]) (\d{3})(?= ?(?:kj|kcal))""")
    private val loneNine = Regex("""^9 (?=\d)""")
    private val acids = setOf("vetzuren", "vetzuur", "fettsauren", "fettsaeuren", "acids", "grassi", "gras")
    private val firstUnit = Regex("""^(kj|kcal|g)\b""")
    private val wordAtNumber = Regex("""[a-z]{3,}(?=\d)""")
    private val unitAtWord = Regex("""(?<=\d ?)(g|kj|kcal)([a-z]{3,})""")
    private val letters = Regex("""[a-z]{3,}""")
    private val leads = listOf("waarvan", "dont", "davon", "hiervon", "ofwhich", "dicui", "delascuales")

    private fun scan(piece: Piece, page: Page, unit: String) {
        val text = apart(piece.text.replace(thousand, "$1$2").replace(loneNine, "g ")) + unit
        for (word in letters.findAll(text)) meaning(word.value)?.let { page.marks += Mark(it, piece.x(word.range.first), piece) }
        val heads = hundred.findAll(text).toList()
        for (head in heads) Number(100.0, "g", piece.x((head.range.first + head.range.last + 1) / 2), piece).let {
            page.heads += it
            // Sugar is 100 g of carbohydrates per 100 g.
            page.numbers += it
        }
        for (found in amount.findAll(text)) {
            if (heads.any { found.range.first in it.range || it.range.first in found.range }) continue
            val written = found.groupValues[2].replace('o', '0').replace('i', '1').replace('l', '1').replace('|', '1').replace(" ", "")
            val unit = when (val after = found.groupValues[3]) { "kca", "cal" -> "kcal"; "gr" -> "g"; "" -> ahead(text.take(found.range.first)); else -> after }
            val value = value(written, unit) ?: continue
            val whole = written.all(Char::isDigit)
            page.numbers += Number(value, unit, piece.x((found.range.first + found.range.last + 1) / 2), piece, if (unit.isEmpty() && written.last() in "98") written.dropLast(1).replace(',', '.').takeIf { it.lastOrNull()?.isDigit() == true }?.toDoubleOrNull() else null, written.last() == '9', whole && written.length in 2..3)
        }
    }

    /** Puts back the spaces that small letters lose: "vetten31gwaarvan" is "vetten 31g waarvan". */
    private fun apart(text: String): String = text
        .replace(wordAtNumber) { if (it.value in acids || meaning(it.value) != null) it.value + " " else it.value }
        .replace(unitAtWord) { found -> found.groupValues.let { (all, unit, word) -> if (meaning(all) == null && meaning(word) != null) "$unit $word" else all } }

    /** Some labels have the unit before the number: "kcal 60" or "g 3,1". */
    private fun ahead(before: String): String {
        // "(kJ/kcal) 2081/499"
        both.find(before)?.let {
            val (first, second) = it.groupValues[1].split('/').map(String::trim)
            return if (it.groupValues[2].isEmpty()) first else second
        }
        // "1550 kJ / 368", where "kcal" was read as part of what stands next to it
        otherUnit.find(before)?.let { return if (it.groupValues[1] == "kj") "kcal" else "kj" }
        return units.findAll(before).lastOrNull()?.takeIf { unit -> before.substring(unit.range.last + 1).none(Char::isLetterOrDigit) }?.value.orEmpty()
    }

    /** "1.046" of energy is a thousand, and in "3,5" the comma stands before the decimals. */
    private fun value(written: String, unit: String): Double? {
        val at = written.indexOfAny(charArrayOf('.', ','))
        if (at > 0 && written.length - at == 4 && (unit == "kj" || unit == "kcal")) return written.filter(Char::isDigit).toDoubleOrNull()
        return written.replace(',', '.').toDoubleOrNull()
    }

    private fun meaning(word: String): Word? {
        words[word]?.let { return it }
        if (word.length < 6) return null
        // Small letters are often read without the spaces between them: "waarvansuikers", "dontacidesgrassatures".
        leads.firstOrNull { word.startsWith(it) }?.let { lead ->
            val rest = word.substring(lead.length)
            words[rest]?.let { return it }
            words.keys.filter { it.length >= 6 && it in rest }.maxByOrNull { it.length }?.let { return words[it] }
        }
        // "verzadigdevetzuren", "fibreballaststoffe"
        if (word.length > 12) words.keys.filter { (it.length >= 8 || it.startsWith("fib")) && word.startsWith(it) }.maxByOrNull { it.length }?.let { return words[it] }
        val slack = if (word.length >= 10) 2 else 1
        return words.entries.filter { abs(it.key.length - word.length) <= slack && it.key.length >= 6 }.map { it.value to distance(it.key, word, slack) }.filter { it.second <= slack }.minByOrNull { it.second }?.first
    }

    private fun distance(a: String, b: String, most: Int): Int {
        var before = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val row = IntArray(b.length + 1)
            row[0] = i
            for (j in 1..b.length) row[j] = minOf(before[j] + 1, row[j - 1] + 1, before[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            if (row.min() > most) return most + 1
            before = row
        }
        return before[b.length]
    }

    // endregion
    // region Which number belongs to which word

    /** A value that is worked out the first time that it is asked for, and that can be changed after that. */
    private class OnceSet(private val make: () -> Double) {
        private var value: Double? = null
        operator fun getValue(owner: Any?, property: KProperty<*>): Double = value ?: make().also { value = it }
        operator fun setValue(owner: Any?, property: KProperty<*>, to: Double) { value = to }
    }

    /** Everything that stands on the label, with the lines that run through it. */
    private class Page(val pieces: List<Piece>) {
        val marks = mutableListOf<Mark>()
        val numbers = mutableListOf<Number>()

        /** Where "100 g" stands. */
        val heads = mutableListOf<Number>()

        /** A pack is round and a photo is askew, so the lines at the top can run differently from those at the bottom. */
        private fun slope(y: Double, height: Double): Double {
            var sum = 0.0
            var weight = 0.0
            for (piece in pieces) {
                val long = piece.x1 - piece.x0
                if (long < 2 * piece.height) continue
                val far = ((piece.y0 + piece.y1) / 2 - y) / (6 * height)
                val w = long * long / (1 + far * far * far * far)
                sum += w * ((piece.y1 - piece.y0) / long).coerceIn(-0.35, 0.35)
                weight += w
            }
            return if (weight == 0.0) 0.0 else sum / weight
        }

        private val slopes = mutableMapOf<Piece, Double>()

        /** How far [right] stands below the line that [left] is on, in heights of the letters. */
        fun below(left: Piece, right: Piece): Double {
            if (left === right) return 0.0
            val slope = listOf(left, right).sumOf { slopes.getOrPut(it) { slope((it.y0 + it.y1) / 2, it.height) } } / 2
            return (right.y0 - (left.y1 + slope * (right.x0 - left.x1))) / max(left.height, right.height)
        }

        /** How much lower the numbers stand than the words, because of the way in which the photo was taken. */
        var shift: Double by OnceSet {
            val table = marks.filter { it.word != Word.Other }.map { mark -> numbers.filter { it.unit != "%" && it.piece.x0 > mark.piece.x1 }.map { below(mark.piece, it.piece) }.filter { abs(it) < 1.6 } }.filter { it.isNotEmpty() }
            (-10..10).map { it / 10.0 }.minBy { s -> table.sumOf { all -> all.minOf { minOf(abs(it - s), 0.6) } } + 0.12 * table.size * abs(s) }
        }

        private fun off(mark: Mark, n: Number): Double = if (n.piece === mark.piece) 0.0 else below(mark.piece, n.piece) - shift

        /** The column below "100 g" first, and otherwise the first one. */
        fun ranked(own: List<Number>): List<Pair<Number, Double>> {
            val columns = mutableListOf<MutableList<Number>>()
            for (n in own.sortedBy { it.x }) (columns.lastOrNull()?.takeIf { n.x - it.last().x < 1.8 * n.piece.height && n.piece !== it.last().piece } ?: mutableListOf<Number>().also { columns += it }) += n
            val under = heads.filter { head -> own.none { it === head } }.flatMap { head -> columns.map { all -> all to all.minOf { abs(it.x - head.x) / it.piece.height } } }.filter { it.second < 3 }.minByOrNull { it.second }?.first
            return columns.flatMapIndexed { index, all -> all.map { it to if (all === under) 0.0 else if (under == null) index * 1.5 else 2.0 + index * 0.5 } }
        }

        /** The numbers that can belong to a word: those after it in its line, up to the next word that means something else. */
        fun choices(mark: Mark, place: Place): List<Option> = when (place) {
            Place.After -> after(mark)
            Place.Before -> before(mark)
            Place.Under -> under(mark)
        }

        private fun fits(n: Number, word: Word) = n.unit == "g" || n.unit.isEmpty() || (n.unit == "mg" && (word == Word.Salt || word == Word.Sodium))

        /** "12 g fat": the last number before the word, which can stand at the end of the line above it. */
        private fun before(mark: Mark): List<Option> {
            val same = numbers.filter { it.x < mark.x && it.unit != "%" && (it.piece === mark.piece || it.piece.x1 < mark.piece.x0 + mark.piece.height) && abs(off(mark, it)) < 0.7 }
            val start = marks.filter { it.word != mark.word && it.x < mark.x && abs(below(it.piece, mark.piece)) < 0.5 }.maxOfOrNull { it.x } ?: -Double.MAX_VALUE
            val own = same.filter { it.x > start }.maxByOrNull { it.x }
            if (own != null) return if (fits(own, mark.word)) options(own, mark.word, 0.0) else emptyList()
            if (start != -Double.MAX_VALUE) return emptyList()
            val last = numbers.filter { it.piece !== mark.piece && letters.containsMatchIn(it.piece.text) && below(it.piece, mark.piece) in 0.7..2.4 }.maxByOrNull { it.x }?.takeIf { fits(it, mark.word) } ?: return emptyList()
            return if (marks.any { it.piece === last.piece && it.x > last.x }) emptyList() else options(last, mark.word, 0.5)
        }

        /** Numbers in a line without any words: what stands in the line of a word belongs to that word. */
        private val loose: List<Number> by lazy { numbers.filter { n -> marks.none { it.word != Word.Other && (it.piece === n.piece || (it.x < n.x && abs(below(it.piece, n.piece)) < 0.6)) } } }

        /** The words stand next to each other, with their numbers below them. */
        private fun under(mark: Mark): List<Option> {
            val inside = marks.filter { it.piece === mark.piece && it.word != mark.word }
            val from = if (inside.any { it.x < mark.x }) mark.x else mark.piece.x0
            val to = inside.filter { it.x > mark.x }.minOfOrNull { it.x } ?: mark.piece.x1
            val height = mark.piece.height
            return loose.filter { it.piece !== mark.piece && fits(it, mark.word) }.mapNotNull { n ->
                val down = below(mark.piece, n.piece)
                val aside = max(max(from - n.x, n.x - to), 0.0) / height
                if (down !in 0.7..4.0 || aside > 0.7) null else options(n, mark.word, aside + (down - 1.5).coerceAtLeast(0.0))
            }.flatten()
        }

        private fun after(mark: Mark): List<Option> {
            val after = marks.filter { it.word != mark.word && it.x > mark.x && abs(below(mark.piece, it.piece)) < 0.5 }.sortedBy { it.x }
            val fitting = numbers.filter { fits(it, mark.word) }
            val line = fitting.filter { it.x > mark.x && (it.piece === mark.piece || it.piece.x0 > mark.piece.x1 - mark.piece.height) }.map { it to abs(off(mark, it)) }.filter { it.second < 1.3 }
            val end = after.firstOrNull()?.x ?: Double.MAX_VALUE
            var own = line.filter { it.first.x < end }
            if (own.isEmpty() && after.isNotEmpty()) {
                // "Fat (of which saturated)   29 g (19 g)": the first number is for the first word.
                val place = marks.filter { it.x < mark.x && it.word != mark.word && abs(below(it.piece, mark.piece)) < 0.5 }.size
                if (place == 0) own = line.groupBy { it.first.piece }.values.filter { it.size >= 2 }.map { all -> all.minBy { it.first.x } }
            } else if (after.isEmpty()) {
                val before = marks.filter { it.word != mark.word && it.x < mark.x && it.piece === mark.piece }
                if (before.isNotEmpty() && own.all { it.first.piece !== mark.piece }) own = own.groupBy { it.first.piece }.values.flatMap { all -> if (all.size >= 2) all.sortedBy { it.first.x }.drop(1) else all }
            }
            if (own.isEmpty() && after.isEmpty()) {
                // The text goes on in the next line.
                val next = fitting.filter { it.x < mark.x && below(it.piece, mark.piece) in -2.4..-0.7 }.minByOrNull { it.x } ?: return emptyList()
                if (marks.any { it.piece === next.piece && it.x < next.x }) return emptyList()
                return options(next, mark.word, 2.0)
            }
            val off = own.toMap()
            return ranked(own.map { it.first }).flatMap { (n, cost) -> options(n, mark.word, cost + 3 * (off.getValue(n) - 0.3).coerceAtLeast(0.0)) }
        }

        /** The numbers stand without a g behind them, so a 9 at the end is a 9. */
        private val bare: Boolean by lazy { numbers.count { it.unit.isEmpty() && it.short == null && it.value != 0.0 && it.value % 1 != 0.0 } >= 3 }

        private fun options(n: Number, word: Word, cost: Double): List<Option> {
            val times = when {
                word == Word.Sodium -> if (n.unit == "mg") 0.0025 else 2.5
                n.unit == "mg" -> 0.001
                else -> 1.0
            }
            val all = mutableListOf(Option(n.value * times, cost + if (n.short != null && !bare) 0.8 else if (n.unit.isEmpty() && !bare) 0.6 else 0.0, n))
            // The g after a number is often read as a 9 and sometimes as an 8, and a comma gets lost.
            if (!bare) n.short?.let {
                // No label says 70.08: from 1 g on there is one decimal at most.
                val letter = cost + if (n.nine || (n.value >= 1 && abs(n.value * 10 - round(n.value * 10)) > 0.001)) 0.5 else 1.0
                all += Option(it * times, letter, n)
                if (n.joined && it >= 10) all += Option(it / 10 * times, letter + 2.5, n)
            }
            if (n.joined) all += Option(n.value / 10 * times, cost + 3, n)
            // Few things have more salt than this.
            return if (word == Word.Salt) all.map { if (it.value > 6) it.copy(cost = it.cost + 3) else it } else all
        }

        fun energy(): List<Option> {
            val found = mutableListOf<Option>()
            val kcal = numbers.filter { it.unit == "kcal" && it.value <= 902 }
            val kj = numbers.filter { it.unit == "kj" && it.value <= 3800 }
            val near = marks.filter { it.word == Word.Energy }
            fun rank(all: List<Number>): Map<Number, Double> {
                val lines = mutableListOf<MutableList<Number>>()
                for (n in all.sortedBy { it.piece.y0 }) (lines.firstOrNull { abs(below(it.first().piece, n.piece)) < 0.6 } ?: mutableListOf<Number>().also { lines += it }) += n
                return lines.flatMapIndexed { index, line -> ranked(line).map { (n, cost) -> n to cost + index * 0.7 } }.toMap()
            }
            val kcalRank = rank(kcal)
            val kjRank = rank(kj)
            for (n in kcal) found += Option(n.value, kcalRank.getValue(n) + if (kj.any { near(it.value / 4.184, n.value) }) 0.0 else 0.8, n)
            for (n in kj) if (kcal.none { near(n.value / 4.184, it.value) }) found += Option(n.value / 4.184, kjRank.getValue(n) + 1.5, n)
            // Numbers without a unit near the word for energy, when two of them are kJ and kcal of the same.
            val loose = numbers.filter { n -> n.unit.isEmpty() && n.value in 5.0..3800.0 && near.any { abs(below(it.piece, n.piece)) < 1.6 && n.x > it.x } }
            for ((a, cost) in rank(loose)) if (a.value <= 902 && (loose + kj).any { it !== a && near(it.value / 4.184, a.value) }) found += Option(a.value, cost + 1, a)
            for ((a, cost) in rank(loose)) if (a.value > 41 && kcal.any { near(a.value / 4.184, it.value) }) found += Option(a.value / 4.184, cost + 2, a)
            return found
        }
    }

    private fun near(a: Double, b: Double) = abs(a - b) <= max(2.0, 0.05 * b)

    // endregion
    // region Everything together

    private fun solve(energy: List<Option>, options: Map<Word, List<Option>>, hundred: Boolean): LabelReading {
        fun top(all: List<Option>, most: Double) = all.filter { it.value <= most }.groupBy { it.value }.map { (value, same) -> same.minBy { it.cost }.let { Option(value, it.cost - 0.2 * (same.size - 1).coerceAtMost(3), it.from) } }.sortedBy { it.cost }.take(5)
        val none = listOf(null)
        val e = top(energy, 902.0).ifEmpty { none }
        val fat = top(options.getValue(Word.Fat), 100.0).ifEmpty { none }
        val carbs = top(options.getValue(Word.Carbs), 100.0).ifEmpty { none }
        val protein = top(options.getValue(Word.Protein), 100.0).ifEmpty { none }
        val fiber = top(options.getValue(Word.Fiber), 100.0).ifEmpty { none }
        var best: List<Option?> = listOf(null, null, null, null, null)
        var least = Double.MAX_VALUE
        for (k in e) for (f in fat) for (c in carbs) for (p in protein) for (b in fiber) {
            val all = listOf(k, f, c, p, b)
            var cost = all.sumOf { it?.cost ?: 0.0 }
            // One number does not stand for two things.
            if ((f != null && (f.from === c?.from || f.from === p?.from || f.from === b?.from)) || (c != null && (c.from === p?.from || c.from === b?.from)) || (p != null && p.from === b?.from)) cost += 4
            if ((f?.value ?: 0.0) + (c?.value ?: 0.0) + (p?.value ?: 0.0) + (b?.value ?: 0.0) > 102) cost += 8
            if (k != null) {
                val sum = sum(f, c, p, b)
                val off = (sum - k.value) / max(k.value, 40.0)
                val whole = f != null && c != null && p != null
                cost += if (off > 0 || whole) (abs(off) - 0.07).coerceIn(0.0, 1.0) * 12 else 0.0
            }
            if (cost < least) {
                least = cost
                best = all
            }
        }
        val (k, f, c, p, b) = best
        val taken = best.mapNotNull { it?.from }.toMutableList()

        /** The best one that is not more than the whole that it is a part of, and that does not stand for something else already. */
        fun rest(word: Word, most: Double): Option? = top(options.getValue(word).map { if (taken.any { used -> used === it.from }) it.copy(cost = it.cost + 4) else it }, most).firstOrNull()?.also { taken += it.from }
        val saturated = rest(Word.SaturatedFat, f?.value ?: 100.0)
        val sugar = rest(Word.Sugar, c?.value ?: 100.0)
        val salt = rest(Word.Salt, 100.0) ?: rest(Word.Sodium, 100.0)
        val values = mapOf(
            Nutrient.Energy to k?.value, Nutrient.Fat to f?.value, Nutrient.SaturatedFat to saturated?.value, Nutrient.Carbs to c?.value, Nutrient.Sugar to sugar?.value,
            Nutrient.Fiber to b?.value, Nutrient.Protein to p?.value, Nutrient.Sodium to salt?.value?.times(400),
        )
        val off = if (k != null && f != null && c != null && p != null) abs(sum(f, c, p, b) - k.value) / max(120.0, k.value) else Double.MAX_VALUE
        return LabelReading(Nutrients(values.mapNotNull { (n, v) -> v?.let { n to it } }.toMap()), hundred && off <= FITS, off)
    }

    private fun sum(f: Option?, c: Option?, p: Option?, b: Option?) = 9 * (f?.value ?: 0.0) + 4 * (c?.value ?: 0.0) + 4 * (p?.value ?: 0.0) + 2 * (b?.value ?: 0.0)

    // endregion
}
