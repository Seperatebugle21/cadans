package app.cadans.app

import app.cadans.coach.Diet
import app.cadans.coach.Questions
import app.cadans.coach.Topic
import app.cadans.model.CoachPermission
import app.cadans.model.GoalType
import app.cadans.model.Ingredient
import app.cadans.model.Nutrient
import app.cadans.nutrition.MealIdea
import app.cadans.product.Allergen
import app.cadans.product.AskedProduct
import app.cadans.product.Certified
import app.cadans.product.Extra
import app.cadans.product.Judged
import app.cadans.product.Level
import app.cadans.product.Product
import app.cadans.product.ProductAsk
import app.cadans.product.ProductFacts
import app.cadans.product.ProductQuestions
import app.cadans.product.Rich
import app.cadans.product.Suits
import app.cadans.product.Watched
import app.cadans.store.Days
import app.cadans.store.RecordStore
import app.cadans.text.T
import app.cadans.text.Texts
import kotlinx.datetime.LocalDate
import kotlin.math.roundToInt

/** The first thing to read about a product. [warning] is true when it has something in it that this person does not eat. */
data class ProductCard(val title: String, val lines: List<String>, val warning: Boolean)

/**
 * Answers questions about one product with fixed rules: what the label says, the limits on food labels, and what is
 * left of the day. It never says that something is safe for an allergy, because the data can be wrong.
 */
class ProductTalk internal constructor(
    private val store: RecordStore,
    private val profiles: ProfileBook,
    private val nutrition: NutritionBook,
    private val products: ProductBook,
    private val texts: () -> Texts,
) {
    private val t get() = texts()
    private val today: LocalDate get() = store.now.today()
    private val minor: Boolean get() = profiles.profile()?.ageBandOn(today)?.isMinor ?: true
    private val pregnant: Boolean get() = profiles.profile()?.pregnantOrNursing ?: false
    private val counts: Boolean get() = profiles.allows(CoachPermission.Nutrition)

    fun card(product: Product): ProductCard {
        val stops = stops(product)
        val judged = product.judged()
        val lines = stops + warnings(product) + listOfNotNull(good(product), bad(product))
        return ProductCard(if (stops.isEmpty()) t.of(judged) else t[T.NotForYou], lines, stops.isNotEmpty())
    }

    /** What makes sense to ask about this product, the most useful first. */
    fun asks(product: Product): List<ProductAsk> {
        val facts = product.facts
        val goal = profiles.profile()?.goals?.firstOrNull()?.type
        return listOfNotNull(
            ProductAsk.Eat, ProductAsk.Healthy, ProductAsk.Tomorrow, ProductAsk.Amount,
            ProductAsk.Training.takeIf { !product.alcohol },
            ProductAsk.LoseFat.takeIf { goal == GoalType.LoseFat && !minor },
            ProductAsk.BuildMuscle.takeIf { goal == GoalType.BuildMuscle || goal == GoalType.GetStronger },
            ProductAsk.Allergy.takeIf { facts != null }, ProductAsk.Diet.takeIf { facts?.vegan != null || facts?.vegetarian != null },
            ProductAsk.Additives.takeIf { facts?.additives?.isNotEmpty() == true }, ProductAsk.Processed.takeIf { facts?.nova != null || facts?.nutriScore != null },
        )
    }

    fun ask(ask: ProductAsk, product: Product): CoachAnswer = answer(AskedProduct(ask), t.of(ask), product)

    /** [CoachAnswer.topic] is null when the question is not about something that these rules know. */
    fun ask(typed: String, product: Product): CoachAnswer {
        val question = typed.trim().take(300)
        val asked = ProductQuestions.understand(question)
            ?: return CoachAnswer(question, null, listOf(t[T.Pro_Unclear]), product = product, asks = asks(product).take(4))
        return answer(asked, question, product)
    }

    /** Plain lines about a product, for a language model that runs on the phone itself. */
    fun facts(product: Product): String = buildString {
        append("- Product: ${listOfNotNull(product.food.name, product.food.brand).joinToString(", ")}\n")
        append("- ${inside(product)}\n")
        product.facts?.ingredients?.let { append("- ${t.with(T.Pro_InsideList, it.take(600))}\n") }
        for (line in card(product).lines) append("- $line\n")
    }

    private fun answer(asked: AskedProduct, question: String, product: Product): CoachAnswer {
        val facts = product.facts
        val stops = stops(product)
        fun say(lines: List<String?>, idea: MealIdea? = null, day: LocalDate? = null) = CoachAnswer(
            question, Topic.Food, lines.filterNotNull().distinct(), listOfNotNull(idea), nutrition.mealNow(), product = product,
            asks = asks(product).filter { it != asked.ask }.take(3), day = day,
        )
        val label = t[T.Pro_Label].takeIf { stops.isNotEmpty() || !products.wishes().none }
        return when (asked.ask) {
            ProductAsk.Eat -> if (stops.isNotEmpty()) say(stops + label) else {
                val grams = asked.grams ?: ((asked.portions ?: 1.0) * product.portion)
                say(listOf(portion(product, grams), fits(product, grams)) + warnings(product) + listOf(judged(product), label), idea(product, grams))
            }
            ProductAsk.Tomorrow -> if (stops.isNotEmpty()) say(stops + label) else {
                val grams = asked.grams ?: ((asked.portions ?: 1.0) * product.portion)
                val idea = idea(product, grams)
                say(listOf(tomorrow(product, grams)) + warnings(product) + listOf(judged(product), t[T.Pro_TomorrowPlan].takeIf { idea != null }, label), idea, Days.shift(today, 1))
            }
            ProductAsk.Amount -> if (stops.isNotEmpty()) say(stops + label) else say(amount(product) + warnings(product), idea(product, product.portion))
            ProductAsk.Healthy -> say(
                listOf(if (product.judged() == Judged.Unknown) "${t.of(Judged.Unknown)}." else "${t.of(product.judged())}.", good(product), bad(product), facts?.nutriScore?.let { t.with(T.Pro_Score, it) }) +
                    warnings(product) + stops + t[T.Pro_Whole],
            )
            ProductAsk.Inside -> say(listOf(inside(product), facts?.ingredients?.let { t.with(T.Pro_InsideList, it.take(400).let { cut -> if (cut.length < it.length) "$cut…" else cut }) }, allergens(product), t[T.Pro_InsideAll]))
            ProductAsk.Contains -> if (asked.thing.isEmpty()) answer(AskedProduct(ProductAsk.Inside), question, product) else say(contains(asked.thing, product))
            ProductAsk.Allergy -> say(stops + listOf(allergens(product), traces(facts), t[T.Pro_AllergensOwn].takeIf { products.wishes().avoids.isEmpty() }, t[T.Pro_Label]))
            ProductAsk.Diet -> say(diet(question, product))
            ProductAsk.Additives -> say(
                when {
                    facts == null || (facts.additives.isEmpty() && facts.ingredients == null) -> listOf(t[T.Pro_HasUnknown])
                    facts.additives.isEmpty() -> listOf(t[T.Pro_AdditivesNone])
                    else -> listOf(t.with(T.Pro_Additives, facts.additives.joinToString()), t[T.Pro_AdditivesNote])
                },
            )
            ProductAsk.Processed -> say(
                listOf(
                    facts?.nova?.let { t.with(T.Pro_Processed, t.nova(it), it) }, facts?.nova?.let { t[T.Pro_ProcessedNote] },
                    facts?.nutriScore?.let { "${t.with(T.Pro_Score, it)} ${t[T.NutriScoreNote]}" },
                ).ifNothing(t[T.Pro_DietUnknown]),
            )
            ProductAsk.Training -> say(training(product))
            ProductAsk.LoseFat -> say(slim(product))
            ProductAsk.BuildMuscle -> say(listOf(muscle(product)) + warnings(product))
        }
    }

    private fun List<String?>.ifNothing(line: String): List<String?> = if (all { it == null }) listOf(line) else this

    // What to know first

    /** Reasons why this person should not have it. */
    private fun stops(product: Product): List<String> {
        val facts = product.facts ?: return emptyList()
        val wishes = products.wishes()
        val hit = facts.allergens intersect wishes.avoids
        return listOfNotNull(
            hit.takeIf { it.isNotEmpty() }?.let { t.with(T.Pro_Avoid, t.allergens(it)) },
            wishes.diet.takeIf { it != Diet.Everything && product.suits(it) == Suits.No }?.let { t.with(T.Pro_AvoidDiet, small(t.of(it))) },
            when {
                !product.alcohol -> null
                minor -> t[T.Pro_AlcoholMinor]
                pregnant -> t[T.Pro_AlcoholPregnant]
                else -> null
            },
        )
    }

    private fun warnings(product: Product): List<String> {
        val facts = product.facts
        val avoids = products.wishes().avoids
        val traces = facts?.traces.orEmpty() intersect avoids
        val mg = facts?.extras?.get(Extra.Caffeine)?.let { it * product.portion / 100 }?.takeIf { it >= 1 }
        return listOfNotNull(
            traces.takeIf { it.isNotEmpty() }?.let { t.with(T.Pro_AvoidTraces, t.allergens(it)) },
            t[T.Pro_AvoidUnknown].takeIf { avoids.isNotEmpty() && facts?.allergensKnown != true },
            t[T.Pro_Alcohol].takeIf { product.alcohol && !minor && !pregnant },
            when {
                !product.caffeine -> null
                minor || pregnant -> t[T.Pro_CaffeineCare]
                mg != null -> t.with(T.Pro_CaffeineMg, mg.roundToInt())
                else -> t[T.Pro_Caffeine]
            },
            t[T.Pro_Pregnant].takeIf { pregnant && !product.alcohol },
        )
    }

    // What it does

    private fun good(product: Product): String? {
        val levels = product.levels()
        val points = listOfNotNull(
            rich(product.protein, Nutrient.Protein), rich(product.fibre, Nutrient.Fiber),
        ) + listOf(Watched.Sugar, Watched.SaturatedFat, Watched.Salt).filter { levels[it] == Level.Low }.map { t.much(T.Pro_Low, t.of(it)) }
        return if (points.isEmpty() || product.alcohol) null else t.with(T.Pro_Good, points.take(4).joinToString())
    }

    private fun rich(rich: Rich, nutrient: Nutrient): String? = when (rich) {
        Rich.High -> t.much(T.Pro_High, t.of(nutrient))
        Rich.Source -> t.much(T.Pro_Source, t.of(nutrient))
        Rich.No -> null
    }

    private fun bad(product: Product): String? {
        val levels = product.levels()
        val points = Watched.counted.filter { levels[it] == Level.High }.map { t.much(T.Pro_High, t.of(it)) } + listOfNotNull(small(t.nova(4)).takeIf { product.facts?.nova == 4 })
        return if (points.isEmpty()) null else t.with(T.Pro_Bad, points.joinToString())
    }

    private fun judged(product: Product): String? = product.judged().takeIf { it != Judged.Unknown && it != Judged.Little }?.let { listOfNotNull("${t.of(it)}.", bad(product)).joinToString(" ") }

    /** No noun, so it has no capital in German either. */
    private fun small(word: String): String = word.replaceFirstChar { it.lowercase() }

    // How much of it

    private fun energy(product: Product, grams: Double): Double? = product.food.per100g[Nutrient.Energy]?.let { it * grams / 100 }

    private fun protein(product: Product, grams: Double = product.portion): Double? = product.food.per100g[Nutrient.Protein]?.let { it * grams / 100 }

    private fun idea(product: Product, grams: Double): MealIdea? {
        val energy = energy(product, grams) ?: return null
        return MealIdea("${product.food.name} ${t.portion(product, grams)}", listOf(Ingredient(product.food, grams)), energy, protein(product, grams))
    }

    private fun portion(product: Product, grams: Double): String {
        val energy = energy(product, grams) ?: return t[T.Pro_NoEnergy]
        // Without a portion on the label 100 g is only a way to compare, and nobody should read it as advice.
        val key = if (product.food.servingGrams == grams) T.Pro_Portion else T.Pro_Grams
        return t.with(key, t.portion(product, grams), t.kcal(energy), t.number(protein(product, grams) ?: 0.0, 1))
    }

    private fun fits(product: Product, grams: Double): String? {
        val energy = energy(product, grams)
        val left = if (counts && energy != null) nutrition.left(today, profiles.target()) else null
        return when {
            energy == null || left == null -> null
            energy <= left -> t.with(T.Say_Food_Fits, t.kcal(left))
            left > 0 -> t.with(T.Say_Food_Over, t.kcal(left))
            else -> t[T.Say_Eat_Used]
        }
    }

    private fun tomorrow(product: Product, grams: Double): String {
        val energy = energy(product, grams) ?: return t[T.Pro_NoEnergy]
        val day = Days.shift(today, 1)
        val left = (if (counts) nutrition.left(day, profiles.target()) else null) ?: return t[T.Pro_TomorrowFree]
        val planned = nutrition.planned(day).isNotEmpty()
        return t.with(if (planned || energy > left) T.Pro_TomorrowLeft else T.Pro_TomorrowFits, t.kcal(left.coerceAtLeast(0.0)), t.kcal(energy))
    }

    private fun amount(product: Product): List<String> {
        val serving = product.food.servingGrams
        val normal = if (serving == null) t[T.Pro_AmountUnknown] else t.with(T.Pro_AmountPlain, t.portion(product))
        val per = product.food.per100g[Nutrient.Energy]
        val left = if (counts) nutrition.left(today, profiles.target()) else null
        return when {
            left != null && left <= 0 -> listOf(t[T.Pro_AmountNone])
            // How much of it still fits is no advice for something that is best kept for now and then.
            product.judged() == Judged.Sometimes -> listOf(normal, t[T.Pro_AmountSometimes], portion(product, product.portion))
            left == null || per == null || per < 5 || product.alcohol -> listOf(normal)
            else -> {
                // Nobody needs to hear that two kilos of something still fit.
                val most = (left / per * 100).coerceAtMost(maxOf(product.portion * 3, 100.0))
                val fits = t.portion(product, (most / 5).toInt() * 5.0)
                listOf(if (serving == null) t.with(T.Pro_AmountOnly, fits) else t.with(T.Pro_AmountFits, fits, t.portion(product)))
            }
        }
    }

    // What is in it

    private fun inside(product: Product): String {
        val per = product.food.per100g
        val shown = listOf(Nutrient.Energy, Nutrient.Protein, Nutrient.Carbs, Nutrient.Sugar, Nutrient.Fat, Nutrient.SaturatedFat, Nutrient.Fiber).mapNotNull { n ->
            per[n]?.let { if (n == Nutrient.Energy) t.kcal(it) else t.grams(it, t.of(n)) }
        } + listOfNotNull(product.salt?.let { t.grams(it, t[T.Extra_Salt]) })
        return if (shown.isEmpty()) t[T.ProductNoValues] else t.with(T.Pro_Inside, product.unit, shown.joinToString())
    }

    private fun allergens(product: Product): String {
        val facts = product.facts
        return when {
            facts == null || !facts.allergensKnown -> t[T.Pro_HasUnknown]
            facts.allergens.isEmpty() -> t[T.Pro_AllergensNone]
            else -> t.with(T.Pro_Allergens, t.allergens(facts.allergens))
        }
    }

    private fun traces(facts: ProductFacts?): String? = facts?.traces?.takeIf { it.isNotEmpty() }?.let { t.with(T.Pro_AllergensTraces, t.allergens(it)) }

    private fun contains(thing: String, product: Product): List<String?> {
        val facts = product.facts
        ProductQuestions.allergen(thing)?.let { return allergen(it, thing, facts) }
        ProductQuestions.nutrient(thing)?.let { n -> return listOf(product.food.per100g[n]?.let { t.with(T.Pro_HasAmount, t.of(n), t.amount(n, it), product.unit) } ?: t[T.Pro_HasUnknown]) }
        ProductQuestions.extra(thing)?.let { return extra(it, product) }
        // The database knows this in every language, also when the ingredients are in another one.
        if (facts?.palmOil != null && thing.replace(" ", "") in PALM_OIL) return when (facts.palmOil) {
            Suits.Yes -> listOf(t.with(T.Pro_Has, t.within(t[T.PalmOil])))
            Suits.No -> listOf(t.with(T.Pro_HasNot, t.within(t[T.PalmOil])), t[T.Pro_Label])
            Suits.Maybe -> listOf(t[T.Pro_HasUnknown])
        }
        val list = facts?.ingredients ?: return listOf(t[T.Pro_HasUnknown])
        val words = Questions.plain(list)
        val found = thing.split(' ').all { word -> stem(word).let { if (it.length < 4) " $it " in " $words " else it in words } }
        return if (found) listOf(t.with(T.Pro_Has, thing)) else listOf(t.with(T.Pro_HasNot, "“$thing”"), other(facts), t[T.Pro_Label])
    }

    private fun allergen(allergen: Allergen, thing: String, facts: ProductFacts?): List<String?> {
        val name = t.within(t.of(allergen))
        val free = facts?.labels?.firstOrNull { label -> Questions.plain(label).let { ("lactos" in thing && "lactos" in it) || ("gluten" in thing && "gluten" in it) } }
        return when {
            facts == null -> listOf(t[T.Pro_HasUnknown])
            // Lactose-free milk is still milk, so the label itself says more than the allergen.
            free != null -> listOf(t.with(T.Pro_LabelYes, "“$free”"), t[T.Pro_Label])
            allergen in facts.allergens -> listOf(t.with(T.Pro_Has, name))
            allergen in facts.traces -> listOf(t.with(T.Pro_HasTraces, name), t[T.Pro_Label])
            !facts.allergensKnown -> listOf(t[T.Pro_HasUnknown])
            else -> listOf(t.with(T.Pro_HasNot, name), t[T.Pro_Label])
        }
    }

    private fun extra(extra: Extra, product: Product): List<String?> {
        val amount = if (extra == Extra.Salt) product.salt else product.facts?.extras?.get(extra)
        val name = t.within(t.of(extra))
        return when {
            amount != null && (amount > 0 || extra == Extra.Salt) -> listOf(if (extra == Extra.Alcohol) "${t.of(extra)}: ${t.amount(extra, amount)}." else t.with(T.Pro_HasAmount, t.of(extra), t.amount(extra, amount), product.unit))
            (extra == Extra.Caffeine && product.caffeine) || (extra == Extra.Alcohol && product.alcohol) -> listOf(t.with(T.Pro_Has, name)) + warnings(product)
            product.facts?.ingredients == null -> listOf(t[T.Pro_HasUnknown])
            else -> listOf(t.with(T.Pro_HasNot, name), other(product.facts), t[T.Pro_Label])
        }
    }

    private fun other(facts: ProductFacts): String? = t[T.Pro_OtherLanguage].takeIf { facts.ingredientsIn != t.language }

    private fun stem(word: String): String = ENDINGS.firstOrNull { word.length - it.length >= 4 && word.endsWith(it) }?.let(word::removeSuffix) ?: word

    private fun diet(question: String, product: Product): List<String?> {
        val facts = product.facts ?: return listOf(t[T.Pro_HasUnknown])
        ProductQuestions.certified(question)?.let { kind ->
            val yes = if (kind == Certified.Halal) facts.halal else facts.kosher
            return listOf(t.with(if (yes) T.Pro_LabelYes else T.Pro_LabelNo, kind.name.lowercase()))
        }
        val asked = ProductQuestions.diet(question)?.let(::listOf) ?: listOf(Diet.Vegetarian, Diet.Vegan)
        val known = asked.mapNotNull { diet -> product.suits(diet)?.let { t.with(T.Pro_Diet, t.of(diet), small(t.of(it))) } }
        return if (known.isEmpty()) listOf(t[T.Pro_DietUnknown]) else known + t[T.Pro_DietFrom]
    }

    // For a goal

    private fun training(product: Product): List<String?> {
        if (product.alcohol) return listOf(t[T.Pro_AlcoholTraining]) + stops(product)
        val part = product.portion / 100
        val per = product.food.per100g
        val carbs = per[Nutrient.Carbs]?.let { it * part }
        val heavy = (per[Nutrient.Fat] ?: 0.0) * part >= HEAVY_FAT || (per[Nutrient.Fiber] ?: 0.0) * part >= HEAVY_FIBRE
        val protein = protein(product)
        return stops(product) + listOf(
            if (carbs == null) null else if (heavy) t[T.Pro_BeforeHeavy] else t[if (carbs < ENOUGH_CARBS) T.Pro_BeforeLittle else if (product.judged() == Judged.Sometimes) T.Pro_BeforeQuick else T.Pro_Before],
            protein?.let { t.with(if (it >= ENOUGH_PROTEIN) T.Pro_After else T.Pro_AfterLittle, t.number(it), unit(product)) },
        ).ifNothing(t[T.ProductNoValues])
    }

    private fun slim(product: Product): List<String?> {
        if (minor) return stops(product) + t[T.Say_Growing]
        val full = listOfNotNull(rich(product.protein, Nutrient.Protein), rich(product.fibre, Nutrient.Fiber))
        val known = product.food.per100g[Nutrient.Protein] != null
        return stops(product) + listOf(
            t[T.Pro_Slim], portion(product, product.portion), fits(product, product.portion),
            if (full.isNotEmpty()) t.with(T.Pro_SlimFull, t.and(full)) else t[T.Pro_SlimEmpty].takeIf { known && product.food.per100g[Nutrient.Fiber] != null },
        )
    }

    private fun muscle(product: Product): String {
        val protein = protein(product) ?: return t[T.ProductNoValues]
        val key = when (product.protein) {
            Rich.High -> T.Pro_MuscleYes
            Rich.Source -> T.Pro_MuscleSome
            Rich.No -> T.Pro_MuscleNo
        }
        return t.with(key, t.number(protein), unit(product))
    }

    private fun unit(product: Product): String = if (product.food.servingGrams == null) t.portion(product) else t[T.Pro_APortion]

    private companion object {
        /** Grams in one portion. */
        const val HEAVY_FAT = 12.0
        const val HEAVY_FIBRE = 7.0
        const val ENOUGH_CARBS = 15.0
        const val ENOUGH_PROTEIN = 15.0
        val PALM_OIL = setOf("palmolie", "palmoil", "huiledepalme", "palmol", "palmoel", "palmvet", "palmfat", "palmfett", "graissedepalme")
        val ENDINGS = listOf("en", "es", "s", "e", "n")
    }
}
