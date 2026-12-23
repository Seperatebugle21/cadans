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
}
