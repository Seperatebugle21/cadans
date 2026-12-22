package app.cadans.android.workout

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** A running pause between sets. */
data class Rest(val endsAtMs: Long, val totalSeconds: Int, val next: String?) {
    fun secondsLeft(nowMs: Long): Int = ((endsAtMs - nowMs + 999) / 1000).coerceAtLeast(0).toInt()
}

object RestTimer {
    private val state = MutableStateFlow<Rest?>(null)
    val rest: StateFlow<Rest?> = state

    fun start(seconds: Int, next: String?, nowMs: Long = System.currentTimeMillis()) {
        state.value = if (seconds > 0) Rest(nowMs + seconds * 1000L, seconds, next) else null
    }

    fun extend(seconds: Int) {
        state.value = state.value?.let { it.copy(endsAtMs = it.endsAtMs + seconds * 1000L, totalSeconds = it.totalSeconds + seconds) }
    }

    fun stop() {
        state.value = null
    }
}
