package app.cadans.android

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.cadans.android.camera.PlateLooker
import app.cadans.nutrition.PlateReader
import app.cadans.nutrition.PlateShot
import app.cadans.nutrition.PlateSize
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs
import kotlin.math.exp

/** Looks at a real photo with the real models. What they say has to be what they said where they were measured. Needs a real or an emulated phone. */
@RunWith(AndroidJUnit4::class)
class PlateLookerTest {
    private val tests = InstrumentationRegistry.getInstrumentation().context
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as CadansApp

    private fun photo(): Bitmap = tests.assets.open("plate.jpg").use { BitmapFactory.decodeStream(it) }
    private fun lines(start: String) = tests.assets.open("plate.txt").bufferedReader().readLines().filter { it.startsWith(start) }.map { it.drop(start.length).split('|') }

    @Test
    fun thePhoneSeesWhatWasMeasured() = runBlocking {
        val foods = app.core.await().nutrition.plateFoods()
        val looker = PlateLooker(app) { foods }
        val start = System.nanoTime()
        val numbers = looker.numbers(photo())
        println("PLATE ${(System.nanoTime() - start) / 1_000_000} ms for a photo")
        val expected = lines("chance|").map { (_, chance) -> chance.toDouble() }
        val found = numbers.present.map { 1 / (1 + exp(-it.toDouble())) }
        assertEquals(foods.size, expected.size)
        assertEquals(expected.size, found.size)
        val off = expected.indices.maxBy { abs(expected[it] - found[it]) }
        assertTrue("${foods[off].food.name}: ${found[off]}, and not ${expected[off]}", abs(expected[off] - found[off]) < 0.15)
        val plate = lines("plate|").associate { (name, grams) -> name to grams.toDouble() }
        val items = PlateReader.read(numbers, foods, PlateShot(PlateSize.Normal))
        assertEquals(plate.keys, items.map { it.food.name }.toSet())
        for (item in items) assertEquals("${item.food.name} in grams", plate.getValue(item.food.name), item.grams, plate.getValue(item.food.name) * 0.2)
    }
}
