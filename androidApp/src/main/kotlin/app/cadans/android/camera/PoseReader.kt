package app.cadans.android.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import app.cadans.training.BodyPoint
import app.cadans.training.BodySide
import org.tensorflow.lite.Interpreter
import java.io.Closeable
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.channels.FileChannel
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

class Body(val left: BodySide, val right: BodySide)

/**
 * Finds the joints of one person with Google's BlazePose models (Apache 2.0), completely on the phone.
 * The first model finds the person. The second one finds the joints in the turned square around the person, and
 * also tells where to look in the next picture, so the first model only runs again when the person was lost.
 *
 * MediaPipe offers the same with less code, but its package sends usage data to Google.
 */
class PoseReader(context: Context) : Closeable {
    private class Point(val x: Double, val y: Double)
    private class Square(val x: Double, val y: Double, val size: Double, val turn: Double)

    private val finder = Interpreter(context.model("pose/detector.tflite"), Interpreter.Options().setNumThreads(2))
    private val joints = Interpreter(context.model("pose/landmarks.tflite"), Interpreter.Options().setNumThreads(2))
    private val finderInput = Input(FINDER)
    private val jointsInput = Input(JOINTS)
    private val boxes = floats(ANCHORS.size * 12)
    private val scores = floats(ANCHORS.size)
    private val points = floats(39 * 5)
    private val present = floats(1)
    private var square: Square? = null

    /** [turned] is how far the picture has to turn clockwise to stand upright: 0, 90, 180 or 270 degrees. */
    fun read(picture: Bitmap, turned: Int): Body? {
        val sideways = turned % 180 != 0
        val width = (if (sideways) picture.height else picture.width).toDouble()
        val height = (if (sideways) picture.width else picture.height).toDouble()
        val upright = Matrix().apply {
            postTranslate(-picture.width / 2f, -picture.height / 2f)
            postRotate(turned.toFloat())
            postTranslate((width / 2).toFloat(), (height / 2).toFloat())
        }
        val around = square ?: find(picture, upright, width, height) ?: return null
        jointsInput.draw(picture, upright, around)
        joints.runForMultipleInputsOutputs(arrayOf(jointsInput.fill(0f, 1f)), mapOf(0 to points.start(), 1 to present.start()))
        if (present[0] < PRESENT) {
            square = null
            return null
        }
        fun place(index: Int): Point {
            val x = (points[index * 5] / JOINTS - 0.5) * around.size
            val y = (points[index * 5 + 1] / JOINTS - 0.5) * around.size
            return Point(around.x + x * cos(around.turn) - y * sin(around.turn), around.y + x * sin(around.turn) + y * cos(around.turn))
        }
        fun joint(index: Int) = place(index).let { BodyPoint(it.x, it.y, likely(points[index * 5 + 3])) }
        square = squareOf(place(33), place(34))
        return Body(left = side(0, ::joint), right = side(1, ::joint))
    }

    private fun side(offset: Int, joint: (Int) -> BodyPoint) =
        BodySide(joint(11 + offset), joint(13 + offset), joint(15 + offset), joint(23 + offset), joint(25 + offset), joint(27 + offset))

    private fun find(picture: Bitmap, upright: Matrix, width: Double, height: Double): Square? {
        val whole = Square(width / 2, height / 2, maxOf(width, height), 0.0)
        finderInput.draw(picture, upright, whole)
        finder.runForMultipleInputsOutputs(arrayOf(finderInput.fill(-1f, 1f)), mapOf(0 to boxes.start(), 1 to scores.start()))
        val best = ANCHORS.indices.maxBy { scores[it] }
        if (likely(scores[best]) < FOUND) return null
        fun place(point: Int) = Point(
            (boxes[best * 12 + 4 + point * 2] / FINDER + ANCHORS[best].x - 0.5) * whole.size + whole.x,
            (boxes[best * 12 + 5 + point * 2] / FINDER + ANCHORS[best].y - 0.5) * whole.size + whole.y,
        )
        return squareOf(place(0), place(1))
    }

    /** The models describe a person with the middle of the hips and a point on the circle around the whole body. */
    private fun squareOf(hips: Point, edge: Point): Square {
        val x = edge.x - hips.x
        val y = edge.y - hips.y
        return Square(hips.x, hips.y, 2 * hypot(x, y) * 1.25, atan2(x, -y))
    }

    override fun close() {
        finder.close()
        joints.close()
    }

    /** The small picture that a model gets. */
    private class Input(private val size: Int) {
        private val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        private val canvas = Canvas(bitmap)
        private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        private val pixels = IntArray(size * size)
        private val values = floats(size * size * 3)

        fun draw(picture: Bitmap, upright: Matrix, square: Square) {
            val place = Matrix(upright).apply {
                postTranslate(-square.x.toFloat(), -square.y.toFloat())
                postRotate((-square.turn * 180 / PI).toFloat())
                postScale((size / square.size).toFloat(), (size / square.size).toFloat())
                postTranslate(size / 2f, size / 2f)
            }
            canvas.drawColor(Color.BLACK)
            canvas.drawBitmap(picture, place, paint)
        }

        fun fill(low: Float, high: Float): FloatBuffer {
            bitmap.getPixels(pixels, 0, size, 0, 0, size, size)
            val step = (high - low) / 255
            values.rewind()
            for (pixel in pixels) {
                values.put(low + (pixel shr 16 and 255) * step).put(low + (pixel shr 8 and 255) * step).put(low + (pixel and 255) * step)
            }
            values.rewind()
            return values
        }
    }

    private companion object {
        const val FINDER = 224
        const val JOINTS = 256
        const val FOUND = 0.4
        const val PRESENT = 0.5f

        /** The first model looks from fixed places: two at each point of the fine grids and six at each point of the coarse one. */
        val ANCHORS = listOf(28 to 2, 14 to 2, 7 to 6).flatMap { (cells, each) ->
            (0 until cells * cells).flatMap { i -> List(each) { Point((i % cells + 0.5) / cells, (i / cells + 0.5) / cells) } }
        }

        fun likely(value: Float): Double = 1 / (1 + exp(-value.toDouble()))
        fun floats(count: Int): FloatBuffer = ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        fun FloatBuffer.start(): FloatBuffer = apply { rewind() }

        fun Context.model(name: String): ByteBuffer = assets.openFd(name).use { file ->
            FileInputStream(file.fileDescriptor).use { it.channel.map(FileChannel.MapMode.READ_ONLY, file.startOffset, file.declaredLength) }
        }
    }
}
