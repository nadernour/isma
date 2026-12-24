package app.talqeen.playback

import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import app.talqeen.data.LongPhrases
import app.talqeen.data.Phrase

/**
 * Which time the current phrase is practised, starting at 1.
 *
 * It is the track number of the playlist, because the screen gets the playlist together with the
 * phrase and the position.
 */
var Player.round: Int
    get() = playlistMetadata.trackNumber ?: 1
    private set(value) {
        playlistMetadata = MediaMetadata.Builder().setTrackNumber(value).build()
    }

/** Lets the player repeat a long phrase until the user has practised it often enough. */
class LongPhraseRepeater(
    private val player: Player,
    private val currentPhrase: () -> Phrase?,
) : Player.Listener {
    var longPhrases = LongPhrases()
        set(value) {
            field = value
            update()
        }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        val isRepeated = reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
        startRound(if (isRepeated) player.round + 1 else 1)
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_ENDED) startRound(1)
    }

    private fun startRound(round: Int) {
        player.round = round
        update()
    }

    private fun update() {
        val phrase = currentPhrase() ?: return
        val isListening = player.currentMediaItem?.isForListening == true
        val isLastRound = isListening || player.round >= longPhrases.roundsOf(phrase)
        player.repeatMode = if (isLastRound) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ONE
    }
}
