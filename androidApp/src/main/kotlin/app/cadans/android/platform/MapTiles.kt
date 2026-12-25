package app.cadans.android.platform

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/** One square of the map of the world. At zoom 0 one square is the whole world, and every step has four times as many. */
data class MapTile(val zoom: Int, val x: Int, val y: Int)

/**
 * Squares of the map of OpenStreetMap. Their rules ask for a name, for no more than two at a time and to keep what was
 * already asked, so a square stays on the phone for a month.
 */
class MapTiles(private val folder: File, private val get: (MapTile) -> ByteArray = ::download) {
    private val ready = ConcurrentHashMap<MapTile, ImageBitmap>()
    private val doors = Semaphore(2)

    fun known(tile: MapTile): ImageBitmap? = ready[tile]

    /** Null when there is no internet and the square was never seen before. */
    suspend fun load(tile: MapTile): ImageBitmap? = ready[tile] ?: withContext(Dispatchers.IO) {
        val file = File(folder, "${tile.zoom}-${tile.x}-${tile.y}.png")
        val fresh = file.exists() && System.currentTimeMillis() - file.lastModified() < MONTH
        val bytes = if (fresh) file.readBytes() else {
            try {
                doors.withPermit { get(tile) }.also { keep(file, it) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // An old map is better than none.
                if (file.exists()) file.readBytes() else return@withContext null
            }
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()?.also {
            if (ready.size > KEPT) ready.clear()
            ready[tile] = it
        }
    }

    private fun keep(file: File, bytes: ByteArray) {
        folder.mkdirs()
        file.writeBytes(bytes)
        val all = folder.listFiles().orEmpty()
        if (all.size > STORED) all.sortedBy { it.lastModified() }.take(all.size - STORED * 3 / 4).forEach { it.delete() }
    }

    companion object {
        const val DEEPEST = 18
        private const val MONTH = 30L * 24 * 3600 * 1000
        private const val KEPT = 80
        private const val STORED = 600

        private fun download(tile: MapTile): ByteArray {
            val connection = URL("https://tile.openstreetmap.org/${tile.zoom}/${tile.x}/${tile.y}.png").openConnection() as HttpURLConnection
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("User-Agent", "Cadans/1.0 (Android; app.cadans)")
            return try {
                check(connection.responseCode == 200)
                connection.inputStream.use { it.readBytes() }
            } finally {
                connection.disconnect()
            }
        }
    }
}
