package ke.co.afyareport.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import ke.co.afyareport.ui.theme.EyebrowStyle

/**
 * The page layout every register uses. In portrait the controls sit above the grid and the buttons below it.
 * On a short screen (a phone in landscape) the grid gets the whole height and the controls move into one Tools panel.
 * The Search button sits in the header on every screen size: it narrows the rows as you type and the grid highlights the matches.
 */
@Composable
fun RegisterLayout(
    eyebrow: String,
    modifier: Modifier = Modifier,
    notice: String? = null,
    query: String = "",
    onQuery: (String) -> Unit = {},
    matchText: String = "",
    tools: @Composable ColumnScope.() -> Unit,
    actions: @Composable ColumnScope.() -> Unit,
    grid: @Composable (Modifier) -> Unit
) {
    val compact = LocalConfiguration.current.screenHeightDp < 480
    var open by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                eyebrow,
                style = EyebrowStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp).weight(1f)
            )
            Row {
                TextButton(onClick = {
                    if (searching) onQuery("")
                    searching = !searching
                }) { Text(if (searching) "Close search" else "Search") }
                if (compact) TextButton(onClick = { open = true }) { Text("Tools") }
            }
        }
        if (searching) {
            OutlinedTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                label = { Text("Type to find and highlight") },
                trailingIcon = { if (query.isNotEmpty()) TextButton(onClick = { onQuery("") }) { Text("Clear") } },
                modifier = Modifier.fillMaxWidth()
            )
            if (matchText.isNotBlank()) {
                Text(matchText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        notice?.let { Notice(it, warning = true) }
        if (!compact) {
            tools()
            Spacer(Modifier.height(8.dp))
        }
        grid(Modifier.weight(1f))
        if (!compact) actions()
    }
    if (compact && open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(eyebrow) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tools()
                    actions()
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("Done") } }
        )
    }
}
