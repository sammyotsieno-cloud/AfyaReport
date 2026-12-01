package ke.co.afyareport.ui.book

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
import androidx.compose.runtime.LaunchedEffect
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
import ke.co.afyareport.domain.asDate
import ke.co.afyareport.domain.bmiOf
import ke.co.afyareport.domain.labelOf
import ke.co.afyareport.ui.common.MonthSelector
import ke.co.afyareport.ui.theme.AfyaTopBar
import ke.co.afyareport.ui.theme.Button
import ke.co.afyareport.ui.theme.Card
import ke.co.afyareport.ui.theme.EyebrowStyle
import ke.co.afyareport.ui.theme.GridColumn
import ke.co.afyareport.ui.theme.OutlinedButton
import ke.co.afyareport.ui.theme.OutlinedTextField
import ke.co.afyareport.ui.theme.RegisterGrid
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** Newest visit at the top. Set to false to read it like the book, oldest first. */
private const val NEWEST_FIRST = true

private val dateFmt = DateTimeFormatter.ofPattern("d/M/yy")
private val C = TextAlign.Center

private val columns = listOf(
    GridColumn("Patient\nNo.", 62.dp, C),
    GridColumn("Date", 58.dp, C),
    GridColumn("Serial\nNo.", 46.dp, C),
    GridColumn("Age\n(years)", 52.dp, C),
    GridColumn("Sex", 40.dp, C),
    GridColumn("First /\nRevisit", 56.dp, C),
    GridColumn("WT\n(kg)", 52.dp, C),
    GridColumn("HT\n(cm)", 52.dp, C),
    GridColumn("WC\n(cm)", 52.dp, C),
    GridColumn("BMI", 50.dp, C),
    GridColumn("BP", 70.dp, C),
    GridColumn("HTN", 58.dp, C),
    GridColumn("DM", 58.dp, C),
    GridColumn("RBS", 50.dp, C),
    GridColumn("FBS", 50.dp, C),
    GridColumn("HbA1c\n(%)", 56.dp, C),
    GridColumn("Diagnosis", 76.dp, C),
    GridColumn("Complications", 104.dp, C),
    GridColumn("Treatment", 80.dp, C),
    GridColumn("Foot\nscreened", 62.dp, C),
    GridColumn("Diabetic\nfoot", 64.dp, C),
    GridColumn("Foot\nrisk", 50.dp, C),
    GridColumn("Foot-care\noutcome", 74.dp, C),
    GridColumn("TB\nscreened", 62.dp, C),
    GridColumn("TB\nstatus", 56.dp, C),
    GridColumn("NHIF\n(Y/N)", 52.dp, C),
    GridColumn("Remarks", 150.dp)
)

private class Line(val patientId: Long, val search: String, val cells: List<String>)

private fun dash(s: String?): String = if (s.isNullOrBlank()) "-" else s

private fun num(d: Double?): String =
    d?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "-"

/** "a1,b2" or "be" becomes "a, b". Words such as NIL are left alone. */
private fun codes(raw: String, keepDigits: Boolean = false): String {
    if (raw.isBlank()) return "-"
    if (raw.length > 1 && raw.all { it.isUpperCase() }) return raw
    val pattern = if (keepDigits) Regex("[a-zA-Z]\\d*") else Regex("[a-zA-Z]")
    return pattern.findAll(raw).map { it.value }.distinct().joinToString(", ")
}

private fun buildLines(patients: List<PatientEntity>, visits: List<VisitEntity>, month: YearMonth): List<Line> {
    val byId = patients.associateBy { it.id }
    val firstVisit = visits.groupBy { it.patientId }
        .mapValues { (_, v) -> v.minWithOrNull(compareBy<VisitEntity>({ it.visitDate }, { it.id }))?.id }
    val inMonth = visits
        .filter { YearMonth.from(it.visitDate.asDate()) == month }
        .sortedWith(compareBy<VisitEntity>({ it.visitDate }, { it.id }))

    val serials = HashMap<Long, Int>()
    val out = inMonth.map { v ->
        val p = byId[v.patientId]
        val serial = (serials[v.visitDate] ?: 0) + 1
        serials[v.visitDate] = serial
        val statusWord = when (v.status) { "a" -> "New"; "b" -> "Known"; else -> "Yes" }
        val htn = if (v.condition == "HTN" || v.condition == "BOTH") statusWord else "-"
        val dm = if (v.condition == "DM" || v.condition == "BOTH") statusWord else "-"
        Line(
            v.patientId,
            (p?.patientNo.orEmpty() + " " + p?.name.orEmpty()),
            listOf(
                p?.patientNo ?: "?",
                v.visitDate.asDate().format(dateFmt),
                serial.toString(),
                v.age?.toString() ?: "-",
                dash(v.sex),
                if (v.id == firstVisit[v.patientId]) "F" else "R",
                num(v.weightKg),
                num(v.heightCm),
                num(v.waistCm),
                bmiOf(v.weightKg, v.heightCm)?.toString() ?: "-",
                if (v.bpSys != null && v.bpDia != null) "${v.bpSys}/${v.bpDia}" else "-",
                htn,
                dm,
                num(v.rbs),
                num(v.fbs),
                num(v.hba1c),
                codes(v.diagnosis),
                codes(v.complications, keepDigits = true),
                codes(v.treatment),
                dash(v.footScreened),
                if (v.diabeticFoot.isBlank()) "-" else Keys.diabeticFoot.labelOf(v.diabeticFoot),
                dash(v.footRisk),
                codes(v.footOutcome),
                dash(v.tbScreened),
                dash(v.tbStatus),
                dash(v.nhif),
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
    onAdd: () -> Unit
) {
    val patients by repo.dao.observePatients().collectAsState(initial = emptyList())
    val visits by repo.dao.observeVisits().collectAsState(initial = emptyList())
    var month by remember { mutableStateOf(YearMonth.now()) }
    var initialized by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }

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
            Text(
                "MOH 222 - ${lines.size} VISITS THIS MONTH" + if (query.isNotBlank()) " - ${shown.size} SHOWN" else "",
                style = EyebrowStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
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
                frozen = 2,
                modifier = Modifier.weight(1f),
                emptyText = if (lines.isEmpty()) "No visits in this month." else "No match.",
                onRowClick = { idx -> onOpenPatient(shown[idx].patientId) }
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
            if (showKey) {
                Card(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    Row(
                        Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState()).padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        KeyColumn("3. Diagnosis", Keys.diagnosis, Modifier.weight(1f))
                        KeyColumn("4. Complications", Keys.complicationKinds, Modifier.weight(1f))
                        KeyColumn("5. Treatment", Keys.treatment, Modifier.weight(1f))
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
