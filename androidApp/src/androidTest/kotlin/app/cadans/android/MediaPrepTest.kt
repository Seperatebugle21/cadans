package app.cadans.android

import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.cadans.android.platform.MediaPrep
import app.cadans.android.platform.VideoTooLong
import app.cadans.social.MediaFile
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.File

/** Nothing about where a photo or video was made may leave the phone. The parts of Android that do this only exist on a phone. */
@RunWith(AndroidJUnit4::class)
class MediaPrepTest {
    private val tests = InstrumentationRegistry.getInstrumentation().context
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private val prep = MediaPrep(app)

    private fun file(name: String): Uri {
        val file = File(app.cacheDir, name)
        tests.assets.open(name).use { from -> file.outputStream().use(from::copyTo) }
        return Uri.fromFile(file)
    }

    private fun holds(bytes: ByteArray, text: String): Boolean = String(bytes, Charsets.ISO_8859_1).contains(text)

    @Test
    fun aPhotoStandsUprightAndForgetsWhereItWasMade() {
        assertTrue(ExifInterface(checkNotNull(file("located.jpg").path)).getLatLong(FloatArray(2)))
        val made = runBlocking { prep.photo(file("located.jpg")) }.file
        assertEquals(listOf(1200, MediaFile.LONGEST_SIDE, false), listOf(made.width, made.height, made.video))
        val exif = ExifInterface(ByteArrayInputStream(made.bytes))
        assertFalse(exif.getLatLong(FloatArray(2)))
        assertNull(exif.getAttribute(ExifInterface.TAG_MAKE))
        // The blue half was on top. After a quarter turn to the right it is on the right.
        val picture = BitmapFactory.decodeByteArray(made.bytes, 0, made.bytes.size)
        assertTrue(Color.blue(picture.getPixel(1000, 800)) > 200)
        assertTrue(Color.red(picture.getPixel(200, 800)) > 200)
    }

    @Test
    fun aVideoBecomesSmallerAndForgetsWhereItWasMade() {
        val made = runBlocking { prep.video(file("located.mp4")) }.file
        assertTrue(made.video)
        assertEquals(720, minOf(made.width, made.height))
        assertTrue("It lies on its side: ${made.width} x ${made.height}", made.height > made.width)
        assertFalse(holds(made.bytes, "50.85"))
        assertFalse(holds(made.bytes, "secret"))
        val out = File(app.cacheDir, "made.mp4").apply { writeBytes(made.bytes) }
        val reader = MediaMetadataRetriever().apply { setDataSource(out.path) }
        assertNull(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION))
        assertEquals("yes", reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO))
        assertTrue(checkNotNull(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)).toInt() in 1_800..2_300)
        reader.release()
    }

    @Test
    fun aLongVideoIsRefusedBeforeAnyWork() {
        val result = runCatching { runBlocking { prep.video(file("long.mp4")) } }
        assertTrue("${result.exceptionOrNull()}", result.exceptionOrNull() is VideoTooLong)
    }
}
