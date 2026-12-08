package ke.co.afyareport.ui.patients

import android.content.Context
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ke.co.afyareport.data.AppDatabase
import ke.co.afyareport.data.PatientEntity
import ke.co.afyareport.data.RegisterEntryEntity
import ke.co.afyareport.data.Repo
import ke.co.afyareport.data.VisitEntity
import ke.co.afyareport.data.VisitExtraEntity
import ke.co.afyareport.data.giveNumber
import ke.co.afyareport.data.parseValues
import ke.co.afyareport.data.valuesToJson
import ke.co.afyareport.domain.FieldKind
import ke.co.afyareport.domain.FieldSpec
import ke.co.afyareport.domain.Fields270
import ke.co.afyareport.domain.KeyBook
import ke.co.afyareport.domain.Keys270
import ke.co.afyareport.domain.lettersOf
import ke.co.afyareport.domain.properName
import ke.co.afyareport.domain.visitToEnrolment
import ke.co.afyareport.ui.common.EditCellDialog
import ke.co.afyareport.ui.common.RegisterLayout
import ke.co.afyareport.ui.common.rememberRegisterPdfExport
import ke.co.afyareport.ui.report.RegisterPdfSpec
import ke.co.afyareport.ui.common.KeyBookCard
import ke.co.afyareport.ui.common.Notice
import ke.co.afyareport.ui.theme.AfyaTopBar
import ke.co.afyareport.ui.theme.Button
import ke.co.afyareport.ui.theme.EyebrowStyle
import ke.co.afyareport.ui.theme.FilterChip
import ke.co.afyareport.ui.theme.GridColumn
import ke.co.afyareport.ui.theme.OutlinedButton
import ke.co.afyareport.ui.theme.OutlinedTextField
import ke.co.afyareport.ui.theme.RegisterGrid
import ke.co.afyareport.ui.theme.RegisterSort
import ke.co.afyareport.ui.theme.SortButton
import ke.co.afyareport.ui.theme.compareNumbers
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val dateFmt = DateTimeFormatter.ofPattern("d/M/yy")
private val dobFmt = DateTimeFormatter.ofPattern("d/M/yyyy")
private val C = TextAlign.Center
private val L = TextAlign.Start

/** MOH 270, newer edition: columns A to Q exactly as printed, then one app-only column. */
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
    GridColumn("Remarks", 150.dp, L, "Q"),
    GridColumn("Next visit\n(TCA)\nApp only", 84.dp, C, "+")
)

/** Which field each column edits. Serial Number is worked out, so it has none. */
private val columnFields = listOf(
    null, "date", "patientNo", "name", "dob", "sex", "phone", "subCounty", "village", "landmark",
    "supporter", "diagnosis", "yearOfDiagnosis", "complications", "treatment", "nhif", "remarks", "tca"
)

private val tcaSpec = FieldSpec("tca", "Next visit (TCA, app only)", FieldKind.DATE)

private class Line(
    val patient: PatientEntity,
    val cells: List<String>,
    val vals: Map<String, String>,
    val day: LocalDate,
    val latestVisitId: Long?,
    val tca: Long?
)

private fun dayOf(v: String?): LocalDate? = v?.toLongOrNull()?.let { LocalDate.ofEpochDay(it) }

private class Enrolment(val p: PatientEntity, val vals: Map<String, String>, val day: LocalDate)

private fun build(
    patients: List<PatientEntity>,
    visits: List<VisitEntity>,
    entries: Map<Long, Map<String, String>>,
    tcaByVisit: Map<Long, Long>
): List<Line> {
    val byPatient = visits.groupBy { it.patientId }
    val first = byPatient.mapValues { (_, v) -> v.minWithOrNull(compareBy<VisitEntity>({ it.visitDate }, { it.id })) }
    val latest = byPatient.mapValues { (_, v) -> v.maxWithOrNull(compareBy<VisitEntity>({ it.visitDate }, { it.id })) }

    val ordered = patients.map { p ->
        val fv = first[p.id]
        val vals = entries[p.id] ?: fv?.let { visitToEnrolment(it) } ?: emptyMap()
        val day = dayOf(vals["date"]) ?: fv?.let { LocalDate.ofEpochDay(it.visitDate) }
            ?: Instant.ofEpochMilli(p.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()
        Enrolment(p, vals, day)
    }.sortedWith(
        compareBy<Enrolment> { it.day }
            .thenComparator { x, y -> compareNumbers(x.p.patientNo, y.p.patientNo) }
            .thenBy { it.p.id }
    )

    return ordered.mapIndexed { index, r ->
        val v = r.vals
        fun t(id: String) = v[id].orEmpty()
        val supporter = t("supporter").ifBlank {
            listOf(t("supporterContact"), t("supporterRelationship")).filter { it.isNotBlank() }.joinToString(" ")
        }
        val dob = dayOf(v["dob"])?.format(dobFmt) ?: r.p.age?.let { "~${it}y" }.orEmpty()
        val lv = latest[r.p.id]
        val tca = lv?.let { tcaByVisit[it.id] }
        Line(
            r.p,
            listOf(
                (index + 1).toString(),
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
                t("remarks"),
                tca?.let { LocalDate.ofEpochDay(it).format(dateFmt) }.orEmpty()
            ),
            v,
            r.day,
            lv?.id,
            tca
        )
    }
}

private fun currentValue(line: Line, id: String): String = when (id) {
    "patientNo" -> line.patient.patientNo
    "name" -> line.patient.name
    "sex" -> line.patient.sex
    "tca" -> line.tca?.toString().orEmpty()
    else -> line.vals[id].orEmpty()
}

/** Saves one edited cell. Returns a message when it could not be saved. */
private suspend fun saveCell(context: Context, repo: Repo, line: Line, id: String, v: String): String? {
    val p = line.patient
    val today = LocalDate.now()
    when (id) {
        "patientNo" -> {
            if (v.isBlank()) return "A patient number cannot be removed here."
            return if (repo.giveNumber(p.id, v)) null else "That number belongs to another patient."
        }
        "name" -> { repo.dao.updatePatient(p.copy(name = properName(v))); return null }
        "sex" -> { repo.dao.updatePatient(p.copy(sex = v)); return null }
        "tca" -> {
            val visitId = line.latestVisitId ?: return "Add a visit for this patient first."
            val dao = AppDatabase.get(context).extraDao()
            if (v.isBlank()) dao.delete(visitId) else dao.put(VisitExtraEntity(visitId, v.toLongOrNull()))
            return null
        }
    }
    val vals = line.vals.toMutableMap()
    if (v.isBlank()) vals.remove(id) else vals[id] = v
    if (id == "dob" && v.isNotBlank()) {
        val dob = LocalDate.ofEpochDay(v.toLong())
        repo.dao.updatePatient(p.copy(age = Period.between(dob, today).years, ageAsOf = today.toEpochDay()))
    }
    AppDatabase.get(context).entryDao().put(RegisterEntryEntity("moh270", p.id, valuesToJson(vals)))
    return null
}

@Composable
fun PermanentRegisterScreen(
    repo: Repo,
    onBack: () -> Unit,
    onOpenPatient: (Long) -> Unit,
    onAdd: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val patients by repo.dao.observePatients().collectAsState(initial = emptyList())
    val visits by repo.dao.observeVisits().collectAsState(initial = emptyList())
    val entryFlow = remember { AppDatabase.get(context).entryDao().observe("moh270") }
    val entryRows by entryFlow.collectAsState(initial = emptyList())
    val extraFlow = remember { AppDatabase.get(context).extraDao().observeAll() }
    val extraRows by extraFlow.collectAsState(initial = emptyList())
    var query by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf(true) }
    var sort by remember { mutableStateOf(RegisterSort.DATE_DESC) }
    var editing by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    val entries = remember(entryRows) { entryRows.associate { it.patientId to parseValues(it.valuesJson) } }
    val tcaByVisit = remember(extraRows) { extraRows.mapNotNull { e -> e.tca?.let { e.visitId to it } }.toMap() }
    val lines = remember(patients, visits, entries, tcaByVisit) { build(patients, visits, entries, tcaByVisit) }
    val shown = remember(lines, query) {
        val q = query.trim()
        if (q.isEmpty()) lines
        else lines.filter { it.patient.patientNo.contains(q, ignoreCase = true) || it.patient.name.contains(q, ignoreCase = true) }
    }
    val sorted = remember(shown, sort) {
        when (sort) {
            RegisterSort.DATE_ASC -> shown.sortedWith(
                compareBy<Line> { it.day }.thenComparator { a, b -> compareNumbers(a.patient.patientNo, b.patient.patientNo) }.thenBy { it.patient.id }
            )
            RegisterSort.DATE_DESC -> shown.sortedWith(
                compareByDescending<Line> { it.day }.thenComparator { a, b -> compareNumbers(a.patient.patientNo, b.patient.patientNo, descending = true) }
                    .thenByDescending { it.patient.id }
            )
            RegisterSort.NUMBER_ASC -> shown.sortedWith(
                Comparator<Line> { a, b -> compareNumbers(a.patient.patientNo, b.patient.patientNo) }.thenBy { it.day }.thenBy { it.patient.id }
            )
            RegisterSort.NUMBER_DESC -> shown.sortedWith(
                Comparator<Line> { a, b -> compareNumbers(a.patient.patientNo, b.patient.patientNo, descending = true) }.thenBy { it.day }.thenBy { it.patient.id }
            )
        }
    }

    val exportPdf = rememberRegisterPdfExport { notice = it }
    val pdfSpec = RegisterPdfSpec(
        moh = "MOH 270",
        title = "Diabetes & Hypertension Comprehensive Care Center - Permanent Register (MOH 270)",
        subtitle = sorted.size.toString() + " patients - printed in " + sort.label.lowercase(),
        columns = columns,
        frozen = 4,
        rows = sorted.map { it.cells },
        fileName = "MOH270-${LocalDate.now()}.pdf",
        keys = KeyBook.moh270
    )

    editing?.let { (r, c) ->
        val line = sorted.getOrNull(r)
        val id = columnFields.getOrNull(c)
        val spec = if (id == "tca") tcaSpec else Fields270.all.firstOrNull { it.id == id }
        if (line != null && id != null && spec != null) {
            EditCellDialog(
                title = spec.label,
                specs = listOf(spec),
                initial = mapOf(id to currentValue(line, id)),
                onSave = { m ->
                    editing = null
                    scope.launch { notice = saveCell(context, repo, line, id, m[id].orEmpty()) }
                },
                onDismiss = { editing = null }
            )
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { AfyaTopBar(title = "Permanent register", onBack = onBack) }
    ) { padding ->
        RegisterLayout(
            eyebrow = "MOH 270 - ${lines.size} ENROLLED" + if (query.isNotBlank()) " - ${shown.size} SHOWN" else "",
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 12.dp),
            notice = notice,
            tools = {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SortButton(sort, { sort = it })
                    FilterChip(selected = pin, onClick = { pin = !pin }, label = { Text("Pin first columns") })
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search by name or patient number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Tap a cell to edit it. Long press a row for the patient summary.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            actions = {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = { showKey = !showKey }, modifier = Modifier.weight(1f)) {
                        Text(if (showKey) "Hide key" else "Show key")
                    }
                    OutlinedButton(onClick = { exportPdf(pdfSpec) }, modifier = Modifier.weight(1f)) { Text("Export PDF") }
                    Button(onClick = onAdd, modifier = Modifier.weight(1f)) { Text("Enrol a patient") }
                }
                if (showKey) KeyBookCard(KeyBook.moh270, Modifier.padding(bottom = 10.dp))
            },
            grid = { gridModifier ->
                RegisterGrid(
                    columns = columns,
                    rows = sorted.map { it.cells },
                    frozen = if (pin) 4 else 0,
                    modifier = gridModifier,
                    emptyText = if (lines.isEmpty()) "No patients enrolled yet." else "No match.",
                    onCellClick = { r, c ->
                        val id = columnFields.getOrNull(c)
                        when {
                            id == null -> notice = "Serial Number is worked out from the enrolment date, so it cannot be edited."
                            id == "tca" && sorted.getOrNull(r)?.latestVisitId == null ->
                                notice = "Add a visit for this patient first. The TCA belongs to a visit."
                            else -> { notice = null; editing = r to c }
                        }
                    },
                    onRowLongClick = { idx -> onOpenPatient(sorted[idx].patient.id) }
                )
            }
        )
    }
}
