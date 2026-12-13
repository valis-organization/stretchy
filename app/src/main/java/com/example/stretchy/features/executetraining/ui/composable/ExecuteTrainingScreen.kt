package com.example.stretchy.features.executetraining.ui.composable

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.stretchy.R
import com.example.stretchy.database.data.TrainingType
import com.example.stretchy.features.executetraining.sound.SoundPlayer
import com.example.stretchy.features.executetraining.sound.managers.consumeSoundEvents
import com.example.stretchy.features.executetraining.ui.ExecuteTrainingViewModel
import com.example.stretchy.features.executetraining.ui.composable.timer.AnalogTimerClock
import com.example.stretchy.features.executetraining.ui.composable.timer.TimerTheme
import com.example.stretchy.features.executetraining.ui.data.ExecuteTrainingUiState
import kotlinx.coroutines.flow.collect

@Composable
fun ExecuteTrainingScreen(
    viewModel: ExecuteTrainingViewModel,
    soundPlayer: SoundPlayer,
    navController: NavController
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var snackbarRequested by remember { mutableStateOf(false) }
    LaunchedEffect(snackbarRequested, state is ExecuteTrainingUiState.Active) {
        if (snackbarRequested && state is ExecuteTrainingUiState.Active) {
            val result = snackbar.showSnackbar(
                context.getString(R.string.do_you_want_to_quit),
                context.getString(R.string.quit),
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) navController.popBackStack()
        }
        snackbarRequested = false
    }
    BackHandler(enabled = state is ExecuteTrainingUiState.Active) {
        if (snackbar.currentSnackbarData != null) {
            navController.popBackStack()
        } else {
            // The snackbar also exposes an explicit Quit action.
            snackbarRequested = true
        }
    }

    BackHandler(enabled = state == ExecuteTrainingUiState.SavingCompletion) {}

    LaunchedEffect(viewModel, soundPlayer) {
        viewModel.soundEvents.collect { consumeSoundEvents(it, scope, soundPlayer, context) }
    }
    DisposableEffect(soundPlayer) {
        onDispose { soundPlayer.stopSound() }
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            when (val current = state) {
                ExecuteTrainingUiState.Loading, ExecuteTrainingUiState.SavingCompletion -> CircularProgressIndicator()
                ExecuteTrainingUiState.CompletionSaveError -> {
                    Text("Couldn't save this completion.", textAlign = TextAlign.Center)
                    Button(onClick = viewModel::retryCompletion) { Text("Retry") }
                }
                ExecuteTrainingUiState.Error -> {
                    Text("This routine could not be opened.", textAlign = TextAlign.Center)
                    TextButton(onClick = { navController.popBackStack() }) { Text("Back") }
                }
                is ExecuteTrainingUiState.Completed -> {
                    Text(stringResource(R.string.you_finished_training), style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.total_exercises, current.exerciseCount))
                    Text(stringResource(R.string.time_spent, current.elapsedTime))
                    Button(onClick = { navController.popBackStack() }) { Text(stringResource(R.string.finish)) }
                }
                is ExecuteTrainingUiState.Active -> {
                    if (current.isBreak) Text("Get Ready")
                    Text(
                        if (current.isBreak) current.nextExerciseName.orEmpty() else current.activity.name,
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center
                    )
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        if (current.timed) {
                            AnalogTimerClock(
                                modifier = Modifier.size(280.dp).clickable(
                                    onClickLabel = if (current.running) "Pause" else "Start",
                                    onClick = viewModel::tapClock
                                ),
                                timeRemaining = current.remainingMs.toFloat(),
                                totalTime = current.activity.duration * 1000f,
                                theme = if (current.trainingType == TrainingType.STRETCH) TimerTheme.STRETCHING else TimerTheme.TRAINING,
                                isBreak = current.isBreak
                            )
                        } else {
                            Button(onClick = viewModel::tapClock) { Text("Tap when ready to continue") }
                        }
                    }
                    if (current.timed) {
                        TextButton(onClick = viewModel::tapClock) { Text(if (current.running) "Pause" else "Start") }
                    }
                    if (!current.isBreak) current.nextExerciseName?.let { Text("Next: $it") }
                    Row {
                        TextButton(onClick = viewModel::previousExercise, enabled = current.previousExercise != null) {
                            Text("Previous")
                        }
                        TextButton(onClick = viewModel::nextExercise, enabled = current.nextExercise != null) {
                            Text("Next")
                        }
                    }
                    LinearProgressIndicator(progress = { current.progress }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}
