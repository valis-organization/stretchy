package com.example.stretchy.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

private class TextFocus {
    var active: EditableText? = null
}

private val LocalTextFocus = compositionLocalOf<TextFocus?> { null }

@Composable
internal fun OutsideTextTapHandler(content: @Composable () -> Unit) {
    val registry = remember { TextFocus() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    CompositionLocalProvider(LocalTextFocus provides registry) {
        Box(Modifier.fillMaxSize().pointerInput(registry, focusManager, keyboard) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val field = registry.active
                val bounds = field?.coordinates?.takeIf { it.isAttached }?.boundsInRoot()
                if (bounds != null && !bounds.contains(down.position)) {
                    var isTap = true
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        isTap = isTap && (change.position - down.position).getDistance() <= viewConfiguration.touchSlop
                        if (!change.pressed && isTap && registry.active === field) {
                            focusManager.clearFocus()
                            keyboard?.hide()
                        }
                    } while (change.pressed)
                }
            }
        }) { content() }
    }
}

internal class EditableText(initialText: String) {
    var fieldValue by mutableStateOf(TextFieldValue(initialText, TextRange(initialText.length)))
    var focused by mutableStateOf(false)
    var coordinates: LayoutCoordinates? = null
}

@Composable
internal fun rememberEditableText(text: String): EditableText = remember { EditableText(text) }

internal fun EditableText.valueFor(text: String): TextFieldValue =
    if (fieldValue.text == text) fieldValue else TextFieldValue(text, TextRange(text.length))

@Composable
internal fun EditableText.focusModifier(text: String, onBlur: () -> Unit = {}): Modifier {
    val registry = LocalTextFocus.current
    val currentText by rememberUpdatedState(text)
    val blur by rememberUpdatedState(onBlur)
    DisposableEffect(registry, this) {
        onDispose { if (registry?.active === this@focusModifier) registry.active = null }
    }
    return Modifier.onGloballyPositioned { coordinates = it }.onFocusChanged {
        if (it.isFocused && !focused) {
            fieldValue = TextFieldValue(currentText, TextRange(currentText.length))
            registry?.active = this
        } else if (!it.isFocused && focused) {
            if (registry?.active === this) registry.active = null
            blur()
        }
        focused = it.isFocused
    }
}
