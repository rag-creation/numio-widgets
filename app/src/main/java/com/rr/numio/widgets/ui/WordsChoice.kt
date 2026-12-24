package com.rr.numio.widgets.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Title("Your words")
        texts.forEachIndexed { i, text ->
            OutlinedTextField(
                text, { new -> onChange(look.copy(texts = texts.toMutableList().also { it[i] = new.take(Quotes.LONGEST) })) },
                label = { Text(if (texts.size == 1) "A quote, a name, anything" else "Day ${i + 1}") }, maxLines = 4,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                trailingIcon = if (texts.size > 1) {
                    { TextButton(onClick = { onChange(look.copy(texts = texts.filterIndexed { k, _ -> k != i })) }) {
                        Text("Remove", fontSize = 13.sp, color = MaterialTheme.colorScheme.tertiary)
                    } }
                } else null,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (texts.size < Quotes.MOST) TextButton(onClick = { onChange(look.copy(texts = texts + "")) }) {
            Text("Add another", color = MaterialTheme.colorScheme.tertiary)
        }
        if (texts.size > 1) Text("The widget shows one each day, in turn.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
