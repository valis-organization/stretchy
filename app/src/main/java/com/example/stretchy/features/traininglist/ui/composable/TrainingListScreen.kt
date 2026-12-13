package com.example.stretchy.features.traininglist.ui.composable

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
    onExportClick: () -> Unit,
    onImportClick: () -> Unit,
    trainingType: TrainingType,
    history: List<TrainingCompletion>,
    today: String
) {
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
                onPerformExport = { viewModel.export() },
                onPerformImport = { viewModel.import() }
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
                onPerformExport = { viewModel.export() },
                onPerformImport = { viewModel.import() }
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
