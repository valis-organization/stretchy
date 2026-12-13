package com.example.stretchy.features.history

import androidx.lifecycle.ViewModel
import com.example.stretchy.database.dao.TrainingCompletionDao
import com.example.stretchy.database.data.TrainingType
import com.example.stretchy.database.entity.TrainingCompletion
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject

@HiltViewModel
class TrainingHistoryViewModel @Inject constructor(dao: TrainingCompletionDao) : ViewModel() {
    val history = dao.observe()
}

private val utc = TimeZone.getTimeZone("UTC")

internal fun localDate(millis: Long, zone: TimeZone = TimeZone.getDefault()): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { timeZone = zone }.format(Date(millis))

// Use UTC for arithmetic on civil dates, which have no time of day or time zone.
internal fun civilDate(date: String): Calendar = Calendar.getInstance(utc, Locale.ROOT).apply {
    time = requireNotNull(SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
        timeZone = utc
    }.parse(date))
}

internal fun Calendar.dateKey(): String = localDate(timeInMillis, utc)

internal fun stretchStreak(history: List<TrainingCompletion>, today: String): Int {
    val dates = history.filter { it.trainingType == TrainingType.STRETCH }.map { it.localDate }.toSet()
    val cursor = civilDate(today)
    if (today !in dates) cursor.add(Calendar.DATE, -1)

    var count = 0
    while (cursor.dateKey() in dates) {
        count++
        cursor.add(Calendar.DATE, -1)
    }
    return count
}

internal fun mostUsedTrainingIds(
    history: List<TrainingCompletion>,
    trainingType: TrainingType,
    playableIds: Set<Long>
): List<Long> = history.filter { it.trainingType == trainingType && it.trainingId in playableIds }
    .groupBy { it.trainingId }
    .entries.sortedWith(
        compareByDescending<Map.Entry<Long, List<TrainingCompletion>>> { it.value.size }
            .thenByDescending { entry -> entry.value.maxOf { it.completedAtMillis } }
            .thenBy { it.key }
    )
    .take(3)
    .map { it.key }
