package app.cadans.training

import app.cadans.text.T

enum class PlankPhase { Ready, Countdown, Holding, Over }

enum class PlankCue { Nothing, Tick, Go, Slip, Over }

/**
 * A plank in front of the camera from beginning to end: five seconds to get into position, then the time that it is
 * held, until the camera sees that it is over or somebody stops it.
 */
class PlankTimer {
    private var watch = HoldWatcher()
    private var startsAt = 0L
    private var unseen = false

    var phase = PlankPhase.Ready
        private set

    /** Seconds left in the countdown, or seconds held. */
    var seconds = 0
        private set

    /** What there is to say about it now. */
    val message: T get() = when (phase) {
        PlankPhase.Ready -> T.PlankReady
        PlankPhase.Countdown -> T.PlankPosition
        PlankPhase.Holding -> when (watch.state) {
            HoldState.NotVisible -> T.CountStepIntoView
            HoldState.GetReady, HoldState.InPosition -> T.PlankPosition
            HoldState.Holding, HoldState.Ended -> T.PlankHolding
            HoldState.Slipping -> T.PlankSlipping
            HoldState.Unseen -> T.PlankUnseen
        }
        PlankPhase.Over -> if (watch.state != HoldState.Ended) T.PlankDone else if (unseen) T.PlankGone else T.PlankOver
    }

    fun start(ms: Long) {
        watch = HoldWatcher()
        unseen = false
        startsAt = ms + LEAD_MS
        seconds = (LEAD_MS / 1000).toInt()
        phase = PlankPhase.Countdown
    }

    /** Has to be called a few times a second. The clock may be another one than that of the pictures. */
    fun tick(ms: Long): PlankCue {
        if (phase != PlankPhase.Countdown) return PlankCue.Nothing
        val left = ((startsAt - ms + 999) / 1000).toInt()
        if (left <= 0) {
            watch.go()
            phase = PlankPhase.Holding
            seconds = 0
            return PlankCue.Go
        }
        if (left == seconds) return PlankCue.Nothing
        seconds = left
        return PlankCue.Tick
    }

    fun see(ms: Long, left: BodySide?, right: BodySide?): PlankCue {
        if (phase == PlankPhase.Over) return PlankCue.Nothing
        val before = watch.state
        val now = watch.see(ms, left, right)
        if (phase != PlankPhase.Holding) return PlankCue.Nothing
        seconds = (watch.heldMs / 1000).toInt()
        if (now == HoldState.Ended) {
            unseen = before == HoldState.Unseen
            phase = PlankPhase.Over
            return PlankCue.Over
        }
        return if (now == HoldState.Slipping && before != HoldState.Slipping) PlankCue.Slip else PlankCue.Nothing
    }

    /** Somebody stops it. Before there is a second to keep, that is starting over. */
    fun stop() {
        phase = if (phase == PlankPhase.Holding && seconds > 0) PlankPhase.Over else PlankPhase.Ready
        if (phase == PlankPhase.Ready) seconds = 0
    }

    fun again() {
        phase = PlankPhase.Ready
        seconds = 0
    }

    /** The person has the last word about the time. */
    fun correct(by: Int) {
        if (phase == PlankPhase.Over) seconds = maxOf(0, seconds + by)
    }

    private companion object {
        const val LEAD_MS = 5000L
    }
}
