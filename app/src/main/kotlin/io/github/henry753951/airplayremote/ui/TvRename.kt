package io.github.henry753951.airplayremote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import io.github.henry753951.airplayremote.R

// same checks the pref applies on write, so the dialog never accepts what would be dropped
internal enum class TvNameError { EMPTY, TOO_LONG, CONTROL }

internal fun tvNameError(name: String): TvNameError? = when {
    name.isBlank() -> TvNameError.EMPTY
    name.any(Char::isISOControl) -> TvNameError.CONTROL
    name.toByteArray(Charsets.UTF_8).size > 63 -> TvNameError.TOO_LONG
    else -> null
}

@Composable
internal fun TvRenameDialog(initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val fieldFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { fieldFocus.requestFocusUntilLanded() }
    val trimmed = text.trim()
    val error = tvNameError(trimmed)
    val bytes = trimmed.toByteArray(Charsets.UTF_8).size
    val save = { if (error == null) onSave(trimmed) }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .widthIn(min = 460.dp, max = 580.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(TvTile)
                .padding(32.dp)
        ) {
            Text(stringResource(R.string.tv_name), color = TvText, fontSize = 24.sp, fontWeight = FontWeight.Light)
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = text,
                // a little headroom past the limit so the error can be shown instead of silently cutting
                onValueChange = { text = it.take(80) },
                singleLine = true,
                isError = error != null,
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 20.sp, color = TvText),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TvText, unfocusedBorderColor = Color(0x55FFFFFF), cursorColor = TvText,
                    errorBorderColor = TvError
                ),
                modifier = Modifier.fillMaxWidth().focusRequester(fieldFocus)
            )
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                Text(
                    when (error) {
                        TvNameError.EMPTY -> stringResource(R.string.tv_name_error_empty)
                        TvNameError.TOO_LONG -> stringResource(R.string.tv_name_error_long)
                        TvNameError.CONTROL -> stringResource(R.string.tv_name_error_control)
                        null -> stringResource(R.string.tv_name_shared)
                    },
                    color = if (error != null) TvError else TvMuted, fontSize = 15.sp,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    stringResource(R.string.tv_name_bytes, bytes),
                    color = if (bytes > 63) TvError else TvMuted, fontSize = 15.sp
                )
            }
            Spacer(Modifier.height(24.dp))
            Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvPill(stringResource(R.string.tv_cancel), onDismiss)
                TvPill(stringResource(R.string.tv_save), { save() }, enabled = error == null)
            }
        }
    }
}
