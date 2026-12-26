package app.cadans.android.platform

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import app.cadans.android.BuildConfig
import app.cadans.app.ThisApp
import app.cadans.app.Trouble
import java.io.File

/** The version that runs, and on what. */
val thisApp = ThisApp(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE, "Android ${Build.VERSION.RELEASE}, ${Build.MANUFACTURER} ${Build.MODEL}")

/**
 * Writes down where it went wrong when the app stops, so that the next start can ask whether the maker may know.
 * Nothing leaves the phone here.
 */
object Stops {
    /** The page that is open, only its name. */
    @Volatile var place: String? = null

    private fun file(context: Context) = File(context.filesDir, "stopped.json")

    fun watch(context: Context) {
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            note(context, error, stopped = true)
            // Android then closes the app as always.
            before?.uncaughtException(thread, error)
        }
    }

    /** With [stopped] false it was something in the background, and the app went on. */
    fun note(context: Context, error: Throwable, stopped: Boolean) {
        try {
            val file = file(context)
            // Closing the app is worse than what went before it.
            if (stopped || !file.exists()) file.writeText(Trouble.of(error, place, thisApp.words, stopped).toJson())
        } catch (_: Throwable) {
            // There is nothing left that could help here, and Android still has to hear about the first error.
        }
    }

    /** What the last time left behind, once. */
    fun take(context: Context): String? {
        val file = file(context)
        val written = if (file.exists()) file.readText().also { file.delete() } else null
        val seen = if (Build.VERSION.SDK_INT >= 30) fromAndroid(context) else null
        return written ?: seen
    }

    /** The camera and the models are no Kotlin, and a page that hangs is no error. Android itself knows about both. */
    @RequiresApi(30)
    private fun fromAndroid(context: Context): String? {
        val preferences = DevicePreferences(context)
        val before = preferences.exitSeen
        preferences.exitSeen = System.currentTimeMillis()
        val exit = context.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(null, 0, 1).firstOrNull()?.takeIf { before > 0 && it.timestamp > before } ?: return null
        return when (exit.reason) {
            ApplicationExitInfo.REASON_CRASH_NATIVE -> "signal ${exit.status}"
            ApplicationExitInfo.REASON_ANR -> {
                val main = exit.traceInputStream?.use { it.bufferedReader().readLines() }.orEmpty().dropWhile { !it.startsWith("\"main\"") }.drop(1).takeWhile { !it.startsWith("\"") }
                Trouble.ofFrames("Not responding", main, null, thisApp.words).toJson()
            }
            else -> null
        }
    }
}
