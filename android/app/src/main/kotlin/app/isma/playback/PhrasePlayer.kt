package app.isma.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.ogg.OggExtractor

/** The previous button starts the phrase again, or goes back when the phrase has just started. */
private const val JUST_STARTED_MS = 1_500L

/** About as long as the sheikh pauses himself. */
private const val LISTENING_PAUSE_MS = 1_000L

/** Whether the phrase ends after a short pause, instead of the silence to recite in. */
val MediaItem.isForListening: Boolean
    get() = clippingConfiguration.endPositionMs != C.TIME_END_OF_SOURCE

/** How long the phrase takes when the user only listens. */
fun listeningMs(recitedMs: Long): Long = recitedMs + minOf(recitedMs, LISTENING_PAUSE_MS)

fun MediaItem.Builder.setForListening(recitedMs: Long): MediaItem.Builder =
    setClippingConfiguration(
        MediaItem.ClippingConfiguration.Builder()
            .setEndPositionMs(listeningMs(recitedMs))
            .build(),
    )

/**
 * Creates a player for the sound files of the phrases.
 *
 * It supports nothing but audio in Ogg files. Without this limit the app would be
 * larger, see https://developer.android.com/media/media3/exoplayer/shrinking.
 */
@OptIn(UnstableApi::class)
fun createPhrasePlayer(context: Context): ExoPlayer {
    val audioOnly = RenderersFactory { handler, _, audioListener, _, _ ->
        arrayOf<Renderer>(
            MediaCodecAudioRenderer(context, MediaCodecSelector.DEFAULT, handler, audioListener),
        )
    }
    val oggFiles = ExtractorsFactory { arrayOf<Extractor>(OggExtractor()) }
    val speech = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
        .build()
    return ExoPlayer.Builder(context, audioOnly, DefaultMediaSourceFactory(context, oggFiles))
        .setAudioAttributes(speech, /* handleAudioFocus = */ true)
        .setHandleAudioBecomingNoisy(true)
        .setWakeMode(C.WAKE_MODE_LOCAL)
        .setMaxSeekToPreviousPositionMs(JUST_STARTED_MS)
        .build()
}
