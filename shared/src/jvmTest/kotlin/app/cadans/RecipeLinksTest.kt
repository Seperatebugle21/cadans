package app.cadans

import app.cadans.app.RecipeLinks
import app.cadans.app.RecipeRead
import app.cadans.app.RecipeTrouble
import app.cadans.nutrition.NutritionMath
import app.cadans.nutrition.RecipePage
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** From a link, or from pasted text, to a recipe with its energy. */
class RecipeLinksTest {
    private var asked: String? = null
    private var agent: String? = null

    private fun read(typed: String, page: String, status: HttpStatusCode = HttpStatusCode.OK, type: String = "text/html; charset=utf-8", bytes: ByteArray = page.encodeToByteArray()): RecipeRead {
        lateinit var read: RecipeRead
        val engine = MockEngine { request ->
            asked = request.url.toString()
            agent = request.headers[HttpHeaders.UserAgent]
            respond(bytes, status, headersOf(HttpHeaders.ContentType, type))
        }
        runTest { read = core(platform = TestPlatform(engine = engine).apply { lang = "nl" }).recipeLinks.read(typed) }
        return read
    }

    private fun ld(json: String, lang: String = "nl", body: String = "") = "<!DOCTYPE html><html lang=\"$lang\"><head><title>Pannenkoeken | Koken voor iedereen</title><script type=\"application/ld+json\">$json</script></head><body>$body</body></html>"

    private val pancakes = """"@type":"Recipe","name":"Pannenkoeken van oma","recipeYield":["4","4 personen"],"recipeIngredient":["250 g bloem","2 eieren","5 dl volle melk","snufje zout","boter om te bakken"],"nutrition":{"calories":"340 kcal"}"""

    @Test
    fun aPageForSearchEnginesGivesTheWholeRecipe() {
        val read = read("Kijk eens: http://www.voorbeeld.be/pannenkoeken?x=1", ld("""{"@context":"https://schema.org","@graph":[{"@type":"WebSite","name":"Koken"},{$pancakes}]}"""))
        assertEquals("https://www.voorbeeld.be/pannenkoeken?x=1", asked)
        assertEquals("Mozilla/5.0 (compatible; Cadans/1.0)", agent)
        assertNull(read.trouble)
        val draft = assertNotNull(read.draft)
        assertEquals("Pannenkoeken van oma", draft.name)
        assertEquals(4.0, draft.servings)
        assertEquals(340.0, draft.kcal)
        assertEquals("https://www.voorbeeld.be/pannenkoeken?x=1", draft.link)
        assertEquals(listOf("250 g bloem", "2 eieren", "5 dl volle melk"), draft.parts.take(3).map { it.text })
        assertTrue(draft.parts.take(3).none { it.check } && draft.parts.last().check, "How much butter goes in the pan is a guess")
        assertTrue(draft.missing.isEmpty())
        val book = core(platform = TestPlatform()).nutrition
        val saved = book.saveRecipe(null, draft.name!!, draft.parts.map { it.ingredient }, draft.servings!!, null, draft.link)
        assertEquals(draft.link, book.recipes().single().link)
        // 910 of the flour, 157 of the eggs, 314 of the milk and the butter, for four.
        assertEquals(365.0, NutritionMath.asFood(saved).let { it.per100g[app.cadans.model.Nutrient.Energy]!! * it.servingGrams!! / 100 }, 35.0)
    }

    @Test
    fun theFormsInWhichSitesDescribeARecipe() {
        val forms = mapOf(
            "a list of types" to """[{"@type":["Recipe","NewsArticle"],"name":"Soep","recipeYield":6,"recipeIngredient":["1 kg wortelen","2 ajuinen","1 l water"]}]""",
            "inside a page" to """{"@type":"WebPage","mainEntity":{"@type":"http://schema.org/Recipe","name":"Soep","recipeYield":"Voor 6 personen","recipeIngredient":["1 kg wortelen","2 ajuinen","1 l water"]}}""",
            "one text with lines" to """{"@type":"Recipe","name":"Soep","recipeYield":"6-8 porties","ingredients":"1 kg wortelen<br>2 ajuinen<br/>1 l water"}""",
            "a comma too many" to """{"@type":"Recipe","name":"Soep","recipeYield":"6","recipeIngredient":["1 kg wortelen","2 ajuinen","1 l water",],}""",
            "in a comment" to """<!-- {"@type":"Recipe","name":"Soep","recipeYield":"6","recipeIngredient":["1 kg wortelen","2 ajuinen","1 l water"]} -->""",
            "signs as words" to """{"@type":"Recipe","name":"Soep","recipeYield":"6 pers.","recipeIngredient":["1&nbsp;kg wortelen","2 &lt;b&gt;ajuinen&lt;/b&gt;","1 l&#32;water"]}""",
        )
        forms.forEach { (what, json) ->
            val recipe = assertNotNull(RecipePage.read(ld(json)), what)
            assertEquals("Soep", recipe.name, what)
            assertEquals(6.0, recipe.servings, what)
            assertEquals(listOf("1 kg wortelen", "2 ajuinen", "1 l water"), recipe.lines, what)
        }
        // A fault further on in the script does not cost the ingredients. The name then comes from the page.
        val torn = assertNotNull(RecipePage.read(ld("""{"@type":"Recipe","recipeIngredient":["1 kg wortelen","2 ajuinen"],"description":"Zegt "ja" tegen soep"}""")))
        assertEquals(listOf("1 kg wortelen", "2 ajuinen"), torn.lines)
        assertEquals("Pannenkoeken", torn.name)
    }

    @Test
    fun namesInThePageItselfWorkToo() {
        val page = """<html lang="fr-BE"><div itemscope itemtype="http://schema.org/Recipe"><h1 itemprop="name">Gâteau au chocolat</h1><meta itemprop="recipeYield" content="8 parts">
            <ul><li itemprop="recipeIngredient"><span>200 g</span> de <a href="/x">chocolat noir</a></li><li itemprop="recipeIngredient">4 &oelig;ufs</li><li itemprop='recipeIngredient'>100 g de sucre</li></ul></div></html>"""
        val recipe = assertNotNull(RecipePage.read(page))
        assertEquals(listOf("200 g de chocolat noir", "4 œufs", "100 g de sucre"), recipe.lines)
        assertEquals(listOf("Gâteau au chocolat", 8.0, "fr"), listOf(recipe.name, recipe.servings, recipe.language))
    }

    @Test
    fun withoutAnyFormTheListUnderTheHeadingIsRead() {
        fun page(heading: String, stop: String, vararg lines: String) = "<html><head><title>Lekker</title><style>p{}</style></head><body><nav><a>$heading</a><a>Over ons</a><a>Contact</a></nav><h1>Lekker</h1><h2>$heading</h2><ul>" +
            lines.joinToString("") { "<li>$it</li>" } + "</ul><h2>$stop</h2><ol><li>1. Meng alles.</li><li>2. Bak 20 minuten.</li></ol><script>var x='<li>9 eieren</li>'</script></body></html>"

        val cases = listOf(
            page("Ingrediënten", "Bereiding", "300 g rijst", "2 paprika's", "zout"), page("Ingredients", "Instructions", "2 cups rice", "1 onion", "salt"),
            page("Ingrédients", "Préparation", "300 g de riz", "2 tomates", "sel"), page("Zutaten für 4 Portionen", "Zubereitung", "300 g Reis", "2 Tomaten", "Salz"),
        )
        cases.forEach { assertEquals(3, RecipePage.read(it)?.lines?.size, it.take(200)) }
        assertEquals(4.0, RecipePage.read(cases.last())?.servings)
        // An amount and its food in two boxes belong together.
        assertEquals(listOf("300 g rijst", "2 paprika's"), RecipePage.read("<body><h3>Ingrediënten</h3><div>300 g</div><div>rijst</div><table><tr><td>2</td><td>paprika's</td></tr></table><h3>Werkwijze</h3></body>")?.lines)
        assertNull(RecipePage.read("<html><body><h1>Nieuws</h1><p>Ingrediënten worden duurder.</p><p>Dat zegt de bakker.</p></body></html>"))
    }

    @Test
    fun pastedIngredientsNeedNoInternet() {
        val whole = read("Tomatensoep\nVoor 4 personen\n\nIngrediënten\n- 1 kg tomaten\n- 1 ajuin\n- 1 l groentebouillon\n- peper en zout\n\nBereiding\nSnij 2 ajuinen en kook alles 20 minuten.", "")
        assertNull(asked)
        val draft = assertNotNull(whole.draft)
        assertEquals("Tomatensoep", draft.name)
        assertEquals(4.0, draft.servings)
        assertEquals(3, draft.parts.size)
        assertEquals(listOf("peper en zout"), draft.left)
        assertNull(draft.link)
        val bare = assertNotNull(read("200 g spaghetti\n100 g geraspte kaas\n3 zwevende blorkjes", "").draft)
        assertEquals(2, bare.parts.size)
        assertEquals(listOf("3 zwevende blorkjes"), bare.missing)
        assertNull(bare.servings)
        assertEquals(RecipeTrouble.Nothing, read("hallo daar", "").trouble)
        assertEquals(RecipeTrouble.Nothing, read("", "").trouble)
    }

    @Test
    fun whenItDoesNotWorkItSaysWhy() {
        val link = "https://voorbeeld.be/recept"
        assertEquals(RecipeTrouble.Gone, read(link, "", HttpStatusCode.NotFound).trouble)
        assertEquals(RecipeTrouble.Refused, read(link, "", HttpStatusCode.Forbidden).trouble)
        assertEquals(RecipeTrouble.Refused, read(link, "", HttpStatusCode.BadGateway).trouble)
        assertEquals(RecipeTrouble.Nothing, read(link, "<html><body>Hallo</body></html>").trouble)
        assertEquals(RecipeTrouble.Nothing, read(link, "x", type = "image/jpeg").trouble)
        runTest { assertEquals(RecipeTrouble.Offline, core(platform = TestPlatform(engine = MockEngine { throw IOException("no connection") })).recipeLinks.read(link).trouble) }
    }

    @Test
    fun aLinkIsRecognisedAndOldLettersAreRead() {
        assertEquals("https://dagelijksekost.be/gerechten/soep", RecipePage.link("dagelijksekost.be/gerechten/soep"))
        assertEquals("https://www.x.be/a", RecipePage.link("Lekker! (https://www.x.be/a)"))
        listOf("250 g bloem\n1/2 l melk", "soep", "1.5 dl/2 el", "").forEach { assertNull(RecipePage.link(it), it) }
        assertFalse(core().recipeLinks.isLink("2 eieren"))
        val old = "Crème brûlée – 5 €".toByteArray(charset("windows-1252"))
        assertEquals("Crème brûlée – 5 €", RecipeLinks.readWords(old, "iso-8859-1"))
        assertEquals("Crème brûlée – 5 €", RecipeLinks.readWords(old, null), "Without a word about it, what is no UTF-8 is the old kind")
        assertEquals("Crème", RecipeLinks.readWords("Crème".encodeToByteArray(), "utf-8"))
    }

    @Test
    fun aStrangePageDoesNotHurt() {
        val deep = "[".repeat(3000) + "]".repeat(3000)
        listOf("<", "<html", "<script type=\"application/ld+json\">", ld(deep), ld("""{"@type":"Recipe","recipeIngredient":[]}"""), "<div itemprop=\"recipeIngredient\">" + "<div>".repeat(5000), "itemprop=\"ingredients\"", "&#xFFFFFFFF;&#0;&;", "<title>")
            .forEach { RecipePage.read(it) }
        assertEquals("½ & 😀 é &onbekend;", RecipePage.decode("&frac12; &amp; &#128512; &eacute; &onbekend;"))
    }
}
