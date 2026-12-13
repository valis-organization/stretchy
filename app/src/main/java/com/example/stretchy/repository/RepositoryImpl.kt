package com.example.stretchy.repository

import com.example.stretchy.database.AppDatabase
import com.example.stretchy.database.data.ActivityType
import com.example.stretchy.database.data.WorkoutType
import com.example.stretchy.database.entity.TrainingEntity
import com.example.stretchy.database.entity.TrainingStepEntity
import com.example.stretchy.database.entity.WorkoutEntity
import java.util.concurrent.Callable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RepositoryImpl(private val db: AppDatabase) : Repository {
    private val trainings = db.trainingDao()
    private val workouts = db.workoutDao()

    override suspend fun addTrainingWithActivities(training: TrainingWithActivity) {
        transaction { insertRoutine(training) }
    }

    private fun insertRoutine(training: TrainingWithActivity) {
        require(!training.finished || training.activities.isNotEmpty())
        val id = maxOf(
            trainings.maxId() ?: -1L,
            db.trainingCompletionDao().maxTrainingId() ?: -1L
        ) + 1
        trainings.add(training.toEntity(id))
        trainings.addSteps(training.toSteps(id))
    }

    override suspend fun editTrainingWithActivities(trainingId: Long, editedTraining: TrainingWithActivity) {
        transaction { replaceRoutine(trainingId, editedTraining) }
    }

    private fun replaceRoutine(trainingId: Long, editedTraining: TrainingWithActivity) {
        require(!editedTraining.finished || editedTraining.activities.isNotEmpty())
        requireNotNull(trainings.getById(trainingId)) { "Training $trainingId not found" }
        val previousWorkouts = trainings.workoutIds(trainingId).distinct()
        val steps = editedTraining.toSteps(trainingId)
        trainings.update(editedTraining.toEntity(trainingId))
        trainings.deleteSteps(trainingId)
        trainings.addSteps(steps)
        workouts.deleteUnused(previousWorkouts)
    }

    override suspend fun deleteTrainingById(trainingId: Long) {
        transaction {
            val previousWorkouts = trainings.workoutIds(trainingId).distinct()
            trainings.deleteById(trainingId)
            workouts.deleteUnused(previousWorkouts)
        }
    }

    internal suspend fun applyImport(
        copies: List<TrainingWithActivity>,
        replacements: List<RoutineReplacement>,
        replaceAll: List<TrainingWithActivity>?
    ) = transaction {
        if (replaceAll != null) {
            require(copies.isNotEmpty()) { "The file contains no routines." }
            check(trainings.getAll().map { it.toRoutine() }.associateBy { it.id }.let { current ->
                current.size == replaceAll.size && replaceAll.all { current[it.id]?.matches(it) == true }
            }) { "Local routines changed. Close the preview and open the file again." }
            val previousWorkouts = replaceAll.flatMap { trainings.workoutIds(it.id) }.distinct()
            copies.forEach(::insertRoutine)
            replaceAll.forEach { trainings.deleteById(it.id) }
            workouts.deleteUnused(previousWorkouts)
        } else {
            require(replacements.map { it.expected.id }.distinct().size == replacements.size)
            replacements.forEach { replacement ->
                val expected = replacement.expected
                check(trainings.getById(expected.id)?.toRoutine()?.matches(expected) == true) {
                    "Routine '${expected.name}' changed. Close the preview and open the file again."
                }
                require(expected.trainingType == replacement.imported.trainingType)
                replaceRoutine(expected.id, replacement.imported)
            }
            copies.forEach(::insertRoutine)
        }
    }

    private fun TrainingWithActivity.matches(other: TrainingWithActivity): Boolean =
        name == other.name && trainingType == other.trainingType &&
            finished == other.finished && activities == other.activities

    override suspend fun getTrainingsWithActivities(): List<TrainingWithActivity> =
        transaction { trainings.getAll().map { it.toRoutine() } }

    override suspend fun getTrainingWithActivitiesById(id: Long): TrainingWithActivity =
        transaction {
            requireNotNull(trainings.getById(id)) { "Training $id not found" }.toRoutine()
        }

    override suspend fun findOrCreateBreakWorkout(durationSeconds: Int): Long =
        transaction { findOrCreateWorkout("", durationSeconds, WorkoutType.BREAK) }

    private fun TrainingWithActivity.toEntity(id: Long) =
        TrainingEntity(id, name, trainingType, if (finished) null else true)

    private fun TrainingWithActivity.toSteps(id: Long) = activities.mapIndexed { position, activity ->
        val type = when (activity.activityType) {
            ActivityType.STRETCH -> WorkoutType.STRETCH
            ActivityType.EXERCISE, ActivityType.TIMELESS_EXERCISE -> WorkoutType.BODYWEIGHT
            ActivityType.BREAK -> WorkoutType.BREAK
        }
        TrainingStepEntity(id, position, findOrCreateWorkout(activity.name, activity.duration, type))
    }

    private fun findOrCreateWorkout(name: String, duration: Int, type: WorkoutType): Long =
        workouts.findId(name, duration, type)
            ?: workouts.insert(WorkoutEntity(name = name, durationSeconds = duration, workoutType = type))

    private fun TrainingEntity.toRoutine(): TrainingWithActivity {
        val activities = trainings.orderedWorkouts(trainingId).mapIndexed { position, workout ->
            val type = when (workout.workoutType) {
                WorkoutType.STRETCH -> ActivityType.STRETCH
                WorkoutType.BODYWEIGHT -> ActivityType.EXERCISE
                WorkoutType.BREAK -> ActivityType.BREAK
            }
            Activity(workout.name, position, workout.durationSeconds, type).apply {
                activityId = workout.workoutId
            }
        }
        return TrainingWithActivity(name, trainingType, isDraft != true, activities).apply {
            id = trainingId
        }
    }

    private suspend fun <T> transaction(action: () -> T): T = withContext(Dispatchers.IO) {
        db.runInTransaction(Callable { action() })
    }
}
