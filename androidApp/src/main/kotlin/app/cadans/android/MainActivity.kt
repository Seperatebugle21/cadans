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
import androidx.lifecycle.lifecycleScope
import app.cadans.android.platform.DevicePreferences
import app.cadans.android.platform.DeviceState
import app.cadans.android.platform.News
import app.cadans.android.platform.PhoneOwnerCheck
import app.cadans.android.platform.SignInReturn
import app.cadans.android.platform.hideFromRecents
import app.cadans.android.ui.CadansRoot
import app.cadans.android.ui.settings.Lock
import app.cadans.app.AppCore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var core by mutableStateOf<AppCore?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setKeepOnScreenCondition { core == null }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch { core = cadans.core.await() }
        SignInReturn.take(intent)
        News.take(intent)
        val device = DeviceState(DevicePreferences(this))
        val lock = Lock(cadans.lock, PhoneOwnerCheck(this))
        setContent {
            val hide = lock.state.on
            LaunchedEffect(hide) { hideFromRecents(hide) }
            core?.let { CadansRoot(it, device, lock = lock) }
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
        if (DevicePreferences(this).healthConnected) lifecycleScope.launch(Dispatchers.IO) { cadans.refreshHealth() }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) cadans.lock.left()
    }
}
