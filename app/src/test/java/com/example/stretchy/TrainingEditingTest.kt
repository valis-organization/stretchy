package com.example.stretchy

import com.example.stretchy.database.data.ActivityType
import com.example.stretchy.database.data.TrainingType
import com.example.stretchy.features.domain.usecases.CreateTrainingDomainUseCase
import com.example.stretchy.features.domain.usecases.CopyTrainingRepoAdapter
import com.example.stretchy.features.createtraining.domain.UIDomainMapper
import com.example.stretchy.features.createtraining.ui.composable.list.ExercisesWithBreaks
import com.example.stretchy.features.createtraining.ui.data.Exercise
import com.example.stretchy.features.domain.usecases.EditTrainingDomainUseCase
import com.example.stretchy.features.domain.usecases.FetchTrainingDomainUseCase
import com.example.stretchy.features.traininglist.domain.calculateTrainingDuration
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

    @Test
    fun draftRetainsAllBreakStatesAndCanBePublishedUnderTheSameId() = runTest {
        val repository = FirstRoutineRepository()
        val fetch = FetchTrainingDomainUseCase(repository)
        val edit = EditTrainingDomainUseCase(repository)
        val durations = listOf(null, 0, 23)
        val uiExercises = durations.mapIndexed { index, duration ->
            ExercisesWithBreaks(
                listId = index,
                exercise = Exercise(name = "Exercise $index", duration = 30),
                nextBreakDuration = duration,
                isExpanded = false
            )
        }
        val draft = UIDomainMapper.createDomainFromUI(0L, "", uiExercises, TrainingType.STRETCH)
            .copy(isFinished = false)
        edit(0L, draft)

        val reloaded = fetch(0L)
        assertEquals(false, reloaded.isFinished)
        assertEquals("", reloaded.name)
        assertEquals(durations, reloaded.exercisesWithBreaks.map { it.breakAfter?.duration })
        assertEquals(180, calculateTrainingDuration(repository.getTrainingWithActivitiesById(0L).activities))

        val extended = reloaded.copy(exercisesWithBreaks = reloaded.exercisesWithBreaks +
            reloaded.exercisesWithBreaks.first())
        edit(0L, extended)
        assertEquals(233, calculateTrainingDuration(repository.getTrainingWithActivitiesById(0L).activities))

        edit(0L, reloaded.copy(name = "Ready", isFinished = true))
        assertEquals(0L, fetch(0L).id)
        assertTrue(fetch(0L).isFinished)
    }

    @Test
    fun incompleteDraftCanBeCreatedAndCopiesKeepSourceStatus() = runTest {
        val repository = FirstRoutineRepository()
        val fetch = FetchTrainingDomainUseCase(repository)
        val copy = CopyTrainingRepoAdapter(repository)
        copy(0L)
        assertTrue(repository.added.last().finished)

        val draft = fetch(0L).copy(id = null, name = "", exercisesWithBreaks = emptyList(), isFinished = false)
        CreateTrainingDomainUseCase(repository)(draft)
        assertEquals(draft, fetch(2L).copy(id = null))
        copy(2L)
        assertEquals(false, repository.added.last().finished)
        assertTrue(repository.added.last().activities.isEmpty())
    }

    private class FirstRoutineRepository : Repository {
        val added = mutableListOf<TrainingWithActivity>()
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
            return if (id == 0L) routine else added[(id - 1).toInt()]
        }

        override suspend fun editTrainingWithActivities(trainingId: Long, editedTraining: TrainingWithActivity) {
            assertEquals(0L, trainingId)
            routine = editedTraining
        }

        override suspend fun getTrainingsWithActivities() = error("Unused")
        override suspend fun addTrainingWithActivities(training: TrainingWithActivity) {
            training.id = added.size.toLong() + 1
            added += training
        }
        override suspend fun deleteTrainingById(trainingId: Long) = error("Unused")
        override suspend fun findOrCreateBreakWorkout(durationSeconds: Int) = error("Unused")
    }
}
