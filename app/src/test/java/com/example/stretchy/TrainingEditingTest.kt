package com.example.stretchy

import com.example.stretchy.database.data.ActivityType
import com.example.stretchy.database.data.TrainingType
import com.example.stretchy.features.domain.usecases.EditTrainingDomainUseCase
import com.example.stretchy.features.domain.usecases.FetchTrainingDomainUseCase
import com.example.stretchy.repository.Activity
import com.example.stretchy.repository.Repository
import com.example.stretchy.repository.TrainingWithActivity
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingEditingTest {
    @Test
    fun firstRoutineCanBeLoadedAndEdited() = runTest {
        val repository = FirstRoutineRepository()
        val fetch = FetchTrainingDomainUseCase(repository)
        val edit = EditTrainingDomainUseCase(repository)

        val routine = fetch(0L)
        edit(0L, routine.copy(name = "Updated"))

        assertEquals("Updated", fetch(0L).name)
        assertTrue(runCatching { fetch(-1L) }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching { edit(-1L, routine) }.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun editedBreakStaysAfterItsExerciseWhenReloaded() = runTest {
        val repository = FirstRoutineRepository()
        val fetch = FetchTrainingDomainUseCase(repository)
        val edit = EditTrainingDomainUseCase(repository)

        val routine = fetch(0L)
        assertEquals(listOf(null, 10, null), routine.exercisesWithBreaks.map { it.breakAfter?.duration })

        val exercises = routine.exercisesWithBreaks.toMutableList()
        val second = exercises[1]
        exercises[1] = second.copy(
            exercise = second.exercise.copy(name = "Renamed"),
            breakAfter = second.breakAfter?.copy(duration = 23)
        )
        edit(0L, routine.copy(exercisesWithBreaks = exercises))

        val reloaded = fetch(0L).exercisesWithBreaks
        assertEquals(listOf("First", "Renamed", "Third"), reloaded.map { it.exercise.name })
        assertEquals(listOf(null, 23, null), reloaded.map { it.breakAfter?.duration })
        assertEquals(listOf(0, 1, 2, 3), repository.getTrainingWithActivitiesById(0L).activities.map { it.activityOrder })
    }

    private class FirstRoutineRepository : Repository {
        private var routine = TrainingWithActivity(
            "First routine",
            TrainingType.STRETCH,
            true,
            listOf(
                Activity("First", 0, 30, ActivityType.STRETCH),
                Activity("Second", 1, 0, ActivityType.STRETCH),
                Activity("", 2, 10, ActivityType.BREAK),
                Activity("Third", 3, 30, ActivityType.STRETCH)
            )
        ).apply { id = 0L }

        override suspend fun getTrainingWithActivitiesById(id: Long): TrainingWithActivity {
            assertEquals(0L, id)
            return routine
        }

        override suspend fun editTrainingWithActivities(trainingId: Long, editedTraining: TrainingWithActivity) {
            assertEquals(0L, trainingId)
            routine = editedTraining
        }

        override suspend fun getTrainingsWithActivities() = error("Unused")
        override suspend fun addTrainingWithActivities(training: TrainingWithActivity) = error("Unused")
        override suspend fun deleteTrainingById(trainingId: Long) = error("Unused")
        override suspend fun findOrCreateBreakWorkout(durationSeconds: Int) = error("Unused")
    }
}
