package ke.co.afyareport.ui.book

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ke.co.afyareport.data.PatientEntity
import ke.co.afyareport.data.Repo
import ke.co.afyareport.data.VisitEntity
import ke.co.afyareport.domain.KeyBook
import ke.co.afyareport.domain.Keys
import ke.co.afyareport.domain.asDate
import ke.co.afyareport.domain.bmiOf
import ke.co.afyareport.domain.labelOf
import ke.co.afyareport.ui.common.KeyBookCard
import ke.co.afyareport.ui.common.MonthSelector
import ke.co.afyareport.ui.theme.AfyaTopBar
import ke.co.afyareport.ui.theme.Button
import ke.co.afyareport.ui.theme.EyebrowStyle
import ke.co.afyareport.ui.theme.FilterChip
import ke.co.afyareport.ui.theme.GridColumn
import ke.co.afyareport.ui.theme.OutlinedButton
import ke.co.afyareport.ui.theme.OutlinedTextField
import ke.co.afyareport.ui.theme.RegisterGrid
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Newest visit at the top. Set to false to read it like the book, oldest first. */
private const val NEWEST_FIRST = true

private val dateFmt = DateTimeFormatter.ofPattern("d/M/yy")
private val C = TextAlign.Center
private val L = TextAlign.Start

/** MOH 222, revised July 2022: columns A to AA exactly as printed. Blood Sugar (O) has two sub-columns. */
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
    GridColumn("Remarks", 150.dp, L, "AA")
)

private class Line(val patientId: Long, val visitId: Long, val search: String, val cells: List<String>)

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

/** F for the first visit of the month, R for each revisit. The month's visit count is 1 plus the number of R's. */
private fun visitMark(v: VisitEntity, all: List<VisitEntity>): String {
    val month = YearMonth.from(v.visitDate.asDate())
    val earlier = all.count {
        it.patientId == v.patientId && YearMonth.from(it.visitDate.asDate()) == month &&
            (it.visitDate < v.visitDate || (it.visitDate == v.visitDate && it.id < v.id))
    }
    return if (earlier == 0) "F" else "R"
}

private fun buildLines(patients: List<PatientEntity>, visits: List<VisitEntity>, month: YearMonth): List<Line> {
    val byId = patients.associateBy { it.id }
    val inMonth = visits
        .filter { YearMonth.from(it.visitDate.asDate()) == month }
        .sortedWith(compareBy<VisitEntity>({ it.visitDate }, { it.id }))
    val out = inMonth.map { v ->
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
                v.remarks
            )
        )
    }
    return if (NEWEST_FIRST) out.reversed() else out
}

@Composable
fun DailyRegisterScreen(
    repo: Repo,
    onBack: () -> Unit,
    onOpenPatient: (Long) -> Unit,
    onEditVisit: (Long) -> Unit = {},
    onAdd: () -> Unit
) {
    val patients by repo.dao.observePatients().collectAsState(initial = emptyList())
    val visits by repo.dao.observeVisits().collectAsState(initial = emptyList())
    var month by remember { mutableStateOf(YearMonth.now()) }
    var initialized by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf(true) }

    LaunchedEffect(visits.isEmpty()) {
        if (!initialized && visits.isNotEmpty()) {
            month = YearMonth.from(visits.maxOf { it.visitDate }.asDate())
            initialized = true
        }
    }

    val months = remember(visits) { visits.map { YearMonth.from(it.visitDate.asDate()) }.toSet() }
    val lines = remember(patients, visits, month) { buildLines(patients, visits, month) }
    val shown = remember(lines, query) {
        val q = query.trim()
        if (q.isEmpty()) lines else lines.filter { it.search.contains(q, ignoreCase = true) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { AfyaTopBar(title = "Daily register", onBack = onBack) }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 12.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "MOH 222 - ${lines.size} VISITS" + if (query.isNotBlank()) " - ${shown.size} SHOWN" else "",
                    style = EyebrowStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilterChip(selected = pin, onClick = { pin = !pin }, label = { Text("Pin first columns") })
            }
            MonthSelector(month = month, onChange = { month = it }, monthsWithData = months, label = null)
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
                frozen = if (pin) 3 else 0,
                modifier = Modifier.weight(1f),
                emptyText = if (lines.isEmpty()) "No visits in this month." else "No match.",
                onRowClick = { idx -> onEditVisit(shown[idx].visitId) },
                onRowLongClick = { idx -> onOpenPatient(shown[idx].patientId) }
            )
            Row(
                Modifier.fillMaxWidth().padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = { showKey = !showKey }, modifier = Modifier.weight(1f)) {
                    Text(if (showKey) "Hide key" else "Show key")
                }
                Button(onClick = onAdd, modifier = Modifier.weight(1f)) { Text("Add a visit") }
            }
            if (showKey) KeyBookCard(KeyBook.moh222, Modifier.padding(bottom = 10.dp))
        }
    }
}
