package com.example.stretchy.design.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
import com.example.stretchy.ui.screen.ExerciseWidget
import com.example.stretchy.ui.screen.ExerciseBreakPanel
import com.example.stretchy.ui.screen.ExerciseWidgetState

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
    val breakCount = exercises.dropLast(1).count { it.breakTimeSeconds != null }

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
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Exercise Summary
            item {
                Text(
                    text = "$exerciseCount exercises • $breakCount breaks",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }

            // Exercise List
            itemsIndexed(exercises, key = { _, exercise -> exercise.rowKey }) { index, exercise ->
                ExerciseWidget(
                    state = exercise,
                    onStateChange = { onExerciseStateChange(exercise.rowKey, it) },
                    onDelete = { onDeleteExercise(exercise.rowKey) },
                    enabled = !isSaving,
                    numberCircleSize = 18.5.dp,
                    modifier = Modifier.fillMaxWidth()
                )
                if (index < exercises.lastIndex) {
                    ExerciseBreakPanel(exercise, enabled = !isSaving) { onExerciseStateChange(exercise.rowKey, it) }
                }
            }

            // Bottom padding for FAB
            item {
                Spacer(modifier = Modifier.height(80.dp))
            }
        }
    }
}

@Composable
internal fun EditableName(
    name: String,
    hint: String,
    onChange: (String) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium
) {
    var editing by remember { mutableStateOf(false) }
    var hadFocus by remember { mutableStateOf(false) }
    val requester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val color = MaterialTheme.colorScheme.onSurface
    val placeholder = MaterialTheme.colorScheme.onSurfaceVariant
    if (editing && enabled) {
        BasicTextField(
            value = name,
            onValueChange = onChange,
            singleLine = true,
            textStyle = style.copy(color = color),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                focusManager.clearFocus()
                keyboard?.hide()
            }),
            modifier = modifier.fillMaxWidth().focusRequester(requester).onFocusChanged {
                if (it.isFocused) hadFocus = true
                else if (hadFocus) editing = false
            },
            decorationBox = { field ->
                Box {
                    if (name.isBlank()) Text(hint, style = style, color = placeholder)
                    field()
                }
            }
        )
        LaunchedEffect(Unit) {
            requester.requestFocus()
            keyboard?.show()
        }
    } else {
        Text(
            text = name.ifBlank { hint },
            modifier = modifier.fillMaxWidth().clickable(enabled = enabled) {
                hadFocus = false
                editing = true
            }.padding(vertical = 8.dp),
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
                isBreakExpanded = false,
                isExpanded = false,
                accentColor = Color(0xFF4CAF50)
            ),
            ExerciseWidgetState(
                id = 2,
                title = "Shoulder Stretch",
                selectedTimeSeconds = 45,
                customTimeSeconds = 45f,
                isTimelessExercise = false,
                breakTimeSeconds = 15,
                isBreakExpanded = false,
                isExpanded = false,
                accentColor = Color(0xFF66BB6A)
            ),
            ExerciseWidgetState(
                id = 3,
                title = "Side Bend",
                selectedTimeSeconds = 60,
                customTimeSeconds = 60f,
                isTimelessExercise = true,
                breakTimeSeconds = 0,
                isBreakExpanded = false,
                isExpanded = false,
                accentColor = Color(0xFF81C784)
            ),
            ExerciseWidgetState(
                id = 4,
                title = "Hamstring Stretch",
                selectedTimeSeconds = 60,
                customTimeSeconds = 60f,
                isTimelessExercise = false,
                breakTimeSeconds = 10,
                isBreakExpanded = false,
                isExpanded = false,
                accentColor = Color(0xFF4CAF50)
            )
        )

        TrainingEditScreen(
            trainingName = "Upper Body Release",
            exercises = sampleExercises
        )
    }
}
