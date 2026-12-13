package com.example.stretchy.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.stretchy.database.data.TrainingType

@Entity(
    tableName = "training_completion",
    indices = [Index(value = ["completedAtMillis", "playbackId"], orders = [Index.Order.DESC, Index.Order.ASC])]
)
data class TrainingCompletion(
    @PrimaryKey val playbackId: String,
    val trainingId: Long,
    val trainingName: String,
    val trainingType: TrainingType,
    val completedAtMillis: Long,
    val localDate: String,
    val zoneId: String,
    val elapsedMillis: Long? = null,
    val plannedDurationMillis: Long? = null
)
