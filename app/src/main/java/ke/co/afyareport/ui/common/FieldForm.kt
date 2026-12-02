@file:OptIn(ExperimentalLayoutApi::class)

package ke.co.afyareport.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ke.co.afyareport.domain.FieldKind
import ke.co.afyareport.domain.FieldSpec
import ke.co.afyareport.domain.Keys
import ke.co.afyareport.domain.dayFormat
import ke.co.afyareport.ui.theme.FilterChip
import ke.co.afyareport.ui.theme.OutlinedButton
import ke.co.afyareport.ui.theme.OutlinedTextField
import ke.co.afyareport.ui.theme.SectionHeader
import java.time.LocalDate

/** Builds the entry form for any register from its field list. Compulsory fields get a star. */
@Composable
fun FieldForm(
    fields: List<FieldSpec>,
    values: SnapshotStateMap<String, String>,
    required: Set<String>,
    errors: Map<String, String>,
    skip: Set<String> = emptySet(),
    custom: Map<String, @Composable () -> Unit> = emptyMap(),
    onChange: () -> Unit = {}
) {
    var picking by remember { mutableStateOf<String?>(null) }
    picking?.let { id ->
        DatePickDialog(
            initial = values[id]?.toLongOrNull()?.let { LocalDate.ofEpochDay(it) } ?: LocalDate.now(),
            onPick = { values[id] = it.toEpochDay().toString(); picking = null; onChange() },
            onDismiss = { picking = null }
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        fields.filter { it.id !in skip }.groupBy { it.group }.forEach { (group, list) ->
            if (group.isNotBlank()) SectionHeader(group)
            list.forEach { f ->
                custom[f.id]?.let { it(); return@forEach }
                val label = f.label + if (f.id in required) " *" else ""
                val error = errors[f.id]
                val hint: (@Composable () -> Unit)? =
                    (error ?: f.hint.takeIf { it.isNotBlank() })?.let { msg -> { Text(msg) } }
                when (f.kind) {
                    FieldKind.TEXT, FieldKind.LONG_TEXT, FieldKind.PHONE -> OutlinedTextField(
                        value = values[f.id].orEmpty(),
                        onValueChange = { values[f.id] = it; onChange() },
                        label = { Text(label) },
                        isError = error != null,
                        supportingText = hint,
                        singleLine = f.kind != FieldKind.LONG_TEXT,
                        keyboardOptions = KeyboardOptions(
                            capitalization = if (f.kind == FieldKind.LONG_TEXT) KeyboardCapitalization.Sentences else KeyboardCapitalization.Words,
                            keyboardType = if (f.kind == FieldKind.PHONE) KeyboardType.Phone else KeyboardType.Text,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    FieldKind.NUMBER -> NumberField(label, values[f.id].orEmpty(), { values[f.id] = it; onChange() }, error, decimal = false)
                    FieldKind.DATE -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val shown = values[f.id]?.toLongOrNull()?.let { LocalDate.ofEpochDay(it).format(dayFormat) } ?: "not set"
                        OutlinedButton(onClick = { picking = f.id }, modifier = Modifier.fillMaxWidth()) { Text("$label: $shown") }
                        (error ?: f.hint.takeIf { it.isNotBlank() })?.let {
                            Text(
                                it, style = MaterialTheme.typography.bodySmall,
                                color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    FieldKind.CHOICE -> SingleChoice(label, f.choices, values[f.id].orEmpty(), { values[f.id] = it; onChange() }, error)
                    FieldKind.YESNO -> SingleChoice(label, Keys.yesNo, values[f.id].orEmpty(), { values[f.id] = it; onChange() }, error)
                    FieldKind.MULTI -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(label, style = MaterialTheme.typography.labelLarge)
                        val chosen = values[f.id].orEmpty().split(',').filter { it.isNotBlank() }.toSet()
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            f.choices.forEach { c ->
                                FilterChip(
                                    selected = c.code in chosen,
                                    onClick = {
                                        val next = if (c.code in chosen) chosen - c.code else chosen + c.code
                                        values[f.id] = f.choices.map { it.code }.filter { it in next }.joinToString(",")
                                        onChange()
                                    },
                                    label = { Text(c.label) }
                                )
                            }
                        }
                        error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
}
