package app.cadans.android.platform

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Decides when the app asks for the owner of the phone again. The phone itself does the asking. */
class AppLock(private val stored: DevicePreferences, private val phoneHasCode: () -> Boolean, private val elapsedMs: () -> Long = SystemClock::elapsedRealtime) {
    private var onState by mutableStateOf(stored.locks)
    private var leftAt: Long? = null

    /** Without a code on the phone nobody could open the app again, so then there is no lock. */
    val available: Boolean get() = phoneHasCode()

    var on: Boolean
        get() = onState
        set(value) { stored.locks = value; onState = value }

    var locked by mutableStateOf(stored.locks && phoneHasCode())
        private set

    fun left() {
        leftAt = elapsedMs()
    }

    fun returned(duringWorkout: Boolean) {
        val since = leftAt ?: return
        leftAt = null
        if (on && !duringWorkout && elapsedMs() - since >= AWAY_MS) locked = true
        if (!available) locked = false
    }

    fun open() {
        locked = false
    }

    companion object {
        const val AWAY_MS = 60_000L

        fun of(context: Context) = AppLock(DevicePreferences(context), { context.getSystemService(KeyguardManager::class.java).isDeviceSecure })
    }
}

/** Asks for a fingerprint, a face or the code of the phone. */
fun interface OwnerCheck {
    fun ask(title: String, onProven: () -> Unit)
}

/** Has to be created before the activity starts, because of the result it waits for on older phones. */
class PhoneOwnerCheck(private val activity: ComponentActivity) : OwnerCheck {
    private var proven: (() -> Unit)? = null
    private val older = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { if (it.resultCode == Activity.RESULT_OK) proven?.invoke() }

    override fun ask(title: String, onProven: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            prompt(title, onProven)
        } else {
            proven = onProven
            @Suppress("DEPRECATION")
            activity.getSystemService(KeyguardManager::class.java).createConfirmDeviceCredentialIntent(title, null)?.let(older::launch)
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun prompt(title: String, onProven: () -> Unit) {
        val answer = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onProven()
        }
        BiometricPrompt.Builder(activity).setTitle(title)
            .setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL)
            .build().authenticate(CancellationSignal(), activity.mainExecutor, answer)
    }
}

/** Keeps the contents out of the overview of recent apps. Before Android 13 that also stops screenshots. */
fun Activity.hideFromRecents(hide: Boolean) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        setRecentsScreenshotEnabled(!hide)
    } else if (hide) {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    } else {
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}
