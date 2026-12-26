package app.cadans.android.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.cadans.android.R
import app.cadans.android.platform.DeviceState
import app.cadans.app.AppCore
import app.cadans.text.Texts
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val LocalCore = staticCompositionLocalOf<AppCore> { error("No core") }
val LocalTexts = staticCompositionLocalOf<Texts> { error("No texts") }
val LocalDevice = staticCompositionLocalOf<DeviceState> { error("No device preferences") }

/** Reads run one at a time next to the main thread. Tests replace this to stay predictable. */
var readDispatcher: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1)

/**
 * The result of [read], again after every change in the data. Null until the first read is done, and once more when one
 * of the [keys] changes. After a change of [also] the old result stays until the new one is there.
 */
@Composable
fun <R : Any> live(vararg keys: Any?, also: Any? = null, read: (AppCore) -> R): R? {
    val core = LocalCore.current
    val texts = LocalTexts.current
    val revision by core.store.revision.collectAsStateWithLifecycle()
    var value by remember(*keys) { mutableStateOf<R?>(null) }
    val broken = LocalBroken.current
    LaunchedEffect(revision, texts, also, broken?.turn, *keys) {
        value = try {
            withContext(readDispatcher) { read(core) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The page says so, and everything else goes on.
            (broken ?: throw e).note(core, e)
            return@LaunchedEffect
        }
    }
    return value
}
