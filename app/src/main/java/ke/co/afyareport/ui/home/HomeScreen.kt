package ke.co.afyareport.ui.home

import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import ke.co.afyareport.data.BackupManager
import ke.co.afyareport.data.Repo
import ke.co.afyareport.domain.DraftStore
import ke.co.afyareport.domain.asDate
import ke.co.afyareport.domain.dayFormat
import ke.co.afyareport.domain.registerCatalog
import ke.co.afyareport.domain.reportCatalog
import ke.co.afyareport.ui.common.Notice
import ke.co.afyareport.ui.theme.Button
import ke.co.afyareport.ui.theme.ChipTone
import ke.co.afyareport.ui.theme.DateStamp
import ke.co.afyareport.ui.theme.DayStrip
import ke.co.afyareport.ui.theme.EyebrowStyle
import ke.co.afyareport.ui.theme.LeaderRow
import ke.co.afyareport.ui.theme.MarginCard
import ke.co.afyareport.ui.theme.OutlinedButton
import ke.co.afyareport.ui.theme.RegisterHeader
import ke.co.afyareport.ui.theme.RegisterPage
import ke.co.afyareport.ui.theme.SectionHeader
import ke.co.afyareport.ui.theme.StatusChip
import java.text.DateFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    repo: Repo,
    drafts: DraftStore,
    onContinueDraft: () -> Unit,
    onAddVisit: () -> Unit,
    onReport: () -> Unit,
    onOpen: (String) -> Unit,
    onBackup: () -> Unit
) {
    val context = LocalContext.current
    val patients by repo.dao.observePatients().collectAsState(initial = emptyList())
    val visits by repo.dao.observeVisits().collectAsState(initial = emptyList())
    val draft by drafts.info.collectAsState()
    var confirmDiscard by remember { mutableStateOf(false) }
    val lastBackup = remember { BackupManager.lastBackup(context) }
    val weekMs = 7L * 24 * 60 * 60 * 1000
    val today = remember { LocalDate.now() }
    val thisMonth = remember { YearMonth.now() }
    val monthVisits = remember(visits) { visits.count { YearMonth.from(it.visitDate.asDate()) == thisMonth } }
    val daysWithEntries = remember(visits) {
        visits.map { it.visitDate.asDate() }
            .filter { YearMonth.from(it) == thisMonth }
            .map { it.dayOfMonth }
            .toSet()
    }
    val lastVisit = visits.maxOfOrNull { it.visitDate }?.asDate()?.format(dayFormat)
    val greeting = remember {
        val h = LocalTime.now().hour
        when {
            h < 12 -> "Good morning"
            h < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Discard the paused entry?") },
            text = { Text("Everything typed in it will be lost.") },
            confirmButton = {
                TextButton(onClick = { drafts.clear(); confirmDiscard = false }) { Text("Discard") }
            },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Keep it") } }
        )
    }

    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            RegisterHeader(
                eyebrow = "AfyaReport",
                title = greeting,
                stamp = {
                    DateStamp(
                        today.month.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault()).uppercase(),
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
                RegisterPage {
                    Text("This month", style = MaterialTheme.typography.titleLarge)
                    Text(
                        if (lastVisit != null) "Last visit $lastVisit" else "No visits entered yet",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    LeaderRow("Patients", patients.size.toString())
                    LeaderRow("Visits this month", monthVisits.toString())
                    LeaderRow("All visits", visits.size.toString())
                    Spacer(Modifier.height(10.dp))
                    DayStrip(days = thisMonth.lengthOfMonth(), filled = daysWithEntries, today = today.dayOfMonth)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "DAYS WITH ENTRIES · ${daysWithEntries.size} OF ${today.dayOfMonth} SO FAR",
                        style = EyebrowStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    registerCatalog.forEach { r ->
                        val route = r.addRoute
                        if (route != null) {
                            Button(onClick = { onOpen(route) }, modifier = Modifier.fillMaxWidth()) { Text("${r.addLabel} (${r.moh})") }
                        }
                    }
                    reportCatalog.forEach { t ->
                        OutlinedButton(onClick = { onOpen(t.route) }, modifier = Modifier.fillMaxWidth()) { Text("${t.title} (${t.moh})") }
                    }
                }

                if (visits.isNotEmpty() && System.currentTimeMillis() - lastBackup > weekMs) {
                    Notice(
                        if (lastBackup == 0L) "You have not backed up yet. Do it now so nothing is lost."
                        else "Your last backup is more than a week old.",
                        warning = true
                    )
                }

                SectionHeader("Continue where you left off")
                val d = draft
                if (d != null) {
                    RegisterPage(ruled = false) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Paused entry", style = MaterialTheme.typography.titleMedium)
                            StatusChip("Paused", ChipTone.Draft)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Patient ${d.patientNo.ifBlank { "(number not entered yet)" }}  •  saved " +
                                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(d.savedAt)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onContinueDraft, modifier = Modifier.weight(1f)) { Text("Continue") }
                            OutlinedButton(onClick = { confirmDiscard = true }, modifier = Modifier.weight(1f)) {
                                Text("Discard")
                            }
                        }
                    }
                } else {
                    Text(
                        "Nothing is paused. Anything you leave half-finished while adding a visit waits for you here, even if you close the app.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                SectionHeader("Registers in use")
                registerCatalog.forEach { r ->
                    MarginCard(onClick = { onOpen(r.openRoute) }) {
                        Text("${r.name} (${r.moh})", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${r.purpose}  •  tap to open the register.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                SectionHeader("Safekeeping")
                MarginCard(onClick = onBackup) {
                    Text("Backup and restore", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Keep a copy of your data safe.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
