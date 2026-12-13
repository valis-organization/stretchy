package com.example.stretchy.database.dao

import androidx.room.*
import com.example.stretchy.database.entity.TrainingEntity
import com.example.stretchy.database.entity.TrainingStepEntity
import com.example.stretchy.database.entity.WorkoutEntity

@Dao
interface TrainingDao {
    @Query("SELECT * FROM training")
    fun getAll(): List<TrainingEntity>

    @Query("SELECT * FROM training WHERE trainingId = :trainingId")
    fun getById(trainingId: Long): TrainingEntity?

    @Insert
    fun add(trainingEntity: TrainingEntity)

    @Delete
    fun delete(trainingEntity: TrainingEntity)

    @Query("DELETE FROM training WHERE trainingId = :trainingId")
    fun deleteById(trainingId: Long)

    @Update
    fun update(trainingEntity: TrainingEntity)

    @Query("SELECT MAX(trainingId) FROM training")
    fun maxId(): Long?

    @Insert
    fun addSteps(steps: List<TrainingStepEntity>)

    @Query("DELETE FROM training_step WHERE trainingId = :trainingId")
    fun deleteSteps(trainingId: Long)

    @Query("SELECT workoutId FROM training_step WHERE trainingId = :trainingId")
    fun workoutIds(trainingId: Long): List<Long>

    @Query("""
        SELECT workout.* FROM training_step
        JOIN workout ON workout.workoutId = training_step.workoutId
        WHERE training_step.trainingId = :trainingId
        ORDER BY training_step.position
    """)
    fun orderedWorkouts(trainingId: Long): List<WorkoutEntity>
}
