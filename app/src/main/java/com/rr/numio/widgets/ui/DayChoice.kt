package com.rr.numio.widgets.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rr.numio.widgets.Countdown
import com.rr.numio.widgets.Look
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Which day a countdown is for: the next celebration, New Year, Christmas, or any day with a name. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DayChoice(look: Look, onChange: (Look) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val own = look.day !in listOf(Countdown.NEXT, Countdown.NEW_YEAR, Countdown.CHRISTMAS)
    val date = Countdown.date(look) ?: LocalDate.now()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Choice("Counting to", listOf(Countdown.NEXT to "Next celebration", Countdown.NEW_YEAR to "New Year", Countdown.CHRISTMAS to "Christmas", "own" to "My own day"),
            if (own) "own" else look.day) {
            if (it != "own") onChange(look.copy(day = it))
            else if (!own) {
                onChange(look.copy(day = LocalDate.now().plusDays(30).toString()))
                picking = true
            }
        }
        if (look.day == Countdown.NEXT) Hint("New Year, Valentine's Day, Easter, Halloween and Christmas. When one is over, it counts to the next one by itself.")
        if (own) {
            OutlinedTextField(
                look.title, { onChange(look.copy(title = it.take(Countdown.LONGEST_TITLE))) },
                singleLine = true, label = { Text("Name, like Mum's birthday") }, modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(onClick = { picking = true }, shape = LeafShape) {
                Text(date.format(DateTimeFormatter.ofPattern("d MMMM yyyy")), color = MaterialTheme.colorScheme.onBackground)
            }
            Toggle("Every year", look.yearly) { onChange(look.copy(yearly = it)) }
            if (look.yearly) Text("For days that keep the same date. Eid and Diwali move, so set those again each year.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (picking) {
        // The picker works in UTC, so the day can't move with the time zone
        val state = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        onChange(look.copy(day = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()))
                    }
                    picking = false
                }) { Text("Use") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } }
        ) { DatePicker(state) }
    }
}
