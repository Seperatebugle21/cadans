package app.cadans.android.ui.settings

import android.content.ClipData
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.cadans.android.platform.SignInReturn
import app.cadans.android.ui.LocalCore
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.Navigator
import app.cadans.android.ui.onboarding.Toggle
import app.cadans.android.ui.parts.Button
import app.cadans.android.ui.parts.Confirm
import app.cadans.android.ui.parts.Empty
import app.cadans.android.ui.parts.Field
import app.cadans.android.ui.parts.Flush
import app.cadans.android.ui.parts.Line
import app.cadans.android.ui.parts.Quiet
import app.cadans.android.ui.parts.Screen
import app.cadans.android.ui.parts.Section
import app.cadans.android.ui.parts.SoftButton
import app.cadans.android.ui.parts.openFirst
import app.cadans.app.AccountBook
import app.cadans.app.AccountStep
import app.cadans.sync.CloudDevice
import app.cadans.sync.CloudException
import app.cadans.sync.SignInWay
import app.cadans.sync.SyncState
import app.cadans.sync.WrongSecretException
import app.cadans.text.T
import java.time.Instant
import kotlinx.coroutines.launch

@Composable
fun AccountScreen(go: Navigator) {
    Screen(LocalTexts.current[T.Account], go::back) { item { AccountContent() } }
}

/** Sign-up, sign-in and the signed-in state. Each step says what is still needed. */
@Composable
fun AccountContent(signInOnly: Boolean = false) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val account = core.account ?: return Empty(t[T.NoCloudTitle], t[T.NoCloudBody])
    var step by remember { mutableStateOf<AccountStep?>(null) }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var email by remember { mutableStateOf(account.email ?: "") }
    var deleting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun run(action: suspend () -> AccountStep?) {
        scope.launch {
            busy = true
            problem = null
            try {
                step = action()
            } catch (e: CloudException) {
                problem = t.of(e.problem)
            } catch (_: WrongSecretException) {
                problem = t[T.WrongCode]
            } finally {
                busy = false
            }
        }
    }
    LaunchedEffect(Unit) { if (account.signedIn) run(account::proceed) }
    val returned = SignInReturn.address.collectAsStateWithLifecycle().value
    LaunchedEffect(returned) {
        if (returned == null) return@LaunchedEffect
        SignInReturn.address.value = null
        run { account.finishSignIn(returned, onlyExisting = signInOnly) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (deleting) DeleteAccount(account, busy, ::run) { problem = null; deleting = false } else when (val now = step) {
            is AccountStep.SaveRecoveryCode -> {
                Text(t[T.RecoveryCodeTitle], style = MaterialTheme.typography.headlineSmall)
                Quiet(t[T.RecoveryCodeBody])
                Code(now.code)
                Button({ run { account.sync(); AccountStep.Ready } }, enabled = !busy) { Text(t[T.SavedMyCode]) }
            }
            is AccountStep.EnterMailCode -> {
                var code by remember { mutableStateOf("") }
                Text(t[T.EnterMailTitle], style = MaterialTheme.typography.headlineSmall)
                now.problem?.let { Text(t.of(it), color = MaterialTheme.colorScheme.error) } ?: Quiet(t.with(T.EnterMailBody, now.email))
                MailCode(code) { code = it }
                Button({ run { account.openWithMailCode(code) } }, Modifier.heightIn(min = 48.dp), enabled = !busy && code.isNotBlank()) { Text(t[T.Continue]) }
                Flush({ run(account::sendCodeAgain) }, enabled = !busy) { Text(t[T.SendAgain]) }
                Flush({ step = AccountStep.EnterRecoveryCode }, enabled = !busy) { Text(t[T.UseRecoveryCode]) }
                Flush({ run { account.signOut(everywhere = false); null } }, enabled = !busy) { Text(t[T.SignOut]) }
            }
            AccountStep.EnterRecoveryCode -> {
                var code by remember { mutableStateOf("") }
                Text(t[T.EnterCodeTitle], style = MaterialTheme.typography.headlineSmall)
                Quiet(t[T.EnterCodeBody])
                Field(code, { code = it }, Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(KeyboardCapitalization.Characters, autoCorrectEnabled = false))
                Button({ run { account.unlock(code) } }, enabled = !busy && code.isNotBlank()) { Text(t[T.Continue]) }
            }
            AccountStep.OtherAccountsData -> {
                Text(t[T.OtherAccountTitle], style = MaterialTheme.typography.headlineSmall)
                Quiet(t[T.OtherAccountBody])
                Button({ run(account::replaceOtherAccountsData) }, enabled = !busy) { Text(t[T.EraseAndContinue]) }
                Flush({ run { account.signOut(everywhere = false); null } }, enabled = !busy) { Text(t[T.Cancel]) }
            }
            AccountStep.ConfirmEmail -> {
                Text(t[T.ConfirmEmailTitle], style = MaterialTheme.typography.headlineSmall)
                Quiet(t.with(T.ConfirmEmailBody, email))
                var code by remember { mutableStateOf("") }
                MailCode(code) { code = it }
                Button({ run { account.confirmEmail(email, code) } }, Modifier.heightIn(min = 48.dp), enabled = !busy && code.isNotBlank()) { Text(t[T.Confirm]) }
                Flush({ run { account.sendConfirmationAgain(email) } }, enabled = !busy) { Text(t[T.SendAgain]) }
                Flush({ step = null }, enabled = !busy) { Text(t[T.Cancel]) }
            }
            AccountStep.NewPassword -> {
                Text(t[T.NewPassword], style = MaterialTheme.typography.headlineSmall)
                Quiet(t.with(T.ResetSent, email))
                var code by remember { mutableStateOf("") }
                val field = remember { TextFieldState() }
                val password = field.text.toString()
                MailCode(code) { code = it }
                PasswordField(t[T.NewPassword], field)
                Button({ run { account.choosePassword(email, code, password) } }, Modifier.heightIn(min = 48.dp), enabled = !busy && code.isNotBlank() && password.isNotEmpty()) { Text(t[T.Save]) }
                Flush({ step = null }, enabled = !busy) { Text(t[T.Cancel]) }
            }
            else -> if (account.signedIn) SignedIn(account, busy, ::run, onDelete = { deleting = true }) else SignIn(account, signInOnly, busy, email, { email = it }, ::run)
        }
    }
}

@Composable
private fun MailCode(code: String, onChange: (String) -> Unit) = Field(
    code, onChange, Modifier.fillMaxWidth(), label = { Text(LocalTexts.current[T.EmailCode]) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
)

@Composable
private fun Code(code: String) {
    val t = LocalTexts.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    SelectionContainer { Text(code, style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace)) }
    SoftButton({
        scope.launch {
            val clip = ClipData.newPlainText("Cadans", code)
            // Keeps the code out of the keyboard's clipboard preview.
            clip.description.extras = android.os.PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
            clipboard.setClipEntry(clip.toClipEntry())
            copied = true
        }
    }) { Text(t[if (copied) T.Copied else T.CopyCode]) }
}

@Composable
private fun SignIn(account: AccountBook, signInOnly: Boolean, busy: Boolean, email: String, onEmail: (String) -> Unit, run: (suspend () -> AccountStep?) -> Unit) {
    val t = LocalTexts.current
    val field = remember { TextFieldState() }
    val password = field.text.toString()
    val allowed = signInOnly || account.oldEnough(LocalConfiguration.current.locales[0].country)
    if (!allowed) return Quiet(t[T.TooYoungForAccount])
    val filled = '@' in email && password.isNotEmpty() && !busy
    val context = LocalContext.current
    var ways by remember { mutableStateOf(emptyList<SignInWay>()) }
    LaunchedEffect(account) { ways = account.signInWays() }
    Quiet(t[T.AccountBody])
    if (ways.isNotEmpty()) {
        Column(Modifier.padding(top = 8.dp), Arrangement.spacedBy(10.dp)) {
            ways.forEach { way ->
                SoftButton({ run { context.openFirst(Intent(Intent.ACTION_VIEW, account.signInPage(way).toUri())); null } }, Modifier.fillMaxWidth().heightIn(min = 56.dp), enabled = !busy) { Text(t.with(T.ContinueWith, way.label)) }
            }
        }
        Quiet(t[T.SignInWaysBody])
        Text(t[T.OrWithEmail], Modifier.padding(top = 12.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
    }
    Field(email, { onEmail(it.trim()) }, Modifier.fillMaxWidth(), label = { Text(t[T.Email]) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrectEnabled = false))
    PasswordField(t[T.Password], field)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({ run { account.signIn(email, password) } }, Modifier.heightIn(min = 48.dp), enabled = filled) { Text(t[T.SignIn]) }
        if (!signInOnly) SoftButton({ run { account.signUp(email, password) } }, Modifier.heightIn(min = 48.dp), enabled = filled) { Text(t[T.SignUp]) }
    }
    Flush({ run { account.requestPasswordReset(email) } }, enabled = '@' in email && !busy) { Text(t[T.ForgotPassword]) }
}

@Composable
private fun SignedIn(account: AccountBook, busy: Boolean, run: (suspend () -> AccountStep?) -> Unit, onDelete: () -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    val state = core.sync?.state?.collectAsStateWithLifecycle()?.value ?: return
    var devices by remember { mutableStateOf<List<CloudDevice>>(emptyList()) }
    var code by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) { run { devices = account.devices(); AccountStep.Ready } }
    val status = when (state) {
        SyncState.Idle -> if (account.waitingChanges > 0) t.with(T.SyncWaiting, account.waitingChanges) else ""
        SyncState.Running -> t[T.SyncRunning]
        SyncState.Locked -> t[T.SyncLocked]
        is SyncState.Done -> t.with(T.SyncDone, t.time(state.atMs))
        is SyncState.Failed -> t.of(state.problem)
    }
    Line(account.email ?: "", "", status.ifEmpty { null })
    Button({ run { account.sync(); AccountStep.Ready } }, enabled = !busy && state != SyncState.Running) { Text(t[T.SyncNow]) }
    // Known after the look at the server that opening this page starts.
    val byMail = if (busy && account.codeByMail == null) null else account.codeByMail == true
    if (account.canMail) {
        Toggle(t[T.CodeByMail], t[if (byMail != false) T.CodeByMailOn else T.CodeByMailOff], byMail == true) {
            run {
                account.setCodeByMail(byMail != true)
                code = byMail == true
                AccountStep.Ready
            }
        }
    }
    Flush({ code = !code }) { Text(t[T.ShowRecoveryCode]) }
    if (code) account.recoveryCode?.let { Code(it) }
    Section(t[T.Devices]) {
        devices.forEach { d -> Line(d.name, if (d.id == account.thisDeviceId) t[T.ThisDevice] else "", d.lastSeen?.let { t.with(T.LastSeen, t.relative(core.store.now.dayOf(kotlin.time.Instant.parse(it).toEpochMilliseconds()))) }) }
    }
    SoftButton({ leaving = false }, enabled = !busy) { Text(t[T.SignOut]) }
    Flush({ leaving = true }, enabled = !busy) { Text(t[T.SignOutEverywhere]) }
    Flush(onDelete, enabled = !busy) { Text(t[T.DeleteAccount], color = MaterialTheme.colorScheme.error) }
    leaving?.let { everywhere -> Confirm(t[if (everywhere) T.SignOutEverywhere else T.SignOut], t[T.SignOutNote], t[T.SignOut], { leaving = null }) { run { account.signOut(everywhere); null } } }
}

/** First the warning, then a code by e-mail, and only with that code the account goes away. */
@Composable
private fun DeleteAccount(account: AccountBook, busy: Boolean, run: (suspend () -> AccountStep?) -> Unit, onDone: () -> Unit) {
    val core = LocalCore.current
    val t = LocalTexts.current
    var mailed by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    var waiting by remember { mutableStateOf(false) }
    var until by remember { mutableStateOf(account.leavingAtMs) }

    fun mail() = run { account.mailDeleteCode(); mailed = true; AccountStep.Ready }

    fun delete(code: String?) = run { account.deleteAccount(code); onDone(); null }
    Text(t[T.DeleteAccount], style = MaterialTheme.typography.headlineSmall)
    if (mailed) {
        Quiet(t.with(T.DeleteAccountMail, account.email ?: ""))
        MailCode(code) { code = it }
        Button({ delete(code) }, Modifier.heightIn(min = 48.dp), enabled = !busy && code.isNotBlank()) { Text(t[T.DeleteAccount]) }
        Flush(::mail, enabled = !busy) { Text(t[T.SendAgain]) }
    } else {
        Text(t[T.DeleteAccountBody], style = MaterialTheme.typography.bodyLarge)
        Button(::mail, Modifier.heightIn(min = 48.dp), enabled = !busy) { Text(t[T.DeleteAccountNext]) }
    }
    val moment = until
    if (moment == null) Flush({ waiting = true }, enabled = !busy) { Text(t[T.DeleteLater]) }
    else if (account.canLeaveNow) {
        Quiet(t[T.DeleteLaterNow])
        SoftButton({ delete(null) }, enabled = !busy) { Text(t[T.DeleteAccount]) }
    } else Quiet(t.with(T.DeleteLaterFrom, "${t.date(core.store.now.dayOf(moment))}, ${t.time(moment)}"))
    Flush(onDone, enabled = !busy) { Text(t[T.Cancel]) }
    if (waiting) Confirm(t[T.DeleteLater], t[T.DeleteLaterBody], t[T.DeleteLaterGo], { waiting = false }) { run { until = account.deleteLater(); AccountStep.Ready } }
}
