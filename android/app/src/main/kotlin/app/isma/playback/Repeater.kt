package app.isma.playback

import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.PlayerMessage
import app.isma.data.Phrase
import app.isma.data.Repetition

/** How long before the end of a phrase the player jumps back. It is silent there. */
private const val JUMP_BEFORE_END_MS = 60L

/**
 * Which time the current part or verse is practised, starting at 1.
 *
 * The rounds are the track and disc number of the playlist, because the screen gets the playlist
 * together with the phrase and the position.
 */
val Player.round: Int get() = playlistMetadata.trackNumber ?: 1

/** How often the current part or verse is practised. */
val Player.rounds: Int get() = playlistMetadata.totalTrackCount ?: 1

/** Which time all the chosen verses are practised, starting at 1. */
val Player.rangeRound: Int get() = playlistMetadata.discNumber ?: 1

/**
 * Lets the player go back until the user has practised everything often enough, or to the start of
 * a surah that the user hears again and again.
 *
 * It goes back at the end of a phrase, before the next phrase can be heard. The playlist
 * has every phrase only once, because a long playlist would slow down a weak phone.
 *
 * The player can miss that moment, most often after the user starts a phrase again. Then it goes
 * back when the next phrase begins or the player ends.
 */
@OptIn(UnstableApi::class)
class Repeater(
    private val player: ExoPlayer,
    private val phraseOf: (MediaItem) -> Phrase?,
) : Player.Listener {
    var repetition = Repetition()
        set(value) {
            field = value
            showRounds()
            planJump()
        }

    /** Whether a surah starts again at its end while the user only listens. */
    var repeatsSurah = false
        set(value) {
            field = value
            planJump()
        }

    private var partRound = 1
    private var verseRound = 1
    private var lastPhrase: Phrase? = null
    private var plannedJump: PlayerMessage? = null

    /** Whether the player hasn't told yet that it went to the phrase of the last jump. */
    private var isJumping = false

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        val last = lastPhrase
        val phrase = mediaItem?.let(phraseOf)
        lastPhrase = phrase
        val wentOn = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
        val missedJump = if (wentOn) nextJump(player.currentMediaItemIndex - 1) else null
        when {
            isJumping -> isJumping = false
            missedJump != null -> return jump(missedJump)
            phrase == null -> Unit
            reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED ||
                last?.surah != phrase.surah -> setRounds()
            // The user can go back to an earlier part of the same verse
            verseAround(player.currentMediaItemIndex).any { phraseAt(it) == last } ->
                setRounds(verse = verseRound, range = player.rangeRound)
            else -> setRounds(range = player.rangeRound)
        }
        planJump()
    }

    /** Starting the same phrase again is no transition, but the jump from its old end must not happen. */
    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        if (reason == Player.DISCONTINUITY_REASON_SEEK) planJump()
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState != Player.STATE_ENDED) return
        val missedJump = nextJump()
        if (missedJump != null) return jump(missedJump)
        player.pause()
        player.seekToDefaultPosition(startOfSurah(player.currentMediaItemIndex))
        setRounds()
        planJump()
    }

    private fun planJump() {
        plannedJump?.cancel()
        plannedJump = null
        val phrase = player.currentMediaItem?.let(phraseOf) ?: return
        if (nextJump() == null) return
        plannedJump = player.createMessage { _, _ -> nextJump()?.let(::jump) }
            .setLooper(Looper.getMainLooper())
            .setPosition(player.currentMediaItemIndex, phrase.lengthMs(isListening) - JUMP_BEFORE_END_MS)
            .send()
    }

    private fun jump(jump: Jump) {
        isJumping = jump.index != player.currentMediaItemIndex
        player.seekToDefaultPosition(jump.index)
        setRounds(jump.partRound, jump.verseRound, jump.rangeRound)
        planJump() // A jump to the start of the same phrase is no transition
    }

    private val isListening: Boolean get() = player.currentMediaItem?.isForListening == true

    /** Where to go back to at the end of a phrase, or null to go on. */
    private fun nextJump(index: Int = player.currentMediaItemIndex): Jump? {
        val phrase = phraseAt(index) ?: return null
        val isLast = phraseAt(index + 1)?.surah != phrase.surah
        val startOfSurah = startOfSurah(index)
        if (player.getMediaItemAt(index).isForListening) {
            return if (repeatsSurah && isLast) Jump(startOfSurah) else null
        }
        val verse = verseAround(index)
        return when {
            verse.first < verse.last && partRound < repetition.partRounds ->
                Jump(index, partRound + 1, verseRound, player.rangeRound)
            index < verse.last -> null
            verseRound < verseRoundsOf(phrase) ->
                Jump(verse.first, verseRound = verseRound + 1, rangeRound = player.rangeRound)
            !isLast -> null
            player.rangeRound < repetition.rangeRounds ->
                Jump(startOfSurah, rangeRound = player.rangeRound + 1)
            else -> null
        }
    }

    /** The surah of a phrase may come after the surah that was played before it. */
    private fun startOfSurah(index: Int): Int {
        val surah = phraseAt(index)?.surah
        // Without any phrases, the player also ends and returns to the start
        return (0..<player.mediaItemCount).firstOrNull { phraseAt(it)?.surah == surah } ?: 0
    }

    /** The basmala before a surah isn't a verse, so it isn't repeated. In al-Fatihah it is verse 1. */
    private fun verseRoundsOf(phrase: Phrase?): Int =
        if (phrase?.verses?.last == 0) 1 else repetition.verseRounds

    /** The places of all the parts of the verse that this phrase belongs to. */
    private fun verseAround(index: Int): IntRange {
        var first = index
        while (areInOneVerse(first - 1, first)) first--
        var last = index
        while (areInOneVerse(last, last + 1)) last++
        return first..last
    }

    /** Verses that the sheikh joins without a stop can only be repeated together. */
    private fun areInOneVerse(index: Int, next: Int): Boolean {
        val phrase = phraseAt(index) ?: return false
        val nextPhrase = phraseAt(next) ?: return false
        return phrase.surah == nextPhrase.surah && phrase.verses.last >= nextPhrase.verses.first
    }

    private fun phraseAt(index: Int): Phrase? =
        if (index in 0..<player.mediaItemCount) phraseOf(player.getMediaItemAt(index)) else null

    private fun setRounds(part: Int = 1, verse: Int = 1, range: Int = 1) {
        partRound = part
        verseRound = verse
        showRounds(range)
    }

    /** The screen counts what is repeated next: each part, if the verse has several, or else the verse. */
    private fun showRounds(rangeRound: Int = player.rangeRound) {
        val verse = verseAround(player.currentMediaItemIndex)
        val countsParts = verse.first < verse.last && repetition.partRounds > 1
        val rounds = when {
            countsParts -> repetition.partRounds
            else -> verseRoundsOf(phraseAt(player.currentMediaItemIndex))
        }
        player.playlistMetadata = MediaMetadata.Builder()
            .setTrackNumber(minOf(if (countsParts) partRound else verseRound, rounds))
            .setTotalTrackCount(rounds)
            .setDiscNumber(rangeRound)
            .build()
    }

    private class Jump(
        val index: Int,
        val partRound: Int = 1,
        val verseRound: Int = 1,
        val rangeRound: Int = 1,
    )
}
