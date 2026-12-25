package app.cadans.android.workout

import app.cadans.app.AppCore
import app.cadans.model.Workout
import app.cadans.training.ClockMoment
import app.cadans.training.ClockStep
import app.cadans.training.Running
import app.cadans.training.WorkoutClock
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The clock of the training that runs: pauses, and sets in seconds that start by themselves. Both the screen and the
 * service call [tick], so it goes on with only one of them. All of this happens on the main thread.
 */
object TrainingClock {
    /** The clock went on by itself: what the training looks like now, and what somebody has to hear about it. */
    class Turn(val step: ClockStep, val moment: ClockMoment)

    private val state = MutableStateFlow<WorkoutClock?>(null)
    private val turned = MutableSharedFlow<Turn>(extraBufferCapacity = 8)
    val clock: StateFlow<WorkoutClock?> = state
    val turns: SharedFlow<Turn> = turned

    /** The exercise on the screen. What somebody looks at is what starts after a pause. */
    private var viewing: String? = null
    private var ticked = 0

    /** Picks up what was still running when the app was closed. */
    fun attach(core: AppCore) {
        state.value = if (core.training.activeWorkout() == null) null else core.training.clock
    }

    fun set(core: AppCore, clock: WorkoutClock?) {
        if (state.value == clock) return
        state.value = clock
        ticked = 0
        core.training.clock = clock
    }

    /** Follows the exercise on the screen, and changes that somebody makes during a pause. */
    fun aim(core: AppCore, workout: Workout, viewing: String?) {
        this.viewing = viewing
        state.value?.let { set(core, core.training.clocks.aimed(workout, it, viewing)) }
    }

    fun longer(core: AppCore, by: Int) = set(core, state.value?.longer(by))

    /** Skips the pause, or ends a set with the seconds that were held. */
    fun stop(core: AppCore) {
        val clock = state.value ?: return
        val workout = core.training.activeWorkout() ?: return set(core, null)
        go(core, clock, workout, core.training.clocks.stop(workout, clock, core.store.now.ms()))
    }

    /** Makes the sounds of the last seconds, and goes on when the time is over. Returns after how long it wants to be called again. */
    fun tick(core: AppCore, play: (Sounds.Cue) -> Unit): Long {
        val clock = state.value ?: return 1000
        val ends = clock.endsMs ?: return 1000
        val now = core.store.now.ms()
        if (now >= ends) {
            val workout = core.training.activeWorkout()
            if (workout == null) set(core, null) else {
                // Whoever comes back later does not have to hear it any more.
                if (now - ends < 2000) play(if (clock.running == Running.Hold) Sounds.Cue.Done else Sounds.Cue.Go)
                go(core, clock, workout, core.training.clocks.caughtUp(workout, clock, now))
            }
            return 1000
        }
        val left = clock.shown(now)
        if (left != ticked) {
            ticked = left
            if (left in 1..3 && (clock.running == Running.Ready || clock.leadsOn)) play(Sounds.Cue.Tick)
        }
        return (ends - now) % 1000 + 1
    }

    private fun go(core: AppCore, from: WorkoutClock, workout: Workout, step: ClockStep) {
        if (step.workout != workout) core.training.saveWorkout(step.workout)
        val next = step.clock?.let { if (viewing == null) it else core.training.clocks.aimed(step.workout, it, step.page ?: viewing) }
        set(core, next)
        turned.tryEmit(Turn(step, ClockMoment(core.store.now.ms(), from.running, next?.running, next?.next ?: from.next.takeIf { from.running == Running.Rest }, next?.seconds)))
    }
}
