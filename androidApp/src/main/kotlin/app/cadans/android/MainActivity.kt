package app.cadans.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.cadans.android.platform.DevicePreferences
import app.cadans.android.platform.DeviceState
import app.cadans.android.platform.News
import app.cadans.android.platform.PhoneOwnerCheck
import app.cadans.android.platform.SignInReturn
import app.cadans.android.platform.hideFromRecents
import app.cadans.android.ui.CadansRoot
import app.cadans.android.ui.settings.Lock
import app.cadans.app.AppCore
import app.cadans.sync.CloudException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var core by mutableStateOf<AppCore?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setKeepOnScreenCondition { core == null }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch {
            val opened = cadans.core.await()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) opened.reports.card.cameIn()
            core = opened
        }
        SignInReturn.take(intent)
        News.take(intent)
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { lookForNews(cadans.core.await()) } }
        lifecycleScope.launch(Dispatchers.IO) { repeatOnLifecycle(Lifecycle.State.STARTED) { followHealth() } }
        val device = DeviceState(DevicePreferences(this))
        val lock = Lock(cadans.lock, PhoneOwnerCheck(this))
        setContent {
            val hide = lock.state.on
            LaunchedEffect(hide) { hideFromRecents(hide) }
            core?.let { CadansRoot(it, device, lock = lock) }
        }
    }

    /** As long as the app is open. Nearly always the answer is that nothing changed, which costs a few bytes. */
    private suspend fun lookForNews(core: AppCore) {
        while (true) {
            delay(45_000)
            try {
                core.social?.peek()
            } catch (_: CloudException) {
                // The pages themselves say what is wrong.
            }
            News.tell(this, core)
        }
    }

    /** Every time the app opens, and then as long as it stays open. */
    private suspend fun followHealth() {
        while (true) {
            cadans.refreshHealth()
            delay(10 * 60_000L)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        SignInReturn.take(intent)
        News.take(intent)
    }

    override fun onStart() {
        super.onStart()
        cadans.lock.returned(duringWorkout = core?.training?.activeWorkout() != null)
        core?.reports?.card?.cameIn()
    }

    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations) return
        cadans.lock.left()
        core?.reports?.card?.wentOut()
    }
}
