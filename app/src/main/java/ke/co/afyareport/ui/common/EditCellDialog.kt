package ke.co.afyareport.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ke.co.afyareport.domain.FieldSpec

/**
 * Edits one tapped cell of any register. One or more fields are shown (blood pressure has two),
 * keyed fields take their letter codes, and Save returns every field's new value.
 */
@Composable
fun EditCellDialog(
    title: String,
    specs: List<FieldSpec>,
    initial: Map<String, String>,
    onSave: (Map<String, String>) -> Unit,
    onDismiss: () -> Unit,
    extraAction: (@Composable () -> Unit)? = null
) {
    val values = remember {
        mutableStateMapOf<String, String>().also { m -> initial.forEach { (k, v) -> if (v.isNotEmpty()) m[k] = v } }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FieldForm(fields = specs, values = values, required = emptySet(), errors = emptyMap())
                extraAction?.invoke()
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(specs.associate { it.id to values[it.id].orEmpty().trim() }) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
