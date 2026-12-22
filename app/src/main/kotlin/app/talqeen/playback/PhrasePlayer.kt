package app.talqeen.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.FileDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.ogg.OggExtractor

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
    return ExoPlayer.Builder(context, audioOnly, oggFiles)
        .setAudioAttributes(speech, /* handleAudioFocus = */ true)
        .setHandleAudioBecomingNoisy(true)
        .setWakeMode(C.WAKE_MODE_LOCAL)
        .build()
}
