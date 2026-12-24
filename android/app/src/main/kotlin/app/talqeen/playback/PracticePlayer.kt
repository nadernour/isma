package app.talqeen.playback

import android.content.ComponentName
import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import app.talqeen.data.Phrase
import app.talqeen.data.RecitationFiles
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.guava.await

/** How often the position is reported while a phrase plays. */
val POSITION_INTERVAL = 200.milliseconds

/** What the screen can do with the practice. The sound comes from [PlaybackService]. */
interface PracticePlayer {
    /** Null while no surah is loaded. */
    val state: Flow<PlayerState?>

    /** Loads the practice of a surah at the phrase the user reached, if it isn't loaded yet. */
    suspend fun open(reciter: String, surah: Int)

    /** Loads the practice of a surah again, after the user has chosen something else. */
    suspend fun reload(surah: Int)

    suspend fun playOrPause()

    suspend fun repeatPhrase()

    suspend fun nextPhrase()
}

@OptIn(UnstableApi::class)
class MediaControllerPracticePlayer(
    private val context: Context,
    private val files: RecitationFiles,
) : PracticePlayer {
    /** The connection to the service, which is shared and closes a moment after its last use. */
    private val controller: Flow<MediaController> = callbackFlow {
        val service = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val controller = MediaController.Builder(context, service).buildAsync().await()
        send(controller)
        awaitClose { controller.release() }
    }.shareIn(
        MainScope(),
        SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000, replayExpirationMillis = 0),
        replay = 1,
    )

    @kotlin.OptIn(ExperimentalCoroutinesApi::class)
    override val state: Flow<PlayerState?> = controller.flatMapLatest { it.states() }

    override suspend fun open(reciter: String, surah: Int) = withController {
        val isLoaded = currentPhrase?.let { it.reciter == reciter && it.surah == surah } ?: false
        if (!isLoaded) load(surah)
    }

    override suspend fun reload(surah: Int) = withController { load(surah) }

    override suspend fun playOrPause() = withController { Util.handlePlayPauseButtonAction(this) }

    override suspend fun repeatPhrase() = withController {
        seekToDefaultPosition()
        Util.handlePlayButtonAction(this)
    }

    override suspend fun nextPhrase() = withController { seekToNextMediaItem() }

    private suspend fun withController(command: MediaController.() -> Unit) =
        controller.first().command()

    /** The service replaces the surah by the phrases to practise. */
    private fun MediaController.load(surah: Int) {
        pause()
        setMediaItem(MediaItem.Builder().setMediaId(surah.toString()).build())
    }

    private val MediaController.currentPhrase: Phrase?
        get() = currentMediaItem?.let { files.phrase(it.mediaId) }

    /** Emits every change. While a phrase plays, its position changes all the time. */
    private fun MediaController.states(): Flow<PlayerState?> = channelFlow {
        changes().collectLatest {
            do {
                send(currentState())
                delay(POSITION_INTERVAL)
            } while (isPlaying)
        }
    }.distinctUntilChanged()

    private fun MediaController.currentState(): PlayerState? {
        return PlayerState(
            phrase = currentPhrase ?: return null,
            round = round,
            positionMs = currentPosition,
            isPlaying = !Util.shouldShowPlayButton(this),
            hasNextPhrase = hasNextMediaItem(),
        )
    }
}

private fun Player.changes(): Flow<Unit> = callbackFlow {
    val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            trySend(Unit)
        }
    }
    addListener(listener)
    send(Unit)
    awaitClose { removeListener(listener) }
}.conflate()
