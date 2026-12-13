package com.example.stretchy

import com.example.stretchy.database.data.TrainingType
import com.example.stretchy.database.entity.TrainingCompletion
import com.example.stretchy.features.history.localDate
import com.example.stretchy.features.history.mostUsedTrainingIds
import com.example.stretchy.features.history.stretchStreak
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class TrainingHistoryTest {
    @Test
    fun streakStartsTodayOrYesterdayCountsEachDayOnceAndStopsAtGap() {
        val history = listOf(
            completion(1, 1, "2026-01-01"),
            completion(1, 2, "2026-01-01"),
            completion(2, 3, "2025-12-31"),
            completion(1, 4, "2025-12-29"),
            completion(2, 5, "2025-12-30", TrainingType.BODYWEIGHT),
            completion(2, 6, "2026-01-02", TrainingType.BODYWEIGHT)
        )
        assertEquals(2, stretchStreak(history, "2026-01-01"))
        assertEquals(2, stretchStreak(history, "2026-01-02"))
        assertEquals(0, stretchStreak(history, "2026-01-03"))
    }

    @Test
    fun shortcutsRankPlayableRoutinesByCountThenRecencyThenId() {
        val history = listOf(
            completion(3, 5), completion(3, 6),
            completion(2, 7), completion(1, 7), completion(4, 2),
            completion(5, 8), completion(6, 8, type = TrainingType.BODYWEIGHT)
        )
        assertEquals(listOf(3L, 1L, 2L), mostUsedTrainingIds(history, TrainingType.STRETCH, setOf(1, 2, 3, 4, 6)))
        assertEquals(emptyList<Long>(), mostUsedTrainingIds(history, TrainingType.STRETCH, emptySet()))
        assertEquals(emptyList<Long>(), mostUsedTrainingIds(emptyList(), TrainingType.STRETCH, setOf(1)))
    }

    @Test
    fun completionDateUsesZoneAtCompletion() {
        val instant = 1_767_225_600_000L // 2026-01-01 00:00 UTC
        assertEquals("2026-01-01", localDate(instant, TimeZone.getTimeZone("Europe/Warsaw")))
        assertEquals("2025-12-31", localDate(instant, TimeZone.getTimeZone("America/Los_Angeles")))
    }

    private fun completion(
        id: Long,
        millis: Long,
        date: String = "2026-01-01",
        type: TrainingType = TrainingType.STRETCH
    ) = TrainingCompletion("$id-$millis", id, "Training $id", type, millis, date, "UTC")
}
