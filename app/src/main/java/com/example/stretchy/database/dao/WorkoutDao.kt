package com.example.stretchy.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.stretchy.database.data.WorkoutType
import com.example.stretchy.database.entity.WorkoutEntity

@Dao
interface WorkoutDao {
    @Insert
    fun insert(workout: WorkoutEntity): Long

    @Query("""
        SELECT workoutId FROM workout
        WHERE name = :name AND durationSeconds = :duration AND workoutType = :type
    """)
    fun findId(name: String, duration: Int, type: WorkoutType): Long?

    @Query("""
        DELETE FROM workout WHERE workoutId IN (:candidates)
        AND NOT EXISTS (
            SELECT 1 FROM training_step WHERE training_step.workoutId = workout.workoutId
        )
    """)
    fun deleteUnused(candidates: List<Long>)
}
