package app.cadans.android.camera

import android.content.Context
import android.graphics.Bitmap
import app.cadans.nutrition.PlateFood
import app.cadans.nutrition.PlateItem
import app.cadans.nutrition.PlateNumbers
import app.cadans.nutrition.PlateReader
import app.cadans.nutrition.PlateShot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Looks at a photo of a plate, completely on the phone. The first model sees what is where, the second one knows food: docs/AI_MODELS.md
 * tells where they come from and how well they do. Together they need a lot of memory, so they are gone again after each photo.
 */
class PlateLooker(private val context: Context, private val foods: () -> List<PlateFood>) {
    suspend fun look(square: Bitmap, shot: PlateShot): List<PlateItem> = withContext(Dispatchers.Default) { PlateReader.read(numbers(square), foods(), shot) }

    internal fun numbers(square: Bitmap): PlateNumbers {
        val places = floats(PLACES * SEEN)
        val whole = floats(WHOLE)
        run("plate/eyes.tflite", mapOf("image" to pixels(square)), mapOf("tokens" to places, "pool" to whole))
        val count = foods().size
        val out = mapOf(
            "present" to count, "here" to PLACES * count, "weight" to PLACES * count, "middle" to PLACES * count, "food" to PLACES, "mass" to PLACES, "rich" to PLACES,
        ).mapValues { floats(it.value) }
        run("plate/food.tflite", mapOf("tokens" to places, "pool" to whole), out)

        fun all(name: String) = out.getValue(name).all()
        return PlateNumbers(all("present"), all("here"), all("weight"), all("middle"), all("food"), all("mass"), all("rich"))
    }

    private fun run(name: String, inputs: Map<String, FloatBuffer>, outputs: Map<String, FloatBuffer>) {
        val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
        Interpreter(context.model(name), Interpreter.Options().setNumThreads(threads)).use { model ->
            (inputs.values + outputs.values).forEach { it.rewind() }
            model.runSignature(inputs, outputs, "serving_default")
        }
    }

    private fun floats(count: Int): FloatBuffer = ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()

    private fun FloatBuffer.all() = FloatArray(capacity()).also { rewind(); get(it) }

    companion object {
        private const val PLACES = PlateShot.SIDE * PlateShot.SIDE
        private const val SEEN = 384
        private const val WHOLE = 768
        private const val INPUT = 256

        /** Red, green and blue from -1 to 1. Halving a few times takes every pixel along, where shrinking at once skips some. */
        internal fun pixels(square: Bitmap): FloatBuffer {
            var small = square
            while (small.width >= INPUT * 2) small = Bitmap.createScaledBitmap(small, small.width / 2, small.width / 2, true)
            if (small.width != INPUT) small = Bitmap.createScaledBitmap(small, INPUT, INPUT, true)
            val colors = IntArray(INPUT * INPUT)
            small.getPixels(colors, 0, INPUT, 0, 0, INPUT, INPUT)
            val out = ByteBuffer.allocateDirect(INPUT * INPUT * 3 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            for (color in colors) {
                out.put((color shr 16 and 255) / 127.5f - 1)
                out.put((color shr 8 and 255) / 127.5f - 1)
                out.put((color and 255) / 127.5f - 1)
            }
            return out
        }
    }
}
