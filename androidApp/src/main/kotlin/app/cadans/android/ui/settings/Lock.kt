package app.cadans.android.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.cadans.android.R
import app.cadans.android.platform.AppLock
import app.cadans.android.platform.OwnerCheck
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.onboarding.Toggle
import app.cadans.text.T

class Lock(val state: AppLock, val owner: OwnerCheck)

val LocalLock = staticCompositionLocalOf<Lock?> { null }

@Composable
fun LockScreen(lock: Lock) {
    val t = LocalTexts.current
    fun ask() = lock.owner.ask(t[T.UnlockTitle], lock.state::open)
    LaunchedEffect(lock) { ask() }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), Arrangement.spacedBy(24.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Icon(painterResource(R.drawable.ic_lock), null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
        Text(t[T.LockedTitle], Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Button(::ask, Modifier.heightIn(min = 52.dp)) { Text(t[T.Unlock]) }
    }
}

/** Turning the lock on asks for the owner first, which also shows that it works on this phone. */
@Composable
fun LockSwitch() {
    val lock = LocalLock.current ?: return
    val t = LocalTexts.current
    val available = lock.state.available
    Toggle(t[T.AppLock], t[if (available) T.AppLockBody else T.AppLockNoCode], lock.state.on && available, available, R.drawable.ic_lock) {
        if (lock.state.on) lock.state.on = false else lock.owner.ask(t[T.AppLock]) { lock.state.on = true }
    }
}
