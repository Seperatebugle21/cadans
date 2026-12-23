package app.cadans.android

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import app.cadans.android.ui.CadansTheme
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.food.FoodForm
import app.cadans.android.ui.food.LabelDialog
import app.cadans.android.ui.food.TypedFood
import app.cadans.model.Nutrient
import app.cadans.model.Nutrients
import app.cadans.nutrition.LabelReading
import app.cadans.text.T
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class LabelPhotoTest : AppTest() {
    private fun Harness.draw(theme: String = "light", content: @Composable () -> Unit) {
        val t = core.texts()
        ui.setContent { CompositionLocalProvider(LocalCore provides core, LocalTexts provides t) { CadansTheme(theme) { content() } } }
    }

    private fun form(reading: LabelReading, then: Harness.(() -> TypedFood?) -> Unit) {
        val app = Harness("nl")
        val t = app.core.texts()
        var saved: TypedFood? = null
        app.draw {
            FoodForm(t[T.CreateFood], "5400141000009", full = true, onDismiss = { }, label = { _, read -> androidx.compose.material3.TextButton({ read(reading) }) { Text("photo") } }) { saved = it }
        }
        type(t[T.NameLabel], "Muesli")
        reach(hasText(t[T.Label_Title]))
        tap(t[T.Label_Title])
        tap("photo")
        app.then { saved }
    }

    @Test
    fun aPhotoOfTheLabelFillsInTheValues() = form(
        LabelReading(Nutrients(mapOf(Nutrient.Energy to 368.0, Nutrient.Fat to 6.25, Nutrient.Carbs to 62.0, Nutrient.Protein to 11.0, Nutrient.Sodium to 20.0)), sure = true),
    ) { saved ->
        val t = core.texts()
        see(t[T.Label_Sure])
        see(t[T.Label_Salt])
        shoot("label-filled")
        reach(hasText("6,25"))
        ui.onNodeWithText("6,25").assertIsDisplayed()
        tap(t[T.Save])
        val food = assertNotNull(saved())
        assertEquals("Muesli", food.name)
        assertEquals(mapOf(Nutrient.Energy to 368.0, Nutrient.Fat to 6.25, Nutrient.Carbs to 62.0, Nutrient.Protein to 11.0, Nutrient.Sodium to 20.0), food.nutrients.amounts)
    }

    @Test
    fun aDoubtfulPhotoSaysThatEveryNumberHasToBeChecked() = form(LabelReading(Nutrients(mapOf(Nutrient.Energy to 368.0)), sure = false)) { see(core.texts()[T.Label_Unsure]) }

    @Test
    fun theCameraExplainsWhatToDo() {
        val app = Harness("nl")
        val t = app.core.texts()
        app.draw { LabelDialog({ }, { }) { _, _ -> } }
        ui.onNodeWithText(t[T.Label_Hint]).assertIsDisplayed()
        ui.onNodeWithText(t[T.Label_Privacy]).assertIsDisplayed()
        ui.onNodeWithText(t[T.Label_Choose]).assertIsDisplayed()
        shoot("label-photo")
    }
}
