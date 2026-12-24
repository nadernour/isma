package app.talqeen.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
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

/** Remembers the user's choices, and for every surah of every reciter the place they reached. */
class PracticeRepository(private val dataStore: DataStore<Preferences>) {
    private val preferences: Flow<Preferences> = dataStore.data.catch { cause ->
        if (cause is IOException) emit(emptyPreferences()) else throw cause
    }

    val reciter: Flow<Reciter> = preferences.map { reciter(it[reciterKey]) }.distinctUntilChanged()

    /** The surah that was practised last, or null before the first practice. */
    val lastSurah: Flow<Int?> = preferences.map { it[lastSurahKey] }.distinctUntilChanged()

    /** Whether the user only listens, without a silence to recite in. */
    val isListening: Flow<Boolean> =
        preferences.map { it[listeningKey] ?: false }.distinctUntilChanged()

    val longPhrases: Flow<LongPhrases> = preferences.map {
        val default = LongPhrases()
        LongPhrases(it[longSecondsKey] ?: default.seconds, it[longRoundsKey] ?: default.rounds)
    }.distinctUntilChanged()

    /** The practice of a surah, which is the whole surah until the user chooses verses. */
    fun practice(reciter: String, surah: Surah): Flow<Practice> = preferences.map {
        val firstVerse = it[firstVerseKey(surah.number)] ?: 1
        val lastVerse = it[lastVerseKey(surah.number)] ?: surah.verseCount
        Practice(firstVerse..lastVerse, it[reachedPhraseKey(reciter, surah.number)] ?: 0)
    }.distinctUntilChanged()

    suspend fun setReciter(reciter: Reciter) {
        dataStore.edit { it[reciterKey] = reciter.id }
    }

    /** Also forgets the reached phrase, so the practice starts with the first of these verses. */
    suspend fun setVerses(surah: Int, verses: IntRange) {
        dataStore.edit {
            it[firstVerseKey(surah)] = verses.first
            it[lastVerseKey(surah)] = verses.last
            reciters.forEach { reciter -> it -= reachedPhraseKey(reciter.id, surah) }
        }
    }

    suspend fun setReachedPhrase(phrase: Phrase) {
        dataStore.edit {
            it[lastSurahKey] = phrase.surah
            it[reachedPhraseKey(phrase.reciter, phrase.surah)] = phrase.index
        }
    }

    /** Forgets the place in a surah that is finished, so that it starts again the next time. */
    suspend fun startAgain(reciter: String, surah: Int) {
        dataStore.edit { it -= reachedPhraseKey(reciter, surah) }
    }

    suspend fun setListening(isListening: Boolean) {
        dataStore.edit { it[listeningKey] = isListening }
    }

    suspend fun setLongPhrases(longPhrases: LongPhrases) {
        dataStore.edit {
            it[longSecondsKey] = longPhrases.seconds
            it[longRoundsKey] = longPhrases.rounds
        }
    }

    private companion object {
        val reciterKey = stringPreferencesKey("reciter")
        val lastSurahKey = intPreferencesKey("last_surah")
        val listeningKey = booleanPreferencesKey("listening")
        val longSecondsKey = intPreferencesKey("long_phrase_seconds")
        val longRoundsKey = intPreferencesKey("long_phrase_rounds")

        fun firstVerseKey(surah: Int) = intPreferencesKey("first_verse_$surah")

        fun lastVerseKey(surah: Int) = intPreferencesKey("last_verse_$surah")

        fun reachedPhraseKey(reciter: String, surah: Int) =
            intPreferencesKey("reached_phrase_${reciter}_$surah")
    }
}
