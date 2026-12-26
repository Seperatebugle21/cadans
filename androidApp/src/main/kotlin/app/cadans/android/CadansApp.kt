package app.cadans.android

import android.app.Application
import android.content.Context
import android.os.SystemClock
import app.cadans.android.platform.AndroidPlatform
import app.cadans.android.platform.AppLock
import app.cadans.android.platform.DevicePreferences
import app.cadans.android.platform.HealthReader
import app.cadans.android.platform.HealthWorker
import app.cadans.android.platform.News
import app.cadans.android.platform.Reminders
import app.cadans.android.platform.Stops
import app.cadans.android.platform.backUp
import app.cadans.android.widget.Widgets
import app.cadans.app.AppCore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class CadansApp : Application() {
    /** Something in the background that goes wrong is written down, and the app goes on. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, error -> Stops.note(this, error, stopped = false) })

    /** Opening the databases takes a moment on the first launch, when the food data is unpacked. */
    val core: Deferred<AppCore> by lazy { scope.async(Dispatchers.IO) { AppCore(AndroidPlatform(this@CadansApp)).also { core -> Stops.take(this@CadansApp)?.let(core.troubles::put) } } }

    /** Belongs to the app and not to its screen, which is made again after every rotation. */
    val lock by lazy { AppLock.of(this) }

    private val readingHealth = Mutex()
    private var healthReadAt: Long? = null

    /**
     * Whoever connected Health Connect does not have to ask for new data. Gives how much was new. A failure is quiet: the
     * next time comes soon. Somebody who goes back and forth between two apps does not start it again every time.
     */
    suspend fun refreshHealth(): Int = readingHealth.withLock {
        val before = healthReadAt
        val justNow = before != null && SystemClock.elapsedRealtime() - before < 60_000
        if (!DevicePreferences(this).healthConnected || justNow) return@withLock 0
        try {
            HealthReader(this).update(core.await()).also { healthReadAt = SystemClock.elapsedRealtime() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            0
        }
    }

    private suspend fun going(work: suspend () -> Unit) {
        try {
            work()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Stops.note(this, e, stopped = false)
        }
    }

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        Stops.watch(this)
        scope.launch {
            val core = core.await()
            Reminders.schedule(this@CadansApp, core)
            going { HealthWorker.schedule(this@CadansApp) }
            core.store.revision.drop(1).debounce(1500).collect { going { Widgets.refresh(this@CadansApp) } }
        }
        scope.launch {
            val core = core.await()
            core.social?.state?.map { (it?.me != null) to (it?.moderator == true) }?.distinctUntilChanged()?.collect { going { News.schedule(this@CadansApp, core) } }
        }
        scope.launch {
            // Shortly after the start and after each pause in the changes. Signed out or offline this does nothing.
            val core = core.await()
            core.store.revision.debounce(4000).collect {
                // One by one, so that a fault in the first does not keep the others from their work.
                going { if (core.account?.signedIn == true && core.sync?.hasKey == true) core.sync?.sync() }
                going { core.social?.keepUp() }
                going { core.products.keepUp() }
                going { core.updates.keepUp() }
                going { if (core.autoBackup.due()) core.backUp(this@CadansApp) }
            }
        }
    }
}

val Context.cadans: CadansApp get() = applicationContext as CadansApp
