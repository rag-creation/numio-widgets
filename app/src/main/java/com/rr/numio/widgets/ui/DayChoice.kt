package com.rr.numio.widgets.ui

import com.rr.numio.widgets.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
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

/** Which day a countdown is for: the next celebration, New Year, Christmas, any day with a name, or the days since one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DayChoice(look: Look, minute: Long, onChange: (Look) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val own = look.day !in Countdown.PRESETS
    val since = own && look.since
    val chosen = if (since) "since" else if (own) "own" else look.day
    val date = Countdown.date(look) ?: LocalDate.now()
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Real small countdowns to choose from, each in its own colour
        val days = listOf(Countdown.NEXT to R.string.day_next, Countdown.NEW_YEAR to R.string.day_new_year, Countdown.CHRISTMAS to R.string.day_christmas, "own" to R.string.day_own, "since" to R.string.day_since)
        val backs = listOf(0xFF1F3A8A, 0xFF4A3B73, 0xFF7A2E2A, 0xFF24452F, 0xFF191815).map { it.toInt() }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            days.indices.chunked(2).forEach { row ->
                Row {
                    row.forEach { i ->
                        val (key, label) = days[i]
                        val shown = look.copy(card = true, seeThrough = false, shape = Look.SHAPE_FILL, back = backs[i]).let {
                            when (key) {
                                chosen -> it
                                "own" -> it.copy(day = LocalDate.now().plusDays(30).toString(), title = "your day", since = false)
                                "since" -> it.copy(day = LocalDate.now().minusDays(120).toString(), title = "", since = true)
                                else -> it.copy(day = key)
                            }
                        }
                        Picture(shown, stringResource(label), key == chosen, minute, Modifier.weight(1f), ratio = 1.12f) {
                            if (key != "own" && key != "since") onChange(look.copy(day = key, since = false))
                            else if (key != chosen) {
                                val today = LocalDate.now()
                                // A day that was already picked stays, if it can
                                val kept = date.takeIf { own && it.isBefore(today) == (key == "since") }
                                onChange(look.copy(day = (kept ?: if (key == "since") today else today.plusDays(30)).toString(), since = key == "since"))
                                picking = true
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        if (look.day == Countdown.NEXT) Panel {
            Text(stringResource(R.string.day_next_title), fontFamily = Serif, fontSize = 25.sp, lineHeight = 29.sp, color = MaterialTheme.colorScheme.onBackground)
            Hint(stringResource(R.string.day_next_about))
        }
        if (own) Panel {
            OutlinedTextField(
                look.title, { onChange(look.copy(title = it.take(Countdown.LONGEST_TITLE))) },
                singleLine = true, label = { Text(if (since) stringResource(R.string.day_since_name) else stringResource(R.string.day_own_name)) }, modifier = Modifier.fillMaxWidth()
            )
            PanelButton(date.format(DateTimeFormatter.ofPattern("d MMMM yyyy"))) { picking = true }
            if (!since) Toggle(stringResource(R.string.every_year), look.yearly) { onChange(look.copy(yearly = it)) }
            if (!since && look.yearly) Text(stringResource(R.string.every_year_about),
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (picking) {
        // The picker works in UTC, so the day can't move with the time zone
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            // Only days that have been can be counted from
            selectableDates = if (!since) DatePickerDefaults.AllDates else object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isAfter(LocalDate.now())
                override fun isSelectableYear(year: Int) = year <= LocalDate.now().year
            }
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        onChange(look.copy(day = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()))
                    }
                    picking = false
                }) { Text(stringResource(R.string.use)) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.cancel)) } }
        ) { DatePicker(state) }
    }
}
