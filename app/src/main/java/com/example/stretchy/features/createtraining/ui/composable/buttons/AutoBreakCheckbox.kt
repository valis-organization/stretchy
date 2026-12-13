package com.example.stretchy.features.createtraining.ui.composable.buttons

import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import com.example.stretchy.ui.focusModifier
import com.example.stretchy.ui.rememberEditableText
import com.example.stretchy.ui.valueFor
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.Checkbox
import androidx.compose.material.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.text.isDigitsOnly
import com.example.stretchy.R
import com.example.stretchy.features.createtraining.ui.CreateOrEditTrainingViewModel

@Composable
fun AutoBreakCheckbox(viewModel: CreateOrEditTrainingViewModel) {
    var isAutoBreakChecked by remember { mutableStateOf(true) }
    var autoBreakDuration by remember { mutableStateOf("${viewModel.getAutoBreakDuration()}") }
    val input = rememberEditableText(autoBreakDuration)
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            checked = isAutoBreakChecked,
            onCheckedChange = {
                isAutoBreakChecked = it
                if (isAutoBreakChecked) {
                    viewModel.enableAutoBreaks()
                } else {
                    viewModel.disableAutoBreaks()
                }
            },
        )
        Text(
            modifier = Modifier,
            maxLines = 1,
            text = stringResource(id = R.string.append_auto_break),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        BasicTextField(
            modifier = Modifier
                .padding(start = 4.dp)
                .width(32.dp).then(input.focusModifier(autoBreakDuration)),
            value = input.valueFor(autoBreakDuration),
            textStyle = TextStyle(fontSize = 16.sp),
            singleLine = true,
            onValueChange = {
                val text = it.text
                if (text.length <= 3 && text.isDigitsOnly()) {
                    input.fieldValue = it
                    if (autoBreakDuration != text) {
                        autoBreakDuration = text
                        text.toIntOrNull()?.let(viewModel::updateAutoBreakDuration)
                    }
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = {
                focusManager.clearFocus()
                keyboard?.hide()
            })
        )
        Text(
            modifier = Modifier,
            maxLines = 1,
            text = stringResource(id = R.string.secs),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}