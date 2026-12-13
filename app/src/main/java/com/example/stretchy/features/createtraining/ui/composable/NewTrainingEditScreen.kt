package com.example.stretchy.features.createtraining.ui.composable

import androidx.activity.compose.BackHandler
import com.example.stretchy.database.data.TrainingType
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.example.stretchy.design.components.TrainingEditScreen
import com.example.stretchy.features.createtraining.ui.CreateOrEditTrainingViewModel
import com.example.stretchy.features.createtraining.ui.CreateTrainingUiState
import com.example.stretchy.features.createtraining.ui.composable.list.ExercisesWithBreaks
import com.example.stretchy.features.createtraining.ui.data.Exercise
import com.example.stretchy.ui.screen.ExerciseWidgetState

@Composable
fun NewTrainingEditScreen(
    navController: NavController,
    viewModel: CreateOrEditTrainingViewModel = hiltViewModel(),
    onSaved: () -> Unit = { navController.popBackStack() }
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    LaunchedEffect(viewModel, context) {
        viewModel.events.collect { event ->
            if (event is CreateOrEditTrainingViewModel.UiEvent.ShowToast) {
                Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
            }
        }
    }
    var deletingExerciseKey by remember { mutableStateOf<String?>(null) }

    val onBack = { viewModel.saveTraining(finished = false) }
    val leaving = uiState as? CreateTrainingUiState.Leaving
    val keyboard = LocalSoftwareKeyboardController.current
    val currentEntry by navController.currentBackStackEntryAsState()
    val backStackEntry = remember { navController.currentBackStackEntry }
    BackHandler(
        enabled = (uiState is CreateTrainingUiState.Success || leaving != null) &&
            currentEntry == backStackEntry
    ) {
        onBack()
    }
    LaunchedEffect(leaving) {
        if (leaving != null && navController.currentBackStackEntry == backStackEntry) {
            keyboard?.hide()
            if (leaving.saved) onSaved() else navController.popBackStack()
        }
    }

    when (val state = leaving?.editor ?: uiState) {
        is CreateTrainingUiState.Success -> {
            // Convert ExercisesWithBreaks to ExerciseWidgetState
            val exerciseWidgetStates = state.exercisesWithBreaks.mapIndexed { index, exerciseWithBreak ->
                ExerciseWidgetState(
                    id = index + 1,
                    title = exerciseWithBreak.exercise.name,
                    rowKey = exerciseWithBreak.rowKey,
                    selectedTimeSeconds = exerciseWithBreak.exercise.duration,
                    customTimeSeconds = exerciseWithBreak.exercise.duration.toFloat(),
                    isTimelessExercise = exerciseWithBreak.exercise.duration <= 0,
                    breakTimeSeconds = exerciseWithBreak.nextBreakDuration,
                    accentColor = generateExerciseColor(index)
                )
            }

            TrainingEditScreen(
                trainingName = state.currentName,
                exercises = exerciseWidgetStates,
                onBackClick = onBack,
                onTrainingNameEdit = { newName ->
                    viewModel.setTrainingName(newName)
                },
                onExerciseStateChange = { key, newState ->
                    val current = (viewModel.uiState.value as? CreateTrainingUiState.Success)
                    if (current != null) {
                        viewModel.setExercises(current.exercisesWithBreaks.map { row ->
                            if (row.rowKey != key) row else row.copy(
                                exercise = row.exercise.copy(
                                    name = newState.title,
                                    duration = if (newState.isTimelessExercise) 0 else newState.selectedTimeSeconds
                                ),
                                nextBreakDuration = newState.breakTimeSeconds
                            )
                        })
                    }
                },
                onAddExercise = {
                    val current = (viewModel.uiState.value as? CreateTrainingUiState.Success)
                    if (current != null) {
                        viewModel.setExercises(current.exercisesWithBreaks + ExercisesWithBreaks(
                            listId = current.exercisesWithBreaks.size,
                            exercise = Exercise(name = "New Exercise", duration = 30),
                            nextBreakDuration = null,
                            isExpanded = false
                        ))
                    }
                },
                onDeleteExercise = { deletingExerciseKey = it },
                minimumExercisesMessage = if (state.trainingType == TrainingType.STRETCH) {
                    "Add at least two exercises to save this stretching routine."
                } else {
                    "Add at least two exercises to save this workout."
                },
                onSave = { viewModel.saveTraining(finished = true) },
                canSave = state.saveButtonCanBeClicked && !state.isSaving,
                isEditing = state.editingTraining,
                isSaving = state.isSaving
            )

            val target = state.exercisesWithBreaks.find { it.rowKey == deletingExerciseKey }
            if (target != null) {
                val position = state.exercisesWithBreaks.indexOf(target) + 1
                DeleteConfirmationDialog(
                    exerciseName = target.exercise.name.ifBlank { "Exercise $position" },
                    onDismiss = { deletingExerciseKey = null },
                    onConfirm = {
                        val current = viewModel.uiState.value as? CreateTrainingUiState.Success
                        if (current != null) {
                            viewModel.setExercises(current.exercisesWithBreaks
                                .filterNot { it.rowKey == target.rowKey }
                                .mapIndexed { index, exercise -> exercise.copy(listId = index) })
                        }
                        deletingExerciseKey = null
                    }
                )
            }
        }
        is CreateTrainingUiState.Leaving -> Unit
        is CreateTrainingUiState.Error -> {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("Couldn't open or save this routine")
                Button(onClick = { navController.popBackStack() }) { Text("Back") }
            }
        }
        CreateTrainingUiState.Init -> {
            // Show loading indicator while initializing
            TrainingEditLoadingScreen()
        }
    }
}

@Composable
private fun DeleteConfirmationDialog(
    exerciseName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete Exercise") },
        text = {
            Text("Are you sure you want to delete \"$exerciseName\"? This action cannot be undone.")
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text("Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

// Generate colors for exercises
private fun generateExerciseColor(index: Int): Color {
    val colors = listOf(
        Color(0xFF4CAF50), // Green
        Color(0xFF66BB6A), // Light Green
        Color(0xFF81C784), // Lighter Green
        Color(0xFF2196F3), // Blue
        Color(0xFF64B5F6), // Light Blue
        Color(0xFF9C27B0), // Purple
        Color(0xFFBA68C8), // Light Purple
        Color(0xFFFF9800), // Orange
        Color(0xFFFFB74D), // Light Orange
        Color(0xFFF44336)  // Red
    )
    return colors[index % colors.size]
}

@Composable
private fun TrainingEditLoadingScreen() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(48.dp),
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 4.dp
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Loading training...",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium
            )
        }
    }
}



