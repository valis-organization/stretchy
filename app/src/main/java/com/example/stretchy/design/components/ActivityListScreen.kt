package com.example.stretchy.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.stretchy.R
import com.example.stretchy.database.data.TrainingType
import com.example.stretchy.features.traininglist.ui.composable.Menu
import com.example.stretchy.features.traininglist.ui.data.Training

data class ActivityItem(
    val id: String, // training ID
    val title: String,
    val sets: Int, // numberOfExercises from Training
    val minutes: Int, // timeInSeconds converted to minutes from Training
    val isDraft: Boolean = false
)

// Extension function to convert Training to ActivityItem
fun Training.toActivityItem(): ActivityItem {
    return ActivityItem(
        id = id,
        title = name,
        sets = numberOfExercises,
        minutes = timeInSeconds / 60, // convert seconds to minutes
        isDraft = !finished
    )
}

@Composable
fun ActivityListScreen(
    activities: List<ActivityItem>,
    trainingType: TrainingType,
    modifier: Modifier = Modifier,
    onAdd: () -> Unit = {},
    onActivityClick: (ActivityItem) -> Unit = {},
    onActivityEdit: (ActivityItem) -> Unit = {},
    onActivityCopy: (ActivityItem) -> Unit = {},
    onActivityDelete: (ActivityItem) -> Unit = {},
    onExportClick: () -> Unit = {},
    onImportClick: () -> Unit = {},
    onPerformExport: () -> Unit = {},
    onPerformImport: suspend () -> Unit = {},
    mostUsed: List<ActivityItem> = emptyList(),
    stretchStreak: Int = 0
) {
    ActivityListContent(
        activities = activities,
        modifier = modifier,
        trainingType = trainingType,
        onAdd = onAdd,
        onActivityClick = onActivityClick,
        onActivityEdit = onActivityEdit,
        onActivityCopy = onActivityCopy,
        onActivityDelete = onActivityDelete,
        onExportClick = onExportClick,
        onImportClick = onImportClick,
        onPerformExport = onPerformExport,
        onPerformImport = onPerformImport,
        mostUsed = mostUsed,
        stretchStreak = stretchStreak
    )
}

@Composable
private fun SectionHeader(
    title: String,
    trainingType: TrainingType
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        // Circular icon based on training type
        val (backgroundColor, iconColor) = when (trainingType) {
            TrainingType.STRETCH -> Pair(Color(0xFF4CAF50), Color.White) // Green
            TrainingType.BODYWEIGHT -> Pair(Color(0xFFFF9800), Color.White) // Orange
        }

        Box(
            modifier = Modifier
                .size(32.dp)
                .background(backgroundColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = when (trainingType) {
                    TrainingType.STRETCH -> "S"
                    TrainingType.BODYWEIGHT -> "T"
                },
                color = iconColor,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun ActivityListContent(
    activities: List<ActivityItem>,
    trainingType: TrainingType,
    modifier: Modifier = Modifier,
    onAdd: () -> Unit = {},
    onActivityClick: (ActivityItem) -> Unit = {},
    onActivityEdit: (ActivityItem) -> Unit = {},
    onActivityCopy: (ActivityItem) -> Unit = {},
    onActivityDelete: (ActivityItem) -> Unit = {},
    onExportClick: () -> Unit = {},
    onImportClick: () -> Unit = {},
    onPerformExport: () -> Unit = {},
    onPerformImport: suspend () -> Unit = {},
    mostUsed: List<ActivityItem> = emptyList(),
    stretchStreak: Int = 0
) {
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    activities.find { it.id == deleteId }?.let { target ->
        val name = target.title.ifBlank { "Training name" }
        AlertDialog(
            onDismissRequest = { deleteId = null },
            title = { Text("Delete training") },
            text = { Text("Delete \"$name\"?") },
            confirmButton = {
                TextButton(onClick = {
                    deleteId = null
                    onActivityDelete(target)
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteId = null }) { Text("Cancel") }
            }
        )
    }

    // Define colors based on training type
    val (primaryColor, secondaryColor) = when (trainingType) {
        TrainingType.STRETCH -> Pair(activityListTopTint(trainingType), Color(0xFF66BB6A))
        TrainingType.BODYWEIGHT -> Pair(activityListTopTint(trainingType), Color(0xFFFF5722))
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAdd,
                containerColor = LocalDesignColors.current.floatingButtonBackground,
                contentColor = Color.White,
                shape = CircleShape
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Add")
            }
        }
    ) { paddingValues ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            primaryColor,
                            secondaryColor.copy(alpha = 0.02f)
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                // Custom header with title and import/export icons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(id = R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Menu(
                        onRequestExportPermission = onExportClick,
                        onRequestImportPermission = onImportClick,
                        onPerformExport = onPerformExport,
                        onPerformImport = onPerformImport
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (trainingType == TrainingType.STRETCH) {
                        item {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Whatshot, "Stretch streak in days",
                                    tint = MaterialTheme.colorScheme.primary)
                                Text(stretchStreak.toString(), style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                    if (mostUsed.isNotEmpty()) item {
                        SectionHeader("Most Used", trainingType)
                        mostUsed.forEach { item ->
                            TextButton(onClick = { onActivityClick(item) }) {
                                Text(item.title)
                            }
                        }
                    }

                    // All Trainings/Stretches Section
                    item {
                        SectionHeader(
                            title = when (trainingType) {
                                TrainingType.STRETCH -> "All Stretchings"
                                TrainingType.BODYWEIGHT -> "All Trainings"
                            },
                            trainingType = trainingType
                        )
                    }

                    itemsIndexed(activities, key = { _, item -> item.id }) { index, item ->
                        ActivityCard(
                            title = item.title.ifBlank { "Training name" },
                            setsCount = item.sets,
                            durationMinutes = item.minutes,
                            state = if (item.isDraft) ActivityCardState.Draft else ActivityCardState.Normal,
                            trainingType = trainingType,
                            colorIndex = index,
                            onClick = { onActivityClick(item) },
                            onEdit = { onActivityEdit(item) },
                            onCopy = { onActivityCopy(item) },
                            onDelete = { deleteId = item.id }
                        )
                    }
                    item { Spacer(Modifier.size(80.dp)) }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ActivityListScreenStretchPreviewDark() {
    StretchingTheme(darkTheme = true) {
        val demo = listOf(
            ActivityItem("1", "Upper Body Release", 9, 6),
            ActivityItem("2", "Lower Body Mobility", 9, 8),
            ActivityItem("3", "Complete Neck & Shoulders Relief Program", 6, 4),
            ActivityItem("4", "Yoga Flow Stretch", 6, 10, isDraft = true)
        )
        ActivityListScreen(activities = demo, trainingType = TrainingType.STRETCH)
    }
}

@Preview(showBackground = true)
@Composable
private fun ActivityListScreenBodyweightPreviewDark() {
    TrainingTheme(darkTheme = true) {
        val demo = listOf(
            ActivityItem("1", "Deep Hip Openers", 7, 12),
            ActivityItem("2", "Quick Energy Boost", 5, 5),
            ActivityItem("3", "HIIT Workout", 6, 10, isDraft = true),
            ActivityItem("4", "Dynamic Warm-up", 5, 6)
        )
        ActivityListScreen(activities = demo, trainingType = TrainingType.BODYWEIGHT)
    }
}


internal fun activityListTopTint(type: TrainingType): Color = when (type) {
    TrainingType.STRETCH -> Color(0xFF4CAF50)
    TrainingType.BODYWEIGHT -> Color(0xFFFF8A65)
}.copy(alpha = 0.08f)
