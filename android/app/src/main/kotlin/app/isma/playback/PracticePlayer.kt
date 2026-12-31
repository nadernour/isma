package app.isma.playback

import android.content.ComponentName
import android.content.Context
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import app.isma.data.Phrase
import app.isma.data.RecitationFiles
import kotlin.time.Duration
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

/** How often, while the screen waits for the sound to start. */
private val WAITING_INTERVAL = 20.milliseconds

/** What the screen can do with the practice. The sound comes from [PlaybackService]. */
interface PracticePlayer {
    /** Null while no surah is loaded. */
    val state: Flow<PlayerState?>

    /**
     * Loads the practice of a surah at the phrase the user reached, if it isn't loaded yet.
     *
     * @param play whether it also starts. Otherwise a surah that is loaded already goes on.
     */
    suspend fun open(reciter: String, surah: Int, play: Boolean = false)

    /**
     * Loads the last practice if nothing is loaded. Android stops the service some minutes after a
     * pause, while the screen stays in memory.
     */
    suspend fun restore()

    /** Loads the practice of a surah again, after the user has chosen something else. */
    suspend fun reload(surah: Int, keepPlaying: Boolean = false)

    /** Stops playing these surahs before they are deleted. */
    suspend fun unload(reciter: String, surahs: Set<Int>)

    suspend fun playOrPause()

    /** Starts the phrase again, or goes to the one before it when it has just started. */
    suspend fun previousPhrase()

    suspend fun nextPhrase()

    /** Goes to the phrase that this verse of the current surah starts with. */
    suspend fun goToVerse(verse: Int)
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

    override suspend fun open(reciter: String, surah: Int, play: Boolean) = withController {
        val isLoaded = currentPhrase?.let { it.reciter == reciter && it.surah == surah } ?: false
        if (!isLoaded) {
            pause()
            load(surah)
        }
        if (play) {
            prepare()
            play()
        }
    }

    /** Any id that isn't a surah stands for the last practice, see [PracticeLibrary.phrases]. */
    override suspend fun restore() = withController {
        if (mediaItemCount == 0) setMediaItem(MediaItem.EMPTY)
    }

    override suspend fun reload(surah: Int, keepPlaying: Boolean) = withController {
        if (!keepPlaying) pause()
        load(surah)
    }

    override suspend fun unload(reciter: String, surahs: Set<Int>) = withController {
        fun isIn(item: MediaItem) = surahs.any { item.mediaId.startsWith("$reciter/$it/") }
        val items = (0..<mediaItemCount).filter { isIn(getMediaItemAt(it)) }
        if (currentMediaItem?.let(::isIn) == true) {
            pause()
            clearMediaItems()
        } else if (items.isNotEmpty()) { // It was going to be the next surah
            removeMediaItems(items.first(), items.last() + 1)
        }
    }

    override suspend fun playOrPause() = withController { Util.handlePlayPauseButtonAction(this) }

    override suspend fun previousPhrase() = withController { seekToPrevious() }

    override suspend fun nextPhrase() = withController { seekToNextMediaItem() }

    override suspend fun goToVerse(verse: Int) = withController {
        val surah = currentPhrase?.surah
        (0..<mediaItemCount)
            .firstOrNull { index ->
                val phrase = files.phrase(getMediaItemAt(index).mediaId)
                phrase?.surah == surah && phrase?.verses?.contains(verse) == true
            }
            ?.let(::seekToDefaultPosition)
    }

    private suspend fun withController(command: MediaController.() -> Unit) =
        controller.first().command()

    /** The service replaces the surah by the phrases to practise. */
    private fun MediaController.load(surah: Int) {
        setMediaItem(MediaItem.Builder().setMediaId(surah.toString()).build())
    }

    private val MediaController.currentPhrase: Phrase?
        get() = currentMediaItem?.let { files.phrase(it.mediaId) }

    /** Emits every change. While a phrase plays, its position changes all the time. */
    private fun MediaController.states(): Flow<PlayerState?> = channelFlow {
        val clock = PhraseClock()
        changes().collectLatest {
            do {
                val state = currentState()?.let { clock.follow(it, SystemClock.elapsedRealtime()) }
                send(state)
                delay(state?.nextUpdate ?: break)
            } while (isPlaying)
        }
    }.distinctUntilChanged()

    private fun MediaController.currentState(): PlayerState? {
        return PlayerState(
            phrase = currentPhrase ?: return null,
            round = round,
            rounds = rounds,
            rangeRound = rangeRound,
            positionMs = currentPosition,
            isPlaying = !Util.shouldShowPlayButton(this),
            hasNextPhrase = hasNextMediaItem(),
            isListening = currentMediaItem?.isForListening == true,
        )
    }
}

/** How long the state is right. The user's turn is shown exactly when it starts. */
private val PlayerState.nextUpdate: Duration
    get() {
        val untilTurn = (phrase.recitedMs - positionMs).milliseconds
        return when {
            movesSinceMs == null -> WAITING_INTERVAL
            untilTurn.isPositive() -> minOf(untilTurn, POSITION_INTERVAL)
            else -> POSITION_INTERVAL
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
