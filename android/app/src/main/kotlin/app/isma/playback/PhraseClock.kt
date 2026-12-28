package app.isma.playback

import kotlin.math.abs

/** With a larger difference, the phrase was started again or the sound got stuck. */
private const val MAX_DIFFERENCE_MS = 500L

/**
 * Lets the position go on evenly from the start of a phrase to its end.
 *
 * The player only guesses its position, and corrects it now and then. The ring on the screen would go
 * back or stop at every correction. So the position starts with the sound, and then follows the clock.
 * During a pause it stays where it is, and afterwards it waits there for the sound.
 */
class PhraseClock {
    private var last: PlayerState? = null

    /** Returns the state of the player with the position to show. */
    fun follow(player: PlayerState, nowMs: Long): PlayerState {
        val last = last?.takeIf {
            it.isSameRoundAs(player) && abs(it.positionAt(nowMs) - player.positionMs) <= MAX_DIFFERENCE_MS
        }
        val hasSound = last?.movesSinceMs != null || player.positionMs > (last?.positionMs ?: 0)
        return player.copy(
            positionMs = last?.positionAt(nowMs) ?: player.positionMs,
            movesSinceMs = nowMs.takeIf { player.isPlaying && hasSound },
        ).also { this.last = it }
    }

    private fun PlayerState.isSameRoundAs(other: PlayerState): Boolean =
        phrase == other.phrase && round == other.round && rangeRound == other.rangeRound &&
            isListening == other.isListening
}
