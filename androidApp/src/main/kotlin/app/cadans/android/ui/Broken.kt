package app.cadans.android.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.LocalBarRoom
import app.cadans.android.ui.parts.PageWidth
import app.cadans.android.ui.parts.Panel
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.TextButton
import app.cadans.android.ui.social.Problem
import app.cadans.android.ui.social.rememberRequests
import app.cadans.app.AppCore
import app.cadans.app.Trouble
import app.cadans.app.Version
import app.cadans.text.T

/** What could not be read on one page. */
class Broken(private val place: String) {
    var trouble by mutableStateOf<Trouble?>(null)
        private set

    /** Another number makes every part of the page read again. */
    var turn by mutableIntStateOf(0)
        private set

    fun note(core: AppCore, error: Exception) {
        trouble = core.troubles.broke(error, place)
    }

    fun again() {
        trouble = null
        turn++
    }
}

val LocalBroken = staticCompositionLocalOf<Broken?> { null }

/** A page on which something can go wrong while the rest of the app goes on. [place] is its name, for the people behind the app. */
@Composable
fun Forgiving(place: String, content: @Composable () -> Unit) {
    val broken = remember { Broken(place) }
    var telling by remember { mutableStateOf<Trouble?>(null) }
    CompositionLocalProvider(LocalBroken provides broken) {
        Box(Modifier.fillMaxSize()) {
            content()
            broken.trouble?.let { trouble ->
                BrokenNote(Modifier.align(Alignment.BottomCenter), broken::again) { telling = trouble }
            }
        }
    }
    telling?.let { TroubleDialog(it) { telling = null } }
}

@Composable
private fun BrokenNote(modifier: Modifier, onAgain: () -> Unit, onTell: () -> Unit) {
    val t = LocalTexts.current
    Box(modifier.navigationBarsPadding().padding(16.dp).padding(bottom = LocalBarRoom.current)) {
        Panel(Modifier.widthIn(max = PageWidth).semantics { liveRegion = LiveRegionMode.Polite }) {
            Text(t[T.BrokenTitle], style = MaterialTheme.typography.titleMedium)
            Quiet(t[T.BrokenBody], Modifier.padding(top = 4.dp))
            FlowRow(Modifier.padding(top = 14.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
                Button(onAgain) { Text(t[T.Retry]) }
                SoftButton(onTell) { Text(t[T.BrokenTell]) }
            }
        }
    }
}

/** Shows what would be sent, and sends it only after a yes. */
@Composable
fun TroubleDialog(trouble: Trouble, onDone: () -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val context = LocalContext.current
    val requests = rememberRequests()
    var looking by rememberSaveable { mutableStateOf(false) }
    var sent by rememberSaveable { mutableStateOf(false) }
    val direct = core.troubles.canSend
    fun close(settled: Boolean) {
        if (settled) core.troubles.settle(trouble)
        onDone()
    }
    AlertDialog(
        // Touching next to it is no answer, so the question then comes again another time.
        onDismissRequest = { close(settled = false) },
        title = { Text(t[if (trouble.stopped) T.StoppedTitle else T.TroubleTitle]) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
                if (sent) Text(t[T.TroubleSent]) else {
                    if (trouble.stopped) Text(t[T.StoppedBody])
                    Text(t[T.TroubleBody])
                    if (!direct) Text(t[T.TroubleShare])
                    if (looking) Text("${trouble.about}\n\n${trouble.message}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                    else Flush({ looking = true }) { Text(t[T.TroubleLook]) }
                    Problem(requests)
                }
            }
        },
        confirmButton = {
            if (sent) TextButton(onDone) { Text(t[T.Close]) }
            else TextButton({
                if (direct) requests.run { core.troubles.send(trouble); sent = true }
                else {
                    share(context, trouble, t[T.TroubleTitle])
                    close(settled = true)
                }
            }, enabled = !requests.busy) { Text(t[if (direct) T.Send else T.Share]) }
        },
        dismissButton = { if (!sent) TextButton({ close(settled = true) }) { Text(t[T.TroubleNot]) } },
    )
}

private fun share(context: Context, trouble: Trouble, title: String) =
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "${trouble.about}\n\n${trouble.message}"), title))

/** What the app has to say when it opens: that it stopped the last time, or what is new after an update. */
@Composable
fun FirstWords() {
    val core = LocalCore.current
    val t = LocalTexts.current
    var trouble by remember { mutableStateOf(core.troubles.waiting) }
    var news by remember { mutableStateOf<Version?>(core.updates.news()) }
    val stopped = trouble
    val version = news
    if (stopped != null) TroubleDialog(stopped) { trouble = null }
    else if (version != null) {
        fun close() {
            core.updates.seen()
            news = null
        }
        AlertDialog(
            onDismissRequest = ::close,
            title = { Text(t.with(T.UpdateNewsIn, version.name)) },
            text = { NewsList(version.news, Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(::close) { Text(t[T.Close]) } },
        )
    }
}

/** What is new in a version, one sentence under the other. */
@Composable
fun NewsList(news: List<String>, modifier: Modifier = Modifier) = Column(modifier, Arrangement.spacedBy(10.dp)) { news.forEach { Text(it) } }
