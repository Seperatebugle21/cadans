package app.cadans.android.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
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
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

class Body(val left: BodySide, val right: BodySide)

/**
 * Finds the joints of one person with Google's BlazePose models (Apache 2.0), completely on the phone.
 * The first model finds the person. The second one finds the joints in the turned square around the person, and
 * also tells where to look in the next picture, so the first model only runs again when the person was lost.
 *
 * MediaPipe offers the same with less code, but its package sends usage data to Google. This does what MediaPipe does,
 * including the average of the found boxes, the heat map and the stretched edges. It does not steady the joints
 * between pictures: RepCounter does that.
 */
class PoseReader(context: Context) : Closeable {
    private class Point(val x: Double, val y: Double)
    private class Square(val x: Double, val y: Double, val size: Double, val turn: Double)

    private val finder = Interpreter(context.model("pose/detector.tflite"), Interpreter.Options().setNumThreads(2))
    private val joints = Interpreter(context.model("pose/landmarks.tflite"), Interpreter.Options().setNumThreads(2))
    private val finderInput = Input(FINDER, stretchEdges = false)
    private val jointsInput = Input(JOINTS, stretchEdges = true)
    private val boxes = floats(ANCHORS.size * 12)
    private val scores = floats(ANCHORS.size)
    private val points = floats(39 * 5)
    private val heat = floats(HEAT * HEAT * 39)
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
        joints.runForMultipleInputsOutputs(arrayOf(jointsInput.fill(0f, 1f)), mapOf(0 to points.start(), 1 to present.start(), 3 to heat.start()))
        if (present[0] < PRESENT) {
            square = null
            return null
        }
        fun place(index: Int): Point {
            val sharp = sharpen(index, points[index * 5] / JOINTS.toDouble(), points[index * 5 + 1] / JOINTS.toDouble())
            val x = (sharp.x - 0.5) * around.size
            val y = (sharp.y - 0.5) * around.size
            return Point(around.x + x * cos(around.turn) - y * sin(around.turn), around.y + x * sin(around.turn) + y * cos(around.turn))
        }
        fun joint(index: Int) = place(index).let { BodyPoint(it.x, it.y, likely(points[index * 5 + 3])) }
        square = squareOf(place(33), place(34))
        return Body(left = side(0, ::joint), right = side(1, ::joint))
    }

    /** Moves a joint to the middle of the warm spot around it on the heat map, when there is one. */
    private fun sharpen(joint: Int, x: Double, y: Double): Point {
        val column = floor(x * HEAT).toInt()
        val row = floor(y * HEAT).toInt()
        if (column !in 0 until HEAT || row !in 0 until HEAT) return Point(x, y)
        var most = 0.0
        var sum = 0.0
        var across = 0.0
        var down = 0.0
        for (r in maxOf(0, row - 3)..minOf(HEAT - 1, row + 3)) for (c in maxOf(0, column - 3)..minOf(HEAT - 1, column + 3)) {
            val warm = likely(heat[(r * HEAT + c) * 39 + joint])
            most = maxOf(most, warm)
            sum += warm
            across += warm * c
            down += warm * r
        }
        return if (most < 0.5) Point(x, y) else Point(across / sum / HEAT, down / sum / HEAT)
    }

    private fun side(offset: Int, joint: (Int) -> BodyPoint) =
        BodySide(joint(11 + offset), joint(13 + offset), joint(15 + offset), joint(23 + offset), joint(25 + offset), joint(27 + offset))

    private fun find(picture: Bitmap, upright: Matrix, width: Double, height: Double): Square? {
        val whole = Square(width / 2, height / 2, maxOf(width, height), 0.0)
        finderInput.draw(picture, upright, whole)
        finder.runForMultipleInputsOutputs(arrayOf(finderInput.fill(-1f, 1f)), mapOf(0 to boxes.start(), 1 to scores.start()))
        val best = ANCHORS.indices.maxBy { scores[it] }
        if (likely(scores[best]) < FOUND) return null
        // The model finds one person many times. The average of those is steadier than the best one alone.
        val same = ANCHORS.indices.filter { likely(scores[it]) >= FOUND && overlap(it, best) > 0.3 }
        val weight = same.sumOf { likely(scores[it]) }
        fun place(point: Int) = Point(
            (same.sumOf { likely(scores[it]) * (boxes[it * 12 + 4 + point * 2] / FINDER + ANCHORS[it].x) } / weight - 0.5) * whole.size + whole.x,
            (same.sumOf { likely(scores[it]) * (boxes[it * 12 + 5 + point * 2] / FINDER + ANCHORS[it].y) } / weight - 0.5) * whole.size + whole.y,
        )
        return squareOf(place(0), place(1))
    }

    /** Which part of two found boxes together is in both: from 0 to 1. */
    private fun overlap(one: Int, other: Int): Double {
        fun size(box: Int, side: Int) = boxes[box * 12 + 2 + side] / FINDER.toDouble()
        fun shared(side: Int): Double {
            fun middle(box: Int) = boxes[box * 12 + side] / FINDER.toDouble() + ANCHORS[box].let { if (side == 0) it.x else it.y }
            val end = minOf(middle(one) + size(one, side) / 2, middle(other) + size(other, side) / 2)
            val start = maxOf(middle(one) - size(one, side) / 2, middle(other) - size(other, side) / 2)
            return maxOf(0.0, end - start)
        }
        val both = shared(0) * shared(1)
        return both / (size(one, 0) * size(one, 1) + size(other, 0) * size(other, 1) - both)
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

    /** The small picture that a model gets. Outside the camera picture it is black, or [stretchEdges] repeats the last pixels. */
    private class Input(private val size: Int, private val stretchEdges: Boolean) {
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
            if (stretchEdges) {
                paint.shader = BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(place) }
                canvas.drawPaint(paint)
                paint.shader = null
            } else {
                canvas.drawColor(Color.BLACK)
                canvas.drawBitmap(picture, place, paint)
            }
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
        const val HEAT = 64
        const val FOUND = 0.5
        const val PRESENT = 0.5f

        /** The first model looks from fixed places: two at each point of the fine grids and six at each point of the coarse one. */
        val ANCHORS = listOf(28 to 2, 14 to 2, 7 to 6).flatMap { (cells, each) ->
            (0 until cells * cells).flatMap { i -> List(each) { Point((i % cells + 0.5) / cells, (i / cells + 0.5) / cells) } }
        }

        fun likely(value: Float): Double = 1 / (1 + exp(-value.toDouble()))
        fun floats(count: Int): FloatBuffer = ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        fun FloatBuffer.start(): FloatBuffer = apply { rewind() }
    }
}

/** A model from the assets, which stays on the disk and is only read where it is needed. */
internal fun Context.model(name: String): ByteBuffer = assets.openFd(name).use { file ->
    FileInputStream(file.fileDescriptor).use { it.channel.map(FileChannel.MapMode.READ_ONLY, file.startOffset, file.declaredLength) }
}
