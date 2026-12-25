package app.cadans

import app.cadans.catalog.Catalog
import app.cadans.model.FoodSource
import app.cadans.model.Nutrient
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CatalogTest {
    private var lang = "nl"
    private val catalog = Catalog(catalogDriver("generic.db"), catalogDriver("off.db")) { lang }

    @Test
    fun commonFoodsAreFoundInEveryLanguageAndComeFirst() {
        for ((language, word, name) in listOf(Triple("nl", "ajuin", "Ajuin"), Triple("fr", "oignon", "Oignon"), Triple("de", "zwiebel", "Zwiebel"), Triple("en", "onion", "Onion"))) {
            lang = language
            val first = catalog.search(word).first()
            assertEquals(name, first.name)
            assertEquals(FoodSource.Generic, first.source)
        }
    }

    @Test
    fun whatSomebodyMeansComesFirst() {
        val expected = mapOf(
            "nl" to "kaas=Gouda, kip=Kippenborst, rauw, brood=Wit brood, ham=Gekookte ham, hesp=Gekookte ham, puree=Puree (aardappelpuree), aardappelpuree=Puree (aardappelpuree), appel=Appel, met schil, ei=Ei, rauw, " +
                "stoofvlees=Stoofvlees (stoverij), speculoos=Speculoos, frikandel=Frikandel, tomatensoep=Tomatensoep, soep=Pikant-zure soep, wafel=Wafel, kaaskroket=Kaaskroket",
            "fr" to "pomme=Pomme, avec peau, fromage=Emmental, carbonade=Carbonade flamande, moules=Moules, cuites, tarte aux pommes=Tarte aux pommes",
            "de" to "apfel=Apfel, mit Schale, kartoffelsalat=Kartoffelsalat (mit Brühe), brot=Weißbrot, schnitzel=Paniertes Schnitzel",
            "en" to "chips=Chips (fries), chicken=Chicken breast, raw, apple pie=Apple pie, bread=White bread",
        )
        val wrong = expected.flatMap { (language, pairs) ->
            lang = language
            Regex("([^=,]+)=(.+?)(?=, [^=,]+=|$)").findAll(pairs).mapNotNull { match ->
                val (typed, name) = match.destructured
                val found = catalog.search(typed.trim()).take(4).map { it.name }
                if (found.firstOrNull() == name) null else "$typed: $found"
            }
        }
        assertEquals(emptyList(), wrong)
    }

    @Test
    fun everyDishIsFoundByItsNameInEveryLanguage() {
        for (language in listOf("nl", "fr", "de", "en")) {
            lang = language
            val dishes = catalog.common().filter { it.code.startsWith("fndds") || it.code.startsWith("dish") }
            assertTrue(dishes.size > 600)
            for (dish in dishes.filterIndexed { at, _ -> at % 9 == 0 }) {
                assertTrue(catalog.search(dish.name).take(3).any { it.code == dish.code }, "$language: ${dish.name}")
                assertTrue(dish.servingGrams != null && dish.servingLabel != null, dish.name)
            }
        }
    }

    @Test
    fun accentsAndOperatorsInTheSearchDoNotMatter() {
        assertTrue(catalog.search("cote d'or").isNotEmpty())
        assertTrue(catalog.search("CÔTE D'OR").isNotEmpty())
        for (odd in listOf("\"", "a OR b", "NEAR/3", "*", "-", "'; DROP TABLE food;", "((")) catalog.search(odd)
        assertTrue(catalog.search("   ").isEmpty())
    }

    @Test
    fun barcodesAreFoundInTheFormatsScannersReport() {
        val food = assertNotNull(catalog.food("3274080005003"))
        assertEquals("Cristaline", food.brand)
        assertNull(catalog.food("0000000000000"))
        assertNull(catalog.food("abc"))
        assertTrue("0012345678905" in Catalog.variants("012345678905"))
    }

    @Test
    fun everyFoodHasMacrosAndNoImpossibleValues() {
        for (food in catalog.search("brood", 400) + catalog.search("kaas", 400) + catalog.search("choco", 400)) {
            val macros = Nutrient.macros.map { assertNotNull(food.per100g[it], "${food.name} misses $it") }
            assertTrue(macros[0] <= 920 && macros.drop(1).sum() <= 105.1, food.name)
        }
        assertTrue(catalog.foodCount() > 100_000)
    }

    @Test
    fun exerciseNamesFollowTheLanguage() {
        assertEquals("Bankdrukken", catalog.exercises().first { it.id == "barbell-bench-press-medium-grip" }.name)
        lang = "de"
        assertEquals("Bankdrücken", catalog.exercises().first { it.id == "barbell-bench-press-medium-grip" }.name)
        assertTrue(catalog.exercises().size > 2500)
        assertEquals(catalog.exercises().size, catalog.exercises().map { it.id }.toSet().size)
        assertEquals(catalog.exercises().size, catalog.exercises().map { it.name.lowercase() }.toSet().size)
        assertTrue(catalog.exercises().all { it.primary.isNotEmpty() })
    }

    @Test
    fun everyExerciseSaysHowItIsDoneInEveryLanguage() {
        val all = listOf("en", "nl", "fr", "de").map { language ->
            lang = language
            catalog.exercises().associate { it.id to assertNotNull(catalog.guide(it.id), "${it.name} in $language") }
        }
        for ((id, english) in all.first()) {
            val said = all.map { it.getValue(id) }
            assertEquals(4, said.map { it.how }.toSet().size, "$id says the same in two languages")
            assertTrue(said.all { it.how.length in 40..480 && it.watch.length in 15..220 }, "$id: ${english.how}")
            assertTrue(said.all { it.how.last() in ".!" && it.watch.last() in ".!" && "//" !in it.how }, id)
        }
        lang = "xx"
        assertEquals(all.first().values.first(), catalog.guide(all.first().keys.first()), "a language that is not there falls back on English")
        assertNull(catalog.guide("something-of-somebody"))
    }

    @Test
    fun theExplanationFitsTheWayAnExerciseIsDone() {
        lang = "en"
        fun how(name: String) = assertNotNull(catalog.guide(catalog.exercises().first { catalog.englishName(it.id) == name }.id)).how
        val row = how("Barbell Row")
        assertTrue(how("Paused Barbell Row").startsWith(row) && how("Paused Barbell Row").length > row.length)
        assertTrue(how("Push-Up") != row && how("Tree Pose") != row)
    }
}
