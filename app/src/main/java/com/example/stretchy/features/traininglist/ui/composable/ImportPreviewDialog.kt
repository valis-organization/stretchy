package com.example.stretchy.features.traininglist.ui.composable

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stretchy.features.datatransport.ImportPreview
import com.example.stretchy.repository.RoutineReplacement
import com.example.stretchy.repository.TrainingWithActivity
import com.example.stretchy.repository.hasCountdown
import com.example.stretchy.database.data.ActivityType

private sealed interface ImportAction {
    data class Append(val name: String) : ImportAction
    data class Replace(val target: TrainingWithActivity) : ImportAction
}

@Composable
internal fun ImportPreviewDialog(
    preview: ImportPreview,
    busy: Boolean,
    onClose: () -> Unit,
    onApply: (List<TrainingWithActivity>, List<RoutineReplacement>, Boolean) -> Unit
) {
    val actions = remember(preview) { mutableStateMapOf<Int, ImportAction>() }
    var selected by remember(preview) { mutableStateOf<Int?>(null) }
    var confirmation by remember(preview) { mutableStateOf<Boolean?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    val index = selected
    val replaceAll = confirmation
    when {
        replaceAll != null -> {
            val replacements = actions.values.filterIsInstance<ImportAction.Replace>()
            val copies = actions.values.count { it is ImportAction.Append }
            AlertDialog(
                onDismissRequest = { if (!busy) confirmation = null },
                title = { Text(if (replaceAll) "Replace all routines?" else "Apply import changes?") },
                text = {
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        if (replaceAll) {
                            item {
                                Text("Remove ${preview.local.size} local routines across both categories and import ${preview.imported.size} routines. Past workouts stay in history.")
                            }
                        } else {
                            item { Text("Append $copies and replace ${replacements.size}.") }
                            replacements.forEach { replacement -> item { Text(replacement.target.name) } }
                        }
                    }
                },
                dismissButton = { TextButton(enabled = !busy, onClick = { confirmation = null }) { Text("Back") } },
                confirmButton = {
                    TextButton(enabled = !busy, onClick = {
                        val entries = actions.toSortedMap()
                        val appended = entries.mapNotNull { (position, action) ->
                            (action as? ImportAction.Append)?.let {
                                val routine = preview.imported[position]
                                TrainingWithActivity(it.name, routine.trainingType, routine.finished, routine.activities)
                            }
                        }
                        val replaced = entries.mapNotNull { (position, action) ->
                            (action as? ImportAction.Replace)?.let { RoutineReplacement(it.target, preview.imported[position]) }
                        }
                        onApply(appended, replaced, replaceAll)
                    }) { Text(if (busy) "Saving…" else if (replaceAll) "Replace All" else "Apply") }
                }
            )
        }
        index != null -> {
            val routine = preview.imported[index]
            val candidates = preview.local.filter { local ->
                local.trainingType == routine.trainingType && actions.none { (position, action) ->
                    position != index && action is ImportAction.Replace && action.target.id == local.id
                }
            }
            ImportRoutineDetails(routine, candidates, actions[index], onBack = { selected = null }) { action ->
                if (action == null) actions.remove(index) else actions[index] = action
                selected = null
            }
        }
        else -> AlertDialog(
            onDismissRequest = onClose,
            title = {
                Row {
                    Text("Import routines", Modifier.weight(1f))
                    Box {
                        TextButton(enabled = preview.imported.isNotEmpty(), onClick = { menuOpen = true }) { Text("More") }
                        DropdownMenu(menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(text = { Text("Replace All") }, onClick = {
                                menuOpen = false
                                confirmation = true
                            })
                        }
                    }
                }
            },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    if (preview.imported.isEmpty()) item { Text("This file contains no routines.") }
                    itemsIndexed(preview.imported) { position, routine ->
                        val status = when (val action = actions[position]) {
                            is ImportAction.Append -> "Append as ${action.name}"
                            is ImportAction.Replace -> "Replace ${action.target.name}"
                            null -> "Skipped"
                        }
                        TextButton(onClick = { selected = position }) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(routine.name.ifBlank { "Untitled routine" })
                                Text("${routine.summary()} · $status")
                            }
                        }
                    }
                }
            },
            dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
            confirmButton = {
                TextButton(enabled = actions.isNotEmpty(), onClick = { confirmation = false }) { Text("Apply changes") }
            }
        )
    }
}

@Composable
private fun ImportRoutineDetails(
    routine: TrainingWithActivity,
    candidates: List<TrainingWithActivity>,
    action: ImportAction?,
    onBack: () -> Unit,
    onAction: (ImportAction?) -> Unit
) {
    var name by remember { mutableStateOf((action as? ImportAction.Append)?.name ?: "${routine.name} (imported)") }
    var target by remember {
        mutableStateOf((action as? ImportAction.Replace)?.target ?: candidates.singleOrNull {
            it.name.trim().equals(routine.name.trim(), ignoreCase = true)
        })
    }
    var choosing by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onBack,
        title = { Text(routine.name.ifBlank { "Untitled routine" }) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedTextField(name, { name = it }, label = { Text("Name for appended copy") }, singleLine = true)
                }
                item {
                    if (candidates.isEmpty()) Text("No local routine available in this category.")
                    else TextButton(onClick = { choosing = !choosing }) {
                        Text(if (choosing) "Hide local routines" else "Choose local routine")
                    }
                }
                if (choosing) itemsIndexed(candidates) { _, candidate ->
                    TextButton(onClick = { target = candidate; choosing = false }) {
                        Text("${candidate.name} · ${candidate.activities.size} steps · #${candidate.id}")
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Imported\n${routine.summary()}", Modifier.weight(1f))
                        Text(target?.let { "Local: ${it.name}\n${it.summary()}" } ?: "Local: none selected", Modifier.weight(1f))
                    }
                }
                items(maxOf(routine.activities.size, target?.activities?.size ?: 0)) { position ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(routine.stepText(position), Modifier.weight(1f))
                        Text(target?.stepText(position) ?: "—", Modifier.weight(1f))
                    }
                }
                if (action != null) item { TextButton(onClick = { onAction(null) }) { Text("Clear action") } }
            }
        },
        dismissButton = { TextButton(onClick = onBack) { Text("Back") } },
        confirmButton = {
            Row {
                TextButton(enabled = name.isNotBlank(), onClick = { onAction(ImportAction.Append(name.trim())) }) { Text("Append") }
                TextButton(enabled = target != null, onClick = { target?.let { onAction(ImportAction.Replace(it)) } }) { Text("Replace") }
            }
        }
    )
}

private fun TrainingWithActivity.summary(): String =
    "${trainingType.name.lowercase().replaceFirstChar { it.uppercase() }} · ${if (finished) "Ready" else "Draft"}"

private fun TrainingWithActivity.stepText(position: Int): String =
    activities.getOrNull(position)?.let { step ->
        val label = when (step.activityType) {
            ActivityType.BREAK -> "Break"
            ActivityType.STRETCH -> "${step.name} (stretch)"
            else -> "${step.name} (exercise)"
        }
        "${position + 1}. $label · ${if (step.hasCountdown) "${step.duration}s" else "Untimed"}"
    } ?: "—"
