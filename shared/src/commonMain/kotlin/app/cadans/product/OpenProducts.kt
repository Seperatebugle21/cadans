package app.cadans.product

import app.cadans.model.Food
import app.cadans.model.FoodSource
import app.cadans.model.Nutrient
import app.cadans.model.Nutrients
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/**
 * Asks Open Food Facts about one barcode. The barcode and the language are all it sends: no account, no name and
 * nothing of what somebody eats.
 */
internal class OpenProducts(engine: HttpClientEngine, private val address: String = "https://world.openfoodfacts.org") {
    private val http = HttpClient(engine) {
        install(HttpTimeout) {
            requestTimeoutMillis = 15_000
            connectTimeoutMillis = 8_000
        }
        expectSuccess = false
    }

    /** Null when nobody added this product yet. Throws without a connection or when the service has a problem. */
    suspend fun find(code: String, language: String, now: Long): Product? {
        val response = http.get("$address/api/v2/product/$code.json") {
            parameter("lc", language)
            parameter("fields", fields(language))
            header(HttpHeaders.UserAgent, "Cadans/1.0")
        }
        if (response.status == HttpStatusCode.NotFound) return null
        check(response.status == HttpStatusCode.OK) { "The product database answered ${response.status.value}" }
        return read(response.bodyAsText(), code, language, now)
    }

    internal companion object {
        private fun fields(language: String) = (
            listOf(
                "code", "lang", "product_name", "brands", "quantity", "product_quantity_unit", "serving_quantity", "ingredients_text", "allergens_tags", "traces_tags", "additives_tags", "nutriscore_grade",
                "nova_group", "ecoscore_grade", "ingredients_analysis_tags", "nutriments", "nutrition_data_per", "labels_tags", "categories_tags", "last_modified_t",
            ) + listOf("product_name", "ingredients_text", "additives_tags", "labels_tags", "categories_tags", "origins_tags", "packaging_tags").map { "${it}_$language" }
            ).joinToString(",")

        fun read(text: String, code: String, language: String, now: Long): Product? {
            val p = Json.parseToJsonElement(text).jsonObject["product"] as? JsonObject ?: return null
            val name = p.text("product_name_$language") ?: p.text("product_name") ?: p.text("brands") ?: return null
            val amounts = p["nutriments"] as? JsonObject ?: JsonObject(emptyMap())
            val categories = p.list("categories_tags")
            val liquid = p.text("nutrition_data_per") == "100ml" || p.text("product_quantity_unit") in setOf("ml", "l", "cl") || ("en:beverages" in categories && "en:beverage-preparations" !in categories)
            val own = p.text("ingredients_text_$language")
            val ingredients = own ?: p.text("ingredients_text")
            val analysis = p.list("ingredients_analysis_tags")
            val labels = p.list("labels_tags")
            val food = Food(
                code, name, p.text("brands")?.split(',')?.joinToString(", ") { it.trim() }, FoodSource.OpenFoodFacts, nutrients(amounts),
                p.number("serving_quantity")?.takeIf { it > 0 && it <= 2000 }, if (liquid) "glass" else "portion",
            )
            val facts = ProductFacts(
                ingredients = ingredients?.replace(MARKS, "")?.replace(SPACES, " ")?.trim(),
                ingredientsIn = if (own != null) language else p.text("lang").takeIf { ingredients != null },
                allergens = allergens(p.list("allergens_tags")),
                traces = allergens(p.list("traces_tags")) - allergens(p.list("allergens_tags")),
                // Without the names in this language there is at least the number.
                additives = p.names("additives_tags_$language").ifEmpty { p.names("additives_tags").map { it.uppercase() } },
                nutriScore = p.text("nutriscore_grade")?.uppercase()?.takeIf { it in setOf("A", "B", "C", "D", "E") },
                nova = p.number("nova_group")?.toInt()?.takeIf { it in 1..4 },
                greenScore = p.text("ecoscore_grade")?.let { if (it == "a-plus") "A+" else it.uppercase() }?.takeIf { it in setOf("A+", "A", "B", "C", "D", "E", "F") },
                vegan = suits(analysis, "en:vegan", "en:non-vegan", "en:maybe-vegan"),
                vegetarian = suits(analysis, "en:vegetarian", "en:non-vegetarian", "en:maybe-vegetarian"),
                palmOil = suits(analysis, "en:palm-oil", "en:palm-oil-free", "en:may-contain-palm-oil"),
                extras = Extra.entries.mapNotNull { e -> amounts.number("${e.key}_100g")?.takeIf { it >= 0 }?.let { e to it * e.factor } }.toMap(),
                labels = p.names("labels_tags_$language"),
                categories = p.names("categories_tags_$language"),
                origins = p.names("origins_tags_$language"),
                packaging = p.names("packaging_tags_$language"),
                alcoholic = "en:alcoholic-beverages" in categories,
                caffeinated = categories.any { it in CAFFEINE } || CAFFEINE_WORD.containsMatchIn(ingredients.orEmpty()),
                halal = labels.any { "halal" in it },
                kosher = labels.any { "kosher" in it },
                changedAtMs = p.number("last_modified_t")?.let { it.toLong() * 1000 },
            )
            return Product(food, p.text("quantity")?.replace(ESTIMATED, ""), liquid, facts, now)
        }

        private fun nutrients(amounts: JsonObject) = Nutrients(
            Nutrient.entries.mapNotNull { nutrient ->
                val (key, factor) = KEYS.getValue(nutrient)
                val amount = amounts.number("${key}_100g")?.times(factor) ?: if (nutrient == Nutrient.Energy) amounts.number("energy_100g")?.div(4.184) else null
                amount?.takeIf { it >= 0 && (nutrient.unit != "g" || it <= 100) && (nutrient != Nutrient.Energy || it <= 900) }?.let { nutrient to it }
            }.toMap(),
        )

        private fun allergens(tags: List<String>) = Allergen.entries.filter { it.tag in tags }.toSet()

        private fun suits(tags: List<String>, yes: String, no: String, maybe: String): Suits? = when {
            yes in tags -> Suits.Yes
            no in tags -> Suits.No
            maybe in tags -> Suits.Maybe
            else -> null
        }

        private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.ifEmpty { null }

        private fun JsonObject.number(key: String): Double? = text(key)?.toDoubleOrNull()?.takeIf { it.isFinite() }

        private fun JsonObject.list(key: String): List<String> = (this[key] as? JsonArray).orEmpty().mapNotNull { e: JsonElement -> (e as? JsonPrimitive)?.contentOrNull }

        /** Names in the language of the app. The source puts a code such as "en:" before a name that it could not translate. */
        private fun JsonObject.names(key: String): List<String> = list(key).map { it.replace(CODE, "").trim() }.filter { it.isNotEmpty() }.distinct()

        private val CODE = Regex("^[a-z]{2,3}:")
        private val MARKS = Regex("<[^>]*>|_")
        private val SPACES = Regex("\\s+")

        /** The sign on a package that its weight was estimated. */
        private val ESTIMATED = Regex("\\s*[e℮]$")
        private val CAFFEINE = setOf("en:energy-drinks", "en:coffees", "en:caffeinated-colas", "en:coffee-drinks", "en:caffeinated-beverages")
        private val CAFFEINE_WORD = Regex("caf+e[iï]n|kof+ein|guaran", RegexOption.IGNORE_CASE)

        private val KEYS: Map<Nutrient, Pair<String, Double>> = mapOf(
            Nutrient.Energy to ("energy-kcal" to 1.0), Nutrient.Protein to ("proteins" to 1.0), Nutrient.Carbs to ("carbohydrates" to 1.0), Nutrient.Fat to ("fat" to 1.0),
            Nutrient.Fiber to ("fiber" to 1.0), Nutrient.Sugar to ("sugars" to 1.0), Nutrient.SaturatedFat to ("saturated-fat" to 1.0), Nutrient.Sodium to ("sodium" to 1e3),
            Nutrient.VitaminA to ("vitamin-a" to 1e6), Nutrient.VitaminB1 to ("vitamin-b1" to 1e3), Nutrient.VitaminB2 to ("vitamin-b2" to 1e3), Nutrient.VitaminB3 to ("vitamin-pp" to 1e3),
            Nutrient.VitaminB6 to ("vitamin-b6" to 1e3), Nutrient.Folate to ("vitamin-b9" to 1e6), Nutrient.VitaminB12 to ("vitamin-b12" to 1e6), Nutrient.VitaminC to ("vitamin-c" to 1e3),
            Nutrient.VitaminD to ("vitamin-d" to 1e6), Nutrient.VitaminE to ("vitamin-e" to 1e3), Nutrient.VitaminK to ("vitamin-k" to 1e6),
            Nutrient.Calcium to ("calcium" to 1e3), Nutrient.Iron to ("iron" to 1e3), Nutrient.Magnesium to ("magnesium" to 1e3), Nutrient.Potassium to ("potassium" to 1e3), Nutrient.Zinc to ("zinc" to 1e3),
        )
    }
}
