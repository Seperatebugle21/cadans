package app.cadans.ios

import app.cadans.app.Trouble
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.setUnhandledExceptionHook
import kotlin.native.terminateWithUnhandledException

/**
 * Hears about an error in the shared code that is about to close the app, the only moment at which its name and place are
 * still known. The app closes after that, as it did before.
 */
@OptIn(ExperimentalNativeApi::class)
fun watchStops(about: String, place: () -> String?, write: (String) -> Unit) {
    setUnhandledExceptionHook { error ->
        try {
            write(Trouble.of(error, place(), about, stopped = true).toJson())
        } catch (_: Throwable) {
            // The first error is the one that counts.
        }
        terminateWithUnhandledException(error)
    }
}
