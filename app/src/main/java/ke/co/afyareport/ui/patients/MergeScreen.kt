package ke.co.afyareport.ui.patients

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ke.co.afyareport.data.PatientEntity
import ke.co.afyareport.data.Repo
import ke.co.afyareport.data.VisitEntity
import ke.co.afyareport.data.mergePatients
import ke.co.afyareport.data.moveVisit
import ke.co.afyareport.ui.theme.AfyaTopBar
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private class Pending(val text: String, val leave: Boolean, val action: suspend () -> String?)

/**
 * Two jobs on one screen. With [visitId] it moves that one visit to a patient you pick.
 * Otherwise it shows patient [aId] beside another patient and lets you merge them or move single visits.
 */
@Composable
fun MergeScreen(repo: Repo, aId: Long, bId: Long, visitId: Long, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val patients by repo.dao.observePatients().collectAsState(initial = emptyList())
    val visits by repo.dao.observeVisits().collectAsState(initial = emptyList())
    var other by remember { mutableStateOf(bId) }
    var search by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<Pending?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    val a = patients.firstOrNull { it.id == aId }
    val b = patients.firstOrNull { it.id == other }
    val moving = visits.firstOrNull { it.id == visitId }
    val dateFmt = remember { DateTimeFormatter.ofPattern("d MMM yyyy") }
    LaunchedEffect(a == null, patients.isEmpty()) { if (a == null && patients.isNotEmpty()) onBack() }

    fun label(p: PatientEntity) = p.name.ifBlank { "No name" } + "  (" + p.patientNo.ifBlank { "id${p.id}" } + ")"
    fun about(p: PatientEntity): String {
        val n = visits.count { it.patientId == p.id }
        return listOf(p.sex, p.age?.let { "age $it" } ?: "", "$n visit" + if (n == 1) "" else "s")
            .filter { it.isNotBlank() }.joinToString(", ")
    }
    fun describe(v: VisitEntity): String {
        val bp = if (v.bpSys != null && v.bpDia != null) "${v.bpSys}/${v.bpDia}" else "no BP"
        return LocalDate.ofEpochDay(v.visitDate).format(dateFmt) + " - " + v.condition.ifBlank { "no condition" } +
            " - " + bp + " - age " + (v.age?.toString() ?: "?")
    }
    fun ask(text: String, leave: Boolean, action: suspend () -> String?) { pending = Pending(text, leave, action) }

    val choosing = moving != null || b == null
    val q = search.trim().lowercase()
    val matches = patients
        .filter { it.id != aId && (q.isEmpty() || it.name.lowercase().contains(q) || it.patientNo.lowercase().contains(q)) }
        .sortedBy { it.name.lowercase() }.take(40)

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { AfyaTopBar(title = if (visitId > 0L) "Move a visit" else "Merge patients", onBack = onBack) }
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad).padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            message?.let { m -> item { Text(m, color = MaterialTheme.colorScheme.error) } }
            if (a == null) {
                item { Text("This patient could not be found.") }
            } else if (choosing) {
                if (moving != null) {
                    item {
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("This visit", fontWeight = FontWeight.Bold)
                                Text(describe(moving), style = MaterialTheme.typography.bodyMedium)
                                Text("now belongs to " + label(a), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                } else {
                    item { Text("Patient: " + label(a) + " - " + about(a), fontWeight = FontWeight.Bold) }
                }
                item {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        singleLine = true,
                        label = { Text(if (moving != null) "Move it to which patient?" else "Choose the other patient") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                items(matches, key = { it.id }) { p ->
                    Card(
                        Modifier.fillMaxWidth().clickable {
                            if (moving != null) {
                                ask("Move this visit from " + label(a) + " to " + label(p) + "?", true) { moveVisit(context, moving.id, p.id) }
                            } else other = p.id
                        }
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(label(p), fontWeight = FontWeight.Bold)
                            Text(about(p), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            } else if (b != null) {
                item {
                    PersonCard(
                        label(a), about(a),
                        visits.filter { it.patientId == a.id }.sortedBy { it.visitDate }.map { it.id to describe(it) }
                    ) { vid -> ask("Move this visit to " + label(b) + "?", false) { moveVisit(context, vid, b.id) } }
                }
                item {
                    PersonCard(
                        label(b), about(b),
                        visits.filter { it.patientId == b.id }.sortedBy { it.visitDate }.map { it.id to describe(it) }
                    ) { vid -> ask("Move this visit to " + label(a) + "?", false) { moveVisit(context, vid, a.id) } }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                ask("Merge " + label(b) + " into " + label(a) + "? All its visits move to " + label(a) + " and " + label(b) + " is removed. This cannot be undone.", true) {
                                    mergePatients(context, repo, a.id, b.id)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Keep " + label(a)) }
                        Button(
                            onClick = {
                                ask("Merge " + label(a) + " into " + label(b) + "? All its visits move to " + label(b) + " and " + label(a) + " is removed. This cannot be undone.", true) {
                                    mergePatients(context, repo, b.id, a.id)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Keep " + label(b)) }
                        OutlinedButton(onClick = { other = 0L }, modifier = Modifier.fillMaxWidth()) { Text("Choose a different patient") }
                    }
                }
            }
        }
    }

    pending?.let { p ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Please confirm") },
            text = { Text(p.text) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        val err = p.action()
                        pending = null
                        if (err == null) { if (p.leave) onBack() } else message = err
                    }
                }) { Text("Yes") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PersonCard(title: String, subtitle: String, rows: List<Pair<Long, String>>, onMove: (Long) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
            rows.forEach { (id, text) ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onMove(id) }) { Text("Move") }
                }
            }
        }
    }
}
