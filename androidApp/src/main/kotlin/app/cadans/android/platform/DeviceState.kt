package app.cadans.android.platform

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The device choices as Compose state, so a change shows at once. */
class DeviceState(private val stored: DevicePreferences) {
    private var languageState by mutableStateOf(stored.language)
    private var themeState by mutableStateOf(stored.theme)
    private var mapsState by mutableStateOf(stored.showsMaps)
    private var healthState by mutableStateOf(stored.healthConnected)

    var language: String
        get() = languageState
        set(value) { stored.language = value; languageState = value }
    var theme: String
        get() = themeState
        set(value) { stored.theme = value; themeState = value }
    var showsMaps: Boolean
        get() = mapsState
        set(value) { stored.showsMaps = value; mapsState = value }
    var healthConnected: Boolean
        get() = healthState
        set(value) { stored.healthConnected = value; healthState = value }
}
