package app.cadans.android.ui.settings

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.NewsList
import app.cadans.android.ui.live
import app.cadans.android.ui.onboarding.Toggle
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Panel
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.openFirst
import app.cadans.android.ui.social.rememberRequests
import app.cadans.app.UpdateAnswer
import app.cadans.app.Version
import app.cadans.text.T

/** Which version this is, whether there is a newer one, and where to get it. */
@Composable
fun UpdatesScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val requests = rememberRequests()
    val newer = live { listOfNotNull(it.updates.newer()) }
    var looks by remember { mutableStateOf(core.updates.looks) }
    var failed by remember { mutableStateOf(false) }
    Screen(t[T.Updates], go::back) {
        item {
            val version = (newer ?: return@item).firstOrNull()
            if (version != null) UpdateCard(version, onNews = null)
            else {
                val now = t.with(T.VersionLabel, core.updates.now.name)
                val sure = core.updates.looked && !failed
                Text(if (sure) t[T.UpdateNewest] else now, style = MaterialTheme.typography.titleMedium)
                if (sure) Quiet(now)
            }
            if (failed) Text(t[T.UpdateFailed], Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.error)
            if (version == null) SoftButton({ requests.run { failed = core.updates.look() == UpdateAnswer.Failed } }, Modifier.padding(top = 14.dp), enabled = !requests.busy) { Text(t[T.UpdateLook]) }
        }
        val news = core.updates.now
        if (news.news.isNotEmpty()) item { Section(t.with(T.UpdateNewsIn, news.name)) { NewsList(news.news) } }
        item {
            Spacer(Modifier.height(12.dp))
            Toggle(t[T.UpdateLooks], t[T.UpdateLooksBody], looks) {
                looks = !looks
                core.updates.looks = looks
            }
        }
    }
}

/** There is a newer version, with the way to it. With [onNews] what is new stands on another page, without it here. */
@Composable
fun UpdateCard(version: Version, modifier: Modifier = Modifier, onNews: (() -> Unit)?) {
    val t = LocalTexts.current
    val context = LocalContext.current
    Panel(modifier) {
        Text(t.with(T.UpdateReady, version.name), style = MaterialTheme.typography.titleMedium)
        Quiet(t[T.UpdateReadyBody], Modifier.padding(top = 4.dp))
        if (onNews == null && version.news.isNotEmpty()) NewsList(version.news, Modifier.padding(top = 12.dp))
        FlowRow(Modifier.padding(top = 14.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            Button({ context.openFirst(Intent(Intent.ACTION_VIEW, version.page.toUri())) }) { Text(t[T.UpdateDownload]) }
            if (onNews != null && version.news.isNotEmpty()) SoftButton(onNews) { Text(t[T.UpdateNews]) }
        }
    }
}
