package com.example.stretchy.design.components

import com.example.stretchy.ui.focusModifier
import com.example.stretchy.ui.rememberEditableText
import com.example.stretchy.ui.valueFor
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.example.stretchy.ui.screen.ExerciseBreakPanel
import com.example.stretchy.ui.screen.ExerciseWidget
import com.example.stretchy.ui.screen.ExerciseWidgetState

private enum class EditorPanel { EXERCISE, BREAK }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainingEditScreen(
    modifier: Modifier = Modifier,
    trainingName: String = "Upper Body Release",
    exercises: List<ExerciseWidgetState> = emptyList(),
    onBackClick: () -> Unit = {},
    onTrainingNameEdit: (String) -> Unit = { _ -> },
    onExerciseStateChange: (String, ExerciseWidgetState) -> Unit = { _, _ -> },
    onAddExercise: () -> Unit = {},
    onDeleteExercise: (String) -> Unit = { _ -> },
    onSave: () -> Unit = {},
    canSave: Boolean = true,
    isEditing: Boolean = false,
    isSaving: Boolean = false,
    minimumExercisesMessage: String = "Add at least two exercises to save this workout."
) {
    val exerciseCount = exercises.size
    val exerciseSeconds = exercises.sumOf {
        if (it.isTimelessExercise) 0L else it.selectedTimeSeconds.coerceAtLeast(0).toLong()
    }
    val breaks = exercises.dropLast(1).mapNotNull { it.breakTimeSeconds }
    val breakSeconds = breaks.sumOf { it.coerceAtLeast(0).toLong() }

    var expandedPanel by remember { mutableStateOf<Pair<String, EditorPanel>?>(null) }
    var editorCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var activeCardCoordinates by remember {
        mutableStateOf<Pair<Pair<String, EditorPanel>, LayoutCoordinates>?>(null)
    }
    val expandedRow = expandedPanel?.first
    LaunchedEffect(expandedRow, exercises) {
        if (expandedRow != null && exercises.none { it.rowKey == expandedRow }) expandedPanel = null
    }
    fun togglePanel(rowKey: String, panel: EditorPanel) {
        val selection = rowKey to panel
        expandedPanel = selection.takeUnless { it == expandedPanel }
    }

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val showMinimumMessage = exerciseCount < 2 && !isSaving
    val saveEnabled = canSave && exerciseCount >= 2 && !isSaving

    Scaffold(
        snackbarHost = {
            SnackbarHost(snackbar) { data ->
                Snackbar { Text(data.visuals.message) }
            }
        },
        topBar = {
            TopAppBar(
                title = { EditableName(trainingName, "Training name", onTrainingNameEdit, enabled = !isSaving) },
                expandedHeight = 48.dp,
                navigationIcon = {
                    IconButton(onClick = onBackClick, enabled = !isSaving) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            if (saveEnabled) onSave()
                            else scope.launch {
                                snackbar.currentSnackbarData?.dismiss()
                                snackbar.showSnackbar(minimumExercisesMessage, duration = SnackbarDuration.Short)
                            }
                        },
                        enabled = saveEnabled || showMinimumMessage
                    ) {
                        Text(
                            text = if (isEditing) "Save" else "Create",
                            color = if (saveEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            if (!isSaving) FloatingActionButton(
                onClick = onAddExercise,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Add Exercise",
                    modifier = Modifier.size(24.dp)
                )
            }
        },
        modifier = modifier
            .onGloballyPositioned { editorCoordinates = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val openPanel = expandedPanel ?: return@awaitEachGesture
                    val editor = editorCoordinates?.takeIf { it.isAttached } ?: return@awaitEachGesture
                    val bounds = activeCardCoordinates
                        ?.takeIf { (panel, coordinates) -> panel == openPanel && coordinates.isAttached }
                        ?.second?.boundsInRoot()
                    if (bounds?.contains(editor.localToRoot(down.position)) == true) return@awaitEachGesture

                    var isTap = true
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        isTap = isTap && event.changes.size == 1 &&
                            change.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis &&
                            (change.position - down.position).getDistance() <= viewConfiguration.touchSlop
                        if (!change.pressed && !change.isConsumed && isTap && expandedPanel == openPanel) {
                            expandedPanel = null
                        }
                    } while (change.pressed && isTap)
                }
            }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
        ) {
            // Exercise Summary
            item {
                Text(
                    text = "$exerciseCount exercises · ${summaryDuration(exerciseSeconds)}\n${breaks.size} breaks · ${summaryDuration(breakSeconds)}",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(top = 8.dp, bottom = 24.dp)
                )
            }

            // Exercise List
            items(exercises, key = { it.rowKey }) { exercise ->
                val rowKey = exercise.rowKey
                val exercisePanel = rowKey to EditorPanel.EXERCISE
                val breakPanel = rowKey to EditorPanel.BREAK
                val onChange: (ExerciseWidgetState) -> Unit = { onExerciseStateChange(rowKey, it) }
                Column {
                    ExerciseWidget(
                        state = exercise,
                        onStateChange = onChange,
                        onDelete = { onDeleteExercise(rowKey) },
                        enabled = !isSaving,
                        expanded = expandedPanel == exercisePanel,
                        onToggle = { togglePanel(rowKey, EditorPanel.EXERCISE) },
                        modifier = Modifier.fillMaxWidth().then(
                            if (expandedPanel == exercisePanel) {
                                Modifier.onGloballyPositioned { activeCardCoordinates = exercisePanel to it }
                            } else Modifier
                        )
                    )
                    ExerciseBreakPanel(
                        state = exercise,
                        expanded = expandedPanel == breakPanel,
                        enabled = !isSaving,
                        onToggle = { togglePanel(rowKey, EditorPanel.BREAK) },
                        onStateChange = onChange,
                        cardModifier = Modifier.onGloballyPositioned { activeCardCoordinates = breakPanel to it }
                    )
                }
            }

            // Bottom padding for FAB
            item {
                Spacer(modifier = Modifier.height(96.dp))
            }
        }
    }
}

private fun summaryDuration(seconds: Long): String = "${seconds / 60} min ${seconds % 60} s"

@Composable
internal fun EditableName(
    name: String,
    hint: String,
    onChange: (String) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    textOnlyTap: Boolean = false
) {
    var editing by remember { mutableStateOf(false) }
    val requester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val color = MaterialTheme.colorScheme.onSurface
    val placeholder = MaterialTheme.colorScheme.onSurfaceVariant
    if (editing && enabled) {
        val input = rememberEditableText(name)
        BasicTextField(
            value = input.valueFor(name),
            onValueChange = {
                input.fieldValue = it
                if (it.text != name) onChange(it.text)
            },
            singleLine = true,
            textStyle = style.copy(color = color),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                focusManager.clearFocus()
                keyboard?.hide()
            }),
            modifier = modifier.fillMaxWidth().padding(vertical = 8.dp)
                .focusRequester(requester).then(input.focusModifier(name) { editing = false })
        )
        LaunchedEffect(Unit) {
            requester.requestFocus()
            keyboard?.show()
        }
    } else {
        Text(
            text = name.ifBlank { hint },
            modifier = modifier.then(if (textOnlyTap) Modifier else Modifier.fillMaxWidth())
                .clickable(enabled = enabled) {
                    editing = true
                }.padding(vertical = if (textOnlyTap) 0.dp else 8.dp),
            color = if (name.isBlank()) placeholder else color,
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Preview(showBackground = true, name = "Training Edit Screen")
@Composable
fun TrainingEditScreenPreview() {
    StretchingTheme {
        val sampleExercises = listOf(
            ExerciseWidgetState(
                id = 1,
                title = "Neck Rolls",
                selectedTimeSeconds = 30,
                customTimeSeconds = 30f,
                isTimelessExercise = false,
                breakTimeSeconds = 10,
                accentColor = Color(0xFF4CAF50)
            ),
            ExerciseWidgetState(
                id = 2,
                title = "Shoulder Stretch",
                selectedTimeSeconds = 45,
                customTimeSeconds = 45f,
                isTimelessExercise = false,
                breakTimeSeconds = 15,
                accentColor = Color(0xFF66BB6A)
            ),
            ExerciseWidgetState(
                id = 3,
                title = "Side Bend",
                selectedTimeSeconds = 60,
                customTimeSeconds = 60f,
                isTimelessExercise = true,
                breakTimeSeconds = 0,
                accentColor = Color(0xFF81C784)
            ),
            ExerciseWidgetState(
                id = 4,
                title = "Hamstring Stretch",
                selectedTimeSeconds = 60,
                customTimeSeconds = 60f,
                isTimelessExercise = false,
                breakTimeSeconds = 10,
                accentColor = Color(0xFF4CAF50)
            )
        )

        TrainingEditScreen(
            trainingName = "Upper Body Release",
            exercises = sampleExercises
        )
    }
}
