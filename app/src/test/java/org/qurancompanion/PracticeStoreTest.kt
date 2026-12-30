package org.qurancompanion

import android.app.Application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PracticeStoreTest {
    private lateinit var context: Application
    private lateinit var database: PracticeDatabase
    private lateinit var store: PracticeStore

    @Before fun openDatabase() {
        context = RuntimeEnvironment.getApplication()
        database = Room.inMemoryDatabaseBuilder(context, PracticeDatabase::class.java).build()
        store = PracticeStore(context, database)
    }

    @After fun closeDatabase() = database.close()

    @Test fun retainsLegacyUntilExplicitReplacement() {
        val range = VerseRange(1, surah = 112)
        val audio = PracticeAudio(context)
        val legacy = java.io.File(context.noBackupFilesDir, "recitation-1.m4a")
        legacy.writeBytes(byteArrayOf(1, 2, 3))
        check(audio.hasAttempt(range))
        val draft = audio.waveDraft()
        val wave = PracticeWave()
        wave.append(ShortArray(4000), 4000)
        check(wave.write(draft))
        check(audio.acceptWave(range, draft))
        check(legacy.exists() && audio.hasPending(range))
        check(audio.keepPending(range))
        check(!legacy.exists() && audio.hasAttempt(range) && !audio.hasPending(range))
        val saved = java.io.File(context.noBackupFilesDir, "recitation-1.audio")
        assertEquals(8044L, saved.length())
        check(!draft.exists())
        check(audio.deleteAttempt(range) && !audio.hasAttempt(range))
    }

    @Test fun importsLegacyProgressWithoutOverwritingNewProgress() = runBlocking {
        val job = SupervisorJob()
        val legacy = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            context.preferencesDataStoreFile("practice_progress")
        }
        legacy.edit {
            it[intPreferencesKey("last_verse")] = 3
            it[intPreferencesKey("attempt_count")] = 7
        }
        job.cancelAndJoin()

        assertEquals(PracticeProgress(firstVerse = 3, lastVerse = 3, attemptCount = 7), store.initialize())
        store.visit(VerseRange(2, 4))
        store.recordPractice()
        assertEquals(PracticeProgress(firstVerse = 2, lastVerse = 4, attemptCount = 8), store.initialize())
    }

    @Test fun schedulesReviewsAndAppliesEachAttemptOnce() = runBlocking {
        val range = VerseRange(2, 3)
        store.addMemorized(range, today = 100)
        assertEquals(listOf(ReviewItem(2, 3, dueDay = 100)), store.reviewItems.first())

        store.rate("first", range, Rating.Recalled, today = 100)
        store.rate("first", range, Rating.Recalled, today = 101)
        store.addMemorized(range, today = 102)
        assertEquals(listOf(ReviewItem(2, 3, dueDay = 101, step = 1)), store.reviewItems.first())

        store.rate("second", range, Rating.Recalled, today = 101)
        assertEquals(listOf(ReviewItem(2, 3, dueDay = 104, step = 2)), store.reviewItems.first())

        store.rate("third", range, Rating.RepeatToday, today = 104)
        assertEquals(listOf(ReviewItem(2, 3, dueDay = 104)), store.reviewItems.first())
    }

    @Test fun packagedContentIncludesEveryAyahAndNoUnapprovedAudio() {
        val content = PracticeContent(context.assets)
        val keys = mutableSetOf<Int>()
        for (s in 1..114) {
            for (n in 1..content.count(s)) {
                check(content.verse(s, n).isNotBlank())
                val range = VerseRange(n, surah = s)
                check(keys.add(range.firstKey))
                assertEquals(range, VerseRange.stored(range.firstKey, range.lastKey))
            }
        }
        assertEquals(6236, keys.size)
        assertEquals("", content.opening(9))
        assertEquals(content.verse(1, 1), content.opening(2))
        assertEquals("قُلْ هُوَ ٱللَّهُ أَحَدٌ", content.verse(112, 1))
        assertEquals("وَلَمْ يَكُن لَّهُۥ كُفُوًا أَحَدٌۢ", content.verse(112, 4))
        assertEquals(emptyList<String>(), content.clips(VerseRange(1, 4)))
    }

    @Test fun keepsSurahsSeparate() = runBlocking {
        // Start with a Room row, as the UI does after startup. Keep the legacy
        // DataStore unopened so the migration test can install its own fixture.
        database.practice().seed(PracticeProgress(firstVerse = 1001, lastVerse = 1001))
        val ranges = listOf(1, 2, 112, 114).map { VerseRange(1, 3, it) }
        ranges.forEach {
            store.visit(it)
            assertEquals(it, store.initialize().range)
            store.addMemorized(it, 100)
        }
        assertEquals(ranges.toSet(), store.reviewItems.first().map { it.range }.toSet())
    }

    @Test fun offlineTafsirCoversEveryVerse() {
        val content = PracticeContent(context.assets)
        var total = 0
        for (s in 1..114) for (n in 1..content.count(s)) {
            check(content.tafsir(s, n).isNotBlank()) { "$s/$n" }
            total++
        }
        assertEquals(6236, total)
        check(content.tafsir(114, 6).contains("بيان للشيطان"))
        check(content.tafsir(112, 1).contains("قل يا محمد"))
        check(content.tafsir(2, 255).startsWith("٢٥٥"))
        check(content.tafsir(1, 1).isNotBlank())
    }

    @Test fun tafsirNavigationStopsAtMushafBoundaries() {
        val content = PracticeContent(context.assets)
        val end = VerseRange(7, surah = 1)
        val start = VerseRange(1, surah = 2)
        assertEquals(start, content.adjacent(end, true))
        assertEquals(end, content.adjacent(start, false))
        assertEquals(null, content.adjacent(VerseRange(1, surah = 1), false))
        assertEquals(null, content.adjacent(VerseRange(6, surah = 114), true))
    }
}
