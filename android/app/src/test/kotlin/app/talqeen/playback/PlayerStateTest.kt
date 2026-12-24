package app.talqeen.playback

import app.talqeen.data.phrase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlayerStateTest {
    private val start = PlayerState(phrase(recitedMs = 4_000))

    @Test
    fun sheikhRecitesInTheFirstHalf() {
        val state = start.copy(positionMs = 3_000)

        assertFalse(state.isUsersTurn)
        assertEquals(0.75f, state.turnProgress)
    }

    @Test
    fun userRecitesInTheSecondHalf() {
        val state = start.copy(positionMs = 5_000)

        assertTrue(state.isUsersTurn)
        assertEquals(0.25f, state.turnProgress)
    }

    @Test
    fun listenerHasNoTurn() {
        val state = start.copy(positionMs = 4_500, isListening = true)

        assertFalse(state.isUsersTurn)
        assertEquals(1f, state.turnProgress)
    }

    @Test
    fun turnIsNeverMoreThanOver() {
        assertEquals(1f, start.copy(positionMs = 8_060).turnProgress)
    }
}
