package com.example.stretchy.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.stretchy.database.dao.TrainingCompletionDao
import com.example.stretchy.database.entity.TrainingCompletion
import com.example.stretchy.database.converter.TrainingTypeConverter
import com.example.stretchy.database.converter.WorkoutTypeConverter
import com.example.stretchy.database.dao.TrainingDao
import com.example.stretchy.database.dao.WorkoutDao
import com.example.stretchy.database.entity.TrainingEntity
import com.example.stretchy.database.entity.TrainingStepEntity
import com.example.stretchy.database.entity.WorkoutEntity

@Database(
    entities = [TrainingEntity::class, TrainingStepEntity::class, WorkoutEntity::class, TrainingCompletion::class],
    version = 9,
    exportSchema = false
)
@TypeConverters(TrainingTypeConverter::class, WorkoutTypeConverter::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun trainingDao(): TrainingDao
    abstract fun workoutDao(): WorkoutDao

    abstract fun trainingCompletionDao(): TrainingCompletionDao

    companion object {
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE training_completion (
                        playbackId TEXT NOT NULL PRIMARY KEY,
                        trainingId INTEGER NOT NULL,
                        trainingName TEXT NOT NULL,
                        trainingType TEXT NOT NULL,
                        completedAtMillis INTEGER NOT NULL,
                        localDate TEXT NOT NULL,
                        zoneId TEXT NOT NULL
                    )
                """.trimIndent())
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE training_completion ADD COLUMN elapsedMillis INTEGER")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE training_completion ADD COLUMN plannedDurationMillis INTEGER")
                db.execSQL(
                    "CREATE INDEX index_training_completion_completedAtMillis_playbackId " +
                        "ON training_completion (completedAtMillis DESC, playbackId ASC)"
                )
            }
        }

        const val NAME = "stretchydb"
    }
}
