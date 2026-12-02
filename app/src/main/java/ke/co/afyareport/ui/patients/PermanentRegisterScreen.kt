package ke.co.afyareport.ui.patients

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ke.co.afyareport.data.AppDatabase
import ke.co.afyareport.data.PatientEntity
import ke.co.afyareport.data.Repo
import ke.co.afyareport.data.VisitEntity
import ke.co.afyareport.data.parseValues
import ke.co.afyareport.domain.KeyBook
import ke.co.afyareport.domain.Keys270
import ke.co.afyareport.domain.lettersOf
import ke.co.afyareport.domain.visitToEnrolment
import ke.co.afyareport.ui.common.KeyBookCard
import ke.co.afyareport.ui.theme.AfyaTopBar
import ke.co.afyareport.ui.theme.Button
import ke.co.afyareport.ui.theme.EyebrowStyle
import ke.co.afyareport.ui.theme.FilterChip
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
private val dobFmt = DateTimeFormatter.ofPattern("d/M/yyyy")
private val C = TextAlign.Center
private val L = TextAlign.Start

/** MOH 270, newer edition: columns A to Q exactly as printed. */
private val columns = listOf(
    GridColumn("Serial\nNumber", 46.dp, C, "A"),
    GridColumn("Date", 52.dp, C, "B"),
    GridColumn("Patient\nno.", 56.dp, C, "C"),
    GridColumn("Name", 100.dp, L, "D"),
    GridColumn("D.O.B", 74.dp, C, "E"),
    GridColumn("Sex\n(M/F)", 48.dp, C, "F"),
    GridColumn("Telephone\nNo.", 104.dp, L, "G"),
    GridColumn("Sub County", 86.dp, L, "H"),
    GridColumn("Village/\nEstate", 90.dp, L, "I"),
    GridColumn("Landmark", 96.dp, L, "J"),
    GridColumn("Contact of the\ntreatment\nsupporter and\nrelationship", 134.dp, L, "K"),
    GridColumn("Diagnosis at\nenrolment\n(1)", 86.dp, C, "L"),
    GridColumn("Year of\ndiagnosis", 76.dp, C, "M"),
    GridColumn("Complications/\nCo-morbidities\nat enrolment\n(2)", 114.dp, C, "N"),
    GridColumn("Treatment\nat enrolment\n(3)", 86.dp, C, "O"),
    GridColumn("NHIF\n(Y/N)", 54.dp, C, "P"),
    GridColumn("Remarks", 150.dp, L, "Q")
)

private class Line(val patient: PatientEntity, val cells: List<String>)

private fun dayOf(v: String?): LocalDate? = v?.toLongOrNull()?.let { LocalDate.ofEpochDay(it) }

private fun build(
    patients: List<PatientEntity>,
    visits: List<VisitEntity>,
    entries: Map<Long, Map<String, String>>
): List<Line> {
    val first = visits.groupBy { it.patientId }
        .mapValues { (_, v) -> v.minWithOrNull(compareBy<VisitEntity>({ it.visitDate }, { it.id })) }

    class Row(val p: PatientEntity, val vals: Map<String, String>, val day: LocalDate)

    val rows = patients.map { p ->
        val fv = first[p.id]
        val vals = entries[p.id] ?: fv?.let { visitToEnrolment(it) } ?: emptyMap()
        val day = dayOf(vals["date"]) ?: fv?.let { LocalDate.ofEpochDay(it.visitDate) }
            ?: Instant.ofEpochMilli(p.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()
        Row(p, vals, day)
    }.sortedWith(compareBy<Row>({ it.day }, { it.p.id }))

    val serials = HashMap<LocalDate, Int>()
    val out = rows.map { r ->
        val serial = (serials[r.day] ?: 0) + 1
        serials[r.day] = serial
        val v = r.vals
        fun t(id: String) = v[id].orEmpty()
        val supporter = t("supporter").ifBlank {
            listOf(t("supporterContact"), t("supporterRelationship")).filter { it.isNotBlank() }.joinToString(" ")
        }
        val dob = dayOf(v["dob"])?.format(dobFmt) ?: r.p.age?.let { "~${it}y" }.orEmpty()
        Line(
            r.p,
            listOf(
                serial.toString(),
                r.day.format(dateFmt),
                r.p.patientNo,
                r.p.name,
                dob,
                r.p.sex,
                t("phone"),
                t("subCounty"),
                t("village"),
                t("landmark"),
                supporter,
                Keys270.diagnosis.lettersOf(t("diagnosis")),
                t("yearOfDiagnosis"),
                Keys270.complications.lettersOf(t("complications")),
                Keys270.treatment.lettersOf(t("treatment")),
                t("nhif"),
                t("remarks")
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
    val context = LocalContext.current
    val patients by repo.dao.observePatients().collectAsState(initial = emptyList())
    val visits by repo.dao.observeVisits().collectAsState(initial = emptyList())
    val entryFlow = remember { AppDatabase.get(context).entryDao().observe("moh270") }
    val entryRows by entryFlow.collectAsState(initial = emptyList())
    var query by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf(true) }

    val entries = remember(entryRows) { entryRows.associate { it.patientId to parseValues(it.valuesJson) } }
    val lines = remember(patients, visits, entries) { build(patients, visits, entries) }
    val shown = remember(lines, query) {
        val q = query.trim()
        if (q.isEmpty()) lines
        else lines.filter { it.patient.patientNo.contains(q, ignoreCase = true) || it.patient.name.contains(q, ignoreCase = true) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { AfyaTopBar(title = "Permanent register", onBack = onBack) }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 12.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "MOH 270 - ${lines.size} ENROLLED" + if (query.isNotBlank()) " - ${shown.size} SHOWN" else "",
                    style = EyebrowStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilterChip(selected = pin, onClick = { pin = !pin }, label = { Text("Pin first columns") })
            }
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
                frozen = if (pin) 4 else 0,
                modifier = Modifier.weight(1f),
                emptyText = if (lines.isEmpty()) "No patients enrolled yet." else "No match.",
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
            if (showKey) KeyBookCard(KeyBook.moh270, Modifier.padding(bottom = 10.dp))
        }
    }
}
