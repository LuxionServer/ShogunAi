package app.luxion.shogunai.ui.components

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.text.TextRange

internal class ControlledTextFieldState(val state: TextFieldState, val inputTransformation: InputTransformation)

@Composable
internal fun rememberControlledTextFieldState(value: String, onValueChange: (String) -> Unit): ControlledTextFieldState {
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val controlled = remember {
        ControlledTextFieldState(TextFieldState(value), ForwardEdits { currentOnValueChange(it) })
    }
    val shown = controlled.state.text
    SideEffect { if (!shown.contentEquals(value)) controlled.state.showOnly(value) }
    return controlled
}

private class ForwardEdits(private val onEdit: (String) -> Unit) : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        if (!asCharSequence().contentEquals(originalText)) onEdit(toString())
    }
}

private fun TextFieldState.showOnly(value: String) {
    edit {
        val kept = selection
        replace(0, length, value)
        selection = TextRange(kept.start.coerceAtMost(value.length), kept.end.coerceAtMost(value.length))
    }
}
