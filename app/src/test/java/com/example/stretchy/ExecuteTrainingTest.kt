package com.example.stretchy

import androidx.lifecycle.SavedStateHandle
import com.example.stretchy.database.data.ActivityType
import com.example.stretchy.database.data.TrainingType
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
            val model = ExecuteTrainingViewModel(
                FetchTrainingByIdRepoAdapter(RoutineRepository()),
                SavedStateHandle(mapOf("id" to "1")), { testScheduler.currentTime }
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
        } finally {
            Dispatchers.resetMain()
        }
    }

    private class RoutineRepository : Repository {
        override suspend fun getTrainingWithActivitiesById(id: Long) = TrainingWithActivity(
            "Routine", TrainingType.BODYWEIGHT, true, listOf(
            Activity("First", 0, 1, ActivityType.EXERCISE),
            Activity("Rest", 1, 1, ActivityType.BREAK),
            Activity("Untimed", 2, 0, ActivityType.EXERCISE),
            Activity("Last", 3, 1, ActivityType.EXERCISE)
            )
        )

        override suspend fun getTrainingsWithActivities() = error("Unused")
        override suspend fun addTrainingWithActivities(training: TrainingWithActivity) = error("Unused")
        override suspend fun editTrainingWithActivities(trainingId: Long, editedTraining: TrainingWithActivity) = error("Unused")
        override suspend fun deleteTrainingById(trainingId: Long) = error("Unused")
        override suspend fun findOrCreateBreakWorkout(durationSeconds: Int) = error("Unused")
    }
}
