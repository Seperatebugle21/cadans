package app.cadans.app

import app.cadans.store.RecordStore
import app.cadans.sync.Cloud
import app.cadans.sync.CloudDevice
import app.cadans.sync.SyncEngine
import app.cadans.sync.SyncState

sealed interface AccountStep {
    data object Ready : AccountStep

    /** The server sent an e-mail with a link that has to be opened first. */
    data object ConfirmEmail : AccountStep

    /** Shown once after a new account is made. Without this code nobody can read the synced data. */
    data class SaveRecoveryCode(val code: String) : AccountStep

    data object EnterRecoveryCode : AccountStep

    /** This device holds data that belongs to another account. */
    data object OtherAccountsData : AccountStep
}

/** Signing in, unlocking and leaving. Only exists when this build has a cloud project configured. */
class AccountBook internal constructor(
    private val store: RecordStore,
    private val cloud: Cloud,
    private val sync: SyncEngine,
    private val profiles: ProfileBook,
    private val platform: Platform,
) {
    val email: String? get() = cloud.session?.user?.email
    val signedIn: Boolean get() = cloud.session != null
    val recoveryCode: String? get() = sync.recoveryCode
    val syncState: SyncState get() = sync.state.value
    val waitingChanges: Int get() = store.pendingCount()

    /**
     * Age at which someone may agree to an online service without a parent (GDPR article 8).
     * Countries chose between 13 and 16; where this list has no entry the strictest age applies.
     */
    fun oldEnough(countryCode: String?): Boolean {
        val profile = profiles.profile() ?: return false
        return profile.ageOn(store.now.today()) >= (CONSENT_AGE[countryCode?.uppercase()] ?: 16)
    }

    @Throws(Exception::class)
    suspend fun signUp(email: String, password: String): AccountStep = if (cloud.signUp(email, password)) proceed() else AccountStep.ConfirmEmail

    @Throws(Exception::class)
    suspend fun signIn(email: String, password: String): AccountStep {
        cloud.signIn(email, password)
        return proceed()
    }

    @Throws(Exception::class)
    suspend fun signInWithToken(provider: String, idToken: String, nonce: String?): AccountStep {
        cloud.signInWithToken(provider, idToken, nonce)
        return proceed()
    }

    @Throws(Exception::class)
    suspend fun requestPasswordReset(email: String) = cloud.requestPasswordReset(email)

    /** Where a signed-in user stands now. Also resumes a sign-in that was interrupted. */
    @Throws(Exception::class)
    suspend fun proceed(): AccountStep {
        val user = checkNotNull(cloud.session).user.id
        val owner = store.setting(OWNER)
        if (owner != null && owner != user && store.snapshot().isNotEmpty()) return AccountStep.OtherAccountsData
        store.putSetting(OWNER, user)
        if (!sync.hasKey) {
            val code = sync.setUp() ?: return AccountStep.EnterRecoveryCode
            registerDevice()
            return AccountStep.SaveRecoveryCode(code)
        }
        registerDevice()
        return AccountStep.Ready
    }

    @Throws(Exception::class)
    suspend fun unlock(recoveryCode: String): AccountStep {
        sync.unlock(recoveryCode)
        return proceed()
    }

    /** Clears the previous account's data from this device and continues with the new one. */
    @Throws(Exception::class)
    suspend fun replaceOtherAccountsData(): AccountStep {
        sync.forget()
        store.eraseEverything()
        return proceed()
    }

    @Throws(Exception::class)
    suspend fun sync() = sync.sync()

    @Throws(Exception::class)
    suspend fun devices(): List<CloudDevice> = cloud.devices()

    val thisDeviceId: String get() = store.setting(DEVICE) ?: store.newId().also { store.putSetting(DEVICE, it) }

    private suspend fun registerDevice() = cloud.registerDevice(CloudDevice(thisDeviceId, platform.deviceName, platform.platformName))

    /** The data stays on this device. [everywhere] ends the sessions on all other devices too. */
    @Throws(Exception::class)
    suspend fun signOut(everywhere: Boolean) {
        try {
            cloud.signOut(everywhere)
        } finally {
            sync.forget()
        }
    }

    /** Deletes the account on the server first, so a failure leaves everything as it was. */
    @Throws(Exception::class)
    suspend fun deleteAccount() {
        cloud.deleteAccount()
        sync.forget()
        store.putSetting(OWNER, null)
    }

    private companion object {
        const val OWNER = "account_owner"
        const val DEVICE = "device_id"
        val CONSENT_AGE = mapOf("BE" to 13, "FR" to 15)
    }
}
