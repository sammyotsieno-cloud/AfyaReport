package ke.co.afyareport.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ke.co.afyareport.domain.FieldPrefs
import ke.co.afyareport.domain.registerCatalog
import ke.co.afyareport.ui.theme.AfyaTopBar
import ke.co.afyareport.ui.theme.SectionHeader

/** Lets the clinician choose which of a register's fields must be filled in. Works for any register in the catalog. */
@Composable
fun CompulsoryFieldsScreen(registerId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { FieldPrefs(context) }
    val register = registerCatalog.firstOrNull { it.id == registerId }
    val fields = register?.fields.orEmpty()
    var required by remember { mutableStateOf(prefs.required(registerId, fields)) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { AfyaTopBar(title = "Compulsory fields", onBack = onBack) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                (register?.let { "${it.moh} - ${it.name}. " } ?: "") +
                    "Switch on the fields that must be filled in before an entry can be saved.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            fields.groupBy { it.group }.forEach { (group, list) ->
                if (group.isNotBlank()) SectionHeader(group)
                list.forEach { f ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(f.label, style = MaterialTheme.typography.bodyLarge)
                            if (f.locked) {
                                Text(
                                    "Always compulsory",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = f.id in required,
                            onCheckedChange = {
                                prefs.set(registerId, fields, f.id, it)
                                required = prefs.required(registerId, fields)
                            },
                            enabled = !f.locked
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}
