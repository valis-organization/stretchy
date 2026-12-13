package com.example.stretchy.features.createtraining.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import com.example.stretchy.BuildConfig
import androidx.lifecycle.viewModelScope
import com.example.stretchy.database.data.TrainingType
import com.example.stretchy.features.createtraining.domain.TrainingDomainMapper.toDomain
import com.example.stretchy.features.createtraining.domain.TrainingDomainMapper.toUI
import com.example.stretchy.features.createtraining.domain.BreakManagementUseCase
import com.example.stretchy.features.domain.usecases.FetchTrainingDomainUseCase
import com.example.stretchy.features.domain.usecases.CreateTrainingDomainUseCase
import com.example.stretchy.features.domain.usecases.EditTrainingDomainUseCase
import com.example.stretchy.features.createtraining.ui.composable.list.ExercisesWithBreaks
import com.example.stretchy.features.createtraining.ui.data.AutomaticBreakPreferences
import androidx.lifecycle.SavedStateHandle
import com.example.stretchy.features.createtraining.domain.UIDomainMapper
import com.example.stretchy.features.createtraining.domain.toRepository
import javax.inject.Inject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class CreateOrEditTrainingViewModel @Inject constructor(
    // Clean Architecture: ONLY domain use cases - no repository-level use cases
    internal val breakManagementUseCase: BreakManagementUseCase,
    private val fetchTrainingDomainUseCase: FetchTrainingDomainUseCase,
    private val createTrainingDomainUseCase: CreateTrainingDomainUseCase,
    private val editTrainingDomainUseCase: EditTrainingDomainUseCase,
    private val automaticBreakPreferences: AutomaticBreakPreferences,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    // Get parameters from savedStateHandle
    val trainingId: Long = savedStateHandle.get<String>("id")?.toLongOrNull() ?: -1L
    val trainingType: TrainingType = savedStateHandle.get<String>("trainingType")?.let {
        try {
            TrainingType.valueOf(it)
        } catch (_: IllegalArgumentException) {
            TrainingType.STRETCH
        }
    } ?: TrainingType.STRETCH

    // ✅ Use cases now injected directly - no manual instantiation needed


    private val _uiState: MutableStateFlow<CreateTrainingUiState> =
        MutableStateFlow(CreateTrainingUiState.Init)
    val uiState: StateFlow<CreateTrainingUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    sealed class UiEvent {
        data class ShowToast(val message: String) : UiEvent()
        data class ShowErrorDialog(val message: String) : UiEvent()
    }

    private var originalTraining: CreateTrainingUiState.Success? = null

    init {
        if (trainingId != -1L) {
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    val trainingDomain = fetchTrainingDomainUseCase(trainingId)

                    with(trainingDomain) {
                        val exerciseList = exercisesWithBreaks.toUI()
                        val loadedTraining = CreateTrainingUiState.Success(
                            trainingId,
                            true,
                            name,
                            exerciseList,
                            this.trainingType.toRepository(),
                            false,
                            isCreateTrainingButtonVisible(name, exerciseList),
                            isAutomaticBreakButtonClicked = true
                        )
                        originalTraining = loadedTraining
                        _uiState.value = loadedTraining
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    _uiState.value = CreateTrainingUiState.Error(CreateTrainingUiState.Error.Reason.Unknown(failure))
                }
            }
        } else {
            val empty = CreateTrainingUiState.Success(null, false, "", emptyList(), trainingType,
                isAutomaticBreakButtonClicked = true)
            originalTraining = empty
            _uiState.value = empty
        }
    }

    fun saveTraining(finished: Boolean) {
        val state = _uiState.value as? CreateTrainingUiState.Success ?: return
        if (state.isSaving || (finished && !state.saveButtonCanBeClicked)) return
        if (!finished && !state.isTrainingChanged) {
            _uiState.value = CreateTrainingUiState.Leaving(state, saved = false)
            return
        }

        val missingName = state.exercisesWithBreaks.indexOfFirst { it.exercise.name.isBlank() }
        if (finished && missingName >= 0) {
            viewModelScope.launch {
                _events.emit(UiEvent.ShowToast("Enter a name for exercise ${missingName + 1}."))
            }
            return
        }

        _uiState.value = state.copy(isSaving = true)
        viewModelScope.launch {
            try {
                val training = UIDomainMapper.createDomainFromUI(
                    trainingId = state.trainingId,
                    trainingName = state.currentName,
                    exercisesWithBreaks = state.exercisesWithBreaks,
                    trainingType = state.trainingType
                ).copy(isFinished = finished)
                if (state.trainingId == null) createTrainingDomainUseCase(training)
                else editTrainingDomainUseCase(state.trainingId, training)
                _uiState.value = CreateTrainingUiState.Leaving(state, saved = true)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                _uiState.value = state
                val message = if (BuildConfig.DEBUG) {
                    Log.e("RoutineEditor", "Could not save routine", failure)
                    failure.toString()
                } else {
                    "Couldn't save this routine. Try again."
                }
                _events.emit(UiEvent.ShowToast(message))
            }
        }
    }

    fun setTrainingName(trainingName: String) {
        val state = _uiState.value as? CreateTrainingUiState.Success ?: return
        updateDraft(state, trainingName, state.exercisesWithBreaks)
    }

    fun setExercises(exerciseList: List<ExercisesWithBreaks>) {
        val state = _uiState.value as? CreateTrainingUiState.Success ?: return
        updateDraft(state, state.currentName, exerciseList)
    }

    private fun updateDraft(
        state: CreateTrainingUiState.Success,
        name: String,
        exercises: List<ExercisesWithBreaks>
    ) {
        if (state.isSaving) return
        val original = originalTraining
        _uiState.value = state.copy(
            currentName = name,
            exercisesWithBreaks = exercises,
            saveButtonCanBeClicked = isCreateTrainingButtonVisible(name, exercises),
            isTrainingChanged = original == null || original.currentName != name ||
                original.exercisesWithBreaks.map { it.toDomain() } != exercises.map { it.toDomain() }
        )
    }

    fun createTraining(exerciseList: List<ExercisesWithBreaks>) {
        setExercises(exerciseList)
        saveTraining(finished = true)
    }

    fun editTraining(trainingId: Long, exerciseList: List<ExercisesWithBreaks>) {
        if (trainingId != this.trainingId) return
        setExercises(exerciseList)
        saveTraining(finished = true)
    }

    fun enableAutoBreaks() {
        val stateSuccess = _uiState.value as CreateTrainingUiState.Success
        _uiState.value = stateSuccess.copy(isAutomaticBreakButtonClicked = true)
    }

    fun disableAutoBreaks() {
        val stateSuccess = _uiState.value as CreateTrainingUiState.Success
        _uiState.value = stateSuccess.copy(isAutomaticBreakButtonClicked = false)
    }

    fun updateAutoBreakDuration(durationInSec: Int) =
        automaticBreakPreferences.updateAutoBreakDuration(durationInSec)

    fun getAutoBreakDuration(): Int = automaticBreakPreferences.getCurrentAutoBreakDuration()

    private fun isCreateTrainingButtonVisible(
        currentName: String,
        exerciseList: List<ExercisesWithBreaks>
    ) =
        currentName.isNotBlank() && exerciseList.size >= 2

    // ========= NEW DOMAIN-BASED METHODS - Clean Architecture =========

    /**
     * Updates break for specific exercise using domain logic
     * Demonstrates clean separation between UI and domain layers
     */
    fun updateExerciseBreak(exerciseIndex: Int, newBreakDuration: Int?) {
        viewModelScope.launch {
            try {
                val currentState = _uiState.value as? CreateTrainingUiState.Success ?: return@launch
                val currentExercises = currentState.exercisesWithBreaks.toMutableList()

                if (exerciseIndex !in currentExercises.indices) return@launch

                val currentExercise = currentExercises[exerciseIndex].toDomain()

                // Use domain use case for break management
                val updatedExercise = breakManagementUseCase.updateExerciseBreak(
                    currentExercise,
                    newBreakDuration
                )

                // Convert back to UI model
                currentExercises[exerciseIndex] = updatedExercise.toUI(exerciseIndex).copy(rowKey = currentExercises[exerciseIndex].rowKey)

                // Update UI state
                _uiState.value = currentState.copy(
                    exercisesWithBreaks = currentExercises,
                    isTrainingChanged = true,
                    saveButtonCanBeClicked = isCreateTrainingButtonVisible(currentState.currentName, currentExercises)
                )

            } catch (e: Exception) {
                _events.emit(UiEvent.ShowErrorDialog("Failed to update break: ${e.message}"))
            }
        }
    }

    /**
     * Applies automatic break to exercise using domain rules
     */
    fun applyAutomaticBreakToExercise(exerciseIndex: Int) {
        viewModelScope.launch {
            try {
                val currentState = _uiState.value as? CreateTrainingUiState.Success ?: return@launch
                val currentExercises = currentState.exercisesWithBreaks.toMutableList()

                if (exerciseIndex !in currentExercises.indices) return@launch

                val exercise = currentExercises[exerciseIndex].toDomain().exercise
                val autoBreakDuration = getAutoBreakDuration()

                // Use domain use case for automatic break logic
                val exerciseWithBreak = breakManagementUseCase.applyAutomaticBreak(exercise, autoBreakDuration)

                // Convert back to UI model
                currentExercises[exerciseIndex] = exerciseWithBreak.toUI(exerciseIndex).copy(rowKey = currentExercises[exerciseIndex].rowKey)

                _uiState.value = currentState.copy(
                    exercisesWithBreaks = currentExercises,
                    isTrainingChanged = true
                )

            } catch (e: Exception) {
                _events.emit(UiEvent.ShowErrorDialog("Failed to apply automatic break: ${e.message}"))
            }
        }
    }

    /**
     * Validates exercise with break using domain rules
     */
    fun validateExerciseWithBreak(exerciseIndex: Int): Boolean {
        val currentState = _uiState.value as? CreateTrainingUiState.Success ?: return false
        if (exerciseIndex !in currentState.exercisesWithBreaks.indices) return false

        val exerciseWithBreak = currentState.exercisesWithBreaks[exerciseIndex].toDomain()
        return breakManagementUseCase.isBreakCompatibleWithExercise(
            exerciseWithBreak.breakAfter,
            exerciseWithBreak.exercise
        )
    }

    /**
     * Gets break description using domain logic
     */
    fun getBreakDescription(exerciseIndex: Int): String {
        val currentState = _uiState.value as? CreateTrainingUiState.Success ?: return "No break"
        if (exerciseIndex !in currentState.exercisesWithBreaks.indices) return "No break"

        val breakDomain = currentState.exercisesWithBreaks[exerciseIndex].toDomain().breakAfter
        return breakDomain?.getDisplayText() ?: "No break"
    }

    /**
     * Creates training using domain validation (future replacement for legacy method)
     */
    fun createTrainingWithDomainValidation(exerciseList: List<ExercisesWithBreaks>) {
        viewModelScope.launch {
            try {
                val currentState = _uiState.value as? CreateTrainingUiState.Success ?: return@launch

                // Convert UI to domain with validation
                val trainingDomain = com.example.stretchy.features.createtraining.domain.TrainingDomainMapper.createDomainFromUI(
                    name = currentState.currentName,
                    exercisesWithBreaks = exerciseList,
                    trainingType = trainingType
                )

                // Validate using domain rules
                val validationErrors = com.example.stretchy.features.createtraining.domain.TrainingDomainRules.validateTraining(trainingDomain)
                if (validationErrors.isNotEmpty()) {
                    _events.emit(UiEvent.ShowErrorDialog("Validation failed: ${validationErrors.joinToString(", ")}"))
                    return@launch
                }

                // Create using domain use case
                createTrainingDomainUseCase(trainingDomain)
                _uiState.value = CreateTrainingUiState.Leaving(currentState, saved = true)

            } catch (e: Exception) {
                _events.emit(UiEvent.ShowErrorDialog("Failed to create training: ${e.message}"))
            }
        }
    }

    /**
     * Edits training using domain validation (future replacement for legacy method)
     */
    fun editTrainingWithDomainValidation(trainingId: Long, exerciseList: List<ExercisesWithBreaks>) {
        viewModelScope.launch {
            try {
                val currentState = _uiState.value as? CreateTrainingUiState.Success ?: return@launch

                // Convert UI to domain with validation
                val trainingDomain = com.example.stretchy.features.createtraining.domain.TrainingDomainMapper.createDomainFromUI(
                    name = currentState.currentName,
                    exercisesWithBreaks = exerciseList,
                    trainingType = trainingType
                ).copy(id = trainingId)

                // Validate using domain rules
                val validationErrors = com.example.stretchy.features.createtraining.domain.TrainingDomainRules.validateTraining(trainingDomain)
                if (validationErrors.isNotEmpty()) {
                    _events.emit(UiEvent.ShowErrorDialog("Validation failed: ${validationErrors.joinToString(", ")}"))
                    return@launch
                }

                // Edit using domain use case
                editTrainingDomainUseCase(trainingId, trainingDomain)
                _uiState.value = CreateTrainingUiState.Leaving(currentState, saved = true)

            } catch (e: Exception) {
                _events.emit(UiEvent.ShowErrorDialog("Failed to edit training: ${e.message}"))
            }
        }
    }
}
