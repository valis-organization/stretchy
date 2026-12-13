package com.example.stretchy.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.stretchy.database.data.TrainingType

enum class ActivityCardState { Normal, Draft }

@Composable
fun ActivityCard(
    title: String,
    setsCount: Int,
    durationMinutes: Int,
    modifier: Modifier = Modifier,
    state: ActivityCardState = ActivityCardState.Normal,
    trainingType: TrainingType = TrainingType.STRETCH,
    colorIndex: Int = 0,
    onClick: () -> Unit = {},
    onCopy: () -> Unit = {},
    onEdit: () -> Unit = {},
    onDelete: () -> Unit = {}
) {
    val draft = state == ActivityCardState.Draft
    val accent = when {
        draft -> MaterialTheme.colorScheme.outlineVariant
        trainingType == TrainingType.STRETCH -> if (colorIndex % 2 == 0) Color(0xFF49A99B) else Color(0xFF66A98B)
        else -> if (colorIndex % 2 == 0) Color(0xFFFF8A65) else Color(0xFFFF5722)
    }
    val shape = RoundedCornerShape(14.dp)
    SwipeToDelete(shape, "Delete training", onDelete, modifier) { swipeModifier ->
        Card(
            onClick = onClick,
            modifier = swipeModifier,
            shape = shape,
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            colors = CardDefaults.cardColors(containerColor = if (draft) {
                MaterialTheme.colorScheme.surfaceContainerHighest
            } else MaterialTheme.colorScheme.surface)
        ) {
            Row(Modifier.height(IntrinsicSize.Min)) {
                Box(Modifier.width(4.dp).fillMaxHeight().background(accent))
                Column(Modifier.weight(1f).padding(start = 10.dp, end = 4.dp, bottom = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(title, Modifier.weight(1f, fill = false),
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (draft) {
                                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surface) {
                                    Text("Draft", Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        IconButton(onClick = onEdit, modifier = Modifier.size(width = 44.dp, height = 48.dp)) {
                            Icon(Icons.Default.Edit, "Edit", Modifier.size(15.dp))
                        }
                        IconButton(onClick = onCopy, modifier = Modifier.size(width = 44.dp, height = 48.dp)) {
                            Icon(Icons.Default.ContentCopy, "Copy", Modifier.size(15.dp))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CardMetric(Icons.AutoMirrored.Filled.List, "$setsCount exercises")
                        CardMetric(Icons.Default.AccessTime, "$durationMinutes min")
                    }
                }
            }
        }
    }
}

@Composable
private fun CardMetric(icon: ImageVector, label: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Preview(showBackground = true, widthDp = 300, heightDp = 600)
@Composable
private fun ActivityCardPreview() {
    DesignTheme {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Normal stretch card with active streak
                ActivityCard(
                    title = "Deep Hip Openers",
                    setsCount = 7,
                    durationMinutes = 12,
                    trainingType = TrainingType.STRETCH,
                    colorIndex = 0,
                    modifier = Modifier.fillMaxWidth()
                )

                // Bodyweight card with zero streak
                ActivityCard(
                    title = "Push-up Challenge",
                    setsCount = 5,
                    durationMinutes = 8,
                    trainingType = TrainingType.BODYWEIGHT,
                    colorIndex = 1,
                    modifier = Modifier.fillMaxWidth()
                )

                // Draft card with long title
                ActivityCard(
                    title = "Advanced Full Body Stretching Routine for Better Flexibility and Mobility",
                    setsCount = 12,
                    durationMinutes = 25,
                    state = ActivityCardState.Draft,
                    trainingType = TrainingType.STRETCH,
                    colorIndex = 0,
                    modifier = Modifier.fillMaxWidth()
                )

                // Short title with high streak
                ActivityCard(
                    title = "Quick",
                    setsCount = 3,
                    durationMinutes = 5,
                    trainingType = TrainingType.BODYWEIGHT,
                    colorIndex = 0,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 280, heightDp = 140, name = "Compact Card")
@Composable
private fun ActivityCardCompactPreview() {
    DesignTheme {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            ActivityCard(
                title = "Compact View",
                setsCount = 4,
                durationMinutes = 7,
                trainingType = TrainingType.STRETCH,
                colorIndex = 1,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

