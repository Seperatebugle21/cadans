package app.cadans.text

import app.cadans.coach.Diet
import app.cadans.model.Nutrient
import app.cadans.product.Extra
import app.cadans.product.Product
import app.cadans.product.ProductFacts
import app.cadans.product.Watched

/** One row on the page of a product. */
data class ProductLine(val label: String, val value: String, val note: String? = null)

/** Everything that is known about what is in it, in the order of a label. Low and high only make sense per 100 g. */
fun Texts.productValues(product: Product, portion: Boolean): List<ProductLine> {
    val per = product.food.per100g
    val factor = if (portion) product.portion / 100 else 1.0
    val watched = Watched.entries.associateBy { if (it == Watched.Salt) null else it.nutrient }

    fun level(nutrient: Nutrient?): String? = if (portion) null else watched[nutrient]?.let(product::level)?.let(::of)

    fun row(nutrient: Nutrient): ProductLine? = per[nutrient]?.let { ProductLine(of(nutrient), amount(nutrient, it * factor), level(nutrient)) }

    fun row(extra: Extra): ProductLine? {
        if (extra == Extra.Salt) return product.salt?.let { ProductLine(of(extra), amount(extra, it * factor), level(null)) }
        // A percentage stays the same in a bigger glass.
        return product.facts?.extras?.get(extra)?.let { ProductLine(of(extra), amount(extra, if (extra == Extra.Alcohol) it else it * factor)) }
    }
    val main = listOf(
        row(Nutrient.Energy), row(Nutrient.Fat), row(Nutrient.SaturatedFat), row(Extra.Monounsaturated), row(Extra.Polyunsaturated), row(Extra.TransFat), row(Extra.Omega3), row(Extra.Omega6),
        row(Nutrient.Carbs), row(Nutrient.Sugar), row(Extra.AddedSugar), row(Extra.Starch), row(Extra.Polyols), row(Nutrient.Fiber), row(Nutrient.Protein), row(Extra.Salt),
    )
    val shown = setOf(Extra.Monounsaturated, Extra.Polyunsaturated, Extra.TransFat, Extra.Omega3, Extra.Omega6, Extra.AddedSugar, Extra.Starch, Extra.Polyols, Extra.Salt)
    // Sodium is the same thing as the salt above, in another unit.
    val rest = Extra.entries.filter { it !in shown }.map { row(it) } + Nutrient.entries.filter { it > Nutrient.Sodium }.map { row(it) }
    return (main + rest).filterNotNull()
}

/** "Portion" only when the label says how big one is. */
fun Texts.perPortion(product: Product): String = with(if (product.food.servingGrams == null) T.PerAmount else T.ProductPortion, portion(product))

fun Texts.productAllergens(facts: ProductFacts): List<ProductLine> = listOfNotNull(
    ProductLine(this[T.ProductContains], if (facts.allergens.isNotEmpty()) facts.allergens.sorted().joinToString { of(it) } else this[if (facts.allergensKnown) T.ProductAllergensNone else T.ProductAllergensUnknown]),
    facts.traces.takeIf { it.isNotEmpty() }?.let { traces -> ProductLine(this[T.ProductTraces], traces.sorted().joinToString { of(it) }) },
)

fun Texts.productScores(facts: ProductFacts): List<ProductLine> = listOfNotNull(
    facts.nutriScore?.let { ProductLine(this[T.NutriScore], it, this[T.NutriScoreNote]) },
    facts.nova?.let { ProductLine(this[T.Nova], nova(it), with(T.NovaNote, it)) },
    facts.greenScore?.let { ProductLine(this[T.GreenScore], it, this[T.GreenScoreNote]) },
)

fun Texts.productFit(facts: ProductFacts): List<ProductLine> = listOfNotNull(
    facts.vegetarian?.let { ProductLine(of(Diet.Vegetarian), of(it)) },
    facts.vegan?.let { ProductLine(of(Diet.Vegan), of(it)) },
    facts.palmOil?.let { ProductLine(this[T.PalmOil], of(it)) },
)

fun Texts.productMore(product: Product): List<ProductLine> {
    val facts = product.facts
    return listOf(
        T.ProductLabels to facts?.labels, T.ProductKind to facts?.categories?.takeLast(4), T.ProductOrigin to facts?.origins, T.ProductPackaging to facts?.packaging,
    ).mapNotNull { (key, values) -> values?.takeIf { it.isNotEmpty() }?.let { ProductLine(this[key], it.joinToString()) } } + ProductLine(this[T.ProductCode], product.code)
}

/** Such as "Vegetarian, no milk and nuts", or that nothing was chosen. */
fun Texts.wishes(wishes: app.cadans.app.FoodWishes): String = when {
    wishes.none -> this[T.AvoidNone]
    else -> listOfNotNull(of(wishes.diet).takeIf { wishes.diet != Diet.Everything }, wishes.avoids.takeIf { it.isNotEmpty() }?.sorted()?.joinToString { of(it) }).joinToString(" · ")
}
