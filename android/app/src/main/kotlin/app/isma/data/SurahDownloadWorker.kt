package app.isma.data

import android.content.Context
import android.os.SystemClock
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.isma.IsmaApplication
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val MAX_RETRIES = 4
private const val TIMEOUT_MS = 20_000

/** The download waits while the WorkManager saves the progress. */
private const val PROGRESS_INTERVAL_MS = 500L
private const val HTTP_RANGE_NOT_SATISFIABLE = 416

/**
 * Downloads one surah, or one after the other all that are missing.
 *
 * WorkManager runs it as soon as there is internet, also when the app is closed. It runs again
 * after an interruption, and then continues with the part that is still missing.
 */
class SurahDownloadWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {
    private val container = (context.applicationContext as IsmaApplication).container
    private val files = container.recitationFiles

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val reciter = reciter(inputData.getString(RECITER_KEY))
        val surah = inputData.getInt(SURAH_KEY, ALL_SURAHS)
        var isProgressing = false
        try {
            val surahs = if (surah == ALL_SURAHS) missingSurahs(reciter) else listOf(surah)
            for (number in surahs) {
                val archive = files.archive(reciter.id, number)
                val alreadyReceived = archive.length()
                try {
                    download(reciter, number)
                    isProgressing = true
                } catch (e: IOException) {
                    isProgressing = isProgressing || archive.length() > alreadyReceived
                    throw e
                }
            }
            Result.success()
        } catch (_: StorageFullException) {
            Result.failure(workDataOf(STORAGE_FULL_KEY to true))
        } catch (_: MissingFileException) {
            Result.failure()
        } catch (_: IOException) {
            // A bad connection may need many attempts, which is fine as long as something arrives.
            // All surahs take so long that the internet may be gone many times, so nothing stops them
            val mayGoOn = surah == ALL_SURAHS || isProgressing || runAttemptCount < MAX_RETRIES
            if (mayGoOn) Result.retry() else Result.failure()
        }
    }

    private fun missingSurahs(reciter: Reciter): List<Int> {
        val downloaded = files.downloadedSurahs(reciter.id)
        val missing = applicationContext.resources.surahs(reciter).filter { it.number !in downloaded }
        // It is better to know this now than after an hour, with a full phone
        if (files.freeSpace < missing.sumOf(Surah::downloadBytes)) throw StorageFullException()
        return missing.map(Surah::number)
    }

    /** Waits if the same surah is already being downloaded, on its own or as one of all. */
    private suspend fun download(reciter: Reciter, surah: Int) {
        locks.getOrPut("${reciter.id}/$surah", ::Mutex).withLock {
            if (surah in files.downloadedSurahs(reciter.id)) return
            val fileName = surah.toString().padStart(3, '0') + ".zip"
            val url = URL("${container.soundUrl}${reciter.release}/$fileName")
            download(url, files.archive(reciter.id, surah), surah)
            files.unpack(reciter.id, surah)
        }
    }

    private suspend fun download(url: URL, file: File, surah: Int) {
        val connection = url.openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.setRequestProperty("Accept-Encoding", "identity")
        connection.setRequestProperty("Range", "bytes=${file.length()}-")
        try {
            when (val status = connection.responseCode) {
                HttpURLConnection.HTTP_PARTIAL -> connection.copyTo(file, append = true, surah)
                HttpURLConnection.HTTP_OK -> connection.copyTo(file, append = false, surah)
                HttpURLConnection.HTTP_NOT_FOUND -> throw MissingFileException()
                HTTP_RANGE_NOT_SATISFIABLE -> Unit // Everything had arrived before the interruption
                else -> throw IOException("The server answered $status")
            }
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun HttpURLConnection.copyTo(file: File, append: Boolean, surah: Int) {
        var received = if (append) file.length() else 0
        val total = received + contentLengthLong
        // There must be room for the rest of the archive, and then for the unpacked surah
        if (files.freeSpace < contentLengthLong + total) throw StorageFullException()
        var percent = -1L
        var nextReportMs = 0L
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        FileOutputStream(file, append).use { output ->
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = inputStream.read(buffer)
                if (count < 0) break
                output.write(buffer, 0, count)
                received += count
                val now = SystemClock.elapsedRealtime()
                if (received * 100 / total > percent && now >= nextReportMs) {
                    nextReportMs = now + PROGRESS_INTERVAL_MS
                    percent = received * 100 / total
                    setProgress(workDataOf(PROGRESS_KEY to percent / 100f, SURAH_KEY to surah))
                }
            }
        }
    }

    companion object {
        private const val RECITER_KEY = "reciter"
        const val SURAH_KEY = "surah"
        const val PROGRESS_KEY = "progress"
        const val STORAGE_FULL_KEY = "storage_full"
        const val ALL_SURAHS = 0

        private val locks = ConcurrentHashMap<String, Mutex>()

        fun input(reciter: String, surah: Int): Data =
            workDataOf(RECITER_KEY to reciter, SURAH_KEY to surah)
    }
}

private class StorageFullException : IOException()

/** Another attempt would not find the file either. */
private class MissingFileException : IOException()
