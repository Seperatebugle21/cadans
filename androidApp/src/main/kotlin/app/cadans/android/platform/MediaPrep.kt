package app.cadans.android.platform

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.annotation.RequiresApi
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.Clock
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultAssetLoaderFactory
import androidx.media3.transformer.DefaultDecoderFactory
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.InAppMp4Muxer
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import app.cadans.social.MediaFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.roundToInt

/** A picked photo or video that is ready to send, with a picture of it for the screen. */
class ReadyMedia(val file: MediaFile, val preview: Bitmap)

class VideoTooLong : Exception()

/**
 * Makes a picked photo or video small enough to send. Both are made again from their pixels, so that nothing
 * about the place, the time or the device goes along.
 */
class MediaPrep(private val context: Context) {
    suspend fun prepare(uri: Uri): ReadyMedia = if (context.contentResolver.getType(uri)?.startsWith("video/") == true) video(uri) else photo(uri)

    internal suspend fun photo(uri: Uri): ReadyMedia = withContext(Dispatchers.IO) {
        val picture = picture(uri, MediaFile.LONGEST_SIDE)
        val out = ByteArrayOutputStream()
        picture.compress(Bitmap.CompressFormat.JPEG, 84, out)
        ReadyMedia(MediaFile(out.toByteArray(), false, picture.width, picture.height), picture)
    }

    /** The photo with its right side up, and at most [longest] pixels wide or high. */
    suspend fun picture(uri: Uri, longest: Int): Bitmap = withContext(Dispatchers.IO) { opaque(if (Build.VERSION.SDK_INT >= 28) decode(uri, longest) else decodeBefore28(uri, longest)) }

    @RequiresApi(28)
    private fun decode(uri: Uri, longest: Int): Bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val scale = scaleFor(info.size.width, info.size.height, longest)
        if (scale < 1) decoder.setTargetSize((info.size.width * scale).roundToInt().coerceAtLeast(1), (info.size.height * scale).roundToInt().coerceAtLeast(1))
    }

    private fun decodeBefore28(uri: Uri, longest: Int): Bitmap {
        fun <A> open(read: (java.io.InputStream) -> A): A = (context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open the photo")).use(read)
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open { BitmapFactory.decodeStream(it, null, size) }
        val options = BitmapFactory.Options().apply { inSampleSize = (1 / scaleFor(size.outWidth, size.outHeight, longest)).toInt().coerceAtLeast(1).takeHighestOneBit() }
        val raw = open { BitmapFactory.decodeStream(it, null, options) } ?: throw IOException("Cannot read the photo")
        val turn = when (open { ExifInterface(it) }.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        val scale = scaleFor(raw.width, raw.height, longest)
        return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postScale(scale, scale); postRotate(turn) }, true)
    }

    private fun scaleFor(width: Int, height: Int, longest: Int): Float = (longest.toFloat() / maxOf(width, height, 1)).coerceAtMost(1f)

    /** A JPEG has no transparency: without this, what was transparent would become black. */
    private fun opaque(picture: Bitmap): Bitmap {
        if (!picture.hasAlpha()) return picture
        val whole = Bitmap.createBitmap(picture.width, picture.height, Bitmap.Config.ARGB_8888)
        Canvas(whole).run { drawColor(Color.WHITE); drawBitmap(picture, 0f, 0f, null) }
        return whole
    }

    @OptIn(UnstableApi::class)
    internal suspend fun video(uri: Uri): ReadyMedia {
        val shortSide = withContext(Dispatchers.IO) {
            read({ setDataSource(context, uri) }) {
                if (number(MediaMetadataRetriever.METADATA_KEY_DURATION) > (MediaFile.LONGEST_VIDEO_SECONDS + 1) * 1000) throw VideoTooLong()
                minOf(number(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH), number(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT))
            }
        }
        val out = File.createTempFile("video", ".mp4", context.cacheDir)
        try {
            try {
                transform(uri, shortSide, out)
            } catch (failed: ExportException) {
                // Some phones cannot read every video with their own chip. Reading it without that chip is slower but works.
                if (failed.errorCode !in ExportException.ERROR_CODE_DECODER_INIT_FAILED..ExportException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED) throw failed
                transform(uri, shortSide, out, chip = false)
            }
            return withContext(Dispatchers.IO) {
                read({ setDataSource(out.path) }) {
                    if (extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION) != null || out.length() > MediaFile.MOST_BYTES) throw IOException("Not fit to send")
                    val picture = getFrameAtTime(0) ?: throw IOException("A video without a picture")
                    ReadyMedia(MediaFile(out.readBytes(), true, picture.width, picture.height), picture)
                }
            }
        } finally {
            out.delete()
        }
    }

    private fun MediaMetadataRetriever.number(key: Int): Int = extractMetadata(key)?.toIntOrNull() ?: throw IOException("Cannot read the video")

    private fun <A> read(open: MediaMetadataRetriever.() -> Unit, use: MediaMetadataRetriever.() -> A): A {
        val reader = MediaMetadataRetriever()
        try {
            reader.open()
            return reader.use()
        } finally {
            reader.release()
        }
    }

    @OptIn(UnstableApi::class)
    private suspend fun transform(uri: Uri, shortSide: Int, out: File, chip: Boolean = true) = withContext(Dispatchers.Main) {
        val effects = if (shortSide > SHORT_SIDE) listOf(Presentation.createForShortSide(SHORT_SIDE)) else emptyList()
        val item = EditedMediaItem.Builder(MediaItem.fromUri(uri)).setEffects(Effects(emptyList(), effects)).build()
        val whole = Composition.Builder(EditedMediaItemSequence.withAudioAndVideoFrom(listOf(item)))
            .apply { if (Build.VERSION.SDK_INT >= 29) setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL) }.build()
        suspendCancellableCoroutine { waiting ->
            val decoders = DefaultDecoderFactory.Builder(context).setEnableDecoderFallback(true)
                .setMediaCodecSelector(if (chip) MediaCodecSelector.DEFAULT else MediaCodecSelector.PREFER_SOFTWARE).build()
            val transformer = Transformer.Builder(context)
                .setAssetLoaderFactory(DefaultAssetLoaderFactory(context, decoders, Clock.DEFAULT, null))
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                // Asking for a bitrate also makes sure that the picture is made again and not copied.
                .setEncoderFactory(DefaultEncoderFactory.Builder(context).setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(BITRATE).build()).build())
                // Otherwise the place where the video was made would be copied into the new file.
                .setMuxerFactory(InAppMp4Muxer.Factory { it.clear() })
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) = waiting.resume(Unit)
                    override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) = waiting.resumeWithException(exportException)
                }).build()
            transformer.start(whole, out.path)
            waiting.invokeOnCancellation { android.os.Handler(android.os.Looper.getMainLooper()).post { transformer.cancel() } }
        }
    }

    private companion object {
        const val SHORT_SIDE = 720
        const val BITRATE = 4_500_000
    }
}
