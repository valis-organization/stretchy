package com.example.stretchy.features.createtraining.ui.composable.list

import com.example.stretchy.features.createtraining.ui.data.Exercise
import java.util.UUID


data class ExercisesWithBreaks(
    val listId: Int,
    val exercise: Exercise,
    var nextBreakDuration: Int?,
    var isExpanded: Boolean,
    val isBreakExpanded: Boolean = false,
    val rowKey: String = UUID.randomUUID().toString()
)