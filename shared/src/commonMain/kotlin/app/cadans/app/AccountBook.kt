package app.cadans.app

import app.cadans.store.RecordStore
import app.cadans.sync.Cloud
import app.cadans.sync.CloudDevice
import app.cadans.sync.CloudException
import app.cadans.sync.CloudProblem
import app.cadans.sync.CodePurpose
import app.cadans.sync.SignInWay
import app.cadans.sync.SyncEngine
import app.cadans.sync.SyncState

sealed interface AccountStep {
    data object Ready : AccountStep

    /** The server sent an e-mail with a code. */
    data object ConfirmEmail : AccountStep

    /** The server sent a code to choose a new password with. */
    data object NewPassword : AccountStep

    /** A new phone of somebody with data: the server sent a code to [email], or could not do that because of [problem]. */
    data class EnterMailCode(val email: String, val problem: CloudProblem?) : AccountStep

    /** Shown once after a new account is made on a server that cannot keep the key yet. Without this code nobody can read the synced data. */
    data class SaveRecoveryCode(val code: String) : AccountStep

    /** For who chose to get in only with that code, and for when no e-mail arrives. */
    data object EnterRecoveryCode : AccountStep

    /** This device holds data that belongs to another account. */
    data object OtherAccountsData : AccountStep
}

/** Signing in, unlocking and leaving. Only exists when this build has a cloud project configured. */
class AccountBook internal constructor(
    private val store: RecordStore,
    private val cloud: Cloud,
    private val sync: SyncEngine,
    private val social: SocialBook,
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
    suspend fun signUp(email: String, password: String): AccountStep =
        if (cloud.signUp(email, password, platform.language())) proceed() else AccountStep.ConfirmEmail

    @Throws(Exception::class)
    suspend fun signIn(email: String, password: String): AccountStep {
        try {
            cloud.signIn(email, password)
        } catch (e: CloudException) {
            if (e.problem != CloudProblem.EmailNotConfirmed) throw e
            cloud.sendConfirmationAgain(email)
            return AccountStep.ConfirmEmail
        }
        return proceed()
    }

    @Throws(Exception::class)
    suspend fun confirmEmail(email: String, code: String): AccountStep {
        cloud.signInWithCode(email, digits(code), CodePurpose.ConfirmEmail)
        return proceed()
    }

    @Throws(Exception::class)
    suspend fun sendConfirmationAgain(email: String): AccountStep {
        cloud.sendConfirmationAgain(email)
        return AccountStep.ConfirmEmail
    }

    /** The companies that somebody can sign in with. Empty when the server does not say so: e-mail always works. */
    suspend fun signInWays(): List<SignInWay> = try {
        cloud.signInWays()
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        emptyList()
    }

    /** The page to open in a browser. It comes back to an address for [finishSignIn]. */
    @Throws(Exception::class)
    suspend fun signInPage(way: SignInWay): String = cloud.signInPage(way)

    /**
     * Null when somebody changed their mind. These pages make an account for whoever has none, also for a child that
     * did not give a birthday yet. With [onlyExisting] such a new account is taken away again at once.
     */
    @Throws(Exception::class)
    suspend fun finishSignIn(address: String, onlyExisting: Boolean): AccountStep? {
        if (!cloud.signInFromPage(address)) return null
        // An account that already has a key is in use, however young it is.
        if (onlyExisting && cloud.session?.user?.isNew == true && cloud.envelope() == null) {
            cloud.deleteAccount()
            throw CloudException(CloudProblem.NoAccountYet)
        }
        return proceed()
    }

    @Throws(Exception::class)
    suspend fun requestPasswordReset(email: String): AccountStep {
        cloud.requestPasswordReset(email)
        return AccountStep.NewPassword
    }

    /**
     * Synced data stays readable, because it does not depend on the password. A code works once, so
     * when only the second half failed, trying again continues with the session that it opened.
     */
    @Throws(Exception::class)
    suspend fun choosePassword(email: String, code: String, password: String): AccountStep {
        if (password.length < MIN_PASSWORD) throw CloudException(CloudProblem.WeakPassword)
        if (cloud.session?.user?.email != email.trim().lowercase()) cloud.signInWithCode(email, digits(code), CodePurpose.NewPassword)
        cloud.changePassword(password)
        return proceed()
    }

    private fun digits(code: String) = code.filter { it.isDigit() }

    /** Where a signed-in user stands now. Also resumes a sign-in that was interrupted. */
    @Throws(Exception::class)
    suspend fun proceed(): AccountStep {
        val user = checkNotNull(cloud.session).user.id
        val owner = store.setting(OWNER)
        if (owner != null && owner != user && store.snapshot().isNotEmpty()) return AccountStep.OtherAccountsData
        store.putSetting(OWNER, user)
        val before = sync.hasKey
        if (!before && sync.setUp() != null) store.putSetting(WAY, WANTED) else if (!before && !sync.openWithKept()) return newPhone()
        return arrived()
    }

    /** The key is on this phone. What stands on the server comes along at once, because that is what somebody signs in for. */
    private suspend fun arrived(): AccountStep {
        registerDevice()
        val step = settle()
        if (syncState !is SyncState.Done) sync.sync()
        return step
    }

    /** Leaves the key of a new account with the server, or looks how somebody gets in on a new phone now. Another phone may have changed that. */
    private suspend fun settle(): AccountStep {
        val kept = keeps()
        val wanted = store.setting(WAY) == WANTED
        if (wanted && kept == false) sync.keep()
        store.putSetting(MAILED, null)
        store.putSetting(WAY, if (kept == true || (wanted && kept == false)) MAIL else if (codeByMail == null) null else CODE)
        return if (wanted && kept == null) AccountStep.SaveRecoveryCode(sync.recoveryCode.orEmpty()) else AccountStep.Ready
    }

    private suspend fun keeps(): Boolean? = cloud.keepsKey().also { canMail = it != null }

    private suspend fun newPhone(): AccountStep = if (keeps() == true) mailCode(again = false) else AccountStep.EnterRecoveryCode

    /** Opening the page again sends no second e-mail: the code of the first one still works. */
    private suspend fun mailCode(again: Boolean): AccountStep {
        val at = store.now.ms()
        val sent = store.setting(MAILED)?.toLongOrNull()
        val problem = if (!again && sent != null && at - sent < MAIL_WORKS_MS) null else try {
            cloud.sendCode()
            store.putSetting(MAILED, at.toString())
            null
        } catch (e: CloudException) {
            if (e.problem == CloudProblem.Offline || e.problem == CloudProblem.SignedOut) throw e
            e.problem
        }
        return AccountStep.EnterMailCode(email.orEmpty(), problem)
    }

    @Throws(Exception::class)
    suspend fun sendCodeAgain(): AccountStep = mailCode(again = true)

    /** Opens the data with the code from the e-mail. When the copy of the server does not fit, the recovery code still does. */
    @Throws(Exception::class)
    suspend fun openWithMailCode(code: String): AccountStep {
        cloud.signInWithCode(email.orEmpty(), digits(code), CodePurpose.NewPhone)
        return if (sync.openWithKept()) proceed() else AccountStep.EnterRecoveryCode
    }

    @Throws(Exception::class)
    suspend fun unlock(recoveryCode: String): AccountStep {
        sync.unlock(recoveryCode)
        return proceed()
    }

    /** Whether a code by e-mail is enough on a new phone. Null for who was not asked yet and still needs the recovery code. */
    val codeByMail: Boolean? get() = when (store.setting(WAY)) {
        MAIL -> true
        CODE -> false
        else -> null
    }

    /** Whether the server can do this at all. Known after [proceed]. */
    var canMail: Boolean = false
        private set

    /**
     * True for who made an account when only the recovery code opened the data. The server could not read anything then,
     * and does get the key now, so the app asks first. Not again after an answer.
     */
    suspend fun asksAboutMail(): Boolean = signedIn && sync.hasKey && store.setting(WAY) == null && try {
        when (keeps()) {
            true -> false.also { store.putSetting(WAY, MAIL) }
            false -> true
            null -> false
        }
    } catch (_: CloudException) {
        false
    }

    /** With a code by e-mail the server keeps a copy of the key. Without it, only the recovery code opens the data on a new phone. */
    @Throws(Exception::class)
    suspend fun setCodeByMail(on: Boolean) {
        if (on) sync.keep() else if (store.setting(WAY) != null) cloud.forgetKey()
        store.putSetting(WAY, if (on) MAIL else CODE)
    }

    /** Clears the previous account's data from this device and continues with the new one. */
    @Throws(Exception::class)
    suspend fun replaceOtherAccountsData(): AccountStep {
        forget()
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
            forget()
        }
    }

    private fun forget() {
        sync.forget()
        social.forget()
        store.putSetting(WAY, null)
        store.putSetting(MAILED, null)
        provenAtMs = 0
    }

    /** Sends a code to the own address. Only who can read that mail can delete the account. */
    @Throws(Exception::class)
    suspend fun mailDeleteCode() = cloud.sendCode()

    /**
     * Deletes the account on the server first, so a failure leaves everything as it was. Without a [code] it only works
     * after [deleteLater]. The code works once, so when only the rest failed, trying again does not need a new one.
     */
    @Throws(Exception::class)
    suspend fun deleteAccount(code: String?) {
        if (code != null && store.now.ms() - provenAtMs > PROOF_MS) {
            cloud.signInWithCode(email.orEmpty(), digits(code), CodePurpose.NewPhone)
            provenAtMs = store.now.ms()
        }
        social.removeFiles()
        cloud.deleteAccount()
        forget()
        store.putSetting(LEAVING, null)
        store.putSetting(OWNER, null)
    }

    private var provenAtMs = 0L

    /** For who gets no e-mail any more. Returns from when on the account can be deleted without a code. */
    @Throws(Exception::class)
    suspend fun deleteLater(): Long = cloud.deleteLater().also { store.putSetting(LEAVING, it.toString()) }

    /** The moment that [deleteLater] gave, as long as it still means something. */
    val leavingAtMs: Long? get() = store.setting(LEAVING)?.toLongOrNull()?.takeIf { store.now.ms() - it < LEAVING_COUNTS_MS }

    val canLeaveNow: Boolean get() = leavingAtMs?.let { store.now.ms() >= it } ?: false

    companion object {
        const val MIN_PASSWORD = 10
        private const val OWNER = "account_owner"
        private const val DEVICE = "device_id"
        private const val WAY = "new_phone_way"
        private const val MAIL = "mail"
        private const val CODE = "code"

        /** The key still has to go to the server. */
        private const val WANTED = "wanted"
        private const val MAILED = "code_mailed"
        private const val MAIL_WORKS_MS = 15 * 60_000L

        /** A little less than the quarter of an hour of the server. */
        private const val PROOF_MS = 14 * 60_000L
        private const val LEAVING = "account_leaving"

        /** The server forgets the wish fourteen days after it was made, so eleven days after the moment that it gave. */
        private const val LEAVING_COUNTS_MS = 11 * 24 * 3_600_000L
        private val CONSENT_AGE = mapOf("BE" to 13, "FR" to 15)
    }
}
