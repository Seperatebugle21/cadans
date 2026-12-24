package app.cadans.android

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.cadans.android.camera.LabelReader
import app.cadans.model.Nutrient
import app.cadans.nutrition.FoodLabel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Reads drawn labels with the real text recognition. Needs a real or an emulated phone. */
@RunWith(AndroidJUnit4::class)
class LabelReaderTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext

    private fun draw(vararg rows: String): Bitmap = Bitmap.createBitmap(1400, 140 + 90 * rows.size, Bitmap.Config.ARGB_8888).also { picture ->
        val canvas = Canvas(picture).apply { drawColor(Color.WHITE) }
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 46f }
        rows.forEachIndexed { row, text -> text.split('|').forEachIndexed { column, words -> canvas.drawText(words, floatArrayOf(60f, 760f, 1130f)[column], 130f + 90 * row, ink) } }
    }

    private val muesli = arrayOf(
        "Voedingswaarde|per 100 g|per 45 g", "Energie|1550 kJ / 368 kcal|166 kcal", "Vetten|6,2 g|2,8 g", "waarvan verzadigde vetzuren|1,1 g|0,5 g",
        "Koolhydraten|62 g|28 g", "waarvan suikers|15 g|6,8 g", "Vezels|9,4 g|4,2 g", "Eiwitten|11 g|5,0 g", "Zout|0,05 g|0,02 g",
    )

    private suspend fun check(picture: Bitmap, turned: Int = 0) {
        val pieces = LabelReader(app).pieces(picture, turned)
        val seen = "turned $turned: " + pieces.joinToString(" / ") { "${it.text} (${it.leftX.toInt()}, ${it.leftY.toInt()})" }
        val read = FoodLabel.read(pieces)
        val values = listOf(Nutrient.Energy, Nutrient.Fat, Nutrient.SaturatedFat, Nutrient.Carbs, Nutrient.Sugar, Nutrient.Fiber, Nutrient.Protein, Nutrient.Sodium).map { read.per100g[it] }
        assertEquals(seen, listOf(368.0, 6.2, 1.1, 62.0, 15.0, 9.4, 11.0, 20.0), values)
        assertTrue(seen, read.sure)
    }

    @Test
    fun itReadsALabel() = runBlocking { check(draw(*muesli)) }

    @Test
    fun aPhoneThatIsHeldSidewaysMakesNoDifference() = runBlocking {
        val upright = draw(*muesli)
        for (turned in listOf(90, 270)) check(Bitmap.createBitmap(upright, 0, 0, upright.width, upright.height, Matrix().apply { postRotate(-turned.toFloat()) }, true), turned)
    }

    /** A label that is written as a text, in two languages, with the lines in another order. */
    @Test
    fun itReadsALabelThatIsWrittenAsAText() = runBlocking {
        check(
            draw(
                "Gemiddelde voedingswaarde per 100 g - Valeur nutritive par 100 g:", "Eiwitten / Protéines: 11 g - Koolhydraten / Glucides: 62 g -",
                "waarvan suikers / dont sucres: 15 g - Vezels / Fibres: 9,4 g -", "Zout / Sel: 0,05 g - Vetten / Lipides: 6,2 g - waarvan", "verzadigd / dont saturés: 1,1 g - Energie: 1550 kJ / 368 kcal.",
            ),
        )
    }

    @Test
    fun aPictureWithoutALabelGivesNothing() = runBlocking { assertFalse(LabelReader(app).read(draw("Bakkerij De Molen")).found) }

    /** The reader would tell Google how it is used through these parts of its package. They have to stay out of the app. */
    @Test
    fun nothingCanReportTheUse() {
        val parts = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS or PackageManager.GET_PROVIDERS)
        val names = parts.services.orEmpty().map { it.name } + parts.receivers.orEmpty().map { it.name } + parts.providers.orEmpty().map { it.name }
        assertEquals(emptyList<String>(), names.filter { "datatransport" in it || "MlKitInitProvider" in it })
    }
}
