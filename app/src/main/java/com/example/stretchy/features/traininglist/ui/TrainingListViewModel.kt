package com.example.stretchy.features.traininglist.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stretchy.database.data.TrainingType
import android.net.Uri
import com.example.stretchy.features.datatransport.ImportPreview
import com.example.stretchy.features.datatransport.RoutineTransfer
import com.example.stretchy.repository.RoutineReplacement
import kotlinx.coroutines.CancellationException
import com.example.stretchy.features.domain.usecases.CopyTrainingRepoAdapter
import com.example.stretchy.features.domain.usecases.DeleteTrainingRepoAdapter
import com.example.stretchy.features.domain.usecases.FetchTrainingListRepoAdapter
import com.example.stretchy.features.traininglist.domain.toTraining
import com.example.stretchy.features.traininglist.ui.data.Training
import com.example.stretchy.features.traininglist.ui.data.TrainingListUiState
import com.example.stretchy.repository.TrainingWithActivity
import androidx.lifecycle.SavedStateHandle
import javax.inject.Inject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class TrainingListViewModel @Inject constructor(
    private val fetchTrainingListRepoAdapter: FetchTrainingListRepoAdapter,
    private val deleteTrainingRepoAdapter: DeleteTrainingRepoAdapter,
    private val copyTrainingRepoAdapter: CopyTrainingRepoAdapter,
    private val routineTransfer: RoutineTransfer,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {


    // Get trainingType from savedStateHandle or default
    private var trainingType: TrainingType = savedStateHandle.get<TrainingType>("trainingType") ?: TrainingType.STRETCH

    // Method to set trainingType if needed
    fun setTrainingType(type: TrainingType, refresh: Boolean = false) {
        if (trainingType != type || refresh) {
            val sameCategory = trainingType == type
            trainingType = type
            savedStateHandle["trainingType"] = type
            reloadTrainings(keepVisible = sameCategory && refresh)
        }
    }
    private val _uiState = MutableStateFlow<TrainingListUiState>(TrainingListUiState.Empty)
    val uiState: StateFlow<TrainingListUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    sealed class UiEvent {
        data class ShowToast(val message: String) : UiEvent()
        data class ShowErrorDialog(val message: String) : UiEvent()
    }

    private var loadJob: kotlinx.coroutines.Job? = null

    init {
        loadTrainings()
    }

    fun loadTrainings() = reloadTrainings(keepVisible = false)

    private fun reloadTrainings(keepVisible: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            fetchTrainingList(keepVisible)
        }
    }

    private suspend fun fetchTrainingList(keepVisible: Boolean = false) {
        if (!keepVisible) _uiState.value = TrainingListUiState.Loading
        try {
            val trainingWithActivityList = fetchTrainingListRepoAdapter()
            if (trainingWithActivityList.isEmpty()) {
                _uiState.value = TrainingListUiState.Empty
            } else {
                val list: List<Training> = trainingWithActivityList.mapToTraining()
                if (list.isEmpty()) {
                    _uiState.value = TrainingListUiState.Empty
                } else {
                    _uiState.value = TrainingListUiState.Loaded(list)
                }
            }
        } catch (throwable: Throwable) {
            if (throwable is kotlinx.coroutines.CancellationException) throw throwable
            _uiState.value = TrainingListUiState.Error(
                message = throwable.localizedMessage ?: "Failed to load trainings",
                throwable = throwable
            )
        }
    }

    internal data class TransferState(
        val busy: Boolean = false,
        val preview: ImportPreview? = null,
        val message: String? = null
    )

    private val _transfer = MutableStateFlow(TransferState())
    internal val transfer = _transfer.asStateFlow()

    internal fun dismissPreview() {
        if (!_transfer.value.busy) _transfer.value = TransferState()
    }

    internal fun dismissTransferMessage() {
        _transfer.value = _transfer.value.copy(message = null)
    }

    internal fun openImport(uri: Uri) = runTransfer("Couldn't read the import file") {
        TransferState(preview = routineTransfer.preview(uri))
    }

    internal fun export(uri: Uri) = runTransfer("Couldn't export routines") {
        routineTransfer.export(uri)
        TransferState(message = "Routines exported.")
    }

    internal fun applyImport(
        copies: List<TrainingWithActivity>,
        replacements: List<RoutineReplacement>,
        replaceAll: Boolean
    ) {
        val preview = _transfer.value.preview ?: return
        runTransfer("Couldn't import routines") {
            val imported = if (replaceAll) preview.imported else copies
            routineTransfer.apply(imported, replacements, preview.local.takeIf { replaceAll })
            reloadTrainings(keepVisible = true)
            val replaced = if (replaceAll) preview.local.size else replacements.size
            TransferState(message = "Imported ${imported.size + replacements.size} routines. Replaced $replaced.")
        }
    }

    private fun runTransfer(failure: String, action: suspend () -> TransferState) {
        val previous = _transfer.value
        if (previous.busy) return
        _transfer.value = previous.copy(busy = true, message = null)
        viewModelScope.launch {
            try {
                _transfer.value = action()
            } catch (cancelled: CancellationException) {
                _transfer.value = previous
                throw cancelled
            } catch (error: Exception) {
                _transfer.value = previous.copy(message = "$failure. ${error.localizedMessage.orEmpty()}")
            }
        }
    }

    private fun List<TrainingWithActivity>.mapToTraining(): List<Training> {
        val list = mutableListOf<Training>()
        this.forEach {
            if (it.trainingType == trainingType) {
                list.add(it.toTraining())
            }
        }
        return list
    }

    fun deleteTraining(training: Training) {
        viewModelScope.launch {
            try {
                deleteTrainingRepoAdapter(training.id.toLong())
                fetchTrainingList()
                _events.emit(UiEvent.ShowToast("Training '${training.name}' deleted"))
            } catch (throwable: Throwable) {
                _uiState.value = TrainingListUiState.Error(
                    message = throwable.localizedMessage ?: "Failed to delete training",
                    throwable = throwable
                )
            }
        }
    }

    fun copyTraining(training: Training) {
        viewModelScope.launch {
            try {
                copyTrainingRepoAdapter(training.id.toLong())
                fetchTrainingList()
                _events.emit(UiEvent.ShowToast("Training '${training.name}' copied"))
            } catch (throwable: Throwable) {
                _uiState.value = TrainingListUiState.Error(
                    message = throwable.localizedMessage ?: "Failed to copy training",
                    throwable = throwable
                )
            }
        }
    }


}
