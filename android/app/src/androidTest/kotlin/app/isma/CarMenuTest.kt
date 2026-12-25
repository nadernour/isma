package app.isma

import android.content.ComponentName
import android.media.MediaMetadata
import android.media.browse.MediaBrowser
import android.media.session.MediaController
import android.media.session.PlaybackState
import androidx.test.core.app.ActivityScenario
import androidx.test.filters.SdkSuppress
import app.isma.data.surahName
import app.isma.playback.PlaybackService
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Rule

/** Uses the app like Android Auto does, with a browser that Media3 answers since Android 9. */
@SdkSuppress(minSdkVersion = 28)
class CarMenuTest {
    @get:Rule
    val freshApp = FreshAppRule()

    private lateinit var app: ActivityScenario<MainActivity>

    @BeforeTest
    fun openApp() {
        app = ActivityScenario.launch(MainActivity::class.java)
    }

    @AfterTest
    fun closeApp() = app.close()

    @Test
    fun downloadedSurahIsPlayedFromTheMenu() = runBlocking {
        downloadTestSurah()
        withContext(Dispatchers.Main) {
            withTimeout(20_000) {
                val browser = connect()

                val (folder) = browser.children(browser.root)
                assertTrue(folder.isBrowsable)
                val (surah) = browser.children(folder.mediaId!!)
                assertEquals(surahName, surah.description.title)
                assertTrue(surah.isPlayable)

                val car = MediaController(testApp, browser.sessionToken)
                car.transportControls.playFromMediaId(surah.mediaId, null)
                while (car.playbackState?.state != PlaybackState.STATE_PLAYING) delay(50)
                car.transportControls.skipToNext()
                while (car.title != "$surahName 1") delay(50)

                car.transportControls.stop()
                browser.disconnect()
            }
        }
    }

    @Test
    fun carFollowsTheModeOfThePhone() = runBlocking {
        downloadTestSurah()
        withContext(Dispatchers.Main) {
            withTimeout(20_000) {
                val browser = connect()
                val car = MediaController(testApp, browser.sessionToken)
                for (isListening in listOf(false, true)) {
                    testApp.container.practiceRepository.setListening(isListening)
                    car.transportControls.playFromMediaId(TEST_SURAH.toString(), null)
                    testApp.container.practicePlayer.state
                        .first { it?.isListening == isListening && it.isPlaying }
                    car.transportControls.pause()
                    while (car.playbackState?.state != PlaybackState.STATE_PAUSED) delay(50)
                }
                browser.disconnect()
            }
        }
    }

    private suspend fun connect(): MediaBrowser {
        val connected = CompletableDeferred<Unit>()
        val callback = object : MediaBrowser.ConnectionCallback() {
            override fun onConnected() {
                connected.complete(Unit)
            }
        }
        val service = ComponentName(testApp, PlaybackService::class.java)
        return MediaBrowser(testApp, service, callback, null).also {
            it.connect()
            connected.await()
        }
    }

    private suspend fun MediaBrowser.children(folderId: String): List<MediaBrowser.MediaItem> {
        val loaded = CompletableDeferred<List<MediaBrowser.MediaItem>>()
        subscribe(
            folderId,
            object : MediaBrowser.SubscriptionCallback() {
                override fun onChildrenLoaded(
                    parentId: String,
                    children: MutableList<MediaBrowser.MediaItem>,
                ) {
                    loaded.complete(children)
                }

                override fun onError(parentId: String) {
                    loaded.completeExceptionally(AssertionError("Can't open $parentId"))
                }
            },
        )
        return loaded.await()
    }

    private val surahName = testApp.resources.surahName(TEST_SURAH)

    private val MediaController.title: String?
        get() = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
}
