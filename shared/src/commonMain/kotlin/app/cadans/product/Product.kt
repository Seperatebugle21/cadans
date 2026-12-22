package app.cadans.product

import app.cadans.coach.Diet
import app.cadans.model.Food
import app.cadans.model.Nutrient
import kotlinx.serialization.Serializable

/** The fourteen that a label in the European Union always has to name. */
@Serializable
enum class Allergen(internal val tag: String) {
    Gluten("en:gluten"), Milk("en:milk"), Egg("en:eggs"), Nuts("en:nuts"), Peanut("en:peanuts"), Soy("en:soybeans"), Fish("en:fish"),
    Crustaceans("en:crustaceans"), Molluscs("en:molluscs"), Sesame("en:sesame-seeds"), Mustard("en:mustard"), Celery("en:celery"),
    Lupin("en:lupin"), Sulphites("en:sulphur-dioxide-and-sulphites"),
}

/** What a label can list besides the [Nutrient]s that the app counts. The source gives everything in grams, so [factor] turns that into [unit]. */
@Serializable
enum class Extra(internal val key: String, val unit: String, internal val factor: Double = 1.0) {
    Salt("salt", "g"), AddedSugar("added-sugars", "g"), Starch("starch", "g"), Polyols("polyols", "g"),
    Monounsaturated("monounsaturated-fat", "g"), Polyunsaturated("polyunsaturated-fat", "g"), Omega3("omega-3-fat", "g"), Omega6("omega-6-fat", "g"),
    TransFat("trans-fat", "g"), Cholesterol("cholesterol", "mg", 1e3),
    Alcohol("alcohol", "% vol"), Caffeine("caffeine", "mg", 1e3), Taurine("taurine", "mg", 1e3),
    Biotin("biotin", "µg", 1e6), Pantothenic("pantothenic-acid", "mg", 1e3), Phosphorus("phosphorus", "mg", 1e3), Iodine("iodine", "µg", 1e6),
    Selenium("selenium", "µg", 1e6), Copper("copper", "mg", 1e3), Manganese("manganese", "mg", 1e3), Chromium("chromium", "µg", 1e6),
    Molybdenum("molybdenum", "µg", 1e6), Chloride("chloride", "mg", 1e3), Fluoride("fluoride", "mg", 1e3), Bicarbonate("bicarbonate", "mg", 1e3),
    Sulphate("sulphate", "mg", 1e3), Nitrate("nitrate", "mg", 1e3), Silica("silica", "mg", 1e3),
}

@Serializable
enum class Suits { Yes, No, Maybe }

/** What only the live database knows. A list that is empty because nobody filled it in is told apart where that matters. */
@Serializable
data class ProductFacts(
    val ingredients: String? = null,
    /** Two-letter code of the language of [ingredients]. */
    val ingredientsIn: String? = null,
    val allergens: Set<Allergen> = emptySet(),
    val traces: Set<Allergen> = emptySet(),
    val additives: List<String> = emptyList(),
    /** A to E in upper case. */
    val nutriScore: String? = null,
    /** From 1, hardly processed, to 4, ultra-processed. */
    val nova: Int? = null,
    /** A+ to F for the environment. */
    val greenScore: String? = null,
    val vegan: Suits? = null,
    val vegetarian: Suits? = null,
    val palmOil: Suits? = null,
    val extras: Map<Extra, Double> = emptyMap(),
    val labels: List<String> = emptyList(),
    val categories: List<String> = emptyList(),
    val origins: List<String> = emptyList(),
    val packaging: List<String> = emptyList(),
    /** The product belongs to the drinks with alcohol, also when nobody filled in how much. */
    val alcoholic: Boolean = false,
    /** Coffee, cola and energy drinks, also when nobody filled in how much. */
    val caffeinated: Boolean = false,
    val halal: Boolean = false,
    val kosher: Boolean = false,
    val changedAtMs: Long? = null,
) {
    /** Without a list of ingredients an empty list of allergens says nothing. */
    val allergensKnown: Boolean get() = ingredients != null || allergens.isNotEmpty()
}

/** [facts] is null when only the list inside the app knows this product. */
@Serializable
data class Product(
    val food: Food,
    val quantity: String? = null,
    val liquid: Boolean = false,
    val facts: ProductFacts? = null,
    val readAtMs: Long = 0,
) {
    val code: String get() = food.code
    val unit: String get() = if (liquid) "ml" else "g"

    /**
     * Something to reckon with when nobody filled in what a portion is: a glass of 250 ml, 30 g of what is as full of
     * energy as chocolate or nuts, and 100 g of anything else.
     */
    val portion: Double get() = food.servingGrams ?: when {
        liquid -> 250.0
        (food.per100g[Nutrient.Energy] ?: 0.0) >= DENSE -> 30.0
        else -> 100.0
    }

    /** Grams of salt per 100 g. Labels name salt, while the app counts sodium. */
    val salt: Double? get() = facts?.extras?.get(Extra.Salt) ?: food.per100g[Nutrient.Sodium]?.let { it * SALT / 1000 }

    val alcohol: Boolean get() = facts != null && (facts.alcoholic || (facts.extras[Extra.Alcohol] ?: 0.0) > ALCOHOL_FREE)

    val caffeine: Boolean get() = facts != null && (facts.caffeinated || (facts.extras[Extra.Caffeine] ?: 0.0) > 0)

    /** The same nutrients as [level] judges, in the order of a label. */
    fun levels(): Map<Watched, Level> = Watched.entries.mapNotNull { w -> amount(w)?.let { w to level(w, it) } }.toMap()

    fun level(watched: Watched): Level? = amount(watched)?.let { level(watched, it) }

    internal fun amount(watched: Watched): Double? = watched.nutrient?.let { food.per100g[it] } ?: if (watched == Watched.Salt) salt else null

    private fun level(watched: Watched, amount: Double): Level {
        val half = if (liquid) 0.5 else 1.0
        // A big portion counts as well: high is then more than 30 % of what an adult needs, or 15 % for a drink.
        val big = portion > (if (liquid) 150 else 100) && amount * portion / 100 > watched.high * 1.2 * half
        return when {
            big || amount > watched.high * half -> Level.High
            amount <= watched.low * (if (watched == Watched.Salt) 1.0 else half) -> Level.Low
            else -> Level.Medium
        }
    }

    /** The conditions of the European Union for "high in" and "source of". */
    val fibre: Rich get() = when {
        liquid -> Rich.No
        (food.per100g[Nutrient.Fiber] ?: 0.0) >= 6 -> Rich.High
        (food.per100g[Nutrient.Fiber] ?: 0.0) >= 3 -> Rich.Source
        else -> Rich.No
    }

    val protein: Rich get() {
        val energy = food.per100g[Nutrient.Energy]?.takeIf { it > 0 } ?: return Rich.No
        val share = (food.per100g[Nutrient.Protein] ?: return Rich.No) * 4 / energy
        return if (share >= 0.20) Rich.High else if (share >= 0.12) Rich.Source else Rich.No
    }

    /** Null means that nobody knows. */
    fun suits(diet: Diet): Suits? = when (diet) {
        Diet.Everything -> Suits.Yes
        Diet.Vegetarian -> facts?.vegetarian
        Diet.Vegan -> facts?.vegan
    }

    fun judged(): Judged {
        if (alcohol) return Judged.Little
        val levels = levels()
        val score = facts?.nutriScore
        val bad = Watched.counted.count { levels[it] == Level.High }
        return when {
            score == null && levels.size < 3 -> Judged.Unknown
            score == "D" || score == "E" || bad >= 2 || (liquid && levels[Watched.Sugar] == Level.High) -> Judged.Sometimes
            (score == null || score <= "B") && bad == 0 -> Judged.Daily
            else -> Judged.Fine
        }
    }

    internal companion object {
        private const val SALT = 2.5
        private const val DENSE = 400.0

        /** Up to half a percent a drink may be called free of alcohol in most of Europe. */
        private const val ALCOHOL_FREE = 0.5
    }
}

enum class Level { Low, Medium, High }

enum class Rich { No, Source, High }

/** How often something fits. Nothing is forbidden, because it is about what somebody eats on most days. */
enum class Judged { Daily, Fine, Sometimes, Little, Unknown }

/**
 * What a traffic light on a label looks at, with the limits of the British government per 100 g of food. High is
 * more than a quarter of what an adult needs in a day. For a drink all of it is half, except the low limit of salt.
 */
enum class Watched(internal val nutrient: Nutrient?, internal val low: Double, internal val high: Double) {
    Fat(Nutrient.Fat, 3.0, 17.5), SaturatedFat(Nutrient.SaturatedFat, 1.5, 5.0), Sugar(Nutrient.Sugar, 5.0, 22.5), Salt(null, 0.3, 1.5);

    internal companion object {
        /** Fat itself is left out, because nuts and olive oil have a lot of it and are fine. */
        val counted = listOf(SaturatedFat, Sugar, Salt)
    }
}
