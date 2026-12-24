package app.talqeen.playback

import app.talqeen.data.Phrase

/**
 * What the player is doing.
 *
 * @property isListening whether the user only listens, and has no turn.
 * @property round which time the phrase is practised, starting at 1.
 * @property positionMs the position in the phrase and the silence after it.
 */
data class PlayerState(
    val phrase: Phrase,
    val round: Int = 1,
    val positionMs: Long = 0,
    val isPlaying: Boolean = false,
    val hasNextPhrase: Boolean = true,
    val isListening: Boolean = false,
) {
    /** The sheikh recites in the first half of the time, and the user in the second half. */
    val isUsersTurn: Boolean get() = !isListening && positionMs >= phrase.recitedMs

    /** How much of the current turn is over, from 0 to 1. */
    val turnProgress: Float
        get() {
            val turnStartMs = if (isUsersTurn) phrase.recitedMs else 0
            return ((positionMs - turnStartMs).toFloat() / phrase.recitedMs).coerceAtMost(1f)
        }
}
