package app.talqeen

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.WorkManager
import app.talqeen.data.PracticeRepository
import app.talqeen.data.RecitationFiles
import app.talqeen.data.RecitationRepository
import app.talqeen.playback.MediaControllerPracticePlayer
import app.talqeen.playback.PracticePlayer

private val Context.practiceStore by preferencesDataStore(
    name = "practice",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/**
 * Creates the objects that the screens, the downloads and the playback service share.
 *
 * @property recitationUrl the address that the name of a surah's file is added to.
 */
class AppContainer(context: Context, val recitationUrl: String = BuildConfig.RECITATION_URL) {
    /** The system backs up the user's choices, but not this folder: it can be downloaded again. */
    val recitationFiles = RecitationFiles(context.noBackupFilesDir.resolve("recitation"))

    val recitationRepository by lazy {
        RecitationRepository(WorkManager.getInstance(context), recitationFiles)
    }

    val practiceRepository = PracticeRepository(context.practiceStore)

    val practicePlayer: PracticePlayer = MediaControllerPracticePlayer(context, recitationFiles)
}
