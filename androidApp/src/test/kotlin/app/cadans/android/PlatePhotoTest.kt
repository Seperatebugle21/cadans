package app.cadans.android

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.Surface
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import app.cadans.android.platform.Lean
import app.cadans.android.platform.leanOf
import app.cadans.android.ui.CadansTheme
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.food.LocalPlateParts
import app.cadans.android.ui.food.PlateDialog
import app.cadans.android.ui.food.PlateParts
import app.cadans.android.ui.food.cut
import app.cadans.android.ui.food.middle
import app.cadans.home.Place
import app.cadans.model.Meal
import app.cadans.nutrition.PlateGuess
import app.cadans.nutrition.PlateItem
import app.cadans.nutrition.PlateShot
import app.cadans.text.T
import kotlinx.datetime.LocalDate
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The photo of a plate: the ring, what was found, and the diary. */
class PlatePhotoTest : AppTest() {
    private val day = LocalDate(2026, 12, 1)

    private fun photo(width: Int = 900, height: Int = 1200) = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { picture ->
        val canvas = Canvas(picture)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        fun circle(x: Float, y: Float, r: Float, color: String) = canvas.drawCircle(width * x, height / 2f + width * (y - 0.5f), width * r, paint.apply { this.color = Color.parseColor(color) })
        canvas.drawColor(Color.parseColor("#8A6B4F"))
        circle(0.5f, 0.5f, 0.44f, "#F4F1EA")
        circle(0.5f, 0.5f, 0.33f, "#FFFFFF")
        listOf(0.3f to 0.4f, 0.4f to 0.32f, 0.33f to 0.52f).forEach { (x, y) -> circle(x, y, 0.065f, "#E8C56A") }
        circle(0.64f, 0.42f, 0.11f, "#8C5230")
        listOf(0.5f to 0.68f, 0.56f to 0.64f, 0.6f to 0.7f, 0.66f to 0.65f).forEach { (x, y) -> circle(x, y, 0.045f, "#4F9A3E") }
    }

    private fun Harness.found(): List<PlateItem> {
        val foods = core.nutrition.plateFoods()

        fun food(name: String) = foods.first { it.food.name.startsWith(name) }.food
        return listOf(
            PlateItem(0, food("Aardappelen"), 210.0, 3, 0.34, 0.41),
            PlateItem(1, food("Biefstuk"), 160.0, 0, 0.64, 0.42, sure = false, others = listOf(PlateGuess(food("Kippenborst"), 150.0))),
            PlateItem(2, food("Broccoli"), 90.0, 0, 0.58, 0.67),
        )
    }

    private fun open(theme: String = "light", start: Bitmap? = null, lean: Lean? = Lean(0.1, PI / 2), answer: Harness.() -> List<PlateItem> = { found() }): Harness {
        val app = Harness("nl")
        val picture = photo()
        val parts = PlateParts(camera = { _, modifier -> Image(picture.asImageBitmap(), null, modifier, contentScale = ContentScale.Crop) }, lean = { lean }, look = { _, _, _ -> app.answer() }, start = start)
        ui.setContent {
            CompositionLocalProvider(LocalCore provides app.core, LocalTexts provides app.core.texts(), LocalPlateParts provides parts) {
                CadansTheme(theme, Place.Food) { PlateDialog(Meal.Dinner, { }) { app.core.nutrition.logPlate(it, Meal.Dinner, day) } }
            }
        }
        return app
    }

    @Test
    fun whatLiesOnThePlateGoesIntoTheDiaryAfterACheck() {
        val app = open(start = photo())
        val t = app.core.texts()
        see(t[T.Plate_Fit])
        shoot("plate-fit")
        tap(t[T.Plate_Look])
        see(t[T.Plate_Check])
        shoot("plate-result")
        val (potatoes, steak, broccoli) = app.found()
        // One potato more, and the meat was chicken.
        ui.onNodeWithContentDescription(t.with(T.Plate_Plus, potatoes.food.name)).performClick()
        reach(hasText(steak.others.single().food.name))
        tap(steak.others.single().food.name)
        reach(hasText(t.with(T.Plate_Add, t.of(Meal.Dinner))))
        shoot("plate-result-below")
        tap(t.with(T.Plate_Add, t.of(Meal.Dinner)))
        assertEquals(
            mapOf(potatoes.food.name to 280.0, steak.others.single().food.name to 150.0, broccoli.food.name to 90.0),
            app.core.nutrition.logs(day).filter { it.meal == Meal.Dinner }.associate { it.food.name to it.grams },
        )
    }

    @Test
    fun aPhotoWithoutFoodSaysSo() {
        val app = open(start = photo()) { emptyList() }
        val t = app.core.texts()
        tap(t[T.Plate_Look])
        see(t[T.Plate_None])
        ui.onNodeWithText(t[T.Plate_Again]).assertIsDisplayed()
    }

    @Test
    fun theRingLeansWithThePhone() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).grantPermissions(Manifest.permission.CAMERA)
        shadowOf(ApplicationProvider.getApplicationContext<Application>().packageManager).setSystemFeature(PackageManager.FEATURE_CAMERA_ANY, true)
        val app = open("dark", lean = Lean(0.9, PI / 2))
        see(app.core.texts()[T.Plate_Tilted])
        shoot("plate-camera-dark")
        val flat = leanOf(0.0, 0.0, 9.8, Surface.ROTATION_0)!!
        assertEquals(0.0, flat.tilt, 0.01)
        val upright = leanOf(0.0, 6.9, 6.9, Surface.ROTATION_0)!!
        assertEquals(PI / 4, upright.tilt, 0.01)
        assertEquals(PI / 2, abs(upright.way), 0.01)
        assertEquals(0.0, abs(leanOf(0.0, 6.9, 6.9, Surface.ROTATION_90)!!.way) % PI, 0.01)
    }

    @Test
    fun theSquareOfThePhotoIsTheOneOnTheScreen() {
        val picture = photo()
        // The camera gives this photo on its side, a quarter turn back.
        val turned = Bitmap.createBitmap(picture, 0, 0, picture.width, picture.height, android.graphics.Matrix().apply { postRotate(-90f) }, true)
        for (square in listOf(middle(turned, 90), cut(picture, Offset(0.5f, 0.5f), 900f))) {
            assertEquals(square.width, square.height)
            val meat = square.getPixel((square.width * 0.64).toInt(), (square.height * 0.42).toInt())
            assertTrue(Color.red(meat) in 130..150 && Color.blue(meat) in 40..56, Integer.toHexString(meat))
        }
        assertTrue(PlateShot.RING in 0.8..0.95)
    }
}
