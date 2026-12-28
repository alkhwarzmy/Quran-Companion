package org.qurancompanion

internal enum class Rating { RepeatToday, Recalled }

internal data class ReviewSchedule(val step: Int, val dueDay: Long) {
    fun after(rating: Rating, today: Long): ReviewSchedule {
        if (rating == Rating.RepeatToday) return ReviewSchedule(0, today)
        val position = step.coerceIn(intervals.indices)
        return ReviewSchedule((position + 1).coerceAtMost(intervals.lastIndex), today + intervals[position])
    }

    private companion object {
        val intervals = listOf(1, 3, 7, 14, 30)
    }
}
