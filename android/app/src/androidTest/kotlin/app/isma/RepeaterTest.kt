package app.isma

import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.PlayerMessage
import app.isma.data.Phrase
import app.isma.data.RecitationFiles
import app.isma.data.Repetition
import app.isma.playback.Repeater
import app.isma.playback.createPhrasePlayer
import app.isma.playback.lengthMs
import app.isma.playback.round
import app.isma.playback.setPhrase
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/**
 * Repeats although the player never tells when it is time to jump back.
 *
 * Now and then it really misses that moment. Then the end of a phrase is the last chance.
 */
class RepeaterTest {
    private val folder = testApp.cacheDir.resolve("repeater-test")
    private val files = RecitationFiles(folder)

    /** Every phrase that the player went to after the first one. */
    private val starts = mutableListOf<Int>()

    @BeforeTest
    fun unpackTestSurah() {
        files.archive("tones", 1).writeBytes(testApp.server.archive)
        files.unpack("tones", 1)
    }

    @AfterTest
    fun deleteTestSurah() {
        folder.deleteRecursively()
    }

    @Test
    fun partsAndVersesAreRepeated() = play(2..4, isForListening = false) { repeater ->
        repeater.repetition = Repetition(partRounds = 2, verseRounds = 2)
        play()
        waitUntil { !playWhenReady }

        // Every time it goes back only after the next phrase has just begun
        val verse = listOf(3, 2, 3, 4, 3, 4)
        assertEquals(verse + 2 + verse + 4 + 2, starts.toList())
    }

    @Test
    fun surahIsRepeatedUntilThatIsSwitchedOff() = play(3..4, isForListening = true) { repeater ->
        repeater.repeatsSurah = true
        play()
        waitUntil { starts.size == 4 }
        assertEquals(listOf(4, 3, 4, 3), starts.toList())
        assertTrue(playWhenReady, "The surah stopped")

        repeater.repeatsSurah = false
        waitUntil { !playWhenReady }
        assertEquals(listOf(4, 3, 4, 3, 4, 3), starts.toList())
    }

    @Test
    fun userGoesOnWithoutRepeating() = play(2..4, isForListening = false) { repeater ->
        repeater.repetition = Repetition(partRounds = 2)
        play()
        waitUntil { isPlaying }
        seekToNextMediaItem()
        waitUntil { starts.size >= 2 }

        assertEquals(listOf(3, 4), starts.take(2))
        assertFalse(2 in starts)
    }

    @Test
    fun phraseStartedAgainJustBeforeItsEndIsNotCounted() =
        play(1..2, isForListening = false, missesJumps = false) { repeater ->
            repeater.repetition = Repetition(verseRounds = 3)
            play()
            waitUntil { currentPosition > 500 }
            // The jump back is already waiting when the phone gets to what the user tapped
            val end = files.phrases("tones", 1)[1].lengthMs(isForListening = false)
            Thread.sleep(end - 30 - currentPosition)
            assertEquals(1, round)
            seekToPrevious()
            delay(300)

            assertEquals(0, currentMediaItemIndex)
            assertEquals(1, round)

            // It is still repeated as often as the user wants
            waitUntil { round == 2 }
            waitUntil { round == 3 }
            assertEquals(0, currentMediaItemIndex)
        }

    private fun play(
        indexes: IntRange,
        isForListening: Boolean,
        missesJumps: Boolean = true,
        test: suspend Player.(Repeater) -> Unit,
    ) = runBlocking {
        val phrases = files.phrases("tones", 1).slice(indexes)
        fun phraseOf(item: MediaItem): Phrase? = phrases.find { it.id == item.mediaId }
        withContext(Dispatchers.Main) {
            val player = createPhrasePlayer(testApp)
            val repeater = Repeater(if (missesJumps) PlayerWithoutMessages(player) else player, ::phraseOf)
            player.addListener(repeater)
            player.addListener(object : Player.Listener {
                override fun onPositionDiscontinuity(
                    oldPosition: Player.PositionInfo,
                    newPosition: Player.PositionInfo,
                    reason: Int,
                ) {
                    if (reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT) return
                    newPosition.mediaItem?.let(::phraseOf)?.let { starts += it.index }
                }
            })
            try {
                player.setMediaItems(
                    phrases.map {
                        MediaItem.Builder().setMediaId(it.id).setPhrase(it, MediaMetadata.EMPTY, isForListening).build()
                    },
                )
                player.prepare()
                starts.clear()
                player.test(repeater)
            } finally {
                player.release()
            }
        }
    }

    private suspend fun waitUntil(condition: () -> Boolean) = withTimeout(60_000) {
        while (!condition()) delay(20)
    }

    private class PlayerWithoutMessages(private val player: ExoPlayer) : ExoPlayer by player {
        override fun createMessage(target: PlayerMessage.Target): PlayerMessage =
            player.createMessage { _, _ -> }
    }
}
