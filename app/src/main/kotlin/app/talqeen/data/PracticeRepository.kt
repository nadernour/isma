package app.talqeen.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * What the user practises in a surah.
 *
 * @property reachedPhrase the index of the phrase to continue with.
 */
data class Practice(val verses: IntRange, val reachedPhrase: Int)

/** A phrase that takes the sheikh more than [seconds] is long, and is practised [rounds] times. */
data class LongPhrases(val seconds: Int = 15, val rounds: Int = 3) {
    fun roundsOf(phrase: Phrase): Int = if (phrase.recitedMs > seconds * 1000) rounds else 1
}

/** Remembers the user's choices, and for every surah the place they reached. */
class PracticeRepository(private val dataStore: DataStore<Preferences>) {
    private val preferences: Flow<Preferences> = dataStore.data.catch { cause ->
        if (cause is IOException) emit(emptyPreferences()) else throw cause
    }

    /** The surah that was practised last, or null before the first practice. */
    val lastSurah: Flow<Int?> = preferences.map { it[lastSurahKey] }.distinctUntilChanged()

    val longPhrases: Flow<LongPhrases> = preferences.map {
        val default = LongPhrases()
        LongPhrases(it[longSecondsKey] ?: default.seconds, it[longRoundsKey] ?: default.rounds)
    }.distinctUntilChanged()

    /** The practice of a surah, which is the whole surah until the user chooses verses. */
    fun practice(surah: Surah): Flow<Practice> = preferences.map {
        val firstVerse = it[firstVerseKey(surah.number)] ?: 1
        val lastVerse = it[lastVerseKey(surah.number)] ?: surah.verseCount
        Practice(firstVerse..lastVerse, it[reachedPhraseKey(surah.number)] ?: 0)
    }.distinctUntilChanged()

    /** Also forgets the reached phrase, so the practice starts with the first of these verses. */
    suspend fun setVerses(surah: Int, verses: IntRange) {
        dataStore.edit {
            it[firstVerseKey(surah)] = verses.first
            it[lastVerseKey(surah)] = verses.last
            it -= reachedPhraseKey(surah)
        }
    }

    suspend fun setReachedPhrase(phrase: Phrase) {
        dataStore.edit {
            it[lastSurahKey] = phrase.surah
            it[reachedPhraseKey(phrase.surah)] = phrase.index
        }
    }

    suspend fun setLongPhrases(longPhrases: LongPhrases) {
        dataStore.edit {
            it[longSecondsKey] = longPhrases.seconds
            it[longRoundsKey] = longPhrases.rounds
        }
    }

    private companion object {
        val lastSurahKey = intPreferencesKey("last_surah")
        val longSecondsKey = intPreferencesKey("long_phrase_seconds")
        val longRoundsKey = intPreferencesKey("long_phrase_rounds")

        fun firstVerseKey(surah: Int) = intPreferencesKey("first_verse_$surah")

        fun lastVerseKey(surah: Int) = intPreferencesKey("last_verse_$surah")

        fun reachedPhraseKey(surah: Int) = intPreferencesKey("reached_phrase_$surah")
    }
}
