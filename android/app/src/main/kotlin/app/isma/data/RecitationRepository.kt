package app.isma.data

import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkRequest
import androidx.work.await
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

sealed interface DownloadState {
    data object Missing : DownloadState

    /** @property progress from 0 to 1, or null while it waits for the internet. */
    data class Downloading(val progress: Float?) : DownloadState

    /** @property isStorageFull whether the phone has too little space for it. */
    data class Failed(val isStorageFull: Boolean = false) : DownloadState

    data object Ready : DownloadState
}

/**
 * The download of all surahs that are missing.
 *
 * @property state is [DownloadState.Missing] when there is no such download.
 * @property surah the number of the surah that is arriving, if there is one.
 */
data class DownloadOfAll(val state: DownloadState, val surah: Int? = null)

/** The recitations, which are downloaded surah by surah. */
class RecitationRepository(
    private val workManager: WorkManager,
    private val files: RecitationFiles,
) {
    /** Changes when a surah is deleted, because the [WorkManager] doesn't know about that. */
    private val deletions = MutableStateFlow(0)

    /** The state of every surah that is not [DownloadState.Missing]. */
    fun downloads(reciter: String): Flow<Map<Int, DownloadState>> =
        combine(
            workManager.getWorkInfosByTagFlow(reciter),
            downloadOfAll(reciter), // It brings new surahs too
            deletions,
        ) { works, _, _ ->
            works.associate { it.surah to it.downloadState() } +
                files.downloadedSurahs(reciter).associateWith { DownloadState.Ready }
        }.flowOn(Dispatchers.IO)

    fun downloadOfAll(reciter: String): Flow<DownloadOfAll> =
        workManager.getWorkInfosForUniqueWorkFlow("$reciter/all").map { works ->
            val work = works.firstOrNull() ?: return@map DownloadOfAll(DownloadState.Missing)
            val surah = work.progress.getInt(SurahDownloadWorker.SURAH_KEY, 0)
            DownloadOfAll(work.downloadState(), surah.takeIf { it > 0 })
        }

    fun download(reciter: String, surah: Int) {
        val request = request(reciter, surah).addTag(reciter).addTag(surah.toString()).build()
        workManager.enqueueUniqueWork("$reciter/$surah", ExistingWorkPolicy.KEEP, request)
    }

    fun downloadAll(reciter: String) {
        val request = request(reciter, SurahDownloadWorker.ALL_SURAHS)
            // The list still says that it stopped when the user opens the app much later
            .keepResultsForAtLeast(30, TimeUnit.DAYS)
            .build()
        workManager.enqueueUniqueWork("$reciter/all", ExistingWorkPolicy.KEEP, request)
    }

    private fun request(reciter: String, surah: Int): OneTimeWorkRequest.Builder =
        OneTimeWorkRequestBuilder<SurahDownloadWorker>()
            .setInputData(SurahDownloadWorker.input(reciter, surah))
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            .setBackoffCriteria(
                BackoffPolicy.LINEAR,
                WorkRequest.MIN_BACKOFF_MILLIS,
                TimeUnit.MILLISECONDS,
            )

    /** If another download is just bringing one of these surahs too, it starts that one again. */
    suspend fun cancelDownload(reciter: String, surah: Int) {
        workManager.cancelUniqueWork("$reciter/$surah").await()
        withContext(Dispatchers.IO) { files.deleteUnfinished(reciter, surah) }
    }

    suspend fun cancelDownloadOfAll(reciter: String) {
        workManager.cancelUniqueWork("$reciter/all").await()
        withContext(Dispatchers.IO) { files.deleteUnfinished(reciter) }
    }

    /** Downloads that failed are shown until the user has seen it, or tries again. */
    fun forgetFailedDownloads() {
        workManager.pruneWork()
    }

    suspend fun delete(reciter: String, surahs: Set<Int>) {
        withContext(Dispatchers.IO) { surahs.forEach { files.delete(reciter, it) } }
        forgetFailedDownloads() // One that failed for lack of space may work now
        deletions.update { it + 1 }
    }

    /** Returns the phrases of a surah that is [DownloadState.Ready]. */
    suspend fun phrases(reciter: String, surah: Int): List<Phrase> =
        withContext(Dispatchers.IO) { files.phrases(reciter, surah) }
}

private val WorkInfo.surah: Int get() = tags.firstNotNullOf(String::toIntOrNull)

private fun WorkInfo.downloadState(): DownloadState = when (state) {
    WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> DownloadState.Downloading(progress = null)
    WorkInfo.State.RUNNING ->
        DownloadState.Downloading(progress.getFloat(SurahDownloadWorker.PROGRESS_KEY, 0f))
    WorkInfo.State.FAILED ->
        DownloadState.Failed(outputData.getBoolean(SurahDownloadWorker.STORAGE_FULL_KEY, false))
    WorkInfo.State.SUCCEEDED, WorkInfo.State.CANCELLED -> DownloadState.Missing
}
