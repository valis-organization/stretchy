package com.example.stretchy.features.executetraining.ui.data

import com.example.stretchy.database.data.ActivityType
import com.example.stretchy.database.data.TrainingType
import com.example.stretchy.repository.Activity

sealed interface ExecuteTrainingUiState {
    data object Loading : ExecuteTrainingUiState
    data object SavingCompletion : ExecuteTrainingUiState
    data object CompletionSaveError : ExecuteTrainingUiState
    data object Error : ExecuteTrainingUiState

    data class Active(
        val activity: Activity,
        val trainingType: TrainingType,
        val remainingMs: Long,
        val running: Boolean,
        val previousExercise: Int?,
        val nextExercise: Int?,
        val nextExerciseName: String?,
        val progress: Float
    ) : ExecuteTrainingUiState {
        val timed = activity.duration > 0 && activity.activityType != ActivityType.TIMELESS_EXERCISE
        val isBreak = activity.activityType == ActivityType.BREAK
    }

    data class Completed(val elapsedTime: String, val exerciseCount: Int) : ExecuteTrainingUiState
}
