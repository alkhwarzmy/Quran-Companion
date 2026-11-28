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
        assertEquals("قُلْ هُوَ ٱللَّهُ أَحَدٌ", content.verse(1))
        assertEquals("وَلَمْ يَكُن لَّهُۥ كُفُوًا أَحَدٌۢ", content.verse(4))
        assertEquals(emptyList<String>(), content.clips(VerseRange(1, 4)))
    }
}
