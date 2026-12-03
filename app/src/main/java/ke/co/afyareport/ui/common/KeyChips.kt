@file:OptIn(ExperimentalLayoutApi::class)

package ke.co.afyareport.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ke.co.afyareport.domain.Choice
import ke.co.afyareport.ui.theme.FilterChip
import ke.co.afyareport.ui.theme.NumeralStyle

/**
 * Keyed entry, as on paper: you tap the key's letter code. The meanings sit in a legend you can open,
 * and are never the tap targets or the displayed value.
 */
@Composable
fun KeyChips(
    label: String,
    options: List<Choice>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
    error: String? = null,
    modifier: Modifier = Modifier
) {
    var showKey by remember { mutableStateOf(false) }
    val s = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { c ->
                FilterChip(
                    selected = c.code in selected,
                    onClick = { onToggle(c.code) },
                    label = { Text(c.letter ?: c.label, style = NumeralStyle.copy(fontSize = 18.sp)) }
                )
            }
        }
        val picked = options.filter { it.code in selected }.joinToString(", ") { it.letter ?: it.label }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (picked.isEmpty()) "Nothing chosen" else "Chosen: $picked",
                style = MaterialTheme.typography.bodyMedium,
                color = s.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { showKey = !showKey }) { Text(if (showKey) "Hide key" else "Show key") }
        }
        if (showKey) {
            Column {
                options.forEach {
                    Text("${it.letter ?: "-"}. ${it.label}", style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
                }
            }
        }
        error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = s.error) }
    }
}
