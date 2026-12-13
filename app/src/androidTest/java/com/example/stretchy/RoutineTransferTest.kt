package com.example.stretchy

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.stretchy.database.AppDatabase
import com.example.stretchy.database.data.ActivityType
import com.example.stretchy.database.data.TrainingType
import com.example.stretchy.database.entity.TrainingCompletion
import com.example.stretchy.features.datatransport.RoutineFile
import com.example.stretchy.repository.Activity
import com.example.stretchy.repository.RepositoryImpl
import com.example.stretchy.repository.RoutineReplacement
import com.example.stretchy.repository.TrainingWithActivity
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoutineTransferTest {
    @Test
    fun roundTripAndReplaceAllPreserveOrderAndOldHistory() = runBlocking {
        withDatabase { db, repo ->
            repo.addTrainingWithActivities(routine("Stretch"))
            repo.addTrainingWithActivities(TrainingWithActivity("Draft", TrainingType.BODYWEIGHT, false, emptyList()))
            val saved = repo.getTrainingsWithActivities()
            db.trainingCompletionDao().record(
                TrainingCompletion("test", saved.first().id, "Stretch", TrainingType.STRETCH, 0, "2026-01-01", "UTC")
            )
            val json = StringBuilder().also { RoutineFile.write(saved, it) }.toString()
            val imported = RoutineFile.read(json.reader())
            repo.applyImport(imported, emptyList(), saved)
            val restored = repo.getTrainingsWithActivities()
            assertEquals(saved.map { it.name }, restored.map { it.name })
            assertEquals(saved.map { it.finished }, restored.map { it.finished })
            assertEquals(saved.map { it.trainingType }, restored.map { it.trainingType })
            assertEquals(saved.map { it.activities }, restored.map { it.activities })
            assertTrue(restored.none { current -> saved.any { it.id == current.id } })
            assertEquals(saved.first().id, db.trainingCompletionDao().observe().first().single().trainingId)
        }
    }

    @Test
    fun staleReplacementRollsBackEarlierReplacement() = runBlocking {
        withDatabase { _, repo ->
            repo.addTrainingWithActivities(routine("First"))
            repo.addTrainingWithActivities(routine("Second"))
            val (first, second) = repo.getTrainingsWithActivities()
            repo.editTrainingWithActivities(second.id, routine("Edited"))
            val result = runCatching {
                repo.applyImport(
                    listOf(routine("Appended")),
                    listOf(RoutineReplacement(first, routine("Incoming")), RoutineReplacement(second, routine("Other"))),
                    null
                )
            }
            assertTrue(result.isFailure)
            assertEquals(listOf("First", "Edited"), repo.getTrainingsWithActivities().map { it.name })

            repo.applyImport(listOf(routine("Appended")), listOf(RoutineReplacement(first, routine("Incoming"))), null)
            assertEquals("Incoming", repo.getTrainingWithActivitiesById(first.id).name)
            assertEquals(listOf("Incoming", "Edited", "Appended"), repo.getTrainingsWithActivities().map { it.name })
        }
    }

    private suspend fun withDatabase(block: suspend (AppDatabase, RepositoryImpl) -> Unit) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            block(db, RepositoryImpl(db))
        } finally {
            db.close()
        }
    }

    private fun routine(name: String) = TrainingWithActivity(
        name, TrainingType.STRETCH, true,
        listOf(Activity("Reach", 0, 30, ActivityType.STRETCH), Activity("", 1, 0, ActivityType.BREAK))
    )
}
