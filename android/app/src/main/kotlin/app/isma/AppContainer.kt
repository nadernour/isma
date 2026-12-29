package app.isma

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.WorkManager
import app.isma.data.PracticeRepository
import app.isma.data.QuranText
import app.isma.data.RecitationFiles
import app.isma.data.RecitationRepository
import app.isma.data.surahName
import app.isma.playback.MediaControllerPracticePlayer
import app.isma.playback.PracticePlayer
import java.util.Locale

private val Context.practiceStore by preferencesDataStore(
    name = "practice",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/**
 * Creates the objects that the screens, the downloads and the playback service share.
 *
 * @property soundUrl the address that a release and the name of a surah's file are added to.
 */
class AppContainer(context: Context, val soundUrl: String = BuildConfig.SOUND_URL) {
    /** The system backs up the user's choices, but not this folder: it can be downloaded again. */
    val recitationFiles = RecitationFiles(context.noBackupFilesDir.resolve("recitation"))

    val recitationRepository by lazy {
        RecitationRepository(WorkManager.getInstance(context), recitationFiles)
    }

    val quranText = QuranText(
        surahNames = { language -> context.withLanguage(Locale.forLanguageTag(language)).resources::surahName },
        openAsset = context.assets::open,
    )

    val practiceRepository = PracticeRepository(context.practiceStore)

    val practicePlayer: PracticePlayer = MediaControllerPracticePlayer(context, recitationFiles)
}
