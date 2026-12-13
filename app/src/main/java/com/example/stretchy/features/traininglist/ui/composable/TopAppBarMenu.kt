package com.example.stretchy.features.traininglist.ui.composable

import androidx.compose.foundation.layout.Box
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.example.stretchy.R

@Composable
fun Menu(onExportClick: () -> Unit, onImportClick: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Filled.MoreVert, stringResource(R.string.desc_menu_icon), tint = Color.Black)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(onClick = { expanded = false
                onImportClick() }) {
                Text(stringResource(R.string.import_trainings))
            }
            DropdownMenuItem(onClick = { expanded = false
                onExportClick() }) {
                Text(stringResource(R.string.export_trainings))
            }
        }
    }
}
