package org.qurancompanion

import android.content.Context
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

private val Context.legacyProgress by preferencesDataStore("practice_progress")
private val lastVerseKey = intPreferencesKey("last_verse")
private val attemptCountKey = intPreferencesKey("attempt_count")

@Entity
internal data class PracticeProgress(
    @PrimaryKey val id: Int = 1,
    val firstVerse: Int = 1,
    val lastVerse: Int = 1,
    val attemptCount: Int = 0,
) {
    val range get() = VerseRange.stored(firstVerse, lastVerse)
}

@Entity(primaryKeys = ["firstVerse", "lastVerse"])
internal data class ReviewItem(
    val firstVerse: Int,
    val lastVerse: Int,
    val dueDay: Long,
    val step: Int = 0,
) {
    val range get() = VerseRange.stored(firstVerse, lastVerse)
}

@Entity
internal data class ReviewAttempt(
    @PrimaryKey val id: String,
    val firstVerse: Int,
    val lastVerse: Int,
    val rating: String,
    val day: Long,
)

@Dao
internal interface PracticeDao {
    @Query("SELECT * FROM PracticeProgress WHERE id = 1")
    suspend fun progress(): PracticeProgress?

    @Query("SELECT * FROM PracticeProgress WHERE id = 1")
    fun progressUpdates(): Flow<PracticeProgress?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun seed(progress: PracticeProgress)

    @Query("UPDATE PracticeProgress SET firstVerse = :first, lastVerse = :last WHERE id = 1")
    suspend fun setLastRange(first: Int, last: Int)

    @Query("UPDATE PracticeProgress SET attemptCount = attemptCount + 1 WHERE id = 1")
    suspend fun incrementRecordings()

    @Query("SELECT * FROM ReviewItem ORDER BY dueDay, firstVerse, lastVerse")
    fun reviewItems(): Flow<List<ReviewItem>>

    @Query("SELECT * FROM ReviewItem WHERE firstVerse = :first AND lastVerse = :last")
    suspend fun reviewItem(first: Int, last: Int): ReviewItem?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addReviewItem(item: ReviewItem)

    @Upsert
    suspend fun updateReviewItem(item: ReviewItem)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addReviewAttempt(attempt: ReviewAttempt): Long
}

@Database(
    entities = [PracticeProgress::class, ReviewItem::class, ReviewAttempt::class],
    version = 1,
    exportSchema = true,
)
internal abstract class PracticeDatabase : RoomDatabase() {
    abstract fun practice(): PracticeDao

    companion object {
        @Volatile private var instance: PracticeDatabase? = null

        fun get(context: Context): PracticeDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, PracticeDatabase::class.java, "practice.db",
            ).build().also { instance = it }
        }
    }
}

internal class PracticeStore(private val context: Context, private val database: PracticeDatabase) {
    private val dao = database.practice()
    val progressUpdates = dao.progressUpdates()
    val reviewItems = dao.reviewItems()

    suspend fun initialize(): PracticeProgress {
        dao.progress()?.let { return it }
        val legacy = context.legacyProgress.data.first()
        val verse = legacy[lastVerseKey]?.coerceIn(1, 4) ?: VerseRange(1, surah = 1).firstKey
        dao.seed(PracticeProgress(firstVerse = verse, lastVerse = verse, attemptCount = (legacy[attemptCountKey] ?: 0).coerceAtLeast(0)))
        return checkNotNull(dao.progress())
    }

    suspend fun visit(range: VerseRange) = dao.setLastRange(range.firstKey, range.lastKey)
    suspend fun recordPractice() = dao.incrementRecordings()

    suspend fun addMemorized(range: VerseRange, today: Long) {
        dao.addReviewItem(ReviewItem(range.firstKey, range.lastKey, today))
    }

    suspend fun rate(id: String, range: VerseRange, rating: Rating, today: Long) = database.withTransaction {
        val attempt = ReviewAttempt(id, range.firstKey, range.lastKey, rating.name, today)
        if (dao.addReviewAttempt(attempt) == -1L) return@withTransaction
        val current = dao.reviewItem(range.firstKey, range.lastKey) ?: ReviewItem(range.firstKey, range.lastKey, today)
        val next = ReviewSchedule(current.step, current.dueDay).after(rating, today)
        dao.updateReviewItem(current.copy(step = next.step, dueDay = next.dueDay))
    }
}
