package app.cadans.store

import app.cadans.db.Record
import app.cadans.db.Superseded
import app.cadans.db.UserDatabase
import app.cash.sqldelight.db.SqlDriver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.LocalDate
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlin.uuid.Uuid

/** Describes how one type of document is stored. */
class Shelf<T : Any>(
    val name: String,
    internal val serializer: KSerializer<T>,
    internal val idOf: (T) -> String,
    internal val dayOf: (T) -> LocalDate? = { null },
)

/** A stored version of a document as it travels through sync and backup. */
data class StoredRecord(
    val collection: String,
    val id: String,
    val day: String?,
    val payload: String,
    val clock: String,
    val deletedAt: Long?,
)

class RecordStore(driver: SqlDriver, val now: Now = SystemNow) {
    private val database = UserDatabase(driver)
    private val queries = database.recordQueries
    private val clock: HybridClock
    private val changes = MutableStateFlow(0L)

    /** Goes up after every change, so screens know when to read again. */
    val revision: StateFlow<Long> = changes.asStateFlow()

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    /** Names this device in the clock of every change. */
    val node: String

    init {
        node = setting(NODE) ?: newId().filter { it != '-' }.take(HybridClock.NODE_LENGTH).also { putSetting(NODE, it) }
        clock = HybridClock(now, node, setting(CLOCK))
    }

    fun newId(): String = Uuid.random().toString()

    fun <T : Any> save(shelf: Shelf<T>, value: T) = saveAll(shelf, listOf(value))

    fun <T : Any> saveAll(shelf: Shelf<T>, values: List<T>) {
        if (values.isEmpty()) return
        database.transaction {
            for (value in values) {
                queries.upsert(shelf.name, shelf.idOf(value), shelf.dayOf(value)?.toString(), json.encodeToString(shelf.serializer, value), tick(), null, 1)
            }
        }
        changed()
    }

    fun <T : Any> get(shelf: Shelf<T>, id: String): T? =
        queries.byId(shelf.name, id).executeAsOneOrNull()?.takeIf { it.deletedAt == null }?.let { decode(shelf, it) }

    fun <T : Any> all(shelf: Shelf<T>): List<T> = queries.live(shelf.name).executeAsList().mapNotNull { decode(shelf, it) }

    fun <T : Any> between(shelf: Shelf<T>, from: LocalDate, to: LocalDate): List<T> =
        queries.liveBetween(shelf.name, from.toString(), to.toString()).executeAsList().mapNotNull { decode(shelf, it) }

    /** Like [between], for the documents in which the text field [field] holds [value]. */
    fun <T : Any> between(shelf: Shelf<T>, from: LocalDate, to: LocalDate, field: String, value: String): List<T> =
        queries.liveBetweenLike(shelf.name, from.toString(), to.toString(), holds(field, value)).executeAsList().mapNotNull { decode(shelf, it) }

    /** The documents of the last day that has one in which [field] holds [value]. */
    fun <T : Any> newest(shelf: Shelf<T>, field: String, value: String): List<T> =
        queries.newestLike(shelf.name, holds(field, value)).executeAsList().mapNotNull { decode(shelf, it) }

    fun firstDay(shelf: Shelf<*>): LocalDate? = queries.firstDay(shelf.name).executeAsOne().MIN?.let(LocalDate::parse)

    /** Documents are always written by [json], so a field looks the same everywhere. */
    private fun holds(field: String, value: String) = "%\"$field\":\"$value\"%"

    /** Moves the document to the trash. It stays recoverable for [TRASH_DAYS] days. */
    fun <T : Any> delete(shelf: Shelf<T>, id: String) {
        val row = queries.byId(shelf.name, id).executeAsOneOrNull() ?: return
        if (row.deletedAt != null) return
        queries.upsert(row.collection, row.id, row.day, row.payload, tick(), now.ms(), 1)
        changed()
    }

    fun trash(): List<StoredRecord> = queries.trashed(now.ms() - TRASH_DAYS * DAY_MS) { collection, id, day, payload, clock, deletedAt, _ ->
        StoredRecord(collection, id, day, payload, clock, deletedAt)
    }.executeAsList()

    fun restore(collection: String, id: String) {
        val row = queries.byId(collection, id).executeAsOneOrNull() ?: return
        queries.upsert(row.collection, row.id, row.day, row.payload, tick(), null, 1)
        changed()
    }

    /** An unreadable document is skipped here but stays in the database, so nothing is lost. */
    fun <T : Any> read(shelf: Shelf<T>, record: StoredRecord): T? =
        runCatching { json.decodeFromString(shelf.serializer, record.payload) }.getOrNull()

    private fun <T : Any> decode(shelf: Shelf<T>, row: Record): T? = read(shelf, row.toStored())

    // Sync and backup

    fun snapshot(): List<StoredRecord> = queries.everything().executeAsList().map { it.toStored() }

    fun pending(max: Int): List<StoredRecord> = queries.dirty(max.toLong()).executeAsList().map { it.toStored() }

    fun pendingCount(): Int = queries.dirtyCount().executeAsOne().toInt()

    /** Only clears the flag when the version did not change while it was being uploaded. */
    fun confirm(records: List<StoredRecord>) = database.transaction {
        records.forEach { queries.markClean(it.collection, it.id, it.clock) }
    }

    enum class Merge { Applied, KeptLocal, Same }

    /**
     * Merges a version from elsewhere. The newest clock wins; the losing version goes to the
     * conflict history when it held different content that had not been synced yet.
     */
    fun merge(incoming: List<StoredRecord>, fromSync: Boolean): Map<Merge, Int> {
        val counts = mutableMapOf<Merge, Int>()
        database.transaction {
            for (record in incoming) {
                clock.observe(record.clock)
                val local = queries.byId(record.collection, record.id).executeAsOneOrNull()
                val result = when {
                    local == null || local.clock < record.clock -> {
                        if (local != null && local.payload != record.payload && (local.dirty == 1L || !fromSync)) archive(local.toStored())
                        write(record, dirty = !fromSync)
                        Merge.Applied
                    }
                    local.clock == record.clock -> Merge.Same
                    else -> {
                        if (local.payload != record.payload) archive(record)
                        Merge.KeptLocal
                    }
                }
                counts[result] = (counts[result] ?: 0) + 1
            }
        }
        if ((counts[Merge.Applied] ?: 0) > 0) changed()
        return counts
    }

    fun conflictHistory(collection: String, id: String): List<StoredRecord> =
        queries.supersededFor(collection, id).executeAsList().map(Superseded::toStored)

    fun conflictCount(): Int = queries.supersededCount().executeAsOne().toInt()

    fun markAllPending() = queries.markAllDirty()

    fun cleanUp() {
        val before = now.ms() - TRASH_DAYS * DAY_MS
        queries.purgeTrash(before)
        queries.purgeSuperseded(before)
    }

    /** Wipes this device. Used for account and data deletion only. */
    fun eraseEverything() {
        database.transaction {
            queries.eraseRecords()
            queries.eraseSuperseded()
            queries.eraseSettings()
        }
        changed()
    }

    fun setting(name: String): String? = queries.getSetting(name).executeAsOneOrNull()

    fun putSetting(name: String, content: String?) {
        if (content == null) queries.deleteSetting(name) else queries.putSetting(name, content)
    }

    private fun write(record: StoredRecord, dirty: Boolean) =
        queries.upsert(record.collection, record.id, record.day, record.payload, record.clock, record.deletedAt, if (dirty) 1 else 0)

    private fun archive(record: StoredRecord) =
        queries.archive(record.collection, record.id, record.payload, record.clock, now.ms())

    private fun tick(): String = clock.tick().also { putSetting(CLOCK, it) }

    private fun changed() = changes.update { it + 1 }

    /** For a setting that a page shows. Most of them nobody waits for. */
    internal fun tell() = changed()

    companion object {
        const val TRASH_DAYS = 30
        private const val DAY_MS = 86_400_000L
        private const val NODE = "node"
        private const val CLOCK = "clock"

        val schema get() = UserDatabase.Schema
    }
}

private fun Record.toStored() = StoredRecord(collection, id, day, payload, clock, deletedAt)

private fun Superseded.toStored() = StoredRecord(collection, id, null, payload, clock, null)
