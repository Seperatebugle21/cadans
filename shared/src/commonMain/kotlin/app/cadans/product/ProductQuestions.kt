package app.cadans.product

import app.cadans.coach.Diet
import app.cadans.coach.Questions
import app.cadans.model.Nutrient

/** What somebody can ask about one product. */
enum class ProductAsk { Eat, Healthy, Tomorrow, Amount, Inside, Contains, Allergy, Diet, Additives, Processed, Training, LoseFat, BuildMuscle }

/** [thing] is what somebody wants to find in the product, in their own words. [grams] is an amount that they named. */
data class AskedProduct(val ask: ProductAsk, val thing: String = "", val grams: Double? = null, val portions: Double? = null)

/** A label for food that follows a religion. Only a label can tell. */
internal enum class Certified { Halal, Kosher }

/** Recognises a question about a product by its words, in the four languages of the app at the same time. */
object ProductQuestions {
    private class Rule(val ask: ProductAsk, val words: String)

    private const val IN_IT = "zit er, zitten er, zit hier, zitten hier, zit daar, zit dit vol, bevat, contain, is there, are there, =any, have+in it, contient, contenir, y a t il, il y a, enthalt, enthalten, =ist da, =sind da, ist hier, sind hier, ist+drin, sind+drin"

    // The order decides when more than one fits: what matters most for health comes first, and broad words come last.
    private val rules = listOf(
        Rule(ProductAsk.Allergy, "allerg, intoleran, unvertraglich"),
        Rule(ProductAsk.Diet, "vegan, vegetar, veggie, =vega, plantaardig, plant based, vegetal, pflanzlich, halal, koosjer, kosher, casher, koscher"),
        Rule(ProductAsk.Additives, "e nummer, e number, additi, toevoeging, toegevoegd, numero e, e nummern, zusatzstoff, conserveermiddel, preservative, conservateur, konservierung, kleurstof, chemisch, chemical, chimique"),
        Rule(ProductAsk.Processed, "nutri, =nova, bewerkt, processed, transforme, verarbeitet, =score"),
        Rule(ProductAsk.LoseFat, "afval, vermager, vet verlie, gewicht verlie, lose weight, lose fat, losing, slim, dieet, =diet, maigrir, perdre, regime, abnehmen, diat, dik van, dik word, dikker, fat gain, gain fat, make me fat, grossir, dick mach, macht+dick, cut"),
        Rule(ProductAsk.BuildMuscle, "spier, aankom, muscle, bulk, gain weight, prise de masse, muskel, zunehmen, eiwitbron, genoeg eiwit, veel eiwit, enough protein, protein source, assez de proteine, genug eiweiss"),
        Rule(ProductAsk.Training, "train, sport, workout, work out, exercise, seance, entrain, voor het lopen, fitness, =gym"),
        Rule(ProductAsk.Tomorrow, "=morgen, tomorrow, =demain"),
        Rule(ProductAsk.Amount, "hoeveel, how much, how many, combien, quelle quantite, wie viel, wieviel, wie viele"),
        Rule(ProductAsk.Inside, "wat zit er, wat zit hier, wat zit daar, wat zit, ingredient, what is in, what s in, whats in, samenstelling, qu y a t il, il contient quoi, que contient, qu est ce qu il y a, composition, was ist drin, was ist da drin, was steckt, zutaten, wat is dit, what is this, c est quoi, was ist das"),
        Rule(
            ProductAsk.Healthy,
            "gezond, =goed, slecht, =beter, ongezond, health, =good, =bad, =better, =sain, =saine, malsain, =bon, =bonne, mauvais, =mieux, gesund, ungesund, =gut, schlecht, =besser, kwaad, =ok, =oke, =okay, vaak, elke dag, often, every day, souvent, tous les jours, oft, jeden tag",
        ),
        Rule(ProductAsk.Eat, "mag ik, kan ik, zou ik, eten, drinken, =neem, past, can i, may i, should i, could i, =eat, =drink, =have, =fit, fits, puis je, je peux, dois je, pourrais je, manger, boire, prendre, rentre, darf ich, kann ich, soll ich, konnte ich, essen, trinken, passt"),
    )

    /** Null when none of the words are known. */
    fun understand(typed: String): AskedProduct? {
        val plain = Questions.plain(typed)
        val text = " $plain "
        val grams = AMOUNT.find(typed.lowercase())?.let { (it.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return@let null) * if (it.groupValues[2] in BIG) 1000 else 1 }
        val portions = PORTIONS.find(plain)?.groupValues?.get(1)?.toDoubleOrNull()
        val ask = rules.firstOrNull { Questions.hits(it.words, text) }?.ask
        val thing = thing(plain)
        val looks = Questions.hits(IN_IT, text)
        return when {
            // "Is there gluten in it" is about one thing, while "what is in it" is about everything.
            looks && thing.isNotEmpty() && ask !in setOf(ProductAsk.Allergy, ProductAsk.Diet, ProductAsk.Additives) && (ask != ProductAsk.Amount || amountOf(thing)) -> AskedProduct(ProductAsk.Contains, thing)
            looks && ask == null -> AskedProduct(ProductAsk.Inside)
            ask == ProductAsk.Amount && thing.isNotEmpty() && amountOf(thing) -> AskedProduct(ProductAsk.Contains, thing)
            ask == ProductAsk.Amount && looks -> AskedProduct(ProductAsk.Inside)
            ask != null -> AskedProduct(ask, if (ask == ProductAsk.Diet) thing else "", grams, portions)
            allergen(thing) != null || amountOf(thing) -> AskedProduct(ProductAsk.Contains, thing)
            else -> null
        }
    }

    /** Whether a question points at the product that was just scanned, such as "can I eat this". */
    fun points(typed: String): Boolean = Questions.hits(
        "=dit, =deze, dat product, het product, dit product, hiervan, ervan, hierin, =this, =these, that product, the product, =ca, =ceci, =cela, ce produit, cet aliment, le produit, en manger, en prendre, =das, =dies, =dieses, =diese, =davon, darin, das produkt",
        " ${Questions.plain(typed)} ",
    ) && !Questions.hits("deze week, deze maand, dit weekend, dit jaar, this week, this month, this weekend, this year, diese woche, dieses jahr, diesen monat", " ${Questions.plain(typed)} ")

    /** What is left once the words that every such question has are gone. */
    private fun thing(plain: String): String = plain.split(' ').filter { it.length > 1 && it !in COMMON && !it.all(Char::isDigit) }.joinToString(" ")

    private fun amountOf(thing: String): Boolean = nutrient(thing) != null || extra(thing) != null

    fun allergen(thing: String): Allergen? = find(ALLERGENS, thing)

    fun nutrient(thing: String): Nutrient? = find(NUTRIENTS, thing)

    fun extra(thing: String): Extra? = find(EXTRAS, thing)

    internal fun certified(typed: String): Certified? {
        val text = " ${Questions.plain(typed)} "
        return if (Questions.hits("halal", text)) Certified.Halal else if (Questions.hits("koosjer, kosher, casher, koscher", text)) Certified.Kosher else null
    }

    internal fun diet(typed: String): Diet? {
        val text = " ${Questions.plain(typed)} "
        val vegan = Questions.hits("vegan, plantaardig, plant based, vegetal, pflanzlich", text)
        val vegetarian = Questions.hits("vegetar, veggie, =vega", text)
        return if (vegan == vegetarian) null else if (vegan) Diet.Vegan else Diet.Vegetarian
    }

    private fun <V> find(words: List<Pair<V, String>>, thing: String): V? = if (thing.isEmpty()) null else words.firstOrNull { Questions.hits(it.second, " $thing ") }?.first

    private val AMOUNT = Regex("(\\d+(?:[.,]\\d+)?)\\s*(gram|grams|gramm|grammes|gr|g|ml|liter|litre|kilo|kg|l)\\b")
    private val BIG = setOf("liter", "litre", "kilo", "kg", "l")
    private val PORTIONS = Regex("\\b(\\d+) (?:porti|stuk|piece|serving|blik|can|glas|glass|verre|canette|tranche|snee|slice|dose|scheibe)")

    private val ALLERGENS = listOf(
        Allergen.Gluten to "gluten, tarwe, wheat, =ble, froment, weizen, rogge, gerst, barley, orge, gerste, spelt",
        Allergen.Peanut to "pinda, peanut, arachide, cacahuet, erdnuss, erdnuss",
        Allergen.Milk to "melk, lactose, laktose, milk, dairy, zuivel, =lait, laitier, milch",
        Allergen.Egg to "=ei, eieren, eitje, =egg, =eggs, =oeuf, =oeufs, =uf, =ufs, =eier",
        Allergen.Nuts to "noten, =noot, hazelno, amandel, walno, cashew, =nut, =nuts, hazelnut, almond, walnut, noisette, amande, =noix, fruits a coque, nusse, haselnuss, mandel, walnuss",
        Allergen.Soy to "soja, =soy, =soya",
        Allergen.Crustaceans to "schaaldier, garna, garnal, krab, kreeft, crustace, shrimp, prawn, crab, lobster, crevette, crabe, homard, krebs, garnele, hummer",
        Allergen.Molluscs to "weekdier, mossel, oester, inktvis, mollus, mussel, oyster, squid, moule, huitre, calamar, weichtier, muschel, auster, tintenfisch, schelpdier, shellfish",
        Allergen.Fish to "=vis, =fish, poisson, =fisch, zalm, tonijn, salmon, tuna, saumon, =thon, lachs, thunfisch",
        Allergen.Sesame to "sesam",
        Allergen.Mustard to "mosterd, mustard, moutarde, =senf",
        Allergen.Celery to "selder, celery, celeri, sellerie",
        Allergen.Lupin to "lupin",
        Allergen.Sulphites to "sulfiet, sulphit, sulfit",
    )

    private val NUTRIENTS = listOf(
        Nutrient.SaturatedFat to "verzadigd, saturat, sature, gesattigt",
        Nutrient.Sugar to "suiker, sugar, sucre, zucker",
        Nutrient.Protein to "eiwit, protein, proteine, eiweiss",
        Nutrient.Fiber to "vezel, fibre, fiber, ballaststoff",
        Nutrient.Carbs to "koolhydra, =carb, =carbs, carbohydrat, glucide, kohlenhydrat",
        Nutrient.Fat to "=vet, =vetten, =fat, =fats, lipide, =gras, graisse, =fett, =fette",
        Nutrient.Energy to "calorie, =kcal, kalorie, energie, energy",
        Nutrient.Calcium to "calcium, kalzium",
        Nutrient.Iron to "ijzer, =iron, =fer, =eisen",
        Nutrient.Magnesium to "magnesium",
        Nutrient.Potassium to "kalium, potassium",
        Nutrient.Zinc to "=zink, =zinc",
    )

    private val EXTRAS = listOf(
        Extra.Salt to "=zout, =salt, =sel, =salz, natrium, sodium",
        Extra.Caffeine to "cafein, caffein, koffein",
        Extra.Alcohol to "alcohol, alcool, alkohol",
        Extra.Taurine to "taurin",
        Extra.Omega3 to "omega 3",
        Extra.Cholesterol to "cholester",
    )

    private val COMMON = (
        "is er dit deze dat die het een de in van op om te en of ook wel niet geen nog echt eigenlijk zit zitten bevat hier hierin daar daarin erin ervan hiervan product veel weinig heel erg mag kan zou moet ik je mij mijn voor bij als hoe hoeveel wat welk welke " +
            "eten drinken goed slecht gezond ongezond gram ml stukje vandaag morgen nu portie zeker iets " +
            "does do this that these it the an of in to for and or any is are there have has much many how what which can may should could would eat drink good bad healthy unhealthy product contain contains lot some really still me my today tomorrow now something amount be " +
            "est ce que qu il elle ca cela ceci cet cette ces du des la le les un une dans dedans contient contenir produit je puis peux dois manger boire bon bonne mauvais sain combien quel quelle quels quelles beaucoup trop pas pour mon ma mes aujourd hui demain se trouve en il ya quoi " +
            "ist sind da das dies dieses diese drin darin enthalt enthalten viel wenig wie was welche welcher ich darf kann soll konnte essen trinken gut schlecht gesund ungesund produkt der die ein eine einen von fur mit auch noch heute jetzt denn etwas davon menge ware"
        ).split(' ').toSet()
}
