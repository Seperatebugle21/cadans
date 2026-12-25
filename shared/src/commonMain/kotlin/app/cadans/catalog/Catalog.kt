package app.cadans.catalog

import app.cadans.catalog.db.CatalogDatabase
import app.cadans.catalog.db.CatalogQueries
import app.cadans.coach.Questions
import app.cadans.model.Equipment
import app.cadans.model.Exercise
import app.cadans.model.Experience
import app.cadans.model.Food
import app.cadans.model.FoodSource
import app.cadans.model.Guide
import app.cadans.model.Muscle
import app.cadans.model.Nutrient
import app.cadans.model.Nutrients
import app.cadans.nutrition.PlateFood
import app.cadans.training.Drawing
import app.cash.sqldelight.db.SqlDriver
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import app.cadans.catalog.db.Exercise as ExerciseRow
import app.cadans.catalog.db.Food as FoodRow

/** Reads the two databases that ship with the app. [language] is a two-letter code. */
class Catalog(generic: SqlDriver, openFoodFacts: SqlDriver, private val language: () -> String) {
    private val genericQueries = CatalogDatabase(generic).catalogQueries
    private val offQueries = CatalogDatabase(openFoodFacts).catalogQueries
    private val rows: List<ExerciseRow> by lazy { genericQueries.allExercises().executeAsList() }

    private class Named(val lang: String, val ranked: List<Pair<Exercise, Int>>) {
        val byId = ranked.associate { (exercise, _) -> exercise.id to exercise }
    }

    /** Names depend on the language, so the list is rebuilt when that changes. */
    private var cached: Named? = null

    private fun named(): Named {
        val lang = language()
        return cached?.takeIf { it.lang == lang } ?: Named(lang, rows.map { exercise(it, lang) to it.planRank.toInt() }).also { cached = it }
    }

    fun ranked(): List<Pair<Exercise, Int>> = named().ranked

    fun exercises(): List<Exercise> = ranked().map { it.first }

    fun exercise(id: String): Exercise? = named().byId[id]

    private val english by lazy { rows.associate { it.id to it.name } }

    /** What an exercise is called in most books and gyms, whatever the language of the app. */
    internal fun englishName(id: String): String = english[id].orEmpty()

    private val others by lazy { rows.mapNotNull { row -> row.also?.let { row.id to it } }.toMap() }

    /** What else it is called in English, such as "Air Bike" for a bicycle crunch. */
    internal fun otherName(id: String): String? = others[id]

    /** Null when there is none, or when it cannot be read. */
    fun drawing(exercise: Exercise): Drawing? =
        Drawing.read(runCatching { drawingData(exercise.id) }.getOrNull(), exercise.primary)

    internal fun drawingData(id: String): ByteArray? = genericQueries.drawingOf(id).executeAsOneOrNull()

    private val guides by lazy { rows.associate { it.id to it.guide.split(' ') } }

    /** How it is done and what to watch out for. Null for an exercise that is not in the catalog. [brief] leaves out that it has two sides or needs something. */
    fun guide(id: String, brief: Boolean = false): Guide? {
        val keys = guides[id] ?: return null
        val lang = language()
        fun text(key: String) = genericQueries.guideOf(key).executeAsOneOrNull()?.let { Json.parseToJsonElement(it).jsonObject }?.let { it[lang] ?: it["en"] }
        val (how, watch) = (text(keys.first()) ?: return null).jsonArray.map { it.jsonPrimitive.content }
        return Guide((listOf(how) + keys.drop(if (brief) keys.size else 1).mapNotNull { text(it)?.jsonPrimitive?.content }).joinToString(" "), watch)
    }

    fun food(barcode: String): Food? {
        for (code in variants(barcode)) {
            offQueries.foodByCode(code).executeAsOneOrNull()?.let { return food(it, FoodSource.OpenFoodFacts) }
        }
        return packed(barcode)?.takeIf { it.per100g[Nutrient.Energy] != null }
    }

    /** A product of which the app knows the name and not the values, so that nobody has to type the name. */
    fun nameOnly(barcode: String): Food? = packed(barcode)?.takeIf { it.per100g[Nutrient.Energy] == null }

    private val words by lazy { extra(offQueries, "words") }

    private fun packed(barcode: String): Food? {
        val code = barcode.filter(Char::isDigit).takeIf { it.length in 8..14 }?.toLongOrNull() ?: return null
        val block = offQueries.packOf(code).executeAsOneOrNull() ?: return null
        return Pack.find(block.data_, words ?: return null, block.first, code)
    }

    /** The products that people added themselves until this build, as the server gives them. */
    internal fun shared(): String? = extra(genericQueries, "shared")?.decodeToString()

    /** What recipes call the foods, as text for the class Kitchen. */
    internal fun kitchen(): String = extra(genericQueries, "kitchen")?.decodeToString().orEmpty()

    /** What a photo of a plate can show, in the order of the numbers that the model gives. */
    fun plate(): List<PlateFood> = extra(genericQueries, "plate")?.decodeToString().orEmpty().lineSequence().filter(String::isNotEmpty).map { line ->
        val cells = line.split('\t')
        val (portion, piece, density) = cells.subList(1, 4).map(String::toDouble)
        PlateFood(common(cells[0]) ?: error("No food for ${cells[0]}"), portion, piece, density, cells[4].split(',').filter(String::isNotEmpty).toSet(), cells[5] == "1")
    }.toList()

    private fun extra(queries: CatalogQueries, name: String): ByteArray? = queries.extraOf(name).executeAsOneOrNull()

    /** One of the common foods from USDA. */
    fun common(code: String): Food? = genericQueries.foodByCode(code).executeAsOneOrNull()?.let { food(it, FoodSource.Generic) }

    /** What people eat most, with a name in every language. What is mostly for recipes, such as soy sauce, does not come along. */
    fun common(): List<Food> = genericQueries.commonFood().executeAsList().map { food(it, FoodSource.Generic) }

    /** A food with a name in every language, the way somebody could type it. */
    private class Known(val code: String, val packaged: Boolean, private val weight: Long, private val raw: Boolean, name: String, private val also: List<String>, private val elsewhere: List<String>) {
        private val head = Questions.plain(name.substringBefore(',').substringBefore('('))
        private val words = Questions.plain(name.replace(Regex("\\(.*?\\)"), " ")).split(' ')
        val name = Questions.plain(name)

        /** What is mostly for recipes comes last, unless people call it that and it is ready to eat: who types "fromage" means Emmental. */
        fun weight(typed: String): Long = if (weight < DISH && !raw && typed in also && typed != head) DISH + 1 else weight

        /** Whether people call it that: 0 when it is the name itself, 1 when it is another word for it and 2 when it is a kind of it. */
        fun called(typed: String, wanted: List<String>): Int? = if (head == typed) 0 else if (typed in also) 1 else if (words.containsAll(wanted)) 2 else null

        /** How well it fits, 0 is best and null is not at all. [typed] is [wanted] with spaces between. */
        fun distance(typed: String, wanted: List<String>): Int? {
            val names = listOf(words) + also.map { it.split(' ') }
            return when {
                head == typed || typed in also -> 0
                names.any { it.containsAll(wanted) } -> 1
                name.startsWith(typed) || also.any { it.startsWith(typed) } -> 2
                names.any { own -> wanted.all { w -> own.any { it.startsWith(w) } } } -> 3
                // "Saus" is also in "tomatensaus", but "ei" is in half of all words.
                wanted.all { w -> " $name".contains(" $w") } -> INSIDE
                wanted.all { w -> w.length > 3 && w in name } -> INSIDE + 1
                wanted.all { w -> elsewhere.any { it.startsWith(w) } } -> ELSEWHERE
                else -> null
            }
        }
    }

    /** Names depend on the language, so this list is rebuilt too when that changes. */
    private var knownFoods: Pair<String, List<Known>>? = null

    private fun knownFoods(): List<Known> {
        val lang = language()
        knownFoods?.let { if (it.first == lang) return it.second }
        val column = 2 + LANGUAGES.indexOf(lang).coerceAtLeast(0)
        val also = kitchen().lineSequence().map { it.split('\t') }.filter { it.size > column }
            .groupBy({ "usda${it[0]}" }) { it[column].split(", ").map { word -> word.removePrefix("=") }.filter(String::isNotEmpty) }
        fun read(queries: CatalogQueries, until: Long, packaged: Boolean) = queries.foodNames(until).executeAsList().map { row ->
            val names = Json.parseToJsonElement(row.translations.orEmpty()).jsonObject.mapValues { it.value.jsonPrimitive.content } + ("en" to row.name)
            val own = names[lang] ?: row.name
            Known(row.code, packaged, row.popularity, row.name.endsWith(", raw"), own, also[row.code].orEmpty().flatten(), names.values.flatMap { Questions.plain(it).split(' ') }.distinct())
        }
        // The everyday foods come first in the file with products, so that not all of it has to be read.
        return (read(genericQueries, Long.MAX_VALUE, false) + read(offQueries, 1000, true)).also { knownFoods = lang to it }
    }

    /** The food that somebody means with a few words, or null when none of the everyday foods is called that. */
    fun meant(text: String): Food? {
        val typed = Questions.plain(text)
        val wanted = typed.split(' ')
        return knownFoods().filterNot { it.packaged }.mapNotNull { food -> food.called(typed, wanted)?.let { food to it } }
            .minWithOrNull(compareBy({ it.second }, { (food, _) -> -food.weight(typed) }, { it.first.name.length }))?.let { common(it.first.code) }
    }

    /** Foods with a translated name come first, then products, then the long American tail. */
    fun search(text: String, max: Int = 40): List<Food> {
        val query = matchQuery(text) ?: return emptyList()
        val typed = Questions.plain(text)
        val wanted = typed.split(' ')
        val found = knownFoods().mapNotNull { food -> food.distance(typed, wanted)?.let { food to it } }
            .sortedWith(compareBy({ (_, distance) -> maxOf(distance, INSIDE - 1) }, { (food, _) -> -food.weight(typed) }, { it.second }, { it.first.name.length }))
            .take(max)
            .mapNotNull { (food, _) -> (if (food.packaged) offQueries else genericQueries).foodByCode(food.code).executeAsOneOrNull()?.let { food(it, if (food.packaged) FoodSource.OpenFoodFacts else FoodSource.Generic) } }
        val branded = offQueries.searchFood(query, max.toLong()).executeAsList().filter { it.translations == null }.map { food(it, FoodSource.OpenFoodFacts) }
        val tail = genericQueries.searchFood(query, 3L * max).executeAsList().filter { it.translations == null }.map { food(it, FoodSource.Generic) }
        // A short word fits so many of them that there would be no room left for products.
        val room = max * 2 / 3
        return (found.take(room) + branded + tail + found.drop(room)).take(max)
    }

    /** Everything that a scan or a search can find. */
    fun foodCount(): Long = genericQueries.foodCount().executeAsOne() + offQueries.foodCount().executeAsOne() + (extra(offQueries, "barcodes")?.decodeToString()?.toLongOrNull() ?: 0)

    private fun exercise(row: ExerciseRow, lang: String) = Exercise(
        id = row.id,
        name = translated(row.translations, lang) ?: row.name,
        pattern = row.pattern,
        level = Experience.valueOf(row.level),
        equipment = row.equipment?.let(Equipment::valueOf),
        primary = muscles(row.primaryMuscles),
        secondary = muscles(row.secondaryMuscles),
        compound = row.compound == 1L,
        category = row.category,
        seconds = row.seconds.toInt(),
    )

    private fun muscles(text: String) = text.split(',').filter { it.isNotEmpty() }.map(Muscle::valueOf)

    private fun food(row: FoodRow, source: FoodSource) = Food(
        code = row.code,
        name = translated(row.translations, language()) ?: row.name,
        brand = row.brand,
        source = source,
        per100g = nutrients(row.nutrients),
        servingGrams = row.servingGrams,
        servingLabel = row.servingLabel,
    )

    companion object {
        val schema get() = CatalogDatabase.Schema

        /** In the order of data/kitchen.tsv. */
        private val LANGUAGES = listOf("en", "nl", "fr", "de")

        /** What tools/import_fndds.py gives the dishes. */
        private const val DISH = 45_000L
        private const val INSIDE = 4
        private const val ELSEWHERE = 6

        /** Quotes every word, so that search operators in user input have no effect. */
        internal fun matchQuery(text: String): String? =
            text.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }.take(6)
                .takeIf { it.isNotEmpty() }?.joinToString(" ") { "\"$it*\"" }

        /** Scanners report UPC-A with 12 digits, while Open Food Facts stores it as EAN-13. */
        internal fun variants(barcode: String): List<String> {
            val digits = barcode.filter(Char::isDigit)
            val bare = digits.trimStart('0')
            return listOf(digits, digits.padStart(13, '0'), bare.padStart(8, '0'), bare.padStart(13, '0')).filter { it.length >= 8 }.distinct()
        }

        /** Whether the last digit fits the others. Codes that a shop gives out itself mean something else in every shop, so those do not count. */
        internal fun isBarcode(code: String): Boolean {
            if (code.length !in 8..14 || !code.all { it in '0'..'9' }) return false
            val digits = code.padStart(14, '0').map { it - '0' }
            val sum = digits.dropLast(1).withIndex().sumOf { (place, digit) -> if (place % 2 == 0) digit * 3 else digit }
            val ofShop = if (code.length == 8) code[0] == '2' else digits[0] == 0 && (digits[1] == 2 || (digits[1] == 0 && digits[2] == 2))
            return code.any { it != '0' } && (10 - sum % 10) % 10 == digits.last() && !ofShop
        }

        internal fun nutrients(text: String): Nutrients =
            Nutrients(
                Json.parseToJsonElement(text).jsonObject.mapNotNull { (key, value) ->
                    val nutrient = Nutrient.ofKey(key)
                    val amount = value.jsonPrimitive.content.toDoubleOrNull()
                    if (nutrient == null || amount == null) null else nutrient to amount
                }.toMap(),
            )

        private fun translated(translations: String?, lang: String): String? =
            translations?.let { Json.parseToJsonElement(it).jsonObject[lang]?.jsonPrimitive?.content?.ifEmpty { null } }
    }
}
