package app.cadans.sync

import app.cadans.store.RecordStore
import app.cadans.store.StoredRecord
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.io.encoding.Base64

@Serializable
private data class BackupFile(
    val format: String = FORMAT,
    val version: Int = 1,
    val rounds: Int,
    val salt: String,
    val body: String,
) {
    companion object {
        const val FORMAT = "cadans-backup"
    }
}

@Serializable
private data class BackupRecord(val c: String, val i: String, val d: String? = null, val p: String, val k: String, val x: Long? = null)

class NotABackupException : Exception("This file is not a backup of this app")

data class RestoreResult(val added: Int, val alreadyThere: Int, val keptNewer: Int)

/** Encrypted backups for safekeeping, and a readable export for data portability. */
class Backup(private val store: RecordStore) {
    private val json = Json { ignoreUnknownKeys = true }

    @Throws(Exception::class)
    suspend fun create(password: String): String {
        require(password.length >= MIN_PASSWORD) { "A backup password needs at least $MIN_PASSWORD characters" }
        val records = store.snapshot().map { BackupRecord(it.collection, it.id, it.day, it.payload, it.clock, it.deletedAt) }
        val salt = Vault.salt()
        val key = Vault.stretch(password, salt, ROUNDS)
        val body = Vault.seal(key, json.encodeToString(records).encodeToByteArray(), BackupFile.FORMAT)
        return json.encodeToString(BackupFile(rounds = ROUNDS, salt = Base64.encode(salt), body = body))
    }

    /** Merges a backup into the current data. Newer versions on this device are kept, never overwritten. */
    @Throws(Exception::class)
    suspend fun restore(file: String, password: String): RestoreResult {
        val backup = try {
            json.decodeFromString<BackupFile>(file)
        } catch (e: IllegalArgumentException) {
            throw NotABackupException()
        }
        if (backup.format != BackupFile.FORMAT || backup.version != 1 || backup.rounds !in 100_000..5_000_000) throw NotABackupException()
        val key = Vault.stretch(password, Base64.decode(backup.salt), backup.rounds)
        val records = json.decodeFromString<List<BackupRecord>>(Vault.open(key, backup.body, BackupFile.FORMAT).decodeToString())
        val counts = store.merge(records.map { StoredRecord(it.c, it.i, it.d, it.p, it.k, it.x) }, fromSync = false)
        return RestoreResult(counts[RecordStore.Merge.Applied] ?: 0, counts[RecordStore.Merge.Same] ?: 0, counts[RecordStore.Merge.KeptLocal] ?: 0)
    }

    /** Readable JSON of everything the app stores about the user (GDPR article 20). Not encrypted. */
    fun export(): String {
        val byKind = store.snapshot().filter { it.deletedAt == null }.groupBy { it.collection }
        val pretty = Json { prettyPrint = true }
        return pretty.encodeToString(
            JsonElement.serializer(),
            buildJsonObject {
                put("exportedAt", store.now.ms())
                for ((kind, records) in byKind) {
                    put(kind, kotlinx.serialization.json.JsonArray(records.map { Json.parseToJsonElement(it.payload) }))
                }
            },
        )
    }

    companion object {
        const val MIN_PASSWORD = 10

        /** PBKDF2-HMAC-SHA256, the OWASP recommendation at the time of writing. */
        private const val ROUNDS = 600_000
    }
}
