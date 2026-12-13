package com.example.stretchy

import androidx.lifecycle.SavedStateHandle
import com.example.stretchy.database.data.ActivityType
import com.example.stretchy.database.data.TrainingType
import com.example.stretchy.database.entity.TrainingCompletion
import com.example.stretchy.features.domain.usecases.FetchTrainingByIdRepoAdapter
import com.example.stretchy.features.executetraining.ui.ExecuteTrainingViewModel
import com.example.stretchy.features.executetraining.ui.data.ExecuteTrainingUiState
import com.example.stretchy.repository.Activity
import com.example.stretchy.repository.Repository
import com.example.stretchy.repository.TrainingWithActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExecuteTrainingTest {
    @Test
    fun countdownPausesAndAdvancesThroughBreakAndUntimedExercise() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val completions = mutableListOf<TrainingCompletion>()
            val model = ExecuteTrainingViewModel(
                FetchTrainingByIdRepoAdapter(RoutineRepository()),
                SavedStateHandle(mapOf("id" to "1")), { testScheduler.currentTime },
                recordCompletion = { completions.add(it) }
            )
            suspend fun awaitStep(name: String) = model.uiState.first {
                it is ExecuteTrainingUiState.Active && it.activity.name == name
            } as ExecuteTrainingUiState.Active

            assertFalse(awaitStep("First").running)
            model.tapClock()
            model.uiState.first { it is ExecuteTrainingUiState.Active && it.remainingMs < 1000 }
            model.tapClock()
            val paused = model.uiState.value
            delay(1100)
            assertEquals(paused, model.uiState.value)
            model.tapClock()
            assertTrue(awaitStep("Rest").isBreak)
            assertFalse(awaitStep("Untimed").timed)
            model.tapClock()
            assertTrue(awaitStep("Last").running)
            val completed = model.uiState.first { it is ExecuteTrainingUiState.Completed }
            assertEquals(3, (completed as ExecuteTrainingUiState.Completed).exerciseCount)
            model.tapClock()
            assertSame(completed, model.uiState.value)
            val record = completions.single()
            assertEquals(3000L, record.elapsedMillis)
            assertNull(record.plannedDurationMillis)
            assertEquals("0 m 3s", completed.elapsedTime)
            assertEquals(1L, record.trainingId)
            assertEquals("Routine", record.trainingName)
            assertEquals(TrainingType.BODYWEIGHT, record.trainingType)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun directEntryRejectsDraftEvenWithPlayableExercises() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val model = ExecuteTrainingViewModel(
                FetchTrainingByIdRepoAdapter(RoutineRepository(finished = false)),
                SavedStateHandle(mapOf("id" to "1")), { testScheduler.currentTime },
                recordCompletion = { error("Drafts must not be recorded") }
            )
            advanceUntilIdle()
            assertSame(ExecuteTrainingUiState.Error, model.uiState.value)
            model.tapClock()
            model.nextExercise()
            assertSame(ExecuteTrainingUiState.Error, model.uiState.value)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun completionAfterSkippingRetriesSameRecordAndEachPlaybackHasItsOwnId() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val attempts = mutableListOf<TrainingCompletion>()
            var wallTime = 1_800_000_000_000L
            fun open() = ExecuteTrainingViewModel(
                FetchTrainingByIdRepoAdapter(RoutineRepository(manualBreak = true)),
                SavedStateHandle(mapOf("id" to "1")), { testScheduler.currentTime },
                recordCompletion = {
                    attempts.add(it)
                    if (attempts.size == 1) error("Write failed")
                },
                wallTime = { wallTime }
            )

            val unfinished = open()
            runCurrent()
            unfinished.tapClock()
            advanceUntilIdle()
            val manual = unfinished.uiState.value as ExecuteTrainingUiState.Active
            assertTrue(manual.isBreak)
            assertFalse(manual.timed)
            assertTrue(attempts.isEmpty())
            unfinished.tapClock()
            assertEquals("Untimed", (unfinished.uiState.value as ExecuteTrainingUiState.Active).activity.name)
            assertTrue(attempts.isEmpty())

            val first = open()
            runCurrent()
            first.tapClock()
            delay(300)
            first.nextExercise()
            delay(400)
            first.nextExercise()
            advanceUntilIdle()
            assertSame(ExecuteTrainingUiState.CompletionSaveError, first.uiState.value)
            wallTime += 500L
            first.retryCompletion()
            assertSame(ExecuteTrainingUiState.SavingCompletion, first.uiState.value)
            first.retryCompletion()
            advanceUntilIdle()
            assertTrue(first.uiState.value is ExecuteTrainingUiState.Completed)
            assertEquals(attempts[0], attempts[1])
            assertEquals(1700L, attempts[0].elapsedMillis)
            assertEquals(2, attempts.size)

            val second = open()
            runCurrent()
            second.nextExercise()
            second.nextExercise()
            advanceUntilIdle()
            assertTrue(second.uiState.value is ExecuteTrainingUiState.Completed)
            assertEquals(3, attempts.size)
            assertNotEquals(attempts[0].playbackId, attempts[2].playbackId)
            assertEquals(attempts[0].localDate, attempts[2].localDate)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun skippedCountdownsCountTowardThePlanButTheTrailingBreakDoesNot() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val completions = mutableListOf<TrainingCompletion>()
            val model = ExecuteTrainingViewModel(
                FetchTrainingByIdRepoAdapter(RoutineRepository(allTimed = true)),
                SavedStateHandle(mapOf("id" to "1")), { testScheduler.currentTime },
                recordCompletion = { completions.add(it) }
            )
            runCurrent()
            delay(500)
            model.nextExercise()
            model.nextExercise()
            advanceUntilIdle()
            val record = completions.single()
            assertEquals(4000L, record.plannedDurationMillis)
            assertEquals(1000L, record.elapsedMillis)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private class RoutineRepository(
        private val finished: Boolean = true,
        private val manualBreak: Boolean = false,
        private val allTimed: Boolean = false
    ) : Repository {
        override suspend fun getTrainingWithActivitiesById(id: Long) = TrainingWithActivity(
            "Routine", TrainingType.BODYWEIGHT, finished, listOf(
            Activity("First", 0, 1, ActivityType.EXERCISE),
            Activity("Rest", 1, if (manualBreak) 0 else 1, ActivityType.BREAK),
            Activity("Untimed", 2, if (allTimed) 1 else 0, ActivityType.EXERCISE),
            Activity("Last", 3, 1, ActivityType.EXERCISE),
            Activity("Trailing break", 4, 60, ActivityType.BREAK)
            )
        )

        override suspend fun getTrainingsWithActivities() = error("Unused")
        override suspend fun addTrainingWithActivities(training: TrainingWithActivity) = error("Unused")
        override suspend fun editTrainingWithActivities(trainingId: Long, editedTraining: TrainingWithActivity) = error("Unused")
        override suspend fun deleteTrainingById(trainingId: Long) = error("Unused")
        override suspend fun findOrCreateBreakWorkout(durationSeconds: Int) = error("Unused")
    }
}
