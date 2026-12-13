package com.example.stretchy.ui.screen
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import com.example.stretchy.design.components.StretchingTheme
import com.example.stretchy.design.components.EditableName
import com.example.stretchy.design.components.SwipeToDelete

// Compact exercise widget state
data class ExerciseWidgetState(
    val id: Int,
    val title: String,
    val selectedTimeSeconds: Int = 30,
    val availableTimes: List<Int> = listOf(1, 30, 45, 60, 90),
    val customTimeSeconds: Float = 30f,
    val isTimelessExercise: Boolean = false,
    val breakTimeSeconds: Int? = null,
    val availableBreakTimes: List<Int> = listOf(5, 10, 15, 30, 60),
    val isBreakExpanded: Boolean = false,
    val isExpanded: Boolean = false,
    val accentColor: Color = Color(0xFF4CAF50),
    val rowKey: String = id.toString()
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimeSelectionWidget(
    availableTimes: List<Int>,
    selectedTime: Float,
    onTimeSelected: (Int) -> Unit,
    onCustomTimeChanged: (Float) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier,
    showTimelessOption: Boolean = false,
    isTimeless: Boolean = false,
    onTimelessToggle: (() -> Unit)? = null,
    enabled: Boolean = true,
    trailing: @Composable () -> Unit = {}
) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                availableTimes.forEach { time ->
                    TimeButton(
                        isSelected = if (showTimelessOption) {
                            time == selectedTime.toInt() && !isTimeless
                        } else {
                            time == selectedTime.toInt()
                        },
                        onClick = {
                            onTimeSelected(time)
                        },
                        modifier = Modifier
                            .height(24.dp)
                            .defaultMinSize(minWidth = 36.dp),
                        time = time,
                        enabled = enabled
                    )
                }

                // Show timeless button only for exercise time (not break time)
                if (showTimelessOption && onTimelessToggle != null) {
                    TimeButton(
                        isSelected = isTimeless,
                        onClick = onTimelessToggle,
                        modifier = Modifier
                            .height(24.dp)
                            .defaultMinSize(minWidth = 36.dp),
                        isIcon = true,
                        enabled = enabled
                    )
                }
            }
            trailing()
        }

        // Only show slider if not timeless (for exercise) or always show (for break)
        if (!showTimelessOption || !isTimeless) {
            Column {
                Slider(
                    value = selectedTime.coerceIn(1f, 120f),
                    enabled = enabled,
                    onValueChange = onCustomTimeChanged,
                    valueRange = 1f..120f,
                    modifier = Modifier.fillMaxWidth().height(32.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = accentColor,
                        activeTrackColor = accentColor,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))
    }
}

@Composable
fun ExerciseWidget(
    state: ExerciseWidgetState,
    onStateChange: (ExerciseWidgetState) -> Unit,
    modifier: Modifier = Modifier,
    numberCircleSize: Dp = 18.5.dp,
    onDelete: (() -> Unit)? = null,
    enabled: Boolean = true
) {
    val shape = RoundedCornerShape(12.dp)
    val card: @Composable (Modifier) -> Unit = { cardModifier ->
        Card(
            modifier = cardModifier,
            shape = shape,
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            Column(
                Modifier.animateContentSize().padding(horizontal = 10.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 40.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(numberCircleSize)
                            .background(state.accentColor.copy(alpha = 0.14f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(state.id.toString(), fontSize = 10.sp, maxLines = 1)
                    }
                    EditableName(
                        state.title, "Exercise ${state.id}",
                        onChange = { onStateChange(state.copy(title = it)) },
                        enabled = enabled,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(
                        Modifier.clickable(enabled = enabled, onClickLabel = "Exercise time settings") {
                            onStateChange(state.copy(isExpanded = !state.isExpanded))
                        }.padding(vertical = 10.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.isTimelessExercise) {
                            Icon(Icons.Default.AllInclusive, "No countdown", Modifier.size(18.dp))
                        } else {
                            Icon(Icons.Default.AccessTime, null, Modifier.size(16.dp))
                            Text("${state.selectedTimeSeconds}s", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (state.isExpanded) {
                    TimeSelectionWidget(
                        availableTimes = state.availableTimes,
                        selectedTime = state.customTimeSeconds.takeIf { it > 0 } ?: 30f,
                        onTimeSelected = { time ->
                            onStateChange(state.copy(
                                selectedTimeSeconds = time,
                                customTimeSeconds = time.toFloat(),
                                isTimelessExercise = false
                            ))
                        },
                        onCustomTimeChanged = { time ->
                            onStateChange(state.copy(customTimeSeconds = time, selectedTimeSeconds = time.toInt()))
                        },
                        accentColor = state.accentColor,
                        showTimelessOption = true,
                        isTimeless = state.isTimelessExercise,
                        enabled = enabled,
                        onTimelessToggle = {
                            onStateChange(state.copy(
                                isTimelessExercise = !state.isTimelessExercise,
                                selectedTimeSeconds = state.selectedTimeSeconds.takeIf { it > 0 } ?: 30
                            ))
                        }
                    )
                }
            }
        }
    }
    if (onDelete == null) card(modifier)
    else SwipeToDelete(shape, "Delete exercise", onDelete, modifier.shadow(3.dp, shape), enabled, card)
}

@Composable
internal fun ExerciseBreakPanel(
    state: ExerciseWidgetState,
    enabled: Boolean = true,
    onStateChange: (ExerciseWidgetState) -> Unit
) {
    val duration = state.breakTimeSeconds
    val blue = Color(0xFF1976D2)
    Column(
        Modifier.fillMaxWidth().animateContentSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (!state.isBreakExpanded) Row(
            Modifier.clickable(enabled = enabled, onClickLabel = "Break settings", role = Role.Button) {
                onStateChange(state.copy(isBreakExpanded = !state.isBreakExpanded))
            }.padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BreakCup(duration == null, blue, when (duration) {
                null -> "No break"
                0 -> "Break, resume manually"
                else -> "Timed break"
            })
            when {
                duration == 0 -> Icon(Icons.Default.TouchApp, null, Modifier.size(13.dp), tint = blue)
                duration != null -> Text("${duration}s", color = blue, style = MaterialTheme.typography.labelMedium)
            }
        }
        if (state.isBreakExpanded) {
            TimeSelectionWidget(
                availableTimes = state.availableBreakTimes,
                selectedTime = duration?.toFloat() ?: 0f,
                onTimeSelected = { onStateChange(state.copy(breakTimeSeconds = it)) },
                onCustomTimeChanged = { onStateChange(state.copy(breakTimeSeconds = it.toInt())) },
                accentColor = blue,
                enabled = enabled,
                trailing = {
                    Box(Modifier.clickable(enabled = enabled, role = Role.Button) {
                        onStateChange(state.copy(breakTimeSeconds = null))
                    }.padding(horizontal = 6.dp, vertical = 3.dp)) {
                        BreakCup(true, blue, "Remove break")
                    }
                    IconButton(
                        onClick = { onStateChange(state.copy(isBreakExpanded = false)) },
                        enabled = enabled,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Default.AccessTime, "Close break settings", Modifier.size(16.dp))
                    }
                }
            )
        }
    }
}

@Composable
private fun BreakCup(crossedOut: Boolean, tint: Color, description: String) {
    Box {
        Icon(Icons.Default.LocalCafe, description, Modifier.size(18.dp), tint = tint)
        if (crossedOut) {
            Canvas(Modifier.matchParentSize()) {
                drawLine(tint, Offset(0f, size.height), Offset(size.width, 0f), 1.5.dp.toPx())
            }
        }
    }
}

@Composable
private fun TimeButton(
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    time: Int? = null,
    isIcon: Boolean = false,
    enabled: Boolean = true
) {
    // slightly darker primary for stronger selected visual
    val primary = MaterialTheme.colorScheme.primary
    val darken = 0.78f
    val darkerPrimary = Color(
        (primary.red * darken).coerceIn(0f, 1f),
        (primary.green * darken).coerceIn(0f, 1f),
        (primary.blue * darken).coerceIn(0f, 1f),
        primary.alpha
    )

    val bg = if (isSelected) darkerPrimary else MaterialTheme.colorScheme.surfaceVariant
    val contentColor = if (isSelected) {
        if (bg.luminance() < 0.5f) Color.White else Color.Black
    } else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .height(24.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp), // only horizontal padding; vertical centering via fixed height
        contentAlignment = Alignment.Center
    ) {
        if (isIcon) {
            Icon(
                imageVector = Icons.Default.AllInclusive,
                contentDescription = "Timeless",
                tint = contentColor,
                modifier = Modifier.size(16.dp).align(Alignment.Center)
            )
        } else {
            Text(
                text = "${time}s",
                fontSize = 10.sp,
                maxLines = 1,
                color = contentColor,
                modifier = Modifier.align(Alignment.Center),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
fun EditActivityScreen(modifier: Modifier = Modifier) {
    var exercises by remember {
        mutableStateOf(
            listOf(
                ExerciseWidgetState(id = 1, title = "Neck Rolls", selectedTimeSeconds = 30, customTimeSeconds = 30f, isTimelessExercise = false, breakTimeSeconds = 10, isBreakExpanded = false, isExpanded = false, accentColor = Color(0xFF4CAF50)),
                ExerciseWidgetState(id = 2, title = "Shoulder Stretch", selectedTimeSeconds = 60, customTimeSeconds = 60f, isTimelessExercise = false, breakTimeSeconds = 15, isBreakExpanded = false, isExpanded = true, accentColor = Color(0xFF66BB6A)),
                ExerciseWidgetState(id = 3, title = "Deep Breathing", selectedTimeSeconds = 45, customTimeSeconds = 45f, isTimelessExercise = true, breakTimeSeconds = 5, isBreakExpanded = true, isExpanded = false, accentColor = Color(0xFF81C784))
            )
        )
    }
    Column(modifier = modifier.wrapContentWidth().wrapContentHeight().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        exercises.forEachIndexed { i, ex ->
            Box(modifier = Modifier.wrapContentWidth().wrapContentHeight(), contentAlignment = Alignment.Center) {
                ExerciseWidget(state = ex, onStateChange = { new -> exercises = exercises.toMutableList().apply { this[i] = new } }, numberCircleSize = 18.5.dp)
            }
        }
    }
}

@Preview(showBackground = true, name = "List of Widgets")
@Composable
fun EditActivityListPreview() {
    // Use app theme so primaryContainer/onPrimaryContainer are picked from DesignTheme
    StretchingTheme {
        // Constrain preview width and allow height to wrap content so it looks compact
        Box(modifier = Modifier.width(340.dp).wrapContentHeight()) {
            EditActivityScreen(modifier = Modifier.width(340.dp).wrapContentHeight())
        }
    }
}
