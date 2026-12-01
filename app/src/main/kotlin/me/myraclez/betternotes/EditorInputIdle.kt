package me.myraclez.betternotes

import kotlinx.coroutines.delay

/** Background work yields while a gesture is active and until input has settled. */
internal class EditorInputIdle(private val uptimeMillis: () -> Long) {
    @Volatile private var touching = false
    @Volatile private var idleAt = 0L

    fun touchStarted() {
        touching = true
    }

    fun touchEnded() {
        markInput()
        touching = false
    }

    fun markInput() {
        idleAt = uptimeMillis() + QUIET_MILLIS
    }

    suspend fun awaitIdle() {
        while (touching || uptimeMillis() < idleAt) delay(POLL_MILLIS)
    }

    private companion object {
        const val QUIET_MILLIS = 500L
        const val POLL_MILLIS = 100L
    }
}
