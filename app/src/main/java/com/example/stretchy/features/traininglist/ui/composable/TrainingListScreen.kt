package com.example.stretchy.features.traininglist.ui.composable

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.stretchy.database.data.TrainingType
import com.example.stretchy.design.components.ActivityListScreen
import com.example.stretchy.design.components.toActivityItem
import com.example.stretchy.features.traininglist.ui.TrainingListViewModel
import com.example.stretchy.features.traininglist.ui.data.TrainingListUiState
import com.example.stretchy.navigation.NavigationViewModel
import com.example.stretchy.database.entity.TrainingCompletion
import com.example.stretchy.features.history.mostUsedTrainingIds
import com.example.stretchy.features.history.stretchStreak

@Composable
fun TrainingListScreen(
    viewModel: TrainingListViewModel,
    navigationViewModel: NavigationViewModel,
    trainingType: TrainingType,
    history: List<TrainingCompletion>,
    today: String
) {
    val transfer = viewModel.transfer.collectAsState().value
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::openImport)
    }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(viewModel::export)
    }
    val onImportClick = { if (!transfer.busy) importPicker.launch(arrayOf("*/*")) }
    val onExportClick = { if (!transfer.busy) exportPicker.launch("StretchyTrainings.json") }

    transfer.preview?.let {
        ImportPreviewDialog(it, transfer.busy, viewModel::dismissPreview, viewModel::applyImport)
    }
    transfer.message?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::dismissTransferMessage,
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::dismissTransferMessage) { Text("OK") } }
        )
    }
    if (transfer.busy && transfer.preview == null) {
        AlertDialog(onDismissRequest = {}, text = { Text("Working with routine file…") }, confirmButton = {})
    }

    val streak = if (trainingType == TrainingType.STRETCH) stretchStreak(history, today) else 0
    when (val state = viewModel.uiState.collectAsState().value) {
        is TrainingListUiState.Loaded -> {
            val activities = state.trainings.map { it.toActivityItem() }
            val playable = activities.filter { !it.isDraft && it.sets > 0 }.associateBy { it.id.toLong() }
            ActivityListScreen(
                activities = activities,
                mostUsed = mostUsedTrainingIds(history, trainingType, playable.keys).map(playable::getValue),
                stretchStreak = streak,
                trainingType = trainingType,
                onAdd = {
                    navigationViewModel.navigateToCreateTraining(trainingType = trainingType.toString())
                },
                onActivityClick = { activityItem ->
                    if (activityItem.isDraft) {
                        navigationViewModel.navigateToEditTraining(activityItem.id, trainingType.toString())
                    } else {
                        navigationViewModel.navigateToExecuteTraining(activityItem.id)
                    }
                },
                onActivityEdit = { activityItem ->
                    navigationViewModel.navigateToEditTraining(trainingId = activityItem.id, trainingType = trainingType.toString())
                },
                onActivityCopy = { item ->
                    state.trainings.find { it.id == item.id }?.let(viewModel::copyTraining)
                },
                onActivityDelete = { activityItem ->
                    // Find the Training object from the state
                    val trainingToDelete = state.trainings.find { it.id == activityItem.id }
                    trainingToDelete?.let { viewModel.deleteTraining(it) }
                },
                onExportClick = onExportClick,
                onImportClick = onImportClick,
            )
        }
        is TrainingListUiState.Loading -> {
             Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
        is TrainingListUiState.Empty -> {
             ActivityListScreen(
                activities = emptyList(),
                stretchStreak = streak,
                trainingType = trainingType,
                onAdd = {
                    navigationViewModel.navigateToCreateTraining(trainingType = trainingType.toString())
                },
                onExportClick = onExportClick,
                onImportClick = onImportClick,
            )
        }
        is TrainingListUiState.Error -> {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("Couldn't load routines")
                Button(onClick = viewModel::loadTrainings) { Text("Retry") }
            }
        }
    }
}
