@file:OptIn(ExperimentalLayoutApi::class)

package ke.co.afyareport.ui.collect

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ke.co.afyareport.data.Repo
import ke.co.afyareport.domain.Counted
import ke.co.afyareport.domain.RegisterSpec
import ke.co.afyareport.domain.registerCatalog
import ke.co.afyareport.ui.common.CatalogView
import ke.co.afyareport.ui.theme.Button
import ke.co.afyareport.ui.theme.DateStamp
import ke.co.afyareport.ui.theme.EyebrowStyle
import ke.co.afyareport.ui.theme.LeaderRow
import ke.co.afyareport.ui.theme.OutlinedButton
import ke.co.afyareport.ui.theme.RegisterHeader
import ke.co.afyareport.ui.theme.RegisterPage
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Every register in the app, from the catalog. */
@Composable
fun CollectScreen(repo: Repo, onOpen: (String) -> Unit) {
    val patients by repo.dao.observePatients().collectAsState(initial = emptyList())
    val visits by repo.dao.observeVisits().collectAsState(initial = emptyList())
    val today = remember { LocalDate.now() }
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            RegisterHeader(
                eyebrow = "Data collection",
                title = "Registers",
                stamp = {
                    DateStamp(
                        today.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase(),
                        "%02d".format(today.dayOfMonth),
                        today.year.toString()
                    )
                }
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    "Every register in the app is listed here. Open one to browse it, or add an entry.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CatalogView(
                    items = registerCatalog,
                    purposeOf = { it.purpose },
                    mohOf = { it.moh }
                ) { r ->
                    RegisterCard(
                        r = r,
                        count = when (r.counted) {
                            Counted.PATIENTS -> patients.size
                            Counted.VISITS -> visits.size
                        },
                        onOpen = onOpen
                    )
                }
            }
        }
    }
}

@Composable
private fun RegisterCard(r: RegisterSpec, count: Int, onOpen: (String) -> Unit) {
    RegisterPage {
        Text(r.moh.uppercase(), style = EyebrowStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(r.name, style = MaterialTheme.typography.titleLarge)
        Text(
            r.about,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        LeaderRow(r.counted.label, count.toString())
        Spacer(Modifier.height(12.dp))
        Button(onClick = { onOpen(r.openRoute) }, modifier = Modifier.fillMaxWidth()) { Text("Open register") }
        if (r.addRoute != null || r.settingsRoute != null) {
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                r.addRoute?.let { route ->
                    OutlinedButton(onClick = { onOpen(route) }) { Text(r.addLabel) }
                }
                r.settingsRoute?.let { route ->
                    OutlinedButton(onClick = { onOpen(route) }) { Text(r.settingsLabel) }
                }
            }
        }
    }
}
