package app.cadans.sync

import app.cadans.store.RecordStore
import app.cadans.store.StoredRecord
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.io.encoding.Base64

sealed interface SyncState {
    data object Idle : SyncState
    data object Running : SyncState
    data class Done(val atMs: Long, val sent: Int, val received: Int) : SyncState
    data class Failed(val problem: CloudProblem) : SyncState

    /** The key is not on this device yet: it needs the code from an e-mail, or the recovery code. */
    data object Locked : SyncState
}

@Serializable
private data class SealedRecord(val c: String, val i: String, val d: String? = null, val p: String, val x: Long? = null)

@Serializable
private data class KeyDraft(val wrapped: String, val key: String, val code: String)

/**
 * End-to-end encrypted sync. The server sees an opaque key, a clock and a ciphertext for each
 * document, so it can order versions without knowing what they are.
 */
class SyncEngine(private val store: RecordStore, private val cloud: Cloud, private val secrets: SecretStore) {
    private val json = Json { ignoreUnknownKeys = true }
    private val running = Mutex()
    private val mutable = MutableStateFlow<SyncState>(SyncState.Idle)
    val state: StateFlow<SyncState> = mutable.asStateFlow()

    val hasKey: Boolean get() = secrets.read(KEY) != null

    /** The code that unlocks the data on a new device without an e-mail. Kept so that somebody can look it up again. */
    val recoveryCode: String? get() = if (hasKey) secrets.read(CODE) else null

    /**
     * Prepares this account for sync. Returns a recovery code when the data key was made on this
     * device, or null when the account already has a key from elsewhere.
     */
    @Throws(Exception::class)
    suspend fun setUp(): String? {
        cloud.envelope()?.let { return adopt(it) }
        val key = Vault.randomKey()
        val code = RecoveryCode.generate()
        val salt = Vault.salt()
        val wrapped = Vault.seal(Vault.stretch(code.filter { it != '-' }, salt, CODE_ROUNDS), key, ENVELOPE)
        val envelope = KeyEnvelope(Base64.encode(salt), CODE_ROUNDS, wrapped)
        // Kept before sending: if the reply gets lost, the next attempt recognises its own envelope.
        // Without this the account would be locked with a code that nobody has seen.
        secrets.write(DRAFT, json.encodeToString(KeyDraft(wrapped, Base64.encode(key), code)))
        try {
            cloud.saveEnvelope(envelope)
        } catch (e: CloudException) {
            if (e.problem == CloudProblem.Offline) throw e
            return adopt(cloud.envelope() ?: throw e)
        }
        return adopt(envelope)
    }

    private fun adopt(envelope: KeyEnvelope): String? {
        val draft = secrets.read(DRAFT)?.let { json.decodeFromString<KeyDraft>(it) }
        if (draft == null || draft.wrapped != envelope.wrapped) return null
        open(draft.key, draft.code)
        return draft.code
    }

    /** Unlocks existing data on a new device. */
    @Throws(Exception::class)
    suspend fun unlock(recoveryCode: String) {
        val code = RecoveryCode.normalize(recoveryCode) ?: throw WrongSecretException()
        val envelope = cloud.envelope() ?: throw CloudException(CloudProblem.Server, "no key envelope")
        val key = Vault.open(Vault.stretch(code, Base64.decode(envelope.salt), envelope.rounds), envelope.wrapped, ENVELOPE)
        open(Base64.encode(key), code.chunked(4).joinToString("-"))
    }

    /** Leaves a copy of the key on the server, which gives it back after a code by e-mail. */
    internal suspend fun keep() = cloud.keepKey(KeptKey(checkNotNull(secrets.read(KEY)), recoveryCode))

    /** Opens the data with the copy that the server gives. False when it gives none, or one that does not fit what is stored there. */
    internal suspend fun openWithKept(): Boolean {
        val kept = cloud.keptKey() ?: return false
        val first = cloud.pull(0, 1).firstOrNull()
        try {
            if (first != null) Vault.open(Base64.decode(kept.key), first.body, first.key)
        } catch (_: WrongSecretException) {
            return false
        }
        open(kept.key, kept.code)
        return true
    }

    private fun open(key: String, code: String?) {
        secrets.write(KEY, key)
        secrets.write(CODE, code)
        secrets.write(DRAFT, null)
        store.putSetting(CURSOR, null)
        store.markAllPending()
    }

    /** Runs one full sync. Safe to call at any time: a second call while one is running does nothing. */
    @Throws(Exception::class)
    suspend fun sync() {
        if (cloud.session == null || !running.tryLock()) return
        try {
            val key = secrets.read(KEY)?.let(Base64::decode)
            if (key == null) {
                mutable.value = SyncState.Locked
                return
            }
            mutable.value = SyncState.Running
            mutable.value = try {
                val received = receive(key)
                val sent = send(key)
                store.cleanUp()
                SyncState.Done(store.now.ms(), sent, received)
            } catch (e: CloudException) {
                SyncState.Failed(e.problem)
            } catch (e: WrongSecretException) {
                SyncState.Locked
            }
        } finally {
            if (mutable.value == SyncState.Running) mutable.value = SyncState.Idle
            running.unlock()
        }
    }

    fun forget() {
        listOf(KEY, CODE, DRAFT).forEach { secrets.write(it, null) }
        store.putSetting(CURSOR, null)
        mutable.value = SyncState.Idle
    }

    private suspend fun receive(key: ByteArray): Int {
        var total = 0
        while (true) {
            val after = store.setting(CURSOR)?.toLongOrNull() ?: 0
            val page = retrying { cloud.pull(after, PAGE) }
            if (page.isEmpty()) return total
            val records = page.map { item ->
                val sealed = json.decodeFromString<SealedRecord>(Vault.open(key, item.body, item.key).decodeToString())
                StoredRecord(sealed.c, sealed.i, sealed.d, sealed.p, item.clock, sealed.x)
            }
            total += store.merge(records, fromSync = true)[RecordStore.Merge.Applied] ?: 0
            // The cursor moves only after the page is stored, so an interruption repeats a page
            // instead of skipping it.
            store.putSetting(CURSOR, page.maxOf { it.seq }.toString())
            if (page.size < PAGE) return total
        }
    }

    private suspend fun send(key: ByteArray): Int {
        var total = 0
        while (true) {
            val batch = store.pending(BATCH)
            if (batch.isEmpty()) return total
            val sealed = batch.associateBy { Vault.fingerprint(key, "${it.collection}/${it.id}") }
            val items = sealed.map { (name, record) ->
                val body = json.encodeToString(SealedRecord(record.collection, record.id, record.day, record.payload, record.deletedAt))
                CloudItem(name, record.clock, Vault.seal(key, body.encodeToByteArray(), name))
            }
            val rejected = retrying { cloud.push(items) }.toSet()
            store.confirm(sealed.filterKeys { it !in rejected }.values.toList())
            total += items.size - rejected.size
            if (rejected.isNotEmpty()) {
                // The server holds newer versions. Receiving them moves ours to the conflict
                // history, which only works while they are still marked as not uploaded.
                receive(key)
                val stuck = store.pending(BATCH).any { left -> sealed.any { (name, sent) -> name in rejected && sent.id == left.id && sent.clock == left.clock } }
                if (stuck) throw CloudException(CloudProblem.Server, "rejected items did not resolve")
            }
        }
    }

    private suspend fun <T> retrying(block: suspend () -> T): T {
        repeat(RETRIES) { attempt ->
            try {
                return block()
            } catch (e: CloudException) {
                if (e.problem != CloudProblem.Offline && e.problem != CloudProblem.Server) throw e
                delay(500L shl attempt)
            }
        }
        return block()
    }

    private companion object {
        const val KEY = "data_key"
        const val CODE = "recovery_code"
        const val DRAFT = "data_key_draft"
        const val CURSOR = "sync_cursor"
        const val ENVELOPE = "cadans-key"
        const val PAGE = 500
        const val BATCH = 200
        const val RETRIES = 2

        /** The recovery code already has 120 random bits; stretching is only a second line of defence. */
        const val CODE_ROUNDS = 210_000
    }
}
