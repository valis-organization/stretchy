package com.example.stretchy.features.datatransport

import android.content.Context
import android.net.Uri
import com.example.stretchy.database.data.ActivityType
import com.example.stretchy.database.data.TrainingType
import com.example.stretchy.repository.Activity
import com.example.stretchy.repository.RepositoryImpl
import com.example.stretchy.repository.RoutineReplacement
import com.example.stretchy.repository.TrainingWithActivity
import com.google.gson.GsonBuilder
import com.google.gson.Strictness
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

internal data class ImportPreview(
    val imported: List<TrainingWithActivity>,
    val local: List<TrainingWithActivity>
)

class RoutineTransfer @Inject constructor(
    @ApplicationContext context: Context,
    private val repository: RepositoryImpl
) {
    private val resolver = context.contentResolver

    internal suspend fun preview(uri: Uri): ImportPreview {
        val imported = withContext(Dispatchers.IO) {
            val stream = resolver.openInputStream(uri) ?: error("Couldn't open the selected file.")
            stream.bufferedReader(Charsets.UTF_8).use(RoutineFile::read)
        }
        return ImportPreview(imported, repository.getTrainingsWithActivities())
    }

    internal suspend fun apply(
        copies: List<TrainingWithActivity>,
        replacements: List<RoutineReplacement>,
        replaceAll: List<TrainingWithActivity>?
    ) = repository.applyImport(copies, replacements, replaceAll)

    suspend fun export(uri: Uri) {
        val routines = repository.getTrainingsWithActivities()
        withContext(Dispatchers.IO) {
            val stream = resolver.openOutputStream(uri, "wt") ?: error("Couldn't open the destination.")
            stream.bufferedWriter(Charsets.UTF_8).use { RoutineFile.write(routines, it) }
        }
    }
}

internal object RoutineFile {
    private val gson = GsonBuilder().setStrictness(Strictness.STRICT).setPrettyPrinting().create()

    private data class Routine(
        val name: String?,
        val trainingType: TrainingType?,
        val finished: Boolean?,
        val activities: List<Step?>?
    )

    private data class Step(val name: String?, val duration: Int?, val activityType: ActivityType?)

    fun read(reader: java.io.Reader): List<TrainingWithActivity> {
        val routines = gson.fromJson(reader, Array<Routine?>::class.java)
            ?: error("Expected a file containing a list of routines.")
        return routines.mapIndexed { index, routine ->
            val label = "Routine ${index + 1}"
            requireNotNull(routine) { "$label is missing." }
            val name = requireNotNull(routine.name) { "$label has no name." }
            val type = requireNotNull(routine.trainingType) { "$label has an unknown or missing category." }
            val finished = requireNotNull(routine.finished) { "$label has no draft status." }
            val steps = requireNotNull(routine.activities) { "$label has no step list." }
            require(!finished || steps.isNotEmpty()) { "$label is finished but has no steps." }
            val activities = steps.mapIndexed { position, step ->
                val stepLabel = "$label, step ${position + 1}"
                requireNotNull(step) { "$stepLabel is missing." }
                val stepName = requireNotNull(step.name) { "$stepLabel has no name." }
                val duration = requireNotNull(step.duration) { "$stepLabel has no duration." }
                require(duration >= 0) { "$stepLabel has a negative duration." }
                val activityType = requireNotNull(step.activityType) { "$stepLabel has an unknown or missing type." }
                Activity(stepName, position, if (activityType == ActivityType.TIMELESS_EXERCISE) 0 else duration, activityType)
            }
            TrainingWithActivity(name, type, finished, activities)
        }
    }

    fun write(routines: List<TrainingWithActivity>, writer: Appendable) = gson.toJson(routines, writer)
}
