package com.example.stretchy

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.stretchy.database.AppDatabase
import com.example.stretchy.database.data.ActivityType
import com.example.stretchy.database.data.TrainingType
import com.example.stretchy.database.entity.TrainingCompletion
import com.example.stretchy.repository.Activity
import com.example.stretchy.repository.RepositoryImpl
import com.example.stretchy.repository.TrainingWithActivity
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrainingCompletionDatabaseTest {
    @Test
    fun migrationPreservesLegacyEntriesAndHistorySurvivesRoutineChanges() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "history-migration-${UUID.randomUUID()}"
        val builder = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(AppDatabase.MIGRATION_8_9)

        try {
            val legacyDatabase = builder.build()
            try {
                val db = legacyDatabase.openHelper.writableDatabase
                db.beginTransaction()
                try {
                    // Rebuild only the completion table using the released 6-to-8 schema.
                    db.execSQL("DROP TABLE training_completion")
                    AppDatabase.MIGRATION_6_7.migrate(db)
                    AppDatabase.MIGRATION_7_8.migrate(db)
                    db.execSQL("""
                        INSERT INTO training_completion VALUES
                            ('legacy-a', 1, 'Legacy One', 'STRETCH', 100, '2026-01-01', 'UTC', NULL),
                            ('legacy-b', 2, 'Legacy Two', 'BODYWEIGHT', 100, '2026-01-01', 'UTC', 30000)
                    """.trimIndent())
                    db.version = 8
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
            } finally {
                legacyDatabase.close()
            }

            val database = builder.build()
            try {
                val dao = database.trainingCompletionDao()
                val legacy = listOf(
                    TrainingCompletion("legacy-a", 1, "Legacy One", TrainingType.STRETCH, 100, "2026-01-01", "UTC"),
                    TrainingCompletion("legacy-b", 2, "Legacy Two", TrainingType.BODYWEIGHT, 100, "2026-01-01", "UTC", 30_000)
                )
                assertEquals(legacy, dao.observe().first())

                val repository = RepositoryImpl(database)
                val activities = listOf(Activity("Exercise", 0, 30, ActivityType.STRETCH))
                repository.addTrainingWithActivities(TrainingWithActivity("Original", TrainingType.STRETCH, true, activities))
                val routine = repository.getTrainingsWithActivities().single()
                val completion = TrainingCompletion(
                    "new", routine.id, routine.name, routine.trainingType, 200, "2026-01-01", "UTC", 30_000, 30_000
                )
                dao.record(completion)
                dao.record(completion.copy(elapsedMillis = 1))
                repository.editTrainingWithActivities(
                    routine.id, TrainingWithActivity("Edited", TrainingType.STRETCH, true, activities)
                )
                assertEquals(listOf(completion) + legacy, dao.observe().first())
                repository.deleteTrainingById(routine.id)
                assertEquals(listOf(completion) + legacy, dao.observe().first())
            } finally {
                database.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
