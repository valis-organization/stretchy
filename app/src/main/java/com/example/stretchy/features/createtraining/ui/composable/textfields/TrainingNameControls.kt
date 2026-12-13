package com.example.stretchy.features.createtraining.ui.composable.buttons

import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import com.example.stretchy.ui.focusModifier
import com.example.stretchy.ui.rememberEditableText
import com.example.stretchy.ui.valueFor
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Text
import androidx.compose.material.TextField
import androidx.compose.material.TextFieldDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.stretchy.R
import com.example.stretchy.features.createtraining.ui.CreateOrEditTrainingViewModel

@Composable
fun TrainingName(viewModel: CreateOrEditTrainingViewModel, initialTrainingName: String) {
    var trainingName by remember { mutableStateOf(initialTrainingName) }

    val input = rememberEditableText(trainingName)
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    TextField(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(start = 16.dp, end = 16.dp).then(input.focusModifier(trainingName)),
        colors = TextFieldDefaults.textFieldColors(
            backgroundColor = Color.White
        ),
        label = { if (!input.focused || trainingName.isNotBlank()) Text(stringResource(id = R.string.training_name)) },
        value = input.valueFor(trainingName),
        textStyle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = {
            focusManager.clearFocus()
            keyboard?.hide()
        }),
        onValueChange = {
            input.fieldValue = it
            if (trainingName != it.text) {
                trainingName = it.text
                viewModel.setTrainingName(it.text)
            }
        }
    )
}