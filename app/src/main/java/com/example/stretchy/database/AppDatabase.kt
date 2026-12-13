package com.example.stretchy.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.stretchy.database.converter.TrainingTypeConverter
import com.example.stretchy.database.converter.WorkoutTypeConverter
import com.example.stretchy.database.dao.TrainingDao
import com.example.stretchy.database.dao.WorkoutDao
import com.example.stretchy.database.entity.TrainingEntity
import com.example.stretchy.database.entity.TrainingStepEntity
import com.example.stretchy.database.entity.WorkoutEntity

@Database(
    entities = [TrainingEntity::class, TrainingStepEntity::class, WorkoutEntity::class],
    version = 6,
    exportSchema = false
)
@TypeConverters(TrainingTypeConverter::class, WorkoutTypeConverter::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun trainingDao(): TrainingDao
    abstract fun workoutDao(): WorkoutDao

    companion object {
        const val NAME = "stretchydb"
    }
}
