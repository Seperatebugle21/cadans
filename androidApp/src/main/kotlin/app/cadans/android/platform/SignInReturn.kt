package app.cadans.android.platform

import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow

/** The way back from signing in with another company. Android may have closed the app while the browser was open, so it waits here for a screen. */
object SignInReturn {
    val address = MutableStateFlow<String?>(null)

    fun take(intent: Intent) {
        val data = intent.data ?: return
        if (intent.action != Intent.ACTION_VIEW || data.scheme != "cadans" || data.host != "login") return
        address.value = data.toString()
        // A rotation gives the same intent again, and a code works once.
        intent.data = null
    }
}
