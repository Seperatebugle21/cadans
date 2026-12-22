package app.cadans.sync

import dev.whyoleg.cryptography.BinarySize.Companion.bits
import dev.whyoleg.cryptography.CryptographyProvider
import dev.whyoleg.cryptography.algorithms.AES
import dev.whyoleg.cryptography.algorithms.HMAC
import dev.whyoleg.cryptography.algorithms.PBKDF2
import dev.whyoleg.cryptography.algorithms.SHA256
import dev.whyoleg.cryptography.random.CryptographyRandom
import kotlin.io.encoding.Base64

/** Keychain on iOS, a Keystore-wrapped store on Android. */
interface SecretStore {
    fun read(name: String): String?
    fun write(name: String, value: String?)
}

class WrongSecretException : Exception("The code or password is not correct, or the data was damaged")

/** AES-256-GCM with a random nonce per message. The nonce is stored in front of the ciphertext. */
internal object Vault {
    private val provider get() = CryptographyProvider.Default

    fun randomKey(): ByteArray = CryptographyRandom.nextBytes(32)

    suspend fun seal(key: ByteArray, plain: ByteArray, context: String): String =
        Base64.encode(cipher(key).encrypt(plain, context.encodeToByteArray()))

    /** [context] must match the one used to seal, so a ciphertext cannot be moved to another place. */
    suspend fun open(key: ByteArray, sealed: String, context: String): ByteArray = try {
        cipher(key).decrypt(Base64.decode(sealed), context.encodeToByteArray())
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        throw WrongSecretException()
    }

    suspend fun fingerprint(key: ByteArray, text: String): String =
        provider.get(HMAC).keyDecoder(SHA256).decodeFromByteArray(HMAC.Key.Format.RAW, key)
            .signatureGenerator().generateSignature(text.encodeToByteArray()).toHexString()

    suspend fun stretch(secret: String, salt: ByteArray, rounds: Int): ByteArray =
        provider.get(PBKDF2).secretDerivation(SHA256, rounds, 256.bits, salt)
            .deriveSecretToByteArray(secret.encodeToByteArray())

    suspend fun hash(text: String): ByteArray = provider.get(SHA256).hasher().hash(text.encodeToByteArray())

    fun salt(): ByteArray = CryptographyRandom.nextBytes(16)

    private suspend fun cipher(key: ByteArray) =
        provider.get(AES.GCM).keyDecoder().decodeFromByteArray(AES.Key.Format.RAW, key).cipher()
}

/**
 * The code that unlocks synced data on a new device: 24 characters, 120 random bits. Letters that
 * are easy to misread are not used, and case, spaces and dashes do not matter when typing it.
 */
object RecoveryCode {
    private const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"

    fun generate(): String =
        CryptographyRandom.nextBytes(24).map { ALPHABET[it.toInt() and 31] }.chunked(4).joinToString("-") { it.joinToString("") }

    fun normalize(input: String): String? {
        val text = input.uppercase().filter { it.isLetterOrDigit() }.replace('O', '0').replace('I', '1').replace('L', '1')
        return text.takeIf { it.length == 24 && it.all(ALPHABET::contains) }
    }
}
