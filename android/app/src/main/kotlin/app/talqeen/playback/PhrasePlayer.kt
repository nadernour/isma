package app.talqeen.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.FileDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.ClippingMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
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

fun MediaItem.Builder.setForListening(recitedMs: Long): MediaItem.Builder =
    setClippingConfiguration(
        MediaItem.ClippingConfiguration.Builder()
            .setEndPositionMs(recitedMs + minOf(recitedMs, LISTENING_PAUSE_MS))
            .build(),
    )

/**
 * Creates a player for the sound files of the phrases.
 *
 * It supports nothing but audio in Ogg files on the phone. Without this limit the app would be
 * larger, see https://developer.android.com/media/media3/exoplayer/shrinking.
 */
@OptIn(UnstableApi::class)
fun createPhrasePlayer(context: Context): ExoPlayer {
    val audioOnly = RenderersFactory { handler, _, audioListener, _, _ ->
        arrayOf<Renderer>(
            MediaCodecAudioRenderer(context, MediaCodecSelector.DEFAULT, handler, audioListener),
        )
    }
    val oggFiles = ProgressiveMediaSource.Factory(
        FileDataSource.Factory(),
        ExtractorsFactory { arrayOf<Extractor>(OggExtractor()) },
    )
    val speech = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
        .build()
    return ExoPlayer.Builder(context, audioOnly, PhraseSourceFactory(oggFiles))
        .setAudioAttributes(speech, /* handleAudioFocus = */ true)
        .setHandleAudioBecomingNoisy(true)
        .setWakeMode(C.WAKE_MODE_LOCAL)
        .setMaxSeekToPreviousPositionMs(JUST_STARTED_MS)
        .build()
}

/** Ends the phrases where their items say, which [ProgressiveMediaSource] doesn't do by itself. */
@OptIn(UnstableApi::class)
private class PhraseSourceFactory(
    private val files: MediaSource.Factory,
) : MediaSource.Factory by files {
    override fun createMediaSource(mediaItem: MediaItem): MediaSource {
        val file = files.createMediaSource(mediaItem)
        if (!mediaItem.isForListening) return file
        return ClippingMediaSource.Builder(file)
            .setEndPositionMs(mediaItem.clippingConfiguration.endPositionMs)
            .build()
    }
}
