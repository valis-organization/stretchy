package com.example.stretchy.features.executetraining.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stretchy.common.convertSecondsToMinutes
import com.example.stretchy.database.dao.TrainingCompletionDao
import com.example.stretchy.database.entity.TrainingCompletion
import com.example.stretchy.features.history.localDate
import java.util.TimeZone
import java.util.UUID
import com.example.stretchy.database.data.ActivityType
import com.example.stretchy.database.data.TrainingType
import com.example.stretchy.features.domain.usecases.FetchTrainingByIdRepoAdapter
import com.example.stretchy.features.executetraining.sound.data.SoundEvent
import com.example.stretchy.features.executetraining.ui.data.ExecuteTrainingUiState
import com.example.stretchy.repository.Activity
import com.example.stretchy.repository.hasCountdown
import com.example.stretchy.repository.playableSteps
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

@HiltViewModel
class ExecuteTrainingViewModel internal constructor(
    fetchTraining: FetchTrainingByIdRepoAdapter,
    savedStateHandle: SavedStateHandle,
    private val now: () -> Long,
    private val recordCompletion: suspend (TrainingCompletion) -> Unit,
    private val wallTime: () -> Long = System::currentTimeMillis
) : ViewModel() {
    @Inject
    constructor(
        fetchTraining: FetchTrainingByIdRepoAdapter,
        savedStateHandle: SavedStateHandle,
        completionDao: TrainingCompletionDao
    ) : this(fetchTraining, savedStateHandle, { System.nanoTime() / 1_000_000 }, completionDao::record)
    private val state = MutableStateFlow<ExecuteTrainingUiState>(ExecuteTrainingUiState.Loading)
    val uiState = state.asStateFlow()
    private val sounds = Channel<SoundEvent>(Channel.UNLIMITED)
    val soundEvents = sounds.receiveAsFlow()
    private var steps = emptyList<Activity>()
    private var plannedDurationMillis: Long? = null
    private var exercises = emptyList<Int>()
    private var trainingType = TrainingType.BODYWEIGHT
    private val playbackId = UUID.randomUUID().toString()
    private var trainingId = -1L
    private var trainingName = ""
    private var pendingCompletion: TrainingCompletion? = null
    private var pendingSummary: ExecuteTrainingUiState.Completed? = null
    private var index = 0
    private var countdown: Job? = null
    private var deadline = 0L
    private var cuePlayed = false
    private var activeSince: Long? = null
    private var elapsedMillis = 0L

    private fun resumeMeasurement() {
        if (activeSince == null) activeSince = now()
    }

    private fun pauseMeasurement() {
        activeSince?.let { elapsedMillis += (now() - it).coerceAtLeast(0) }
        activeSince = null
    }

    init {
        viewModelScope.launch {
            try {
                val id = requireNotNull(savedStateHandle.get<String>("id")?.toLongOrNull())
                val training = fetchTraining(id)
                require(training.finished)
                steps = training.activities.playableSteps()
                require(steps.isNotEmpty())
                if (steps.all { it.hasCountdown }) {
                    plannedDurationMillis = steps.sumOf { it.duration * 1000L }.takeIf { it > 0 }
                }
                exercises = steps.indices.filter { steps[it].activityType != ActivityType.BREAK }
                trainingId = id
                trainingName = training.name
                trainingType = training.trainingType
                enterStep(0, start = false)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                state.value = ExecuteTrainingUiState.Error
            }
        }
    }

    fun tapClock() {
        val active = state.value as? ExecuteTrainingUiState.Active ?: return
        when {
            !active.timed -> {
                resumeMeasurement()
                advance()
            }
            active.running -> {
                countdown?.cancel()
                val remaining = (deadline - now()).coerceAtLeast(0)
                if (remaining == 0L) advance()
                else {
                    pauseMeasurement()
                    state.value = active.copy(remainingMs = remaining, running = false)
                }
            }
            else -> startCountdown(active)
        }
    }

    fun previousExercise() = jumpTo((state.value as? ExecuteTrainingUiState.Active)?.previousExercise)
    fun nextExercise() = jumpTo((state.value as? ExecuteTrainingUiState.Active)?.nextExercise)

    private fun jumpTo(destination: Int?) {
        if (destination == null) return
        sounds.trySend(SoundEvent.SkipSounds())
        enterStep(destination, start = true)
    }

    private fun enterStep(destination: Int, start: Boolean) {
        countdown?.cancel()
        index = destination
        cuePlayed = false
        val activity = steps[index]
        val next = exercises.firstOrNull { it > index }
        val active = ExecuteTrainingUiState.Active(
            activity, trainingType, activity.duration.coerceAtLeast(0) * 1000L,
            running = false,
            previousExercise = exercises.lastOrNull { it < index },
            nextExercise = next,
            nextExerciseName = next?.let { steps[it].name },
            progress = exercises.count { it < index }.toFloat() / exercises.size
        )
        state.value = active
        val announcement = if (active.isBreak) active.nextExerciseName else activity.name
        announcement?.let { sounds.trySend(SoundEvent.ReadExerciseNameEvent(it)) }
        // An untimed exercise starts as soon as it is shown.
        if (!active.timed) resumeMeasurement()
        if (start && active.timed) startCountdown(active)
    }

    private fun startCountdown(active: ExecuteTrainingUiState.Active) {
        resumeMeasurement()
        val running = active.copy(running = true)
        state.value = running
        deadline = now() + active.remainingMs
        countdown = viewModelScope.launch {
            val cueAt = if (active.isBreak) 100L else 3000L
            while (true) {
                val remaining = (deadline - now()).coerceAtLeast(0)
                if (!cuePlayed && remaining <= cueAt && (active.isBreak || active.activity.duration >= 3)) {
                    cuePlayed = true
                    sounds.trySend(if (active.isBreak) SoundEvent.BreakEndedEvent() else SoundEvent.ActivityEndedEvent())
                }
                if (remaining == 0L) break
                state.value = running.copy(remainingMs = remaining)
                delay(minOf(remaining, 32L))
            }
            advance()
        }
    }

    private fun advance() {
        if (index < steps.lastIndex) {
            enterStep(index + 1, start = true)
        } else {
            countdown?.cancel()
            pauseMeasurement()
            val completedAt = wallTime()
            val zone = TimeZone.getDefault()
            pendingCompletion = TrainingCompletion(
                playbackId, trainingId, trainingName, trainingType,
                completedAt, localDate(completedAt, zone), zone.id, elapsedMillis, plannedDurationMillis
            )
            pendingSummary = ExecuteTrainingUiState.Completed(
                convertSecondsToMinutes(elapsedMillis / 1000),
                exercises.size
            )
            saveCompletion()
        }
    }

    fun retryCompletion() {
        if (state.value == ExecuteTrainingUiState.CompletionSaveError) saveCompletion()
    }

    private fun saveCompletion() {
        val completion = requireNotNull(pendingCompletion)
        val summary = requireNotNull(pendingSummary)
        state.value = ExecuteTrainingUiState.SavingCompletion
        viewModelScope.launch {
            try {
                recordCompletion(completion)
                state.value = summary
                sounds.trySend(SoundEvent.TrainingCompletedEvent())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                state.value = ExecuteTrainingUiState.CompletionSaveError
            }
        }
    }
}
