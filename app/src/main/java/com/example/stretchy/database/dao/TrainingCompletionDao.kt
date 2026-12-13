package com.example.stretchy.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.stretchy.database.entity.TrainingCompletion
import kotlinx.coroutines.flow.Flow

@Dao
interface TrainingCompletionDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun record(completion: TrainingCompletion)

    @Query("SELECT * FROM training_completion ORDER BY completedAtMillis DESC, playbackId ASC")
    fun observe(): Flow<List<TrainingCompletion>>

    @Query("SELECT MAX(trainingId) FROM training_completion")
    fun maxTrainingId(): Long?
}
