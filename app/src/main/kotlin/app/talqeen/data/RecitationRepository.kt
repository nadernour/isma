package app.talqeen.data

import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkRequest
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

sealed interface DownloadState {
    data object Missing : DownloadState

    /** @property progress from 0 to 1, or null while it waits for the internet. */
    data class Downloading(val progress: Float?) : DownloadState

    /** @property isStorageFull whether the phone has too little space for it. */
    data class Failed(val isStorageFull: Boolean = false) : DownloadState

    data object Ready : DownloadState
}

/** The sheikh's recitation, which is downloaded surah by surah. */
class RecitationRepository(
    private val workManager: WorkManager,
    private val files: RecitationFiles,
) {
    /** The state of every surah that is not [DownloadState.Missing]. */
    val downloads: Flow<Map<Int, DownloadState>> =
        workManager.getWorkInfosByTagFlow(SurahDownloadWorker::class.java.name)
            .map { works ->
                works.associate { it.surah to it.downloadState() } +
                    files.downloadedSurahs().associateWith { DownloadState.Ready }
            }
            .flowOn(Dispatchers.IO)

    fun download(surah: Int) {
        val request = OneTimeWorkRequestBuilder<SurahDownloadWorker>()
            .setInputData(workDataOf(SurahDownloadWorker.SURAH_KEY to surah))
            .addTag(surah.toString())
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            .setBackoffCriteria(
                BackoffPolicy.LINEAR,
                WorkRequest.MIN_BACKOFF_MILLIS,
                TimeUnit.MILLISECONDS,
            )
            .build()
        workManager.enqueueUniqueWork(surah.toString(), ExistingWorkPolicy.KEEP, request)
    }

    fun cancelDownload(surah: Int) {
        workManager.cancelUniqueWork(surah.toString())
    }

    /** Returns the phrases of a surah that is [DownloadState.Ready]. */
    suspend fun phrases(surah: Int): List<Phrase> =
        withContext(Dispatchers.IO) { files.phrases(surah) }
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
