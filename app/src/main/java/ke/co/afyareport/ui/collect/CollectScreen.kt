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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ke.co.afyareport.data.Repo
import ke.co.afyareport.domain.registerList
import ke.co.afyareport.ui.theme.Button
import ke.co.afyareport.ui.theme.DateStamp
import ke.co.afyareport.ui.theme.LeaderRow
import ke.co.afyareport.ui.theme.OutlinedButton
import ke.co.afyareport.ui.theme.RegisterHeader
import ke.co.afyareport.ui.theme.RegisterPage

/** The registers currently in the app. */
@Composable
fun CollectScreen(
    repo: Repo,
    onAddVisit: () -> Unit,
    onBook: () -> Unit,
    onPatients: () -> Unit,
    onSettings: () -> Unit
) {
    val patients by repo.dao.observePatients().collectAsState(initial = emptyList())
    val visits by repo.dao.observeVisits().collectAsState(initial = emptyList())
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            RegisterHeader(
                eyebrow = "Data collection",
                title = "Registers",
                stamp = { DateStamp("ENTRY", (visits.size + 1).toString(), "NEXT") }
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
                    "Pick a register to add visits, browse what is recorded, or change its settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                registerList.forEach { r ->
                    RegisterPage {
                        Text("${r.name} (${r.code})", style = MaterialTheme.typography.titleLarge)
                        Text(
                            r.about,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        LeaderRow("Patients", patients.size.toString())
                        LeaderRow("Visits", visits.size.toString())
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onAddVisit, modifier = Modifier.fillMaxWidth()) { Text("Add a visit") }
                        Spacer(Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onBook) { Text("Register book") }
                            OutlinedButton(onClick = onPatients) { Text("Patients") }
                            OutlinedButton(onClick = onSettings) { Text("Compulsory fields") }
                        }
                    }
                }
            }
        }
    }
}
