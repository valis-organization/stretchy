package com.example.stretchy.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import com.example.stretchy.features.history.displayDuration
import com.example.stretchy.database.entity.TrainingCompletion
import com.example.stretchy.features.history.civilDate
import com.example.stretchy.features.history.dateKey
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun MetaTrainingBottomBarScreen(history: List<TrainingCompletion>, today: String) {
    var selectedDate by rememberSaveable { mutableStateOf(today) }
    val month = remember(selectedDate) {
        civilDate(selectedDate).apply { set(Calendar.DAY_OF_MONTH, 1) }
    }
    val completions = remember(history) { history.groupBy { it.localDate } }
    val locale = Locale.getDefault()
    val monthTitle = SimpleDateFormat("MMMM yyyy", locale).apply {
        timeZone = month.timeZone
    }.format(month.time)
    val dayFormat = DateFormat.getDateInstance(DateFormat.FULL, locale).apply {
        timeZone = month.timeZone
    }
    val weekdays = java.text.DateFormatSymbols(locale).shortWeekdays
    val firstDayOfWeek = Calendar.getInstance(locale).firstDayOfWeek
    val leadingDays = (month.get(Calendar.DAY_OF_WEEK) - firstDayOfWeek + 7) % 7
    val dates = remember(month, leadingDays) {
        List(leadingDays) { null } + (1..month.getActualMaximum(Calendar.DAY_OF_MONTH)).map { day ->
            civilDate(month.dateKey()).apply { set(Calendar.DAY_OF_MONTH, day) }
        }
    }
    val changeMonth: (Int) -> Unit = { amount ->
        selectedDate = civilDate(month.dateKey()).apply { add(Calendar.MONTH, amount) }.dateKey()
    }

    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    ) {
        item {
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { changeMonth(-1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month")
                        }
                        Text(monthTitle, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        IconButton(onClick = { changeMonth(1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month")
                        }
                    }
                    Row(Modifier.fillMaxWidth()) {
                        repeat(7) { index ->
                            Text(
                                weekdays[(firstDayOfWeek - 1 + index) % 7 + 1],
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.labelMedium,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                    dates.chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth()) {
                            repeat(7) { index ->
                                val date = week.getOrNull(index)
                                if (date == null) Spacer(Modifier.weight(1f))
                                else {
                                    val key = date.dateKey()
                                    val hasCompletion = key in completions
                                    val isSelected = selectedDate == key
                                    val primary = MaterialTheme.colorScheme.primary
                                    val foreground = if (isSelected) MaterialTheme.colorScheme.onPrimary else primary
                                    val description = dayFormat.format(date.time) + when {
                                        hasCompletion -> ", training completed"
                                        else -> ""
                                    }
                                    Column(
                                        Modifier.weight(1f).heightIn(min = 40.dp).clip(CircleShape)
                                            .then(if (isSelected) Modifier.background(primary) else Modifier)
                                            .clickable { selectedDate = key }
                                            .semantics {
                                                contentDescription = description
                                                selected = isSelected
                                            },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            date.get(Calendar.DAY_OF_MONTH).toString(),
                                            color = if (isSelected || key == today) foreground else MaterialTheme.colorScheme.onBackground
                                        )
                                        Box(Modifier.size(5.dp).background(
                                            if (hasCompletion) foreground else androidx.compose.ui.graphics.Color.Transparent,
                                            CircleShape
                                        ))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Text(
                "Exercise history",
                Modifier.padding(top = 20.dp, bottom = 8.dp),
                style = MaterialTheme.typography.titleMedium
            )
        }

        val entries = completions[selectedDate].orEmpty()
        if (entries.isEmpty()) item { Text("No completions on this day.") }
        items(entries, key = { it.playbackId }) { completion ->
            val time = DateFormat.getTimeInstance(DateFormat.SHORT, locale).apply {
                timeZone = TimeZone.getTimeZone(completion.zoneId)
            }.format(Date(completion.completedAtMillis))
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(completion.trainingName, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(time, style = MaterialTheme.typography.bodySmall)
                completion.displayDuration()?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}
