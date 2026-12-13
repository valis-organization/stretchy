package com.example.stretchy.ui.screen
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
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
import com.example.stretchy.design.components.LocalDesignColors
import com.example.stretchy.design.components.StretchingTheme
import com.example.stretchy.design.components.EditableName
import com.example.stretchy.design.components.SwipeToDelete

private val timeChipSpacing = 6.dp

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
    enabled: Boolean = true
) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(timeChipSpacing),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                availableTimes.forEach { time ->
                    TimeChip(
                        isSelected = if (showTimelessOption) {
                            time == selectedTime.toInt() && !isTimeless
                        } else {
                            time == selectedTime.toInt()
                        },
                        onClick = {
                            onTimeSelected(time)
                        },
                        time = time,
                        enabled = enabled
                    )
                }

                // Show timeless button only for exercise time (not break time)
                if (showTimelessOption && onTimelessToggle != null) {
                    TimeChip(
                        isSelected = isTimeless,
                        onClick = onTimelessToggle,
                        isIcon = true,
                        enabled = enabled
                    )
                }
            }
        }

        // Only show slider if not timeless (for exercise) or always show (for break)
        if (!showTimelessOption || !isTimeless) {
            DurationSlider(selectedTime, onCustomTimeChanged, accentColor, enabled)
        }

        Spacer(modifier = Modifier.height(2.dp))
    }
}

@Composable
private fun DurationSlider(
    seconds: Float,
    onValueChange: (Float) -> Unit,
    accentColor: Color,
    enabled: Boolean
) {
    Slider(
        value = seconds.coerceIn(1f, 120f),
        enabled = enabled,
        onValueChange = onValueChange,
        valueRange = 1f..120f,
        modifier = Modifier.fillMaxWidth().height(32.dp),
        colors = SliderDefaults.colors(
            thumbColor = accentColor,
            activeTrackColor = accentColor,
            inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    )
}

@Composable
fun ExerciseWidget(
    state: ExerciseWidgetState,
    onStateChange: (ExerciseWidgetState) -> Unit,
    modifier: Modifier = Modifier,
    numberCircleSize: Dp = 18.5.dp,
    onDelete: (() -> Unit)? = null,
    enabled: Boolean = true,
    expanded: Boolean = false,
    onToggle: () -> Unit = {}
) {
    val shape = RoundedCornerShape(12.dp)
    val card: @Composable (Modifier) -> Unit = { cardModifier ->
        Card(
            modifier = cardModifier,
            shape = shape,
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            Column(
                Modifier.animateContentSize()
            ) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 40.dp)
                        .clickable(enabled = enabled, onClickLabel = "Exercise time settings", onClick = onToggle)
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(numberCircleSize)
                            .background(state.accentColor.copy(alpha = 0.14f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(state.id.toString(), fontSize = 10.sp, lineHeight = 10.sp, maxLines = 1)
                    }
                    Box(Modifier.weight(1f)) {
                        EditableName(
                            state.title, "Exercise ${state.id}",
                            onChange = { onStateChange(state.copy(title = it)) },
                            enabled = enabled,
                            style = MaterialTheme.typography.bodyMedium,
                            textOnlyTap = true
                        )
                    }
                    Row(
                        Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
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
                if (expanded) {
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 12.dp)) {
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
    }
    if (onDelete == null) card(modifier)
    else SwipeToDelete(shape, "Delete exercise", onDelete, modifier.shadow(3.dp, shape), enabled, card)
}

@Composable
internal fun ExerciseBreakPanel(
    state: ExerciseWidgetState,
    expanded: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    onStateChange: (ExerciseWidgetState) -> Unit,
    cardModifier: Modifier = Modifier
) {
    val duration = state.breakTimeSeconds
    val breakAccent = LocalDesignColors.current.breakAccent
    Column(
        Modifier.fillMaxWidth().animateContentSize().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (expanded) {
            Card(
                modifier = Modifier.fillMaxWidth().then(cardModifier),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text("Edit Break", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(timeChipSpacing),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(timeChipSpacing)
                        ) {
                            state.availableBreakTimes.forEach { time ->
                                TimeChip(
                                    isSelected = duration == time,
                                    onClick = { onStateChange(state.copy(breakTimeSeconds = time)) },
                                    selectedBackground = breakAccent,
                                    enabled = enabled,
                                    time = time,
                                    selectable = true
                                )
                            }
                        }
                        TimeChip(
                            isSelected = duration == null,
                            onClick = { onStateChange(state.copy(breakTimeSeconds = null)) },
                            selectedBackground = breakAccent,
                            enabled = enabled,
                            selectable = true,
                            icon = { BreakCup(true, it, "No break", iconSize = 16.dp) }
                        )
                    }
                    DurationSlider(
                        seconds = duration?.toFloat() ?: 1f,
                        onValueChange = { onStateChange(state.copy(breakTimeSeconds = it.toInt())) },
                        accentColor = breakAccent,
                        enabled = enabled
                    )
                    Spacer(Modifier.height(2.dp))
                }
            }
        } else {
            Row(
                Modifier.clickable(enabled = enabled, onClickLabel = "Break settings", role = Role.Button) {
                    onToggle()
                }.padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BreakCup(duration == null, breakAccent, when (duration) {
                    null -> "No break"
                    0 -> "Break, resume manually"
                    else -> "Timed break"
                })
                when {
                    duration == 0 -> Text("Manual", color = breakAccent, style = MaterialTheme.typography.labelMedium)
                    duration != null -> Text("${duration}s", color = breakAccent, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun BreakCup(
    crossedOut: Boolean,
    tint: Color,
    description: String,
    iconSize: Dp = 18.dp
) {
    Box {
        Icon(Icons.Default.LocalCafe, description, Modifier.size(iconSize), tint = tint)
        if (crossedOut) {
            Canvas(Modifier.matchParentSize()) {
                drawLine(tint, Offset(0f, size.height), Offset(size.width, 0f), 1.5.dp.toPx())
            }
        }
    }
}

@Composable
private fun TimeChip(
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    time: Int? = null,
    isIcon: Boolean = false,
    enabled: Boolean = true,
    selectable: Boolean = false,
    selectedBackground: Color? = null,
    icon: (@Composable (Color) -> Unit)? = null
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

    val bg = if (isSelected) selectedBackground ?: darkerPrimary else MaterialTheme.colorScheme.surfaceVariant
    val contentColor = if (isSelected) {
        if (bg.luminance() < 0.5f) Color.White else Color.Black
    } else MaterialTheme.colorScheme.onSurfaceVariant
    val interaction = if (selectable) {
        Modifier.selectable(isSelected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
    } else {
        Modifier.clickable(enabled = enabled, onClick = onClick)
    }

    Box(modifier = modifier.then(interaction), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .height(24.dp)
                .defaultMinSize(minWidth = 36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(bg)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            if (icon != null) {
                icon(contentColor)
            } else if (isIcon) {
                Icon(
                    imageVector = Icons.Default.AllInclusive,
                    contentDescription = "Timeless",
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Text(
                    text = "${time}s",
                    fontSize = 10.sp,
                    maxLines = 1,
                    color = contentColor
                )
            }
        }
    }
}

@Composable
fun EditActivityScreen(modifier: Modifier = Modifier) {
    var exercises by remember {
        mutableStateOf(
            listOf(
                ExerciseWidgetState(id = 1, title = "Neck Rolls", selectedTimeSeconds = 30, customTimeSeconds = 30f, isTimelessExercise = false, breakTimeSeconds = 10, accentColor = Color(0xFF4CAF50)),
                ExerciseWidgetState(id = 2, title = "Shoulder Stretch", selectedTimeSeconds = 60, customTimeSeconds = 60f, isTimelessExercise = false, breakTimeSeconds = 15, accentColor = Color(0xFF66BB6A)),
                ExerciseWidgetState(id = 3, title = "Deep Breathing", selectedTimeSeconds = 45, customTimeSeconds = 45f, isTimelessExercise = true, breakTimeSeconds = 5, accentColor = Color(0xFF81C784))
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
