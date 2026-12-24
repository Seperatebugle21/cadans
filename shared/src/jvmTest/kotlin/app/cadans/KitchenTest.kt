package app.cadans

import app.cadans.catalog.Catalog
import app.cadans.nutrition.Kitchen
import app.cadans.nutrition.LineState
import app.cadans.nutrition.RecipeLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The lines of a recipe, in the ways in which people write them in four languages. */
class KitchenTest {
    private val catalog = Catalog(catalogDriver("generic.db"), catalogDriver("off.db")) { "en" }
    private val kitchen = Kitchen(catalog.kitchen(), catalog::common) { catalog.search(it) }

    private fun read(line: String, language: String): RecipeLine = assertNotNull(kitchen.read(line, language), line)

    /** Each line with what it is and what it weighs. */
    private fun check(language: String, vararg lines: Triple<String, String, Double>) = lines.forEach { (line, food, grams) ->
        val read = read(line, language)
        assertTrue(food.lowercase() in read.food?.name.orEmpty().lowercase(), "$line is ${read.food?.name}")
        assertEquals(grams, read.grams!!, maxOf(1.0, grams * .06), line)
    }

    @Test
    fun dutchLinesGiveTheFoodAndItsWeight() = check(
        "nl",
        Triple("250 g bloem", "flour", 250.0), Triple("2 eieren", "egg", 100.0), Triple("1 ei + 1 eidooier", "egg", 50.0), Triple("2 dl melk", "milk", 206.0), Triple("½ l volle melk", "milk", 515.0), Triple("1 el olijfolie", "olive oil", 13.8),
        Triple("2 teentjes look, geperst", "garlic", 8.0), Triple("1 grote ajuin", "onion", 137.0), Triple("snufje zout", "salt", .4), Triple("1 blik tomatenblokjes (400 g)", "tomato", 400.0), Triple("2 kipfilets (à 150 g)", "chicken", 300.0),
        Triple("400 g kikkererwten uit blik, uitgelekt", "chickpea", 400.0), Triple("sap van een halve citroen", "lemon juice", 17.5), Triple("2 limoenpartjes", "lime", 12.0), Triple("klontje boter", "butter", 10.0), Triple("1,5 kg mosselen", "mussel", 450.0),
    )

    @Test
    fun englishLinesGiveTheFoodAndItsWeight() = check(
        "en",
        Triple("1 1/2 cups all-purpose flour", "flour", 200.0), Triple("1/2 cup unsalted butter, softened", "butter", 113.0), Triple("2 cloves garlic, minced", "garlic", 8.0), Triple("1 (15 ounce) can black beans, drained", "bean", 255.0),
        Triple("1 lb. salmon", "salmon", 453.6), Triple("4 skinless, boneless chicken breast halves", "chicken", 600.0), Triple("2 lime slices", "lime", 12.0), Triple("juice and zest of 1 lemon", "lemon juice", 35.0), Triple("1-2 tbsp honey", "honey", 32.0),
    )

    @Test
    fun frenchLinesGiveTheFoodAndItsWeight() = check(
        "fr",
        Triple("200 g de farine", "flour", 200.0), Triple("3 œufs", "egg", 150.0), Triple("2 c. à soupe d'huile d'olive", "olive oil", 27.6), Triple("25 cl de lait", "milk", 257.0), Triple("le jus d'un citron", "lemon juice", 35.0),
        Triple("1 gousse d'ail", "garlic", 4.0), Triple("1/2 botte de ciboulette", "chives", 12.5), Triple("2 filets de cabillaud", "cod", 300.0),
    )

    @Test
    fun germanLinesGiveTheFoodAndItsWeight() = check(
        "de",
        Triple("250 g Mehl", "flour", 250.0), Triple("2 Ei(er)", "egg", 100.0), Triple("0,5 Liter Milch", "milk", 515.0), Triple("1 gestr. TL Salz", "salt", 6.0), Triple("1 kl. Dose/n Mais", "corn", 285.0), Triple("Saft einer halben Zitrone", "lemon juice", 17.5),
        Triple("1 Pkt. Puddingpulver, Vanille", "cornstarch", 37.0), Triple("1 Bund Frühlingszwiebel(n)", "spring onion", 100.0),
    )

    @Test
    fun whatTheAppHasToGuessIsMarked() {
        assertEquals(LineState.Sure, read("250 g bloem", "nl").state)
        // Without an amount, and a product that differs from shop to shop.
        assertEquals(LineState.Check, read("olijfolie", "nl").state)
        assertEquals(LineState.Check, read("1 rol bladerdeeg", "nl").state)
        assertEquals(LineState.Nothing, read("peper en zout", "nl").state)
        assertEquals(LineState.Nothing, read("Salt and pepper, to taste", "en").state)
        read("3 zwevende blorkjes", "nl").let {
            assertEquals(LineState.Unknown, it.state)
            assertNull(it.food)
        }
    }

    @Test
    fun aHeadingBetweenTheLinesIsNoIngredient() {
        listOf("Voor de saus:" to "nl", "For the dressing:" to "en", "Pour la pâte :" to "fr", "Für den Teig:" to "de", "" to "nl").forEach { (line, language) -> assertNull(kitchen.read(line, language), line) }
        assertEquals(3, kitchen.read(listOf("Beslag:", "2 eieren", "1 ei + 1 eidooier"), "nl").size)
    }

    @Test
    fun theLanguageComesFromTheLinesWhenThePageIsWrongAboutIt() {
        val lines = listOf("250 g bloem", "2 eieren", "1 snufje zout", "5 dl melk")
        assertEquals("nl", kitchen.language(lines))
        assertEquals("nl", kitchen.language(lines, "en"))
        assertEquals("fr", kitchen.language(listOf("200 g de farine", "3 œufs", "50 cl de lait"), "fr"))
        assertEquals("de", kitchen.language(listOf("250 g Mehl", "3 Eier", "500 ml Milch"), "it"))
    }
}
