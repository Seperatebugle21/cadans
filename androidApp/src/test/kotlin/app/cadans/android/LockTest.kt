package app.cadans.android

import android.provider.Settings
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.cadans.android.platform.AppLock
import app.cadans.android.platform.DevicePreferences
import app.cadans.android.ui.CadansRoot
import app.cadans.android.ui.Route
import app.cadans.android.ui.settings.Lock
import app.cadans.text.T
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LockTest : AppTest() {
    private var clock = 0L
    private var hasCode = true
    private var asked = 0
    private var isOwner = false

    private fun Harness.lock() = AppLock(DevicePreferences(context), { hasCode }) { clock }

    private fun Harness.showLocked(state: AppLock, start: Route = Route.Today) =
        ui.setContent { CadansRoot(core, device, start, Lock(state) { _, proven -> asked++; if (isOwner) proven() }) }

    @Test
    fun theLockHidesEverythingUntilThePhoneKnowsItsOwner() {
        val app = Harness().apply { fill() }
        val t = app.core.texts()
        app.lock().on = true
        val state = app.lock()
        app.showLocked(state)
        ui.onNodeWithText(t[T.LockedTitle]).assertIsDisplayed()
        ui.onNodeWithContentDescription(t[T.TabToday]).assertDoesNotExist()
        assertEquals(1, asked)
        shoot("locked")
        isOwner = true
        ui.onNodeWithText(t[T.Unlock]).performClick()
        ui.onNodeWithText(t[T.LockedTitle]).assertDoesNotExist()
        ui.onNodeWithContentDescription(t[T.TabTraining]).assertIsDisplayed()
    }

    @Test
    fun aShortAbsenceOrAWorkoutDoesNotLock() {
        val state = Harness().lock().also { it.on = true }
        assertFalse(state.locked)
        state.left(); clock += AppLock.AWAY_MS - 1; state.returned(false)
        assertFalse(state.locked)
        state.left(); clock += 600_000; state.returned(duringWorkout = true)
        assertFalse(state.locked)
        state.left(); clock += AppLock.AWAY_MS; state.returned(false)
        assertTrue(state.locked)
        // Without a code on the phone the app could never be opened again.
        hasCode = false
        state.left(); state.returned(false)
        assertFalse(state.locked)
    }

    @Test
    fun turningTheLockOnNeedsTheOwnerAndACodeOnThePhone() {
        val app = Harness().apply { core.profiles.finishOnboarding(adult()) }
        val t = app.core.texts()
        val state = app.lock()
        app.showLocked(state, Route.Settings)
        ui.onNodeWithText(t[T.AppLock]).performClick()
        assertFalse(state.on)
        isOwner = true
        ui.onNodeWithText(t[T.AppLock]).performClick()
        assertTrue(state.on)
        assertTrue(DevicePreferences(app.context).locks)
        shoot("settings-lock")
        ui.onNodeWithText(t[T.AppLock]).performClick()
        assertFalse(state.on)
        assertEquals(2, asked)
    }

    @Test
    fun withoutACodeOnThePhoneTheSwitchExplainsItself() {
        hasCode = false
        val app = Harness().apply { core.profiles.finishOnboarding(adult()) }
        app.showLocked(app.lock(), Route.Settings)
        ui.onNodeWithText(app.core.texts()[T.AppLock]).assertIsNotEnabled()
        ui.onNodeWithText(app.core.texts()[T.AppLockNoCode]).assertExists()
    }
}
