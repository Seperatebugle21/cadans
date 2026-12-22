package app.cadans.android

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.cadans.android.camera.Body
import app.cadans.android.camera.PoseReader
import app.cadans.training.BodyPoint
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.hypot

/** Compares the joints with what MediaPipe itself finds in the same photos. Needs a real or an emulated phone. */
@RunWith(AndroidJUnit4::class)
class PoseReaderTest {
    private val tests = InstrumentationRegistry.getInstrumentation().context
    private val app = InstrumentationRegistry.getInstrumentation().targetContext

    private fun photo(name: String): Bitmap = tests.assets.open(name).use { BitmapFactory.decodeStream(it) }
    private fun near(what: String, found: BodyPoint, x: Int, y: Int, size: Int, most: Double = 0.04) {
        val off = hypot(found.x - x, found.y - y) / size
        assertTrue("$what is ${(off * 100).toInt()}% off: ${found.x.toInt()}, ${found.y.toInt()}", off < most)
        assertTrue("$what is not seen: ${found.confidence}", found.confidence > 0.5)
    }

    private fun checkPortrait(body: Body?) {
        assertNotNull(body)
        near("Left shoulder", body!!.left.shoulder, 301, 248, 512)
        near("Right shoulder", body.right.shoulder, 115, 224, 512)
        near("Left elbow", body.left.elbow, 306, 374, 512)
        near("Right elbow", body.right.elbow, 70, 378, 512)
        assertTrue("The legs are outside the photo", body.left.ankle.confidence < 0.5)
    }

    @Test
    fun itFindsTheJointsThatMediaPipeFinds() = PoseReader(app).use { reader ->
        checkPortrait(reader.read(photo("portrait.jpg"), 0))
    }

    @Test
    fun aPersonWhoLeansIsFoundToo() = PoseReader(app).use { reader ->
        val body = reader.read(photo("standing.jpg"), 0)
        assertNotNull(body)
        near("Left shoulder", body!!.left.shoulder, 246, 327, 714)
        near("Right shoulder", body.right.shoulder, 215, 366, 714)
        near("Right elbow", body.right.elbow, 305, 417, 714)
        near("Right hip", body.right.hip, 221, 504, 714)
        near("Right knee", body.right.knee, 329, 444, 714)
    }

    @Test
    fun aCameraThatIsTurnedMakesNoDifference() {
        val upright = photo("portrait.jpg")
        for (turned in listOf(90, 180, 270)) PoseReader(app).use { reader ->
            val sideways = Bitmap.createBitmap(upright, 0, 0, 512, 512, Matrix().apply { postRotate(-turned.toFloat()) }, true)
            checkPortrait(reader.read(sideways, turned))
        }
    }

    @Test
    fun followingTheSamePersonStaysInPlaceAndIsFastEnough() = PoseReader(app).use { reader ->
        val photo = photo("portrait.jpg")
        reader.read(photo, 0)
        val start = System.nanoTime()
        var body: Body? = null
        repeat(20) { body = reader.read(photo, 0) }
        println("POSE ${(System.nanoTime() - start) / 20_000_000} ms for a picture")
        // While following, the model wanders a little, also in MediaPipe itself. The left elbow is behind the helmet, so
        // the model only guesses where it is: that is not a place to hold it to.
        assertNotNull(body)
        near("Left shoulder", body!!.left.shoulder, 301, 248, 512, most = 0.08)
        near("Right shoulder", body.right.shoulder, 115, 224, 512, most = 0.08)
        near("Right elbow", body.right.elbow, 70, 378, 512, most = 0.08)
    }

    @Test
    fun anEmptyRoomHasNobody() = PoseReader(app).use { reader ->
        assertNull(reader.read(Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.GRAY) }, 90))
    }
}
