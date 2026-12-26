package app.isma.data

import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import app.isma.R

/**
 * A recitation of the whole Quran by one sheikh.
 *
 * @property id names it on the phone, so it must never change.
 * @property release the release of this project on GitHub with its 114 files.
 * @property downloadBytes the sizes of these files.
 */
data class Reciter(
    val id: String,
    @get:StringRes val name: Int,
    val release: String,
    @get:ArrayRes val downloadBytes: Int,
)

/** Everyone the user can choose from. The first one is chosen at the start. */
val reciters = listOf(
    Reciter(
        id = "minshawi-1967",
        name = R.string.minshawi,
        release = "sound-minshawi-1967-v1",
        downloadBytes = R.array.download_bytes_minshawi_1967,
    ),
    Reciter(
        id = "husary",
        name = R.string.husary,
        release = "sound-husary-v1",
        downloadBytes = R.array.download_bytes_husary,
    ),
    Reciter(
        id = "abdul-basit",
        name = R.string.abdul_basit,
        release = "sound-abdul-basit-v1",
        downloadBytes = R.array.download_bytes_abdul_basit,
    ),
    Reciter(
        id = "ali-jaber",
        name = R.string.ali_jaber,
        release = "sound-ali-jaber-v1",
        downloadBytes = R.array.download_bytes_ali_jaber,
    ),
    Reciter(
        id = "ayyub",
        name = R.string.ayyub,
        release = "sound-ayyub-v1",
        downloadBytes = R.array.download_bytes_ayyub,
    ),
    Reciter(
        id = "ibrahim-al-akhdar",
        name = R.string.ibrahim_al_akhdar,
        release = "sound-ibrahim-al-akhdar-v1",
        downloadBytes = R.array.download_bytes_ibrahim_al_akhdar,
    ),
)

/** Returns the first reciter if there is none with this id. */
fun reciter(id: String?): Reciter = reciters.find { it.id == id } ?: reciters.first()
