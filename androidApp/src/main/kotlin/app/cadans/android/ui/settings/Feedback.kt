package app.cadans.android.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import app.cadans.android.BuildConfig
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.onboarding.Toggle
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Choices
import app.cadans.android.ui.parts.Field
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.social.Problem
import app.cadans.android.ui.social.rememberRequests
import app.cadans.social.FeedbackKind
import app.cadans.text.T

/** Goes to the people behind the app for who is signed in, and to the public list on GitHub for others. */
@Composable
fun FeedbackScreen(go: Navigator) {
    val book = LocalCore.current.social?.takeIf { it.signedIn }
    val t = LocalTexts.current
    val links = LocalUriHandler.current
    val requests = rememberRequests()
    var kind by remember { mutableStateOf(FeedbackKind.Problem) }
    var message by rememberSaveable { mutableStateOf("") }
    var reply by rememberSaveable { mutableStateOf(false) }
    var sent by remember { mutableStateOf(false) }
    val about = "Cadans ${BuildConfig.VERSION_NAME}, Android ${Build.VERSION.RELEASE}, ${Build.MANUFACTURER} ${Build.MODEL}"
    Screen(t[T.FeedbackTitle], go::back) {
        item {
            when {
                book == null -> {
                    Text(t[T.FeedbackPublic])
                    Button({ links.openUri(NEW_ISSUE) }, Modifier.padding(top = 16.dp).heightIn(min = 48.dp)) { Text(t[T.FeedbackOpen]) }
                }
                sent -> Text(t[T.FeedbackSent])
                else -> {
                    Problem(requests)
                    Choices(FeedbackKind.entries, { it == kind }, { t.of(it) }) { kind = it }
                    Field(message, { message = it.take(2000) }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text(t[T.FeedbackMessage]) }, minLines = 5)
                    Quiet(t.with(T.FeedbackAlso, about), Modifier.padding(top = 8.dp))
                    if (book.canReply) Toggle(t[T.FeedbackReply], null, reply) { reply = !reply }
                    Button({ requests.run { book.feedback(kind, message, about, reply); sent = true } }, Modifier.padding(top = 16.dp).heightIn(min = 48.dp), enabled = !requests.busy && message.trim().length >= 5) { Text(t[T.Send]) }
                }
            }
        }
    }
}

private const val NEW_ISSUE = "https://github.com/Seperatebugle21/Cadans/issues/new"
