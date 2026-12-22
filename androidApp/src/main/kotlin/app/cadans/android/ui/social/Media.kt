package app.cadans.android.ui.social

import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.cadans.android.R
import app.cadans.android.platform.MediaPrep
import app.cadans.android.platform.ReadyMedia
import app.cadans.android.platform.VideoTooLong
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Night
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Glyph
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Round
import app.cadans.android.ui.parts.SoftButton
import app.cadans.app.SocialBook
import app.cadans.social.ProofRule
import app.cadans.sync.CloudException
import app.cadans.text.T
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A photo or video that somebody picks to go with a post or as proof. */
@Stable
class Picked(private val prep: MediaPrep) {
    var ready by mutableStateOf<ReadyMedia?>(null)
    var working by mutableStateOf(false)
    var problem by mutableStateOf<T?>(null)

    suspend fun take(uri: Uri) {
        working = true
        problem = null
        try {
            ready = prep.prepare(uri)
        } catch (e: CancellationException) {
            throw e
        } catch (_: VideoTooLong) {
            problem = T.VideoTooLong
        } catch (_: Exception) {
            // The phone can fail in many ways on a file it does not know. For the person that is one thing.
            problem = T.MediaUnusable
        } finally {
            working = false
        }
    }
}

@Composable
fun rememberPicked(): Picked {
    val context = LocalContext.current.applicationContext
    return remember { Picked(MediaPrep(context)) }
}

/** Shows what was picked, or the button to pick something. The app itself never sees the other photos on the phone. */
@Composable
fun PickMedia(picked: Picked, label: String, rule: ProofRule = ProofRule.Any) {
    val t = LocalTexts.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(PickVisualMedia()) { uri -> if (uri != null) scope.launch { picked.take(uri) } }
    val kind = when (rule) {
        ProofRule.Photo -> PickVisualMedia.ImageOnly
        ProofRule.Video -> PickVisualMedia.VideoOnly
        else -> PickVisualMedia.ImageAndVideo
    }
    Column {
        val ready = picked.ready
        if (ready != null) {
            Box(Modifier.padding(vertical = 8.dp)) {
                Frame(ready.preview.asImageBitmap(), ready.file.width, ready.file.height, ready.file.video, label)
                Round(R.drawable.ic_close, t[T.Remove], { picked.ready = null }, Modifier.align(Alignment.TopEnd).padding(10.dp), strong = true)
            }
        } else {
            SoftButton({ launcher.launch(PickVisualMediaRequest(kind)) }, Modifier.padding(top = 8.dp), enabled = !picked.working) {
                if (picked.working) CircularProgressIndicator(Modifier.size(22.dp), color = LocalGround.current.ink, strokeWidth = 3.dp) else Glyph(R.drawable.ic_image)
                Text(if (picked.working) t[T.Loading] else label, Modifier.padding(start = 10.dp))
            }
        }
        picked.problem?.let { Text(t[it], Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.error) }
        Quiet(t[T.PostPhotoBody], Modifier.padding(top = 8.dp))
    }
}

/** The shape is known before the picture is there, so that nothing jumps. Extremely tall or wide pictures are cut. */
@Composable
private fun Frame(picture: ImageBitmap?, width: Int?, height: Int?, video: Boolean, label: String, modifier: Modifier = Modifier) {
    val ground = LocalGround.current
    val ratio = if (width != null && height != null && width > 0 && height > 0) (width.toFloat() / height).coerceIn(0.75f, 1.9f) else 1f
    Box(modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(ground.ink.copy(alpha = 0.12f)).aspectRatio(ratio).semantics { contentDescription = label }, Alignment.Center) {
        AnimatedVisibility(picture != null) { if (picture != null) Image(picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        if (video) Box(Modifier.size(64.dp).background(Night, CircleShape), Alignment.Center) { Glyph(R.drawable.ic_play_arrow, Color.White, Modifier.size(34.dp)) }
    }
}

/** A photo or video from the server. Touching it opens it on the whole screen. */
@Composable
fun Media(book: SocialBook, media: String, video: Boolean, width: Int?, height: Int?, label: String, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val address by produceState<String?>(null, media) { if (video) value = quietly { book.videoAddress(media) } }
    val picture by produceState<ImageBitmap?>(null, media, address) {
        value = quietly {
            if (!video) book.photo(media).let { bytes -> withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() } }
            else address?.let { firstFrame(it) }
        }
    }
    Frame(picture, width, height, video, label, modifier.clickable(role = Role.Button) { open = true })
    if (open) Whole(picture, address.takeIf { video }) { open = false }
}

private suspend fun <A> quietly(read: suspend () -> A): A? = try {
    read()
} catch (_: CloudException) {
    null
}

private suspend fun firstFrame(address: String): ImageBitmap? = withContext(Dispatchers.IO) {
    val reader = MediaMetadataRetriever()
    try {
        reader.setDataSource(address, emptyMap())
        reader.getFrameAtTime(0)?.asImageBitmap()
    } catch (_: RuntimeException) {
        null
    } finally {
        reader.release()
    }
}

@Composable
private fun Whole(picture: ImageBitmap?, video: String?, onClose: () -> Unit) {
    val t = LocalTexts.current
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black), Alignment.Center) {
            if (video != null) {
                AndroidView({ context ->
                    VideoView(context).apply {
                        setMediaController(MediaController(context).also { it.setAnchorView(this) })
                        setVideoURI(Uri.parse(video))
                        setOnPreparedListener { start() }
                    }
                }, Modifier.fillMaxWidth(), onRelease = { it.stopPlayback() })
            } else if (picture != null) {
                Zoomed(picture)
            } else {
                CircularProgressIndicator(color = Color.White)
            }
            Round(R.drawable.ic_close, t[T.Close], onClose, Modifier.align(Alignment.TopStart).systemBarsPadding().padding(16.dp))
        }
    }
}

@Composable
private fun Zoomed(picture: ImageBitmap) {
    var scale by remember { mutableFloatStateOf(1f) }
    var place by remember { mutableStateOf(Offset.Zero) }
    val hands = rememberTransformableState { _, zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, 5f)
        place = if (scale == 1f) Offset.Zero else place + pan * scale
    }
    Image(
        picture, null,
        Modifier.fillMaxSize().transformable(hands).graphicsLayer { scaleX = scale; scaleY = scale; translationX = place.x; translationY = place.y },
        contentScale = ContentScale.Fit,
    )
}
