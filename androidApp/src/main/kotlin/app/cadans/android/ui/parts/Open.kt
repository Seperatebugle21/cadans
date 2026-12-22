package app.cadans.android.ui.parts

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent

/** Opens the first screen that this phone has. Not every phone has the Play Store or the same settings. */
fun Context.openFirst(vararg choices: Intent) {
    for (intent in choices) {
        try {
            return startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            continue
        }
    }
}
