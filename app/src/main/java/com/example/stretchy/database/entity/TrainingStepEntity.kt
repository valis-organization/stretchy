package com.example.stretchy.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "training_step",
    primaryKeys = ["trainingId", "position"],
    foreignKeys = [
        ForeignKey(TrainingEntity::class, ["trainingId"], ["trainingId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(WorkoutEntity::class, ["workoutId"], ["workoutId"], onDelete = ForeignKey.RESTRICT)
    ],
    indices = [Index("workoutId")]
)
data class TrainingStepEntity(
    val trainingId: Long,
    val position: Int,
    val workoutId: Long
)
