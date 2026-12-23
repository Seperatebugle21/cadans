package app.cadans.catalog

import app.cadans.catalog.db.CatalogDatabase
import app.cadans.model.Equipment
import app.cadans.model.Exercise
import app.cadans.model.Experience
import app.cadans.model.Food
import app.cadans.model.FoodSource
import app.cadans.model.Muscle
import app.cadans.model.Nutrient
import app.cadans.model.Nutrients
import app.cadans.training.Drawing
import app.cash.sqldelight.db.SqlDriver
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import app.cadans.catalog.db.Exercise as ExerciseRow
import app.cadans.catalog.db.Food as FoodRow

/** Reads the two databases that ship with the app. [language] is a two-letter code. */
class Catalog(generic: SqlDriver, openFoodFacts: SqlDriver, private val language: () -> String) {
    private val genericQueries = CatalogDatabase(generic).catalogQueries
    private val offQueries = CatalogDatabase(openFoodFacts).catalogQueries
    private val rows: List<ExerciseRow> by lazy { genericQueries.allExercises().executeAsList() }

    /** Names depend on the language, so the list is rebuilt when that changes. */
    private var cached: Pair<String, List<Pair<Exercise, Int>>>? = null

    fun ranked(): List<Pair<Exercise, Int>> {
        val lang = language()
        cached?.takeIf { it.first == lang }?.let { return it.second }
        return rows.map { exercise(it, lang) to it.planRank.toInt() }.also { cached = lang to it }
    }

    fun exercises(): List<Exercise> = ranked().map { it.first }

    /** Null when there is none, or when it cannot be read. */
    fun drawing(exercise: Exercise): Drawing? =
        Drawing.read(runCatching { drawingData(exercise.id) }.getOrNull(), exercise.primary)

    internal fun drawingData(id: String): ByteArray? = genericQueries.drawingOf(id).executeAsOneOrNull()

    fun food(barcode: String): Food? {
        for (code in variants(barcode)) {
            offQueries.foodByCode(code).executeAsOneOrNull()?.let { return food(it, FoodSource.OpenFoodFacts) }
        }
        return null
    }

    /** One of the common foods from USDA. */
    fun common(code: String): Food? = genericQueries.foodByCode(code).executeAsOneOrNull()?.let { food(it, FoodSource.Generic) }

    /** The foods with a name in every language. */
    fun common(): List<Food> = genericQueries.commonFood().executeAsList().map { food(it, FoodSource.Generic) }

    fun search(text: String, max: Int = 40): List<Food> {
        val query = matchQuery(text) ?: return emptyList()
        val generic = genericQueries.searchFood(query, max.toLong()).executeAsList()
        val branded = offQueries.searchFood(query, max.toLong()).executeAsList().map { food(it, FoodSource.OpenFoodFacts) }
        // Common foods with a translated name come first, then products, then the long USDA tail.
        val (common, tail) = generic.partition { it.popularity > 0 }
        return (common.map { food(it, FoodSource.Generic) } + branded + tail.map { food(it, FoodSource.Generic) }).take(max)
    }

    fun foodCount(): Long = genericQueries.foodCount().executeAsOne() + offQueries.foodCount().executeAsOne()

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
