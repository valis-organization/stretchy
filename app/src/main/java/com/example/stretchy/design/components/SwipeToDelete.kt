package com.example.stretchy.design.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun SwipeToDelete(
    shape: Shape,
    deleteLabel: String,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable (Modifier) -> Unit
) {
    val requestDelete by rememberUpdatedState(onDelete)
    var drag by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val settledOffset by animateFloatAsState(drag, label = "card offset")
    val offset = if (dragging) drag else settledOffset

    Box(
        modifier.fillMaxWidth().clip(shape).pointerInput(enabled) {
            if (!enabled) return@pointerInput
            detectHorizontalDragGestures(
                onDragStart = { dragging = true },
                onDragCancel = {
                    drag = 0f
                    dragging = false
                },
                onDragEnd = {
                    val crossedThreshold = abs(drag) >= size.width * 0.3f
                    drag = 0f
                    dragging = false
                    if (crossedThreshold) requestDelete()
                }
            ) { change, amount ->
                change.consume()
                drag = (drag + amount).coerceIn(-size.width.toFloat(), size.width.toFloat())
            }
        }
    ) {
        if (offset != 0f) {
            Box(
                Modifier.matchParentSize().background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 16.dp),
                contentAlignment = if (offset > 0) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight
            ) {
                Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
        content(
            Modifier.fillMaxWidth().absoluteOffset { IntOffset(offset.roundToInt(), 0) }
                .semantics {
                    if (enabled) customActions = listOf(CustomAccessibilityAction(deleteLabel) {
                        requestDelete()
                        true
                    })
                }
        )
    }
}
