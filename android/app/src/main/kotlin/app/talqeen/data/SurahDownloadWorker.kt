package app.talqeen.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.talqeen.TalqeenApplication
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

private const val MAX_RETRIES = 4
private const val TIMEOUT_MS = 20_000
private const val HTTP_RANGE_NOT_SATISFIABLE = 416

/**
 * Downloads one surah.
 *
 * WorkManager runs it as soon as there is internet, also when the app is closed. It runs again
 * after an interruption, and then continues with the part that is still missing.
 */
class SurahDownloadWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {
    private val container = (context.applicationContext as TalqeenApplication).container
    private val files = container.recitationFiles

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val reciter = reciter(inputData.getString(RECITER_KEY))
        val surah = inputData.getInt(SURAH_KEY, 0)
        val archive = files.archive(reciter.id, surah)
        val alreadyReceived = archive.length()
        try {
            val fileName = surah.toString().padStart(3, '0') + ".zip"
            download(URL("${container.soundUrl}${reciter.release}/$fileName"), archive)
            files.unpack(reciter.id, surah)
            Result.success()
        } catch (_: StorageFullException) {
            Result.failure(workDataOf(STORAGE_FULL_KEY to true))
        } catch (_: IOException) {
            // A bad connection may need many attempts, which is fine as long as something arrives
            val isProgressing = archive.length() > alreadyReceived
            if (isProgressing || runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
        }
    }

    private suspend fun download(url: URL, file: File) {
        val connection = url.openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.setRequestProperty("Accept-Encoding", "identity")
        connection.setRequestProperty("Range", "bytes=${file.length()}-")
        try {
            when (val status = connection.responseCode) {
                HttpURLConnection.HTTP_PARTIAL -> connection.copyTo(file, append = true)
                HttpURLConnection.HTTP_OK -> connection.copyTo(file, append = false)
                HTTP_RANGE_NOT_SATISFIABLE -> Unit // Everything had arrived before the interruption
                else -> throw IOException("The server answered $status")
            }
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun HttpURLConnection.copyTo(file: File, append: Boolean) {
        var received = if (append) file.length() else 0
        val total = received + contentLengthLong
        // There must be room for the rest of the archive, and then for the unpacked surah
        if (files.freeSpace < contentLengthLong + total) throw StorageFullException()
        var percent = -1L
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        FileOutputStream(file, append).use { output ->
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = inputStream.read(buffer)
                if (count < 0) break
                output.write(buffer, 0, count)
                received += count
                if (received * 100 / total > percent) {
                    percent = received * 100 / total
                    setProgress(workDataOf(PROGRESS_KEY to percent / 100f))
                }
            }
        }
    }

    companion object {
        private const val RECITER_KEY = "reciter"
        private const val SURAH_KEY = "surah"
        const val PROGRESS_KEY = "progress"
        const val STORAGE_FULL_KEY = "storage_full"

        fun input(reciter: String, surah: Int): Data =
            workDataOf(RECITER_KEY to reciter, SURAH_KEY to surah)
    }
}

private class StorageFullException : IOException()
