package app.cadans.android.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.parts.Action
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Rule
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.sync.Backup
import app.cadans.sync.NotABackupException
import app.cadans.sync.WrongSecretException
import app.cadans.text.T
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

@Composable
fun PasswordField(label: String, state: TextFieldState, error: String? = null) {
    val t = LocalTexts.current
    var shown by remember { mutableStateOf(false) }
    OutlinedSecureTextField(
        state, Modifier.fillMaxWidth(), label = { Text(label) }, isError = error != null, supportingText = error?.let { { Text(it) } },
        textObfuscationMode = if (shown) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
        trailingIcon = { Action(if (shown) R.drawable.ic_visibility_off else R.drawable.ic_visibility, t[T.ShowPassword]) { shown = !shown } },
    )
}

@Composable
private fun PasswordDialog(title: String, action: String, minimum: Int, error: String?, busy: Boolean, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    val t = LocalTexts.current
    val field = remember { TextFieldState() }
    val password = field.text.toString()
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(title) },
        text = { PasswordField(t[T.BackupPassword], field, error ?: t.with(T.PasswordTooShort, minimum).takeIf { password.isNotEmpty() && password.length < minimum }) },
        confirmButton = { TextButton({ onDone(password) }, enabled = !busy && password.length >= minimum) { Text(if (busy) t[T.Loading] else action) } },
        dismissButton = { TextButton(onDismiss, enabled = !busy) { Text(t[T.Cancel]) } },
    )
}

/** Picks a backup file, asks the password and shows what was restored. */
@Composable
fun RestoreButton(label: String) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var file by remember { mutableStateOf<Uri?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { file = it; error = null }
    Flush({ pick.launch(arrayOf("*/*")) }) { Text(label) }
    result?.let { Quiet(it) }
    file?.let { uri ->
        PasswordDialog(t[T.RestoreBackup], t[T.Restore], 1, error, busy, { file = null }) { password ->
            scope.launch {
                busy = true
                error = null
                try {
                    val text = withContext(Dispatchers.IO) { resolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } } ?: throw NotABackupException()
                    val done = withContext(Dispatchers.Default) { core.backup.restore(text, password) }
                    result = t.with(T.RestoreDone, done.added, done.alreadyThere, done.keptNewer)
                    file = null
                } catch (e: CancellationException) {
                    throw e
                } catch (_: WrongSecretException) {
                    error = t[T.WrongPassword]
                } catch (_: Exception) {
                    error = t[T.NotABackup]
                }
                busy = false
            }
        }
    }
}

@Composable
fun BackupScreen(go: Navigator) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var asking by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var erasing by remember { mutableStateOf(false) }

    fun write(uri: Uri?, content: suspend () -> String) {
        if (uri == null) return
        scope.launch {
            message = try {
                val text = withContext(Dispatchers.Default) { content() }
                withContext(Dispatchers.IO) { resolver.openOutputStream(uri, "wt")?.use { it.write(text.encodeToByteArray()) } ?: throw IOException("No stream") }
                t[T.Saved]
            } catch (_: IOException) {
                t[T.SaveFailed]
            }
        }
    }
    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> ready?.let { text -> write(uri) { text } }; ready = null }
    val saveExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> write(uri) { core.backup.export() } }
    val stamp = core.store.now.today()
    Screen(t[T.BackupTitle], go::back) {
        item {
            message?.let { Text(it, Modifier.padding(bottom = 8.dp), color = MaterialTheme.colorScheme.primary) }
            Quiet(t[T.BackupBody])
            Button({ asking = true }, Modifier.padding(top = 12.dp)) { Text(t[T.MakeBackup]) }
            Column { RestoreButton(t[T.RestoreBackup]) }
            Rule()
            Section(t[T.ExportData]) {
                Quiet(t[T.ExportBody])
                OutlinedButton({ saveExport.launch("cadans-export-$stamp.json") }, Modifier.padding(top = 8.dp)) { Text(t[T.ExportData]) }
            }
            Rule()
            Flush({ erasing = true }, Modifier.padding(top = 8.dp)) { Text(t[T.EraseDevice], color = MaterialTheme.colorScheme.error) }
        }
    }
    if (asking) PasswordDialog(t[T.MakeBackup], t[T.Continue], Backup.MIN_PASSWORD, null, busy, { asking = false }) { password ->
        scope.launch {
            busy = true
            ready = withContext(Dispatchers.Default) { core.backup.create(password) }
            busy = false
            asking = false
            saveBackup.launch("cadans-$stamp.cadans")
        }
    }
    if (erasing) Confirm(t[T.EraseDevice], t[T.EraseDeviceBody], t[T.Erase], { erasing = false }) { core.eraseThisDevice() }
}
