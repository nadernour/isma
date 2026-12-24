package app.talqeen.data

import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkRequest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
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

/** The recitations, which are downloaded surah by surah. */
class RecitationRepository(
    private val workManager: WorkManager,
    private val files: RecitationFiles,
) {
    /** Changes when a surah is deleted, because the [WorkManager] doesn't know about that. */
    private val deletions = MutableStateFlow(0)

    /** The state of every surah that is not [DownloadState.Missing]. */
    fun downloads(reciter: String): Flow<Map<Int, DownloadState>> =
        combine(workManager.getWorkInfosByTagFlow(reciter), deletions) { works, _ ->
            works.associate { it.surah to it.downloadState() } +
                files.downloadedSurahs(reciter).associateWith { DownloadState.Ready }
        }.flowOn(Dispatchers.IO)

    fun download(reciter: String, surah: Int) {
        val request = OneTimeWorkRequestBuilder<SurahDownloadWorker>()
            .setInputData(SurahDownloadWorker.input(reciter, surah))
            .addTag(reciter)
            .addTag(surah.toString())
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            .setBackoffCriteria(
                BackoffPolicy.LINEAR,
                WorkRequest.MIN_BACKOFF_MILLIS,
                TimeUnit.MILLISECONDS,
            )
            .build()
        workManager.enqueueUniqueWork("$reciter/$surah", ExistingWorkPolicy.KEEP, request)
    }

    fun cancelDownload(reciter: String, surah: Int) {
        workManager.cancelUniqueWork("$reciter/$surah")
    }

    suspend fun delete(reciter: String, surah: Int) {
        withContext(Dispatchers.IO) { files.delete(reciter, surah) }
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
