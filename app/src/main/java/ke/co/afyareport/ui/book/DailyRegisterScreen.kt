package ke.co.afyareport.ui.book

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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ke.co.afyareport.data.AppDatabase
import ke.co.afyareport.data.PatientEntity
import ke.co.afyareport.data.Repo
import ke.co.afyareport.data.VisitEntity
import ke.co.afyareport.data.VisitExtraEntity
import ke.co.afyareport.data.giveNumber
import ke.co.afyareport.domain.FieldSpec
import ke.co.afyareport.domain.KeyBook
import ke.co.afyareport.domain.Keys
import ke.co.afyareport.domain.asDate
import ke.co.afyareport.domain.bmiOf
import ke.co.afyareport.domain.labelOf
import ke.co.afyareport.domain.properName
import ke.co.afyareport.ui.common.EditCellDialog
import androidx.compose.ui.graphics.Color
import ke.co.afyareport.ui.audit.AuditFocus
import ke.co.afyareport.ui.common.RegisterLayout
import ke.co.afyareport.ui.common.rememberRegisterPdfExport
import ke.co.afyareport.ui.report.RegisterPdfSpec
import ke.co.afyareport.ui.common.KeyBookCard
import ke.co.afyareport.ui.common.MonthSelector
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
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateFmt = DateTimeFormatter.ofPattern("d/M/yy")
private val C = TextAlign.Center
private val L = TextAlign.Start

/** MOH 222, revised July 2022: columns A to AA exactly as printed, then one app-only column. Blood Sugar (O) has two sub-columns. */
private val columns = listOf(
    GridColumn("Date", 52.dp, C, "A"),
    GridColumn("Patient\nNo.", 56.dp, C, "B"),
    GridColumn("Patient Name", 100.dp, L, "C"),
    GridColumn("Age\n(in years)", 60.dp, C, "D"),
    GridColumn("Sex:\nIndicate\n(M/F/others)", 76.dp, C, "E"),
    GridColumn("Visit for\nthe month:\nF = first\nR = revisit", 76.dp, C, "F"),
    GridColumn("Weight\n(kg)", 54.dp, C, "G"),
    GridColumn("Height\n(cm)", 54.dp, C, "H"),
    GridColumn("BMI\n(Key 1)", 70.dp, C, "I"),
    GridColumn("Waist\nCircum-\nference", 70.dp, C, "J"),
    GridColumn("BP\n(mmHg)", 70.dp, C, "K"),
    GridColumn("HTN\n(Key 2)", 58.dp, C, "L"),
    GridColumn("Diabetes\n(Key 2)", 66.dp, C, "M"),
    GridColumn("Both diabetes\n(DM) and\nhypertension\n(HTN)\n(Key 2)", 92.dp, C, "N"),
    GridColumn("Blood Sugar\n(mmol/L)\nRBS", 76.dp, C, "O"),
    GridColumn("Blood Sugar\n(mmol/L)\nFBS", 76.dp, C, "O"),
    GridColumn("HbA1C (%)\nwithin\n3 months", 72.dp, C, "P"),
    GridColumn("Diagnosis\n(Key 3)", 70.dp, C, "Q"),
    GridColumn("Complications /\nComorbidities\nDiagnosed\n(Key 4)", 104.dp, C, "R"),
    GridColumn("Treatment\n(Key 5)", 74.dp, C, "S"),
    GridColumn("Diabetic\nFoot\nScreening\n(Y/N)", 70.dp, C, "T"),
    GridColumn("Diabetic\nFoot\n(New, Known,\nNill)", 80.dp, C, "U"),
    GridColumn("Foot Risk\nAssessment\n(Key 6-A/B)", 84.dp, C, "V"),
    GridColumn("Footcare\nOutcome\n(Key 7)", 72.dp, C, "W"),
    GridColumn("Screened\nfor TB\n(Y/N)", 66.dp, C, "X"),
    GridColumn("TB status\nafter\nscreening\n(Key 8)", 78.dp, C, "Y"),
    GridColumn("Active\nNHIF", 56.dp, C, "Z"),
    GridColumn("Remarks", 150.dp, L, "AA"),
    GridColumn("To come\nagain (TCA)\nApp only", 96.dp, C, "+"),
    GridColumn("Visit\ncount\nApp only", 62.dp, C, "+"),
    GridColumn("Same patient\nthis month\nApp only", 92.dp, C, "+")
)

/** The fields each column edits, in the same order as [columns]. BMI is worked out, so it has none. */
private val columnEditors: List<List<String>?> = listOf(
    listOf("date"), listOf("patientNo"), listOf("name"), listOf("age"), listOf("sex"), listOf("visitMark"),
    listOf("weight"), listOf("height"), null, listOf("waist"), listOf("bpSys", "bpDia"),
    listOf("condition", "status"), listOf("condition", "status"), listOf("condition", "status"),
    listOf("rbs"), listOf("fbs"), listOf("hba1c"), listOf("diagnosis"), listOf("complications"), listOf("treatment"),
    listOf("footScreened"), listOf("diabeticFoot"), listOf("footRisk"), listOf("footOutcome"),
    listOf("tbScreened"), listOf("tbStatus"), listOf("nhif"), listOf("remarks"), listOf("tca"),
    null,
    null
)

private class Line(
    val patientId: Long,
    val visitId: Long,
    val search: String,
    val cells: List<String>,
    val date: Long,
    val number: String
)

private fun num(d: Double?): String =
    d?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: ""

/** "a1,b2" or "be" becomes "a, b". Words such as NIL are left alone. */
private fun codes(raw: String, keepDigits: Boolean = false): String {
    if (raw.isBlank()) return ""
    if (raw.length > 1 && raw.all { it.isUpperCase() }) return raw
    val pattern = if (keepDigits) Regex("[a-zA-Z]\\d*") else Regex("[a-zA-Z]")
    return pattern.findAll(raw).map { it.value }.distinct().joinToString(", ")
}

private fun bmiBand(b: Double): String = when {
    b < 18.5 -> "a"
    b < 25.0 -> "b"
    b < 30.0 -> "c"
    else -> "d"
}

/** F for the first visit of the month, R for each revisit. What was entered wins; otherwise it is worked out from the dates. */
private fun visitMark(v: VisitEntity, all: List<VisitEntity>): String {
    v.visitNo?.let { return if (it <= 1) "F" else "R" }
    val month = YearMonth.from(v.visitDate.asDate())
    val earlier = all.count {
        it.patientId == v.patientId && YearMonth.from(it.visitDate.asDate()) == month &&
            (it.visitDate < v.visitDate || (it.visitDate == v.visitDate && it.id < v.id))
    }
    return if (earlier == 0) "F" else "R"
}

/** Adds two app-only cells to every line: the visit's place in the month (earliest = 1) and "k of n" for a patient seen more than once that month. */
private fun addVisitCounts(list: List<Line>): List<Line> {
    val order = list.sortedWith(compareBy<Line>({ it.date }, { it.visitId }))
    val seq = HashMap<Long, Int>()
    order.forEachIndexed { i, l -> seq[l.visitId] = i + 1 }
    val kth = HashMap<Long, String>()
    order.groupBy { it.patientId }.values.forEach { g ->
        if (g.size >= 2) g.forEachIndexed { k, l -> kth[l.visitId] = "${k + 1} of ${g.size}" }
    }
    return list.map { l ->
        Line(
            patientId = l.patientId, visitId = l.visitId, search = l.search,
            cells = l.cells + listOf((seq[l.visitId] ?: 0).toString(), kth[l.visitId].orEmpty()),
            date = l.date, number = l.number
        )
    }
}

private fun buildLines(
    patients: List<PatientEntity>,
    visits: List<VisitEntity>,
    month: YearMonth,
    tca: Map<Long, Long>
): List<Line> {
    val byId = patients.associateBy { it.id }
    return visits.filter { YearMonth.from(it.visitDate.asDate()) == month }.map { v ->
        val p = byId[v.patientId]
        val mark = v.status.ifBlank { "x" }
        val bmi = bmiOf(v.weightKg, v.heightCm)?.toString()?.toDoubleOrNull()
        Line(
            v.patientId,
            v.id,
            (p?.patientNo.orEmpty() + " " + p?.name.orEmpty()),
            listOf(
                v.visitDate.asDate().format(dateFmt),
                p?.patientNo.orEmpty(),
                p?.name.orEmpty(),
                v.age?.toString().orEmpty(),
                v.sex,
                visitMark(v, visits),
                num(v.weightKg),
                num(v.heightCm),
                bmi?.let { String.format(Locale.US, "%.1f (%s)", it, bmiBand(it)) }.orEmpty(),
                num(v.waistCm),
                if (v.bpSys != null && v.bpDia != null) "${v.bpSys}/${v.bpDia}" else "",
                if (v.condition == "HTN") mark else "",
                if (v.condition == "DM") mark else "",
                if (v.condition == "BOTH") mark else "",
                num(v.rbs),
                num(v.fbs),
                num(v.hba1c),
                codes(v.diagnosis),
                codes(v.complications, keepDigits = true),
                codes(v.treatment),
                v.footScreened,
                if (v.diabeticFoot.isBlank()) "" else Keys.diabeticFoot.labelOf(v.diabeticFoot),
                v.footRisk,
                codes(v.footOutcome),
                v.tbScreened,
                v.tbStatus,
                v.nhif,
                v.remarks,
                tca[v.id]?.let { LocalDate.ofEpochDay(it).format(dateFmt) }.orEmpty()
            ),
            v.visitDate,
            p?.patientNo.orEmpty()
        )
    }
}

private fun initialValues(ids: List<String>, column: Int, visit: VisitEntity, patient: PatientEntity?, tca: Map<Long, Long>): Map<String, String> =
    ids.associateWith { id ->
        when (id) {
            "patientNo" -> patient?.patientNo.orEmpty()
            "name" -> patient?.name.orEmpty()
            "tca" -> tca[visit.id]?.toString().orEmpty()
            "condition" -> visit.condition.ifBlank {
                when (column) { 11 -> "HTN"; 12 -> "DM"; 13 -> "BOTH"; else -> "" }
            }
            else -> VisitCells.read(visit, id)
        }
    }

private fun dialogTitle(ids: List<String>, specs: List<FieldSpec>): String = when {
    "bpSys" in ids -> "Blood pressure (mmHg)"
    "diagnosisDm" in ids -> "Diagnosis (Key 3)"
    "condition" in ids -> "Condition and status"
    specs.size == 1 -> specs[0].label
    else -> "Edit"
}

/** Saves what was edited in one tapped cell. Returns a message when something could not be saved. */
private suspend fun saveVisitCells(context: Context, repo: Repo, visit: VisitEntity, edits: Map<String, String>): String? {
    var v = visit
    for ((id, x) in edits) {
        when (id) {
            "patientNo" -> {
                val current = repo.dao.getPatient(v.patientId)?.patientNo.orEmpty()
                if (x.isNotBlank() && x != current && !repo.giveNumber(v.patientId, x)) return "That number belongs to another patient."
            }
            "name" -> repo.dao.getPatient(v.patientId)?.let { repo.dao.updatePatient(it.copy(name = properName(x))) }
            "tca" -> {
                val dao = AppDatabase.get(context).extraDao()
                if (x.isBlank()) dao.delete(v.id) else dao.put(VisitExtraEntity(v.id, x.toLongOrNull()))
            }
            else -> v = VisitCells.write(v, id, x)
        }
    }
    if (v != visit) repo.dao.updateVisit(v.copy(updatedAt = System.currentTimeMillis()))
    return null
}

@Composable
fun DailyRegisterScreen(
    repo: Repo,
    onBack: () -> Unit,
    onOpenPatient: (Long) -> Unit,
    onEditVisit: (Long) -> Unit = {},
    onAdd: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val patients by repo.dao.observePatients().collectAsState(initial = emptyList())
    val visits by repo.dao.observeVisits().collectAsState(initial = emptyList())
    val extraFlow = remember { AppDatabase.get(context).extraDao().observeAll() }
    val extraRows by extraFlow.collectAsState(initial = emptyList())
    val tca = remember(extraRows) { extraRows.mapNotNull { e -> e.tca?.let { e.visitId to it } }.toMap() }
    var month by remember { mutableStateOf(YearMonth.now()) }
    var initialized by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf(true) }
    var sort by remember { mutableStateOf(RegisterSort.DATE_DESC) }
    var editing by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var notice by remember { mutableStateOf<String?>(AuditFocus.hint.ifBlank { null }) }

    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { AuditFocus.clear() } }
    LaunchedEffect(visits.isEmpty()) {
        if (!initialized && visits.isNotEmpty()) {
            val focusVisit = visits.firstOrNull { it.id == AuditFocus.visitId }
            month = YearMonth.from((focusVisit?.visitDate ?: visits.maxOf { it.visitDate }).asDate())
            initialized = true
        }
    }

    val months = remember(visits) { visits.map { YearMonth.from(it.visitDate.asDate()) }.toSet() }
    val lines = remember(patients, visits, month, tca) { addVisitCounts(buildLines(patients, visits, month, tca)) }
    val shown = remember(lines, query) {
        val q = query.trim()
        if (q.isEmpty()) lines else lines.filter { l -> l.cells.any { it.contains(q, ignoreCase = true) } }
    }
    val sorted = remember(shown, sort) {
        when (sort) {
            RegisterSort.DATE_ASC -> shown.sortedWith(compareBy<Line>({ it.date }, { it.visitId }))
            RegisterSort.DATE_DESC -> shown.sortedWith(compareByDescending<Line> { it.date }.thenByDescending { it.visitId })
            RegisterSort.NUMBER_ASC -> shown.sortedWith(
                Comparator<Line> { a, b -> compareNumbers(a.number, b.number) }.thenBy { it.date }.thenBy { it.visitId }
            )
            RegisterSort.NUMBER_DESC -> shown.sortedWith(
                Comparator<Line> { a, b -> compareNumbers(a.number, b.number, descending = true) }.thenBy { it.date }.thenBy { it.visitId }
            )
        }
    }

    val tintOf = remember(lines) {
        val palette = listOf(Color(0xFFFFEFC2), Color(0xFFDCEBF7), Color(0xFFF6DDE5), Color(0xFFDDF0D6))
        val multi = lines.groupBy { it.patientId }.filter { it.value.size >= 2 }.keys.sorted()
        multi.mapIndexed { i, id -> id to palette[i % palette.size] }.toMap()
    }
    val focusRow = if (AuditFocus.visitId > 0L) sorted.indexOfFirst { it.visitId == AuditFocus.visitId } else -1
    val focusCols = columns.indices.filter { columns[it].letter in AuditFocus.columns }.toSet()
    val exportPdf = rememberRegisterPdfExport { notice = it }
    val pdfSpec = RegisterPdfSpec(
        moh = "MOH 222",
        title = "Diabetes and Hypertension Comprehensive Care - Daily Activity Register (MOH 222)",
        subtitle = month.month.getDisplayName(java.time.format.TextStyle.FULL, Locale.getDefault()) + " " + month.year +
            " - " + sorted.size + " visits",
        columns = columns,
        frozen = 3,
        rows = sorted.map { it.cells },
        fileName = "MOH222-$month.pdf",
        keys = KeyBook.moh222
    )

    editing?.let { (r, c) ->
        val line = sorted.getOrNull(r)
        val ids = columnEditors.getOrNull(c)
        val visit = line?.let { l -> visits.firstOrNull { it.id == l.visitId } }
        if (visit != null && ids != null) {
            val shownIds = if (ids == listOf("diagnosis") && visit.condition != "DM" && visit.condition != "HTN") listOf("diagnosisDm", "diagnosisHtn") else ids
            val specs = shownIds.mapNotNull { VisitCells.spec(it, visit.condition) }
            val patient = patients.firstOrNull { it.id == visit.patientId }
            EditCellDialog(
                title = dialogTitle(shownIds, specs),
                specs = specs,
                initial = initialValues(shownIds, c, visit, patient, tca),
                onSave = { edits ->
                    editing = null
                    scope.launch { notice = saveVisitCells(context, repo, visit, edits) }
                },
                onDismiss = { editing = null },
                extraAction = {
                    TextButton(onClick = { editing = null; onEditVisit(visit.id) }) { Text("Open the full visit form") }
                }
            )
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { AfyaTopBar(title = "Daily register", onBack = onBack) }
    ) { padding ->
        RegisterLayout(
            eyebrow = "MOH 222 - ${lines.size} VISITS" + if (query.isNotBlank()) " - ${shown.size} SHOWN" else "",
            query = query,
            onQuery = { query = it },
            matchText = if (query.isBlank()) "" else "${shown.size} of ${lines.size} rows match",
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
                MonthSelector(month = month, onChange = { month = it }, monthsWithData = months, label = null)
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
                    Button(onClick = onAdd, modifier = Modifier.weight(1f)) { Text("Add a visit") }
                }
                if (showKey) KeyBookCard(KeyBook.moh222, Modifier.padding(bottom = 10.dp))
            },
            grid = { gridModifier ->
                RegisterGrid(
                    rowTint = { idx -> if (idx == focusRow) Color(0xFFFFE08A) else sorted.getOrNull(idx)?.let { tintOf[it.patientId] } },
                    markCell = { r, c -> r == focusRow && c in focusCols },
                    scrollTo = focusRow,
                    highlight = query.trim(),
                    columns = columns,
                    rows = sorted.map { it.cells },
                    frozen = if (pin) 3 else 0,
                    modifier = gridModifier,
                    emptyText = if (lines.isEmpty()) "No visits in this month." else "No match.",
                    onCellClick = { r, c ->
                        if (columnEditors.getOrNull(c) == null) {
                            notice = if (c == 8) "BMI is worked out from weight and height, so it cannot be edited." else "This column is worked out by the app, so it cannot be edited."
                        } else {
                            notice = null
                            editing = r to c
                        }
                    },
                    onRowLongClick = { idx -> onOpenPatient(sorted[idx].patientId) }
                )
            }
        )
    }
}
