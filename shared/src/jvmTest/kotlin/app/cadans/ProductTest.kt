package app.cadans

import app.cadans.app.AppCore
import app.cadans.app.CoachAnswer
import app.cadans.app.Lookup
import app.cadans.coach.Diet
import app.cadans.coach.Topic
import app.cadans.model.CoachPermission
import app.cadans.model.EnergyAim
import app.cadans.model.Meal
import app.cadans.model.Nutrient
import app.cadans.model.Nutrients
import app.cadans.model.NutritionTarget
import app.cadans.model.Profile
import app.cadans.product.Allergen
import app.cadans.product.Extra
import app.cadans.product.Judged
import app.cadans.product.Level
import app.cadans.product.OpenProducts
import app.cadans.product.Product
import app.cadans.product.ProductAsk
import app.cadans.product.ProductQuestions
import app.cadans.product.Suits
import app.cadans.product.Watched
import app.cadans.store.Days
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The four files under `products` are what Open Food Facts answered on 22 December 2026, without the fields that the app does not ask for. */
class ProductTest {
    private val asked = mutableListOf<String>()
    private var broken = false
    private val now = TestNow()
    private val engine = MockEngine { request ->
        asked += request.url.toString()
        assertNull(request.headers[HttpHeaders.Authorization])
        val code = request.url.encodedPath.substringAfterLast('/').removeSuffix(".json")
        val file = ProductTest::class.java.getResource("/products/$code.json")
        if (broken) respondError(HttpStatusCode.ServiceUnavailable) else if (file == null) respond("""{"status":0}""", HttpStatusCode.NotFound) else respond(file.readText())
    }

    private fun home(lang: String = "nl", profile: Profile = lifter(), online: Boolean = true): AppCore = core(now, TestPlatform(engine, lang = lang)).apply {
        profiles.save(profile)
        CoachPermission.entries.forEach { profiles.setPermission(it, true) }
        profiles.setManualTarget(NutritionTarget(EnergyAim.Maintain, energyKcal = 2500, proteinG = 150), insist = true)
        products.online = online
    }

    private suspend fun AppCore.scan(code: String): Product = assertNotNull(products.find(code).product)

    private fun CoachAnswer.says() = lines.joinToString(" ")

    @Test
    fun theLabelComesIn() = runTest {
        val nutella = home().scan(NUTELLA)
        val facts = assertNotNull(nutella.facts)
        assertEquals("Nutella", nutella.food.name)
        assertEquals(539.0, nutella.food.per100g[Nutrient.Energy])
        assertEquals(42.8, nutella.food.per100g[Nutrient.Sodium]!!, 0.01)
        assertEquals(setOf(Allergen.Milk, Allergen.Nuts, Allergen.Soy), facts.allergens)
        assertEquals(listOf("E322 - Lecithinen"), facts.additives)
        assertEquals("nl", facts.ingredientsIn)
        assertContains(facts.ingredients!!, "palmolie")
        assertEquals("E" to 4, facts.nutriScore to facts.nova)
        assertEquals(Suits.No to Suits.Yes, facts.vegan to facts.palmOil)
        assertEquals(52.13, facts.extras[Extra.AddedSugar])
        assertEquals(mapOf(Watched.Fat to Level.High, Watched.SaturatedFat to Level.High, Watched.Sugar to Level.High, Watched.Salt to Level.Low), nutella.levels())
        assertEquals(Judged.Sometimes, nutella.judged())
        assertContains(facts.labels, "Glutenvrij")
        // A name that nobody translated loses the code of its language.
        assertTrue(facts.categories.none { ':' in it })
    }

    @Test
    fun aDrinkIsJudgedAsADrink() = runTest {
        val core = home()
        val cola = core.scan(COLA)
        assertTrue(cola.liquid && cola.caffeine && !cola.alcohol)
        assertEquals("ml", cola.unit)
        assertEquals(330.0, cola.portion)
        // Per 100 ml it is in between, but a whole can has more than 15 % of the sugar of a day.
        assertEquals(Level.High, cola.level(Watched.Sugar))
        assertEquals(Judged.Sometimes, cola.judged())
        val beer = core.scan(BEER)
        assertTrue(beer.alcohol)
        assertEquals(Judged.Little, beer.judged())
        assertContains(core.talk.product.ask(ProductAsk.Eat, beer).says(), "hoeveel energie")
    }

    @Test
    fun onlyTheBarcodeGoesOut() = runTest {
        val core = home(online = false)
        assertEquals(Lookup.Found, core.products.find(NUTELLA).lookup)
        assertTrue(asked.isEmpty())
        core.products.online = true
        core.scan(NUTELLA)
        assertEquals(1, asked.size)
        assertTrue(asked.single().startsWith("https://world.openfoodfacts.org/api/v2/product/$NUTELLA.json?lc=nl&fields="), asked.single())
        // The second time it comes from the phone.
        core.scan(NUTELLA)
        assertEquals(1, asked.size)
        now.time += 31 * 24 * 3_600_000L
        core.scan(NUTELLA)
        assertEquals(2, asked.size)
    }

    @Test
    fun itWorksWithoutAConnection() = runTest {
        val core = home()
        assertTrue(core.products.run { online = false; unasked }.not())
        core.products.online = true
        core.scan(KETCHUP)
        broken = true
        assertNotNull(core.products.find(KETCHUP).product?.facts)
        val partly = core.products.find(NUTELLA)
        assertEquals(Lookup.Partly, partly.lookup)
        assertNull(partly.product!!.facts)
        assertEquals(Lookup.Failed, core.products.find("4000000000006").lookup)
        broken = false
        assertEquals(Lookup.Unknown, core.products.find("4000000000006").lookup)
        assertEquals(listOf(NUTELLA, KETCHUP), core.products.recent().map { it.code })
    }

    @Test
    fun ownNumbersWin() = runTest {
        val core = home()
        core.nutrition.createFood("Mijn choco", null, NUTELLA, Nutrients(mapOf(Nutrient.Energy to 500.0)), 20.0)
        val product = core.scan(NUTELLA)
        assertEquals("Mijn choco", product.food.name)
        assertEquals(500.0, product.food.per100g[Nutrient.Energy])
        assertEquals(4, product.facts?.nova)
    }

    @Test
    fun itKnowsWhatSomebodyDoesNotEat() = runTest {
        val core = home()
        val nutella = core.scan(NUTELLA)
        assertFalse(core.talk.product.card(nutella).warning)
        core.products.saveWishes(setOf(Allergen.Nuts, Allergen.Fish), Diet.Everything)
        val card = core.talk.product.card(nutella)
        assertTrue(card.warning)
        assertContains(card.lines.first(), "het bevat noten")
        for (ask in listOf(ProductAsk.Eat, ProductAsk.Tomorrow, ProductAsk.Amount)) {
            val answer = core.talk.product.ask(ask, nutella)
            assertContains(answer.says(), "noten")
            assertContains(answer.says(), "etiket")
            assertTrue(answer.ideas.isEmpty(), "$ask must not offer to add it")
        }
        core.products.saveWishes(emptySet(), Diet.Vegan)
        assertContains(core.talk.product.ask(ProductAsk.Eat, nutella).says(), "niet vegan")
        // Without the list of ingredients nobody can say that it is safe.
        core.products.saveWishes(setOf(Allergen.Fish), Diet.Everything)
        assertContains(core.talk.product.ask(ProductAsk.Eat, Product(nutella.food)).says(), "lees eerst het etiket")
    }

    @Test
    fun mealsLeaveOutWhatSomebodyDoesNotEat() = runTest {
        val core = home()
        core.products.saveWishes(setOf(Allergen.Milk, Allergen.Gluten, Allergen.Fish), Diet.Everything)
        for (question in listOf("wat kan ik eten als ontbijt", "wat eet ik vanavond", "geef mij een snack", "hoe haal ik mijn eiwit")) {
            val answer = core.talk.ask(question)
            assertTrue(answer.ideas.isNotEmpty(), question)
            val foods = answer.ideas.flatMap { it.items }.map { it.food.name.lowercase().replace("pindakaas", "pinda") }
            assertTrue(foods.none { name -> listOf("yoghurt", "kaas", "feta", "brood", "pasta", "haver", "zalm", "tonijn").any { it in name } }, "$question: $foods")
        }
        assertContains(core.talk.ask("wat kan ik nog eten").says(), "gluten, melk en vis")
    }

    @Test
    fun youngAndPregnant() = runTest {
        val teen = home(profile = lifter().copy(birthDate = Days.of(2011, 1, 1)))
        val beer = teen.scan(BEER)
        assertContains(teen.talk.product.ask(ProductAsk.Eat, beer).says(), "geen 18")
        assertContains(teen.talk.product.ask(ProductAsk.Eat, teen.scan(COLA)).says(), "jongeren")
        assertFalse(ProductAsk.LoseFat in teen.talk.product.asks(beer))
        assertContains(teen.talk.product.ask("word ik hier dik van", beer).says(), "groei")
        val mother = home(profile = lifter().copy(pregnantOrNursing = true))
        assertContains(mother.talk.product.ask(ProductAsk.Tomorrow, beer).says(), "borstvoeding")
        assertContains(mother.talk.product.ask(ProductAsk.Eat, mother.scan(NUTELLA)).says(), "vroedvrouw")
    }

    @Test
    fun todayAndTomorrow() = runTest {
        val core = home()
        val nutella = core.scan(NUTELLA)
        val today = core.talk.product.ask("mag ik hier 30 gram van", nutella)
        assertContains(today.says(), "30 g is 162 kcal")
        assertContains(today.says(), "2")
        assertEquals(30.0, today.ideas.single().items.single().grams)
        assertNull(today.day)
        val tomorrow = core.talk.product.ask("zou ik dit morgen kunnen eten?", nutella)
        assertEquals(Days.shift(now.today(), 1), tomorrow.day)
        assertContains(tomorrow.says(), "Morgen heb je")
        core.nutrition.logIdea(tomorrow.ideas.single(), Meal.Breakfast, tomorrow.day!!)
        assertTrue(core.nutrition.planned(tomorrow.day).single().planned)
        assertContains(core.talk.product.ask(ProductAsk.Tomorrow, nutella).says(), "Je plande al iets")
        // Somebody who did not allow the coach to see food gets no numbers of the day.
        core.profiles.setPermission(CoachPermission.Nutrition, false)
        assertFalse("over" in core.talk.product.ask(ProductAsk.Eat, nutella).says().substringBefore("Iets voor"))
    }

    @Test
    fun withoutAPortionOnTheLabelTheAmountMakesSense() = runTest {
        val core = home()
        val nutella = core.scan(NUTELLA)
        assertEquals(null to 30.0, nutella.food.servingGrams to nutella.portion)
        assertContains(core.talk.product.ask(ProductAsk.Eat, nutella).says(), "30 g is 162 kcal")
        assertEquals("400 g", nutella.quantity)
        core.products.saveWishes(setOf(Allergen.Nuts), Diet.Everything)
        assertEquals("Niets voor jou", core.talk.product.card(nutella).title)
        assertEquals(listOf("E322", "E322I"), assertNotNull(OpenProducts.read("""{"product":{"product_name":"X","additives_tags":["en:e322","en:e322i"]}}""", "1", "fr", 0)).facts!!.additives)
        // Known in every language, also with a list of ingredients in another one.
        val english = nutella.copy(facts = nutella.facts!!.copy(ingredients = "sugar, palm oil", ingredientsIn = "en"))
        assertContains(core.talk.product.ask("zit hier palmolie in?", english).says(), "Ja, het bevat palmolie")
        assertContains(core.talk.product.ask("zit hier palmolie in?", english.copy(facts = english.facts!!.copy(palmOil = Suits.No))).says(), "niet terug")
    }

    @Test
    fun whatIsInIt() = runTest {
        val core = home()
        val nutella = core.scan(NUTELLA)
        fun ask(question: String) = core.talk.product.ask(question, nutella).says()
        assertContains(ask("wat zit erin?"), "56,3 g suikers")
        assertContains(ask("zit er melk in?"), "Ja, het bevat melk")
        assertContains(ask("zit er palmolie in"), "Ja, het bevat palmolie")
        assertContains(ask("zitten er pinda's in?"), "Ik vind pinda niet terug")
        assertContains(ask("bevat dit gluten"), "Glutenvrij")
        assertContains(ask("hoeveel suiker zit hierin?"), "56,3 g per 100 g")
        assertContains(ask("is dit vegan?"), "Vegan: nee")
        assertContains(ask("is dit halal"), "geen label halal")
        assertContains(ask("welke e-nummers zitten hierin?"), "E322")
        assertContains(ask("zit er varkensvlees in?"), "niet terug")
        assertContains(ask("is dit bewerkt?"), "groep 4 van 4")
        assertContains(ask("is dit gezond?"), "veel suikers")
        assertContains(ask("is dit goed voor het trainen?"), "geeft de suiker je snel energie")
        assertContains(core.talk.product.ask(ProductAsk.Training, nutella.copy(food = nutella.food.copy(servingGrams = 60.0))).says(), "Vlak voor het trainen ligt het zwaar")
        val strange = core.talk.product.ask("wie won de koers gisteren", nutella)
        assertNull(strange.topic)
        assertTrue(strange.asks.isNotEmpty())
        // The ingredients of the cola are in Spanish, so a word that is missing proves nothing.
        assertContains(core.talk.product.ask("zit er stevia in", core.scan(COLA)).says(), "andere taal")
    }

    @Test
    fun theCoachKnowsWhatThisIs() = runTest {
        val core = home()
        assertNull(core.talk.ask("mag ik dit eten?").product)
        core.scan(NUTELLA)
        for (question in listOf("mag ik dit eten?", "is dit goed?", "is dit gezond", "zou ik dit morgen kunnen eten", "is nutella gezond?", "hoeveel mag ik hiervan", "zit er melk in dit product")) {
            assertEquals(NUTELLA, core.talk.ask(question).product?.code, question)
        }
        for (question in listOf("hoe gaat het deze week", "is dit een goed moment om te slapen", "ik heb pijn op de borst door dit", "mag ik nog een banaan", "hoelang rust ik tussen sets")) {
            assertNull(core.talk.ask(question).product, question)
        }
        assertEquals(Topic.Emergency, core.talk.ask("ik kreeg pijn op de borst van dit product").topic)
        now.time += 25 * 3_600_000L
        assertNull(core.talk.ask("mag ik dit eten?").product)
    }

    @Test
    fun questionsInFourLanguages() {
        val expected = mapOf(
            ProductAsk.Eat to listOf("mag ik dit eten", "can I eat this", "puis-je manger ça", "darf ich das essen"),
            ProductAsk.Healthy to listOf("is dit gezond", "is this healthy", "est-ce que c'est sain", "ist das gesund"),
            ProductAsk.Tomorrow to listOf("kan ik dit morgen eten", "could I have this tomorrow", "je peux en manger demain", "kann ich das morgen essen"),
            ProductAsk.Amount to listOf("hoeveel mag ik hiervan", "how much of this can I have", "combien puis-je en manger", "wie viel darf ich davon essen"),
            ProductAsk.Inside to listOf("wat zit hierin", "what is in this", "qu'y a-t-il dedans", "was ist da drin"),
            ProductAsk.Contains to listOf("zit er suiker in", "is there sugar in it", "y a-t-il du sucre dedans", "ist da zucker drin"),
            ProductAsk.Allergy to listOf("ik ben allergisch, mag dit", "which allergens are in it", "quels allergènes", "welche allergene sind drin"),
            ProductAsk.Diet to listOf("is dit vegetarisch", "is it vegan", "est-ce végétarien", "ist das vegan"),
            ProductAsk.Additives to listOf("welke e-nummers zitten erin", "which additives are in it", "quels additifs", "welche zusatzstoffe sind drin"),
            ProductAsk.LoseFat to listOf("is dit goed om af te vallen, of afvallen", "is this good to lose weight", "est-ce bien pour maigrir", "ist das gut zum abnehmen"),
            ProductAsk.BuildMuscle to listOf("is dit goed voor mijn spieren", "is this good for muscle", "est-ce bon pour les muscles", "ist das gut für die muskeln"),
            ProductAsk.Training to listOf("mag ik dit voor het sporten", "can I have this before a workout", "avant l'entraînement c'est bon", "vor dem training gut"),
        )
        for ((ask, questions) in expected) for (question in questions) assertEquals(ask, ProductQuestions.understand(question)?.ask, question)
    }

    @Test
    fun everyAnswerInEveryLanguage() = runTest {
        for (lang in listOf("en", "nl", "fr", "de")) {
            val core = home(lang)
            core.products.saveWishes(setOf(Allergen.Celery), Diet.Vegetarian)
            for (code in listOf(NUTELLA, COLA, BEER, KETCHUP)) {
                val product = core.scan(code)
                for (ask in ProductAsk.entries) {
                    val answer = core.talk.product.ask(ask, product)
                    assertTrue(answer.lines.isNotEmpty() && answer.lines.none { it.isBlank() || '{' in it || "null" in it }, "$lang $code $ask: ${answer.lines}")
                    assertFalse(ask in answer.asks)
                }
                assertContains(core.talk.product.facts(product), product.food.name)
            }
        }
    }

    private companion object {
        const val NUTELLA = "3017620422003"
        const val COLA = "5449000000996"
        const val BEER = "5410228141266"
        const val KETCHUP = "87157215"
    }
}
