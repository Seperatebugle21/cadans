package app.cadans.android.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cadans.android.R
import app.cadans.android.platform.AppLock
import app.cadans.android.platform.OwnerCheck
import app.cadans.android.ui.LocalGround
import app.cadans.android.ui.LocalTexts
import app.cadans.android.ui.StatusBarOn
import app.cadans.android.ui.onboarding.Toggle
import app.cadans.android.ui.parts.Glyph
import app.cadans.android.ui.parts.Go
import app.cadans.android.ui.parts.Headline
import app.cadans.android.ui.parts.LocalArrival
import app.cadans.android.ui.parts.arrive
import app.cadans.android.ui.parts.rememberArrival
import app.cadans.text.T

class Lock(val state: AppLock, val owner: OwnerCheck)

val LocalLock = staticCompositionLocalOf<Lock?> { null }

@Composable
fun LockScreen(lock: Lock) {
    val t = LocalTexts.current
    fun ask() = lock.owner.ask(t[T.UnlockTitle], lock.state::open)
    LaunchedEffect(lock) { ask() }
    StatusBarOn(LocalGround.current)
    CompositionLocalProvider(LocalArrival provides rememberArrival()) {
        Column(Modifier.fillMaxSize().background(LocalGround.current.field).safeDrawingPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 560.dp).weight(1f), Arrangement.spacedBy(20.dp, Alignment.CenterVertically)) {
                Glyph(R.drawable.ic_lock, modifier = Modifier.arrive(0).size(72.dp))
                Headline(t[T.LockedTitle], Modifier.arrive(1), MaterialTheme.typography.displaySmall.copy(fontSize = 58.sp))
            }
            Go(t[T.Unlock], ::ask, Modifier.widthIn(max = 560.dp).arrive(2))
        }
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
