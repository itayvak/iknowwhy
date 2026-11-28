package com.itayvak.iknowwhy.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.itayvak.iknowwhy.R

/** Longest correction allowed, in minutes (a full day). */
private const val MAX_CORRECTED_MINUTES = 24 * 60

/** Parses the corrected-minutes field: a whole number from 0 to a day, or null if invalid. */
fun parseCorrectedMinutes(input: String): Int? =
    input.trim().toIntOrNull()?.takeIf { it in 0..MAX_CORRECTED_MINUTES }

/**
 * Corrects an open's tracked time. Opens with the reminder that edits are for fixing recording
 * mistakes, and only saves once the user confirms it was one.
 */
@Composable
fun EditTimeDialog(currentMillis: Long?, onDismiss: () -> Unit, onSave: (Long) -> Unit) {
    var minutes by rememberSaveable { mutableStateOf(currentMillis?.let { ((it + 30_000) / 60_000).toString() } ?: "") }
    var confirmed by rememberSaveable { mutableStateOf(false) }
    val parsed = parseCorrectedMinutes(minutes)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_time_title)) },
        text = {
            Column {
                Text(stringResource(R.string.edit_mistake_warning))
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { input -> minutes = input.filter(Char::isDigit).take(4) },
                    label = { Text(stringResource(R.string.edit_time_field)) },
                    suffix = { Text(stringResource(R.string.gate_minutes_suffix)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                MistakeCheckbox(confirmed) { confirmed = it }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { parsed?.let { onSave(it * 60_000L) } },
                enabled = confirmed && parsed != null
            ) {
                Text(stringResource(R.string.edit_time_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_clear_cancel)) }
        }
    )
}

/** Deletes an open from history and stats, behind the same "only fix mistakes" confirmation. */
@Composable
fun DeleteOpenDialog(onDismiss: () -> Unit, onDelete: () -> Unit) {
    var confirmed by rememberSaveable { mutableStateOf(false) }
    val error = MaterialTheme.colorScheme.error

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_open_title)) },
        text = {
            Column {
                Text(stringResource(R.string.edit_mistake_warning))
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.delete_open_body))
                Spacer(Modifier.height(8.dp))
                MistakeCheckbox(confirmed) { confirmed = it }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDelete,
                enabled = confirmed,
                colors = ButtonDefaults.textButtonColors(contentColor = error)
            ) {
                Text(stringResource(R.string.delete_open_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_clear_cancel)) }
        }
    )
}

/** "This was recorded by mistake": must be ticked before any change can be made. */
@Composable
private fun MistakeCheckbox(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.edit_mistake_confirm), style = MaterialTheme.typography.bodyMedium)
    }
}
