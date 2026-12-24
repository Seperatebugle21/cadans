package app.cadans.android

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import app.cadans.android.ui.Route
import app.cadans.app.RecipeTrouble
import app.cadans.text.T
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A recipe from a page on the internet, or from ingredients that somebody pasted. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class RecipeLinkTest : AppTest() {
    private var status = 200
    private var page = ""

    private val app = Harness(
        "nl",
        engine = MockEngine { respond(page, HttpStatusCode.fromValue(status), headersOf(HttpHeaders.ContentType, "text/html; charset=utf-8")) },
    ).apply { fill() }
    private val t = app.core.texts()

    @Test
    fun aLinkBecomesARecipeWithItsEnergy() {
        page = """<html lang="nl"><head><script type="application/ld+json">{"@type":"Recipe","name":"Pannenkoeken van oma","recipeYield":"4 personen",
            "recipeIngredient":["250 g bloem","2 eieren","5 dl volle melk","2 zwevende blorkjes","snufje zout","peper","boter om te bakken"],"nutrition":{"calories":"340 kcal"}}</script></head><body></body></html>"""
        app.show(Route.Recipes)
        shoot("recipes-link")
        tap(t[T.RecipeLink_Title])
        shoot("recipe-link")
        type(t[T.RecipeLink_Field], "https://voorbeeld.be/pannenkoeken")
        tap(t[T.RecipeLink_Read])
        see(t[T.RecipeLink_Done])
        shoot("recipe-link-read")
        reach(hasText(t.with(T.RecipeLink_Check, "boter om te bakken")))
        reach(hasText(t.with(T.RecipeLink_Left, "peper")))
        reach(hasText(t.with(T.RecipeLink_Kcal, t.kcal(340.0))))
        shoot("recipe-link-below")
        // What the app does not know, somebody chooses.
        reach(hasText("2 zwevende blorkjes"))
        tap("2 zwevende blorkjes")
        see(t[T.RecentFoods])
        shoot("recipe-link-choose")
        ui.onAllNodesWithContentDescription(t[T.Back]).onLast().performClick()
        tap(t[T.Save])
        val saved = app.core.nutrition.recipes().first { it.name == "Pannenkoeken van oma" }
        assertEquals("https://voorbeeld.be/pannenkoeken", saved.link)
        assertEquals(4.0, saved.servings)
        assertEquals(listOf(250.0, 100.0), saved.ingredients.take(2).map { it.grams })
    }

    @Test
    fun whenASiteRefusesTheIngredientsCanBePasted() {
        status = 403
        app.show(Route.RecipeEditor(link = true))
        type(t[T.RecipeLink_Field], "https://voorbeeld.be/pannenkoeken")
        tap(t[T.RecipeLink_Read])
        see(t.of(RecipeTrouble.Refused))
        shoot("recipe-link-refused")
        type(t[T.RecipeLink_Field], "250 g bloem\n2 eieren\n5 dl melk")
        tap(t[T.RecipeLink_Read])
        see(t[T.RecipeLink_NoServings])
        type(t[T.NameLabel], "Pannenkoeken")
        // The app took the wrong food, so somebody chooses another one.
        reach(hasText("250 g bloem"))
        ui.onNode(hasText("250 g bloem") and hasClickAction()).performClick()
        see(t[T.RecipeLink_Other])
        shoot("recipe-link-other")
        tap(t[T.RecipeLink_Other])
        see(t[T.RecentFoods])
        ui.onAllNodesWithContentDescription(t[T.Back]).onLast().performClick()
        tap(t[T.Save])
        assertTrue(app.core.nutrition.recipes().any { it.name == "Pannenkoeken" && it.link == null && it.ingredients.size == 3 })
    }
}
