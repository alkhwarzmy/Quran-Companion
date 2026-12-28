package org.qurancompanion

import org.junit.Assert.assertEquals
import org.junit.Test

class ReviewScheduleTest {
    @Test fun successfulRecallUsesIncreasingIntervalsAndCapsAtThirtyDays() {
        var schedule = ReviewSchedule(step = 0, dueDay = 100)
        for (interval in listOf(1, 3, 7, 14, 30, 30)) {
            val today = schedule.dueDay
            schedule = schedule.after(Rating.Recalled, today)
            assertEquals(today + interval, schedule.dueDay)
        }
    }

    @Test fun incorrectRecallResetsIntervalAndKeepsReviewDueToday() {
        assertEquals(
            ReviewSchedule(step = 0, dueDay = 100),
            ReviewSchedule(step = 3, dueDay = 100).after(Rating.RepeatToday, today = 100),
        )
    }
}
