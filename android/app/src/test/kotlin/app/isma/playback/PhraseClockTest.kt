package app.isma.playback

import app.isma.data.phrase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PhraseClockTest {
    private val clock = PhraseClock()
    private val playing = PlayerState(phrase(recitedMs = 4_000), isPlaying = true)
    private val paused = playing.copy(isPlaying = false)

    private fun shown(positionMs: Long, nowMs: Long, player: PlayerState = playing): Long =
        clock.follow(player.copy(positionMs = positionMs), nowMs).positionMs

    @Test
    fun correctionsOfThePlayerAreNotShown() {
        shown(positionMs = 10, nowMs = 1_000)

        assertEquals(410, shown(positionMs = 420, nowMs = 1_400))
        assertEquals(610, shown(positionMs = 383, nowMs = 1_600))
    }

    @Test
    fun phraseStartsWithItsSound() {
        shown(positionMs = 0, nowMs = 1_000)

        assertEquals(0, shown(positionMs = 0, nowMs = 1_300))
        assertEquals(0, shown(positionMs = 20, nowMs = 1_320))
        assertEquals(200, shown(positionMs = 150, nowMs = 1_520))
    }

    @Test
    fun pauseStopsInPlaceAndThenWaitsForTheSound() {
        shown(positionMs = 3_500, nowMs = 1_000)
        assertTrue(clock.follow(playing.copy(positionMs = 4_020), 1_550).isUsersTurn)

        // The player corrects itself to the turn before
        val stopped = clock.follow(paused.copy(positionMs = 3_900), 1_600)
        assertEquals(4_100, stopped.positionMs)
        assertTrue(stopped.isUsersTurn)

        assertEquals(4_100, shown(positionMs = 3_900, nowMs = 9_000))
        assertEquals(4_100, shown(positionMs = 4_090, nowMs = 9_190))
        assertEquals(4_100, shown(positionMs = 4_110, nowMs = 9_210))
        assertEquals(4_300, shown(positionMs = 4_250, nowMs = 9_410))
    }

    @Test
    fun phraseThatStartsAgainIsFollowed() {
        shown(positionMs = 10, nowMs = 1_000)
        shown(positionMs = 3_000, nowMs = 4_000)

        assertEquals(0, shown(positionMs = 0, nowMs = 4_100))
        assertEquals(0, shown(positionMs = 10, nowMs = 4_150))
        assertEquals(200, shown(positionMs = 190, nowMs = 4_350))
    }

    @Test
    fun nextRoundStartsAtItsOwnPosition() {
        shown(positionMs = 10, nowMs = 1_000)

        assertEquals(30, shown(positionMs = 30, nowMs = 1_100, playing.copy(round = 2)))
    }

    @Test
    fun ringMovesBetweenTheUpdates() {
        val state = clock.follow(playing.copy(positionMs = 1_000), nowMs = 5_000)

        assertEquals(0.25f, state.turnProgressAt(5_000))
        assertEquals(0.5f, state.turnProgressAt(6_000))
        assertEquals(0.25f, state.turnProgressAt(4_990)) // The last frame can be older
        assertEquals(1f, state.turnProgressAt(9_000)) // Until the next turn is reported

        val stopped = clock.follow(paused.copy(positionMs = 1_900), nowMs = 6_000)
        assertEquals(0.5f, stopped.turnProgressAt(9_000))
    }
}
