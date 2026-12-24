package app.cadans.android.camera

import android.content.Context
import android.graphics.Bitmap
import app.cadans.nutrition.FoodLabel
import app.cadans.nutrition.LabelPiece
import app.cadans.nutrition.LabelReading
import com.google.mlkit.common.MlKit
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.hypot

/**
 * Reads the nutrition values on a photo of a label with ML Kit, completely on the phone. The model is in the app itself.
 * What ML Kit would report to Google about its use is taken out in the manifest.
 */
class LabelReader(private val context: Context) {
    /** [turned] is how far the picture has to turn clockwise to stand upright: 0, 90, 180 or 270 degrees. */
    suspend fun read(picture: Bitmap, turned: Int = 0): LabelReading = FoodLabel.read(pieces(picture, turned))

    /** The lines of text and where they stand. */
    internal suspend fun pieces(picture: Bitmap, turned: Int = 0): List<LabelPiece> {
        if (!started) MlKit.initialize(context.applicationContext)
        started = true
        val text = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).use { reader ->
            suspendCancellableCoroutine { waiting ->
                reader.process(InputImage.fromBitmap(picture, turned)).addOnSuccessListener(waiting::resume).addOnFailureListener(waiting::resumeWithException)
            }
        }
        return text.textBlocks.flatMap { it.lines }.mapNotNull(::piece)
    }

    /** The corners go around the line, from where its text begins. */
    private fun piece(line: Text.Line): LabelPiece? {
        val (a, b, c, d) = line.cornerPoints?.takeIf { it.size == 4 } ?: return null
        return LabelPiece(line.text, (a.x + d.x) / 2.0, (a.y + d.y) / 2.0, (b.x + c.x) / 2.0, (b.y + c.y) / 2.0, hypot((a.x - d.x).toDouble(), (a.y - d.y).toDouble()))
    }

    private companion object {
        var started = false
    }
}
