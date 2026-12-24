package app.cadans.android.ui.social

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.Route
import app.cadans.android.ui.food.ScannerDialog
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.Field
import app.cadans.android.ui.parts.Glyph
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.SoftButton
import app.cadans.app.SocialBook
import app.cadans.social.FriendCode
import app.cadans.sync.CloudException
import app.cadans.text.T
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.delay
import kotlin.math.ceil

/** Two people who stand next to each other: one shows a code and the other scans it. It also works with a message in between. */
@Composable
fun AddFriendScreen(go: Navigator, given: String? = null) {
    val book = LocalCore.current.social ?: return
    val t = LocalTexts.current
    val state by book.state.collectAsStateWithLifecycle()
    val requests = rememberRequests()
    // Kept while the phone turns or somebody sends the code from another app.
    var text by rememberSaveable { mutableStateOf<String?>(null) }
    var until by rememberSaveable { mutableStateOf(0L) }
    var theirs by rememberSaveable { mutableStateOf(given.orEmpty()) }
    var scanning by remember { mutableStateOf(false) }
    var wrong by remember { mutableStateOf(false) }
    var friend by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(book.signedIn) { if (book.signedIn && book.state.value?.me == null) requests.run { book.refresh() } }

    fun ask(code: String) = requests.run { book.ask(code); go.back() }
    fun make() = requests.run { book.code().let { text = it.text; until = it.untilMs } }
    Screen(t[T.FriendAdd], go::back) {
        if (!book.signedIn) {
            item { Empty(t[T.SocialNeedsAccount], t[T.SocialIntro], t[T.Account]) { go.open(Route.Account) } }
            return@Screen
        }
        item { Problem(requests) }
        val now = state ?: return@Screen
        if (now.me == null) {
            item { Join(book, requests) }
            return@Screen
        }
        // Whoever used the code stands here at once, so nobody has to look for the question on another page.
        now.asking.forEach { person ->
            item("ask${person.id}") { FriendAsks(person, !requests.busy, Modifier.animateItem()) { yes -> requests.run { book.answer(person.id, yes); if (yes) friend = person.name } } }
        }
        friend?.let { item("friend") { Text(t.with(T.Notice_FriendYes, it), Modifier.animateItem().padding(vertical = 8.dp), style = MaterialTheme.typography.titleMedium) } }
        item("code") {
            val code = text?.let { FriendCode(it, until) }
            if (code != null) OwnCode(book, code, !requests.busy, ::make) else {
                Column(Modifier.padding(top = 8.dp)) {
                    Text(t[T.FriendCodeBody])
                    Button(::make, Modifier.padding(top = 12.dp).heightIn(min = 48.dp), enabled = !requests.busy) { Text(t[T.FriendMakeCode]) }
                }
            }
        }
        item("theirs") {
            Section(t[T.FriendHaveCode]) {
                SoftButton({ scanning = true; wrong = false }, Modifier.padding(bottom = 12.dp), enabled = !requests.busy) { Glyph(R.drawable.ic_qr_code_scanner); Text(t[T.FriendScan], Modifier.padding(start = 10.dp)) }
                if (wrong) Text(t[T.FriendScanWrong], Modifier.padding(bottom = 8.dp), color = MaterialTheme.colorScheme.error)
                Field(
                    // A whole message can be pasted here too.
                    theirs, { theirs = if (it.length > 11) book.codeIn(it) ?: it.take(200) else it }, Modifier.fillMaxWidth(), label = { Text(t[T.FriendCode]) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(KeyboardCapitalization.Characters, autoCorrectEnabled = false),
                )
                Button({ ask(theirs) }, Modifier.padding(top = 12.dp).heightIn(min = 48.dp), enabled = !requests.busy && book.codeIn(theirs) != null) { Text(t[T.FriendAsk]) }
            }
        }
    }
    if (scanning) ScannerDialog({ scanning = false }, square = true) { seen ->
        scanning = false
        val code = book.codeIn(seen)
        if (code == null) wrong = true else {
            theirs = code
            ask(code)
        }
    }
}

/** The code as a picture and in letters, with how long it still works. */
@Composable
private fun OwnCode(book: SocialBook, code: FriendCode, enabled: Boolean, onNew: () -> Unit) {
    val t = LocalTexts.current
    val context = LocalContext.current
    var left by remember(code) { mutableIntStateOf(book.secondsLeft(code)) }
    LaunchedEffect(code) {
        while (left > 0) {
            delay(1000)
            left = book.secondsLeft(code)
            // Asks now and then whether somebody used it. It costs almost nothing, and without a connection it just waits.
            if (left % LOOK == 0) try {
                book.peek()
            } catch (_: CloudException) {
                continue
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (left == 0) {
            Text(t[T.FriendCodeOver], Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.titleMedium)
            Button(onNew, Modifier.heightIn(min = 48.dp), enabled = enabled) { Text(t[T.FriendCodeNew]) }
            return@Column
        }
        Squares(code.link, t[T.FriendCodePicture], Modifier.fillMaxWidth(0.82f).widthIn(max = 340.dp))
        SelectionContainer(Modifier.padding(top = 16.dp)) { Text(code.text, style = MaterialTheme.typography.headlineMedium.copy(fontFamily = FontFamily.Monospace)) }
        Quiet(t.with(T.FriendCodeLeft, t.clock(left)), Modifier.padding(top = 2.dp))
        FlowRow(Modifier.padding(top = 12.dp), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            Button(
                {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t.with(T.FriendCodeText, code.text))
                    context.startActivity(Intent.createChooser(send, null))
                },
                Modifier.heightIn(min = 48.dp),
            ) { Text(t[T.Share]) }
            SoftButton(onNew, enabled = enabled) { Text(t[T.FriendCodeNew]) }
        }
    }
}

/** A QR code. Always dark on white, because not every camera reads the other way around. */
@Composable
private fun Squares(content: String, description: String, modifier: Modifier) {
    val code = remember(content) { QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 0)) }
    Canvas(
        modifier.aspectRatio(1f).background(Color.White, MaterialTheme.shapes.extraLarge).padding(28.dp).semantics {
            contentDescription = description
            role = Role.Image
        },
    ) {
        val step = size.width / code.width
        // Rounded up, or thin lines appear between the squares.
        val side = Size(ceil(step), ceil(step))
        for (y in 0 until code.height) for (x in 0 until code.width) if (code[x, y]) drawRect(Color.Black, Offset(x * step, y * step), side)
    }
}

private const val LOOK = 4
