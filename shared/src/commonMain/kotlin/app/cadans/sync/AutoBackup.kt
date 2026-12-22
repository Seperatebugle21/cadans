package app.cadans.sync

import app.cadans.store.RecordStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.io.encoding.Base64
import kotlin.time.Instant

/** A folder outside the app that the user picked. The answers tell whether it worked, because Swift and Kotlin cannot throw to each other. */
interface BackupFolder {
    /** The names of the files, or null when the folder cannot be reached. */
    fun names(): List<String>?

    /** Writes a new file and reads it back. True only when the file holds exactly [text]. */
    fun write(name: String, text: String): Boolean

    fun delete(name: String): Boolean
}

/** [folder] is what the system needs to find the folder again. Belongs to this device and is not synced. */
@Serializable
data class AutoBackupState(
    val folder: String,
    val folderName: String,
    val lastMs: Long? = null,
    val triedMs: Long = 0,
    val failing: Boolean = false,
    /** The newest change in the last backup, so that a day without changes needs no new file. */
    val newest: String = "",
)

/** Encrypted backups without asking, once on every day that something changed. */
class AutoBackup internal constructor(private val store: RecordStore, private val backup: Backup, private val secrets: SecretStore) {
    val state: AutoBackupState? get() = store.setting(SETTING)?.let { Json.decodeFromString(it) }

    /** Only the key made from the password is kept, in the safe place of the phone. */
    @Throws(Exception::class)
    suspend fun turnOn(password: String, folder: String, folderName: String) = withContext(Dispatchers.Default) {
        val lock = Backup.lock(password)
        secrets.write(SECRET, "${Base64.encode(lock.salt)} ${Base64.encode(lock.key)}")
        keep(AutoBackupState(folder, folderName))
    }

    fun move(folder: String, folderName: String) = keep(state?.copy(folder = folder, folderName = folderName, triedMs = 0, newest = ""))

    /** The files that were made stay where they are. */
    fun turnOff() {
        secrets.write(SECRET, null)
        keep(null)
    }

    fun due(): Boolean {
        val state = state ?: return false
        val now = store.now.ms()
        if (state.failing) return now - state.triedMs > HOUR_MS || now < state.triedMs
        val last = state.lastMs ?: return true
        return store.now.dayOf(last) != store.now.today() && newestChange() != state.newest
    }

    /** Makes a backup and removes the ones that are no longer needed. False when it did not work, which [state] then also tells. */
    @Throws(Exception::class)
    suspend fun run(folder: BackupFolder): Boolean = withContext(Dispatchers.Default) {
        val before = state ?: return@withContext false
        val now = store.now.ms()
        val newest = newestChange()
        val lock = secrets.read(SECRET)?.split(' ')?.map(Base64::decode)?.let { (salt, key) -> Backup.Lock(salt, key) }
        val moment = Instant.fromEpochMilliseconds(now).toString().take(16).replace(':', '-')
        val worked = lock != null && folder.write("$PREFIX${store.node}-$moment$SUFFIX", backup.create(lock))
        if (worked) clean(folder)
        // Somebody can change the folder or switch this off while it is busy.
        if (state?.folder == before.folder) keep(before.copy(lastMs = if (worked) now else before.lastMs, triedMs = now, failing = !worked, newest = if (worked) newest else before.newest))
        worked
    }

    /** Keeps the last few and the last one of each month. Files of another device or made by hand are never touched. */
    private fun clean(folder: BackupFolder) {
        val mine = folder.names().orEmpty().filter { NAME.matchEntire(it)?.groupValues?.get(1) == store.node }.sortedDescending()
        val months = mine.distinctBy { NAME.matchEntire(it)!!.groupValues[2] }.take(MONTHS)
        for (name in mine.drop(DAYS) - months.toSet()) folder.delete(name)
    }

    private fun newestChange(): String = store.snapshot().maxOfOrNull { it.clock }.orEmpty()

    private fun keep(state: AutoBackupState?) = store.putSetting(SETTING, state?.let { Json.encodeToString(it) })

    companion object {
        const val DAYS = 7
        const val MONTHS = 12
        private const val HOUR_MS = 3_600_000L
        private const val SETTING = "auto_backup"
        private const val SECRET = "auto_backup"
        private const val PREFIX = "cadans-auto-"
        private const val SUFFIX = ".cadans"
        private val NAME = Regex("""cadans-auto-([0-9a-z]+)-(\d{4}-\d{2})-\d{2}T\d{2}-\d{2}\.cadans""")
    }
}
