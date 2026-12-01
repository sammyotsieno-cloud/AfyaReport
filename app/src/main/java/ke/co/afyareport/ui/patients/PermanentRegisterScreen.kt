package ke.co.afyareport.ui.patients

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import ke.co.afyareport.data.PatientEntity
import ke.co.afyareport.data.Repo
import ke.co.afyareport.data.VisitEntity
import ke.co.afyareport.domain.Choice
import ke.co.afyareport.domain.Keys
import ke.co.afyareport.ui.theme.AfyaTopBar
import ke.co.afyareport.ui.theme.Button
import ke.co.afyareport.ui.theme.Card
import ke.co.afyareport.ui.theme.EyebrowStyle
import ke.co.afyareport.ui.theme.GridColumn
import ke.co.afyareport.ui.theme.OutlinedButton
import ke.co.afyareport.ui.theme.OutlinedTextField
import ke.co.afyareport.ui.theme.RegisterGrid
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Newest patient at the top. Set to false to read it like the book, oldest first. */
private const val NEWEST_FIRST = true

private val dateFmt = DateTimeFormatter.ofPattern("d/M/yy")

private val columns = listOf(
    GridColumn("Patient\nNo.", 62.dp, TextAlign.Center),
    GridColumn("Name", 116.dp),
    GridColumn("Date", 58.dp, TextAlign.Center),
    GridColumn("Serial\nNo.", 46.dp, TextAlign.Center),
    GridColumn("Age\n(years)", 52.dp, TextAlign.Center),
    GridColumn("Sex", 40.dp, TextAlign.Center),
    GridColumn("Diagnosis\n(1)", 82.dp, TextAlign.Center),
    GridColumn("Complications\n/Co-morbidities\n(2)", 112.dp, TextAlign.Center),
    GridColumn("Treatment\n(3)", 82.dp, TextAlign.Center),
    GridColumn("NHIF\n(Y/N)", 52.dp, TextAlign.Center),
    GridColumn("Remarks", 150.dp)
)

private class RegisterEntry(val patient: PatientEntity, val cells: List<String>)

/** "a1,b2" or "be" becomes "a, b". Words such as NIL are left alone. */
private fun codes(raw: String, keepDigits: Boolean = false): String {
    if (raw.length > 1 && raw.all { it.isUpperCase() }) return raw
    val pattern = if (keepDigits) Regex("[a-zA-Z]\\d*") else Regex("[a-zA-Z]")
    return pattern.findAll(raw).map { it.value }.distinct().joinToString(", ")
}

private fun buildEntries(patients: List<PatientEntity>, visits: List<VisitEntity>): List<RegisterEntry> {
    val first = visits.groupBy { it.patientId }
        .mapValues { (_, v) -> v.minWithOrNull(compareBy<VisitEntity>({ it.visitDate }, { it.id })) }

    class Enrol(val p: PatientEntity, val day: LocalDate, val v: VisitEntity?)

    val enrolments = patients.map { p ->
        val v = first[p.id]
        val day = if (v != null) LocalDate.ofEpochDay(v.visitDate)
        else Instant.ofEpochMilli(p.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()
        Enrol(p, day, v)
    }.sortedWith(compareBy<Enrol>({ it.day }, { it.p.id }))

    val serials = HashMap<LocalDate, Int>()
    val out = enrolments.map { e ->
        val serial = (serials[e.day] ?: 0) + 1
        serials[e.day] = serial
        RegisterEntry(
            e.p,
            listOf(
                e.p.patientNo,
                e.p.name.ifBlank { "-" },
                e.day.format(dateFmt),
                serial.toString(),
                e.p.age?.toString() ?: "-",
                e.p.sex.ifBlank { "-" },
                codes(e.v?.diagnosis.orEmpty()),
                codes(e.v?.complications.orEmpty()),
                codes(e.v?.treatment.orEmpty()),
                e.v?.nhif.orEmpty().ifBlank { "-" },
                e.v?.remarks.orEmpty()
            )
        )
    }
    return if (NEWEST_FIRST) out.reversed() else out
}

@Composable
fun PermanentRegisterScreen(
    repo: Repo,
    onBack: () -> Unit,
    onOpenPatient: (Long) -> Unit,
    onAdd: () -> Unit
) {
    val patients by repo.dao.observePatients().collectAsState(initial = emptyList())
    val visits by repo.dao.observeVisits().collectAsState(initial = emptyList())
    var query by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }

    val entries = remember(patients, visits) { buildEntries(patients, visits) }
    val shown = remember(entries, query) {
        val q = query.trim()
        if (q.isEmpty()) entries
        else entries.filter { it.patient.patientNo.contains(q, ignoreCase = true) || it.patient.name.contains(q, ignoreCase = true) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { AfyaTopBar(title = "Permanent register", onBack = onBack) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 12.dp)
        ) {
            Text(
                "MOH 270 - ${entries.size} ENROLLED" + if (query.isNotBlank()) " - ${shown.size} SHOWN" else "",
                style = EyebrowStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search by name or patient number") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            RegisterGrid(
                columns = columns,
                rows = shown.map { it.cells },
                frozen = 2,
                modifier = Modifier.weight(1f),
                emptyText = if (entries.isEmpty()) "No patients enrolled yet." else "No match.",
                onRowClick = { idx -> onOpenPatient(shown[idx].patient.id) }
            )
            Row(
                Modifier.fillMaxWidth().padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = { showKey = !showKey }, modifier = Modifier.weight(1f)) {
                    Text(if (showKey) "Hide key" else "Show key")
                }
                Button(onClick = onAdd, modifier = Modifier.weight(1f)) { Text("Enrol a patient") }
            }
            if (showKey) {
                Card(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    Row(
                        Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState()).padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        KeyColumn("1. Diagnosis", Keys.diagnosis, Modifier.weight(1f))
                        KeyColumn("2. Complications", Keys.complicationKinds, Modifier.weight(1f))
                        KeyColumn("3. Treatment", Keys.treatment, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyColumn(title: String, items: List<Choice>, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.labelLarge, textDecoration = TextDecoration.Underline)
        items.forEach { Text("${it.code}. ${it.label}", style = MaterialTheme.typography.bodySmall) }
    }
}
