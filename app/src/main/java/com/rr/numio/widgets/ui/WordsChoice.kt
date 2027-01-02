package com.rr.numio.widgets.ui

import com.rr.numio.widgets.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.Quotes

/** The texts of a quote widget. */
@Composable
internal fun WordsChoice(look: Look, onChange: (Look) -> Unit) {
    val texts = look.texts.ifEmpty { listOf("") }
    val names = List(texts.size) { look.authors.getOrElse(it) { "" } }
    fun set(t: List<String>, n: List<String>) = onChange(look.copy(texts = t, authors = n))
    fun List<String>.with(i: Int, s: String) = toMutableList().also { it[i] = s }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Title(stringResource(R.string.your_words))
        texts.forEachIndexed { i, text ->
            OutlinedTextField(
                text, { set(texts.with(i, it.take(Quotes.LONGEST)), names) },
                label = { Text(if (texts.size == 1) stringResource(R.string.quote_hint) else stringResource(R.string.quote_day, i + 1)) }, maxLines = 4,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                trailingIcon = if (texts.size > 1) {
                    { TextButton(onClick = { set(texts.filterIndexed { k, _ -> k != i }, names.filterIndexed { k, _ -> k != i }) }) {
                        Text(stringResource(R.string.remove), fontSize = 13.sp, color = MaterialTheme.colorScheme.tertiary)
                    } }
                } else null,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                names[i], { set(texts, names.with(i, it.take(Quotes.LONGEST_NAME))) }, singleLine = true,
                label = { Text(stringResource(R.string.quote_by)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
            )
        }
        if (texts.size < Quotes.MOST) TextButton(onClick = { set(texts + "", names + "") }) {
            Text(stringResource(R.string.add_another), color = MaterialTheme.colorScheme.tertiary)
        }
        if (texts.size > 1) Text(stringResource(R.string.quote_turns), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
