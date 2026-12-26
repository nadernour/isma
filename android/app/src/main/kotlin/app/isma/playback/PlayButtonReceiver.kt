package app.isma.playback

import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaButtonReceiver
import app.isma.IsmaApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Continues the last practice when the play button of a headset is pressed while the app is closed.
 *
 * Without a practice to continue, the service must not start: the system closes an app whose
 * service starts for playback and then plays nothing.
 */
@OptIn(UnstableApi::class)
class PlayButtonReceiver : MediaButtonReceiver() {
    public override fun shouldStartForegroundService(context: Context, intent: Intent): Boolean {
        val container = (context.applicationContext as IsmaApplication).container
        return runBlocking {
            val surah = container.practiceRepository.lastSurah.first()
            val reciter = container.practiceRepository.reciter.first()
            surah in container.recitationFiles.downloadedSurahs(reciter.id)
        }
    }
}
