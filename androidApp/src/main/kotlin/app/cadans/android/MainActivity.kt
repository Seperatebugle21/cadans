package app.cadans.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import app.cadans.android.platform.DevicePreferences
import app.cadans.android.platform.DeviceState
import app.cadans.android.ui.CadansRoot
import app.cadans.app.AppCore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        var core by mutableStateOf<AppCore?>(null)
        installSplashScreen().setKeepOnScreenCondition { core == null }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch { core = cadans.core.await() }
        val device = DeviceState(DevicePreferences(this))
        setContent { core?.let { CadansRoot(it, device) } }
    }
}
