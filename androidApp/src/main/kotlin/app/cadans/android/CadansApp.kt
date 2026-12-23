package app.cadans.android

import android.app.Application
import android.content.Context
import app.cadans.android.platform.AndroidPlatform
import app.cadans.android.platform.AppLock
import app.cadans.android.platform.HealthReader
import app.cadans.android.platform.News
import app.cadans.android.platform.Reminders
import app.cadans.android.platform.backUp
import app.cadans.android.widget.Widgets
import app.cadans.app.AppCore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class CadansApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Opening the databases takes a moment on the first launch, when the food data is unpacked. */
    val core: Deferred<AppCore> by lazy { scope.async(Dispatchers.IO) { AppCore(AndroidPlatform(this@CadansApp)) } }

    /** Belongs to the app and not to its screen, which is made again after every rotation. */
    val lock by lazy { AppLock.of(this) }

    private var healthReadAt = 0L

    /** Whoever connected Health Connect does not have to ask for new data. A failure is quiet: the next time comes soon. */
    suspend fun refreshHealth() {
        val now = System.currentTimeMillis()
        if (now - healthReadAt < 15 * 60_000L) return
        healthReadAt = now
        try {
            HealthReader(this).update(core.await())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            healthReadAt = 0
        }
    }

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        scope.launch {
            val core = core.await()
            Reminders.schedule(this@CadansApp, core)
            core.store.revision.drop(1).debounce(1500).collect { Widgets.refresh(this@CadansApp) }
        }
        scope.launch {
            val core = core.await()
            core.social?.state?.map { (it?.me != null) to (it?.moderator == true) }?.distinctUntilChanged()?.collect { News.schedule(this@CadansApp, core) }
        }
        scope.launch {
            // Shortly after the start and after each pause in the changes. Signed out or offline this does nothing.
            val core = core.await()
            core.store.revision.debounce(4000).collect {
                if (core.account?.signedIn == true && core.sync?.hasKey == true) core.sync?.sync()
                core.social?.keepUp()
                core.products.keepUp()
                if (core.autoBackup.due()) core.backUp(this@CadansApp)
            }
        }
    }
}

val Context.cadans: CadansApp get() = applicationContext as CadansApp
